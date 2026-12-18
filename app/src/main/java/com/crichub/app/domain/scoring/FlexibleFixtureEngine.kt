package com.crichub.app.domain.scoring

import java.util.UUID
import kotlin.math.ceil

data class ReentryCandidate(
    val registration: TournamentRegistration,
    val eliminatedFromFixture: TournamentFixture,
    val attemptNumber: Int,
    val originalResultSummary: String,
)

data class RestructureImpactPreview(
    val removedFixtureNumbers: List<Int>,
    val updatedFixtureNumbers: List<Int>,
    val preservedStartedCount: Int,
    val preservedCompletedCount: Int,
    val summary: String,
)

data class MissingTeamResolutionResult(
    val updatedFixtures: List<TournamentFixture>,
    val updatedRegistrations: List<TournamentRegistration>,
    val updatedReentryEvents: List<TournamentReentryEvent>,
    val auditEntries: List<FixtureChangeAuditEntry>,
    val message: String,
)

object FlexibleFixtureEngine {

    private val defaultTimeSlots = listOf("08:00 AM", "10:30 AM", "01:30 PM", "04:00 PM")

    private sealed interface GenNode {
        val roundIndex: Int
        data class SlotLeaf(
            val label: String,
            val regId: String?,
            override val roundIndex: Int = 0,
        ) : GenNode

        data class MatchWinner(
            val fixtureId: String,
            val matchNumber: Int,
            override val roundIndex: Int,
        ) : GenNode
    }

    private data class DraftMatch(
        val id: String = UUID.randomUUID().toString(),
        val roundName: String,
        val dayNumber: Int,
        val roundIndex: Int,
        val bracketColumn: Int,
        val bracketOrder: Int,
        val leftNode: GenNode,
        val rightNode: GenNode,
        val groupName: String? = null,
        val qualificationGroup: String? = null,
        val leftSlotTypeOverride: FixtureSlotType? = null,
        val rightSlotTypeOverride: FixtureSlotType? = null,
        val leftSourceGroup: String? = null,
        val leftSourcePos: Int = 1,
        val rightSourceGroup: String? = null,
        val rightSourcePos: Int = 1,
    )

    fun buildDefaultDayConfigs(
        daysCount: Int,
        startDateLabel: String,
        expectedTeamCount: Int,
        qualifiersPerDay: Int = 1,
        endDateLabel: String = "",
    ): List<TournamentDayConfig> {
        return TournamentSchedulePlanner.buildCalendarDayConfigs(
            startDateLabel = startDateLabel,
            endDateLabel = endDateLabel,
            expectedTeamCount = expectedTeamCount,
            explicitDaysCount = daysCount.coerceIn(1, 30),
            qualifiersPerDay = qualifiersPerDay,
        )
    }

    fun generateTemplateFixtures(
        config: TournamentFixtureConfig,
        registrations: List<TournamentRegistration>,
        oversQuota: Int,
        defaultVenue: String,
        extraGrounds: List<String> = emptyList(),
        existingTeamNames: List<String> = emptyList(),
        teamAssignmentMode: TeamAssignmentMode = TeamAssignmentMode.MANUAL,
        autoAssignTeams: Boolean = config.autoPopulateFromConfirmed,
        startDateLabel: String = "TBD",
        endDateLabel: String = "",
    ): List<TournamentFixture> {
        val n = config.expectedTeamCount.coerceIn(2, 64)
        val safeDaysCount = config.daysCount.coerceIn(1, 30)
        val dayConfigs = if (config.dayConfigs.size >= safeDaysCount) {
            config.dayConfigs.sortedBy { it.dayNumber }.take(safeDaysCount)
        } else {
            buildDefaultDayConfigs(
                daysCount = safeDaysCount,
                startDateLabel = startDateLabel,
                expectedTeamCount = n,
                qualifiersPerDay = config.qualifiersPerDay,
                endDateLabel = endDateLabel,
            )
        }
        val grounds = (listOf(defaultVenue) + extraGrounds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { listOf("") }

        val effectiveSeedRegs = resolveSeededRegistrations(
            registrations = registrations,
            fallbackTeamNames = existingTeamNames,
            assignmentMode = teamAssignmentMode,
            autoAssign = autoAssignTeams,
        )

        val generated = when (config.template) {
            FixtureTemplate.CUSTOM -> emptyList()
            FixtureTemplate.LEAGUE -> buildLeagueFixtures(
                teamCount = n,
                dayConfigs = dayConfigs,
                oversQuota = oversQuota,
                grounds = grounds,
                firstTimeSlot = config.firstTimeSlot,
            )
            FixtureTemplate.LEAGUE_KNOCKOUT -> buildLeagueKnockoutFixtures(
                teamCount = n,
                dayConfigs = dayConfigs,
                finalMatchDay = config.finalMatchDay.coerceIn(1, safeDaysCount),
                oversQuota = oversQuota,
                grounds = grounds,
                firstTimeSlot = config.firstTimeSlot,
            )
            FixtureTemplate.DAY_WISE_KNOCKOUT -> {
                if (safeDaysCount <= 1 || config.schedulingMethod == FixtureSchedulingMethod.STANDARD_ROUND_WISE) {
                    buildClassicKnockoutFixtures(
                        teamCount = n,
                        dayConfigs = dayConfigs,
                        oversQuota = oversQuota,
                        grounds = grounds,
                        firstTimeSlot = config.firstTimeSlot,
                        distributeAcrossDays = safeDaysCount > 1,
                        finalMatchDay = config.finalMatchDay.coerceIn(1, safeDaysCount),
                    )
                } else {
                    buildDayWiseKnockoutFixtures(
                        teamCount = n,
                        dayConfigs = dayConfigs,
                        qualifiersPerDay = config.qualifiersPerDay,
                        finalMatchDay = config.finalMatchDay.coerceIn(1, safeDaysCount),
                        oversQuota = oversQuota,
                        grounds = grounds,
                        firstTimeSlot = config.firstTimeSlot,
                    )
                }
            }
            FixtureTemplate.CLASSIC_KNOCKOUT -> {
                if (config.schedulingMethod == FixtureSchedulingMethod.DAY_WISE_QUALIFICATION && safeDaysCount > 1) {
                    buildDayWiseKnockoutFixtures(
                        teamCount = n,
                        dayConfigs = dayConfigs,
                        qualifiersPerDay = config.qualifiersPerDay,
                        finalMatchDay = config.finalMatchDay.coerceIn(1, safeDaysCount),
                        oversQuota = oversQuota,
                        grounds = grounds,
                        firstTimeSlot = config.firstTimeSlot,
                    )
                } else {
                    buildClassicKnockoutFixtures(
                        teamCount = n,
                        dayConfigs = dayConfigs,
                        oversQuota = oversQuota,
                        grounds = grounds,
                        firstTimeSlot = config.firstTimeSlot,
                        distributeAcrossDays = safeDaysCount > 1,
                        finalMatchDay = config.finalMatchDay.coerceIn(1, safeDaysCount),
                    )
                }
            }
        }

        return if (autoAssignTeams && effectiveSeedRegs.isNotEmpty() && generated.isNotEmpty()) {
            populateFixturesWithTeams(
                fixtures = generated,
                candidateRegistrations = effectiveSeedRegs,
                mode = teamAssignmentMode,
                dayConfigs = dayConfigs,
                overwriteUnlockedOnly = true,
            )
        } else {
            generated
        }
    }

    private fun resolveSeededRegistrations(
        registrations: List<TournamentRegistration>,
        fallbackTeamNames: List<String>,
        assignmentMode: TeamAssignmentMode,
        autoAssign: Boolean,
    ): List<TournamentRegistration> {
        if (!autoAssign) return emptyList()
        val eligible = registrations.filter {
            it.status == RegistrationStatus.CONFIRMED
        }.ifEmpty {
            fallbackTeamNames.map { name ->
                TournamentRegistration(
                    id = "fallback_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    teamName = name.trim(),
                    status = RegistrationStatus.CONFIRMED,
                )
            }
        }
        return when (assignmentMode) {
            TeamAssignmentMode.AUTO_RANDOM -> eligible.shuffled()
            TeamAssignmentMode.AUTO_REGISTRATION_ORDER -> eligible.sortedBy { it.registeredAtMillis }
            TeamAssignmentMode.AUTO_SEEDED,
            TeamAssignmentMode.AUTO_DAY_WISE,
            TeamAssignmentMode.MANUAL -> eligible
        }
    }

    private fun buildClassicKnockoutFixtures(
        teamCount: Int,
        dayConfigs: List<TournamentDayConfig>,
        oversQuota: Int,
        grounds: List<String>,
        firstTimeSlot: String,
        distributeAcrossDays: Boolean,
        finalMatchDay: Int,
    ): List<TournamentFixture> {
        val n = teamCount.coerceAtLeast(2)
        var bracketSize = 2
        while (bracketSize < n) bracketSize *= 2

        val byesCount = bracketSize - n
        val prelimMatchCount = (n - byesCount) / 2
        val draftMatches = mutableListOf<DraftMatch>()

        val round0Nodes = mutableListOf<GenNode>()
        var orderCounter = 0

        if (prelimMatchCount > 0) {
            val round0Label = knockoutStageLabel(bracketSize, 1)
            repeat(prelimMatchCount) { idx ->
                val id = UUID.randomUUID().toString()
                val draft = DraftMatch(
                    id = id,
                    roundName = "$round0Label ${idx + 1}",
                    dayNumber = 1,
                    roundIndex = 0,
                    bracketColumn = 0,
                    bracketOrder = orderCounter++,
                    leftNode = GenNode.SlotLeaf("Assign Team", null, 0),
                    rightNode = GenNode.SlotLeaf("Assign Team", null, 0),
                )
                draftMatches += draft
                round0Nodes += GenNode.MatchWinner(id, 0, 0)
            }
        }

        val byeSlots = n - (prelimMatchCount * 2)
        repeat(byeSlots) {
            round0Nodes += GenNode.SlotLeaf("Assign Team", null, 0)
        }

        val roundsRemainingEstimate = kotlin.math.ceil(kotlin.math.log2(n.toDouble())).toInt().coerceAtLeast(1)
        val maxRoundIndexEstimate = (roundsRemainingEstimate - 1).coerceAtLeast(0)

        var currentNodes = round0Nodes.toList()
        var roundIdx = if (prelimMatchCount > 0) 1 else 0
        while (currentNodes.size >= 2) {
            val slotsInRound = currentNodes.size
            val nextNodes = mutableListOf<GenNode>()
            val roundMatchesInStage = slotsInRound / 2
            var i = 0
            var stageMatchIdx = 0
            while (i + 1 < currentNodes.size) {
                stageMatchIdx++
                val left = currentNodes[i]
                val right = currentNodes[i + 1]
                val id = UUID.randomUUID().toString()
                val label = knockoutStageLabel(slotsInRound, if (roundMatchesInStage > 1) stageMatchIdx else null)
                val targetDay = when {
                    !distributeAcrossDays || dayConfigs.size <= 1 -> 1
                    slotsInRound == 2 -> finalMatchDay
                    maxRoundIndexEstimate <= 0 -> 1
                    roundIdx == 0 -> 1
                    else -> {
                        val span = (finalMatchDay - 1).coerceAtLeast(1)
                        val mapped = 1 + kotlin.math.round((roundIdx.toFloat() / maxRoundIndexEstimate.toFloat()) * span).toInt()
                        mapped.coerceIn(1, finalMatchDay)
                    }
                }
                draftMatches += DraftMatch(
                    id = id,
                    roundName = label,
                    dayNumber = targetDay,
                    roundIndex = roundIdx,
                    bracketColumn = roundIdx,
                    bracketOrder = stageMatchIdx,
                    leftNode = left,
                    rightNode = right,
                )
                nextNodes += GenNode.MatchWinner(id, 0, roundIdx)
                i += 2
            }
            if (i < currentNodes.size) nextNodes += currentNodes[i]
            currentNodes = nextNodes
            roundIdx++
        }

        // Enforce topological day monotonicity so no dependent match precedes any feeder
        val dayByDraftId = mutableMapOf<String, Int>()
        val normalizedDrafts = draftMatches.sortedWith(
            compareBy<DraftMatch> { it.bracketColumn }.thenBy { it.bracketOrder }
        ).map { draft ->
            val leftDay = (draft.leftNode as? GenNode.MatchWinner)?.let { dayByDraftId[it.fixtureId] } ?: 1
            val rightDay = (draft.rightNode as? GenNode.MatchWinner)?.let { dayByDraftId[it.fixtureId] } ?: 1
            val safeDay = maxOf(draft.dayNumber, leftDay, rightDay).coerceIn(1, dayConfigs.size.coerceAtLeast(1))
            dayByDraftId[draft.id] = safeDay
            draft.copy(dayNumber = safeDay)
        }

        return materializeDraftMatches(
            drafts = normalizedDrafts,
            dayConfigs = dayConfigs,
            oversQuota = oversQuota,
            grounds = grounds,
            firstTimeSlot = firstTimeSlot,
            startStatus = FixtureStatus.SCHEDULED,
        )
    }

    private fun buildDayWiseKnockoutFixtures(
        teamCount: Int,
        dayConfigs: List<TournamentDayConfig>,
        qualifiersPerDay: Int,
        finalMatchDay: Int,
        oversQuota: Int,
        grounds: List<String>,
        firstTimeSlot: String,
    ): List<TournamentFixture> {
        val daysCount = dayConfigs.size.coerceAtLeast(2)
        val n = teamCount.coerceAtLeast(daysCount * 2)
        val rawQuotas = dayConfigs.map { it.targetTeamCount }
        val dayTeamCounts = if (rawQuotas.sum() == n && rawQuotas.all { it >= 2 }) {
            rawQuotas
        } else {
            val base = n / daysCount
            val rem = n % daysCount
            (0 until daysCount).map { idx -> base + if (idx < rem) 1 else 0 }
        }

        val allDrafts = mutableListOf<DraftMatch>()
        val dayQualifierNodes = mutableListOf<Pair<Int, GenNode>>()
        var maxBranchColumn = 0

        dayTeamCounts.forEachIndexed { dayIdx, kTeams ->
            val dayNo = dayConfigs[dayIdx].dayNumber
            val targetQualifiers = qualifiersPerDay.coerceIn(1, (kTeams - 1).coerceAtLeast(1))
            // Build local elimination tree for Day dayNo stopping once nodes.size == targetQualifiers
            var nextPow = 2
            while (nextPow < kTeams) nextPow *= 2
            val byes = nextPow - kTeams
            val prelims = (kTeams - byes) / 2
            val localNodes = mutableListOf<GenNode>()
            var localCol = 0

            if (prelims > 0 && kTeams > targetQualifiers) {
                repeat(prelims) { pIdx ->
                    val id = UUID.randomUUID().toString()
                    allDrafts += DraftMatch(
                        id = id,
                        roundName = "Day $dayNo · Round 1 (${pIdx + 1})",
                        dayNumber = dayNo,
                        roundIndex = localCol,
                        bracketColumn = localCol,
                        bracketOrder = dayIdx * 100 + pIdx + 1,
                        leftNode = GenNode.SlotLeaf("Assign Team", null, localCol),
                        rightNode = GenNode.SlotLeaf("Assign Team", null, localCol),
                        qualificationGroup = "Day $dayNo",
                    )
                    localNodes += GenNode.MatchWinner(id, 0, localCol)
                }
                val directCount = kTeams - (prelims * 2)
                repeat(directCount) {
                    localNodes += GenNode.SlotLeaf("Assign Team", null, localCol)
                }
                localCol++
            } else {
                repeat(kTeams) {
                    localNodes += GenNode.SlotLeaf("Assign Team", null, 0)
                }
            }

            var current = localNodes.toList()
            while (current.size > targetQualifiers) {
                val next = mutableListOf<GenNode>()
                val pairsNeeded = minOf(current.size / 2, current.size - targetQualifiers)
                var pairIdx = 0
                var matchInCol = 0
                while (matchInCol < pairsNeeded && pairIdx + 1 < current.size) {
                    matchInCol++
                    val left = current[pairIdx]
                    val right = current[pairIdx + 1]
                    val willProduceQualifiers = (current.size - pairsNeeded) == targetQualifiers && pairsNeeded == targetQualifiers
                    val stageTitle = when {
                        willProduceQualifiers && targetQualifiers == 1 -> "Day $dayNo Finalist"
                        willProduceQualifiers -> "Day $dayNo Qualifier $matchInCol"
                        else -> "Day $dayNo · R${localCol + 1} ($matchInCol)"
                    }
                    val id = UUID.randomUUID().toString()
                    allDrafts += DraftMatch(
                        id = id,
                        roundName = stageTitle,
                        dayNumber = dayNo,
                        roundIndex = localCol,
                        bracketColumn = localCol,
                        bracketOrder = dayIdx * 100 + matchInCol,
                        leftNode = left,
                        rightNode = right,
                        qualificationGroup = "Day $dayNo",
                    )
                    next += GenNode.MatchWinner(id, 0, localCol)
                    pairIdx += 2
                }
                while (pairIdx < current.size) {
                    next += current[pairIdx++]
                }
                current = next
                if (localCol > maxBranchColumn) maxBranchColumn = localCol
                localCol++
            }
            if (localCol - 1 > maxBranchColumn) maxBranchColumn = (localCol - 1).coerceAtLeast(0)
            current.forEach { qNode -> dayQualifierNodes += dayNo to qNode }
        }

        // Now connect all day qualifiers into Championship Knockout on finalMatchDay
        var champNodes = dayQualifierNodes.map { it.second }
        var champCol = maxBranchColumn + 1
        while (champNodes.size >= 2) {
            val slotsInRound = champNodes.size
            val nextChamp = mutableListOf<GenNode>()
            val totalPairs = slotsInRound / 2
            var idx = 0
            var matchCount = 0
            // Handle odd qualifiers cleanly (e.g. 3-day tournament: 1 Semi-Final + 1 direct finalist)
            val prelimChampNeeded = if (slotsInRound % 2 == 1) 1 else totalPairs
            while (matchCount < prelimChampNeeded && idx + 1 < champNodes.size) {
                matchCount++
                val label = when {
                    slotsInRound == 2 -> "Final"
                    slotsInRound == 3 -> "Semi-Final"
                    slotsInRound == 4 -> "Semi-Final $matchCount"
                    else -> knockoutStageLabel(slotsInRound, matchCount)
                }
                val id = UUID.randomUUID().toString()
                allDrafts += DraftMatch(
                    id = id,
                    roundName = label,
                    dayNumber = finalMatchDay,
                    roundIndex = champCol,
                    bracketColumn = champCol,
                    bracketOrder = matchCount,
                    leftNode = champNodes[idx],
                    rightNode = champNodes[idx + 1],
                    qualificationGroup = "Championship",
                )
                nextChamp += GenNode.MatchWinner(id, 0, champCol)
                idx += 2
            }
            while (idx < champNodes.size) {
                nextChamp += champNodes[idx++]
            }
            champNodes = nextChamp
            champCol++
        }

        // Order column-first, then dayNumber, then bracketOrder so M1..M4 = R1, M5..M6 = Day Finals, M7 = Final!
        val orderedDrafts = allDrafts.sortedWith(
            compareBy<DraftMatch> { it.bracketColumn }
                .thenBy { it.dayNumber }
                .thenBy { it.bracketOrder }
        )

        return materializeDraftMatches(
            drafts = orderedDrafts,
            dayConfigs = dayConfigs,
            oversQuota = oversQuota,
            grounds = grounds,
            firstTimeSlot = firstTimeSlot,
            startStatus = FixtureStatus.SCHEDULED,
        )
    }

    private fun buildLeagueFixtures(
        teamCount: Int,
        dayConfigs: List<TournamentDayConfig>,
        oversQuota: Int,
        grounds: List<String>,
        firstTimeSlot: String,
    ): List<TournamentFixture> {
        val slots = (1..teamCount).map { "Team Slot $it" }.toMutableList()
        if (slots.size % 2 != 0) slots.add("BYE")
        val n = slots.size
        val rounds = n - 1
        val result = mutableListOf<TournamentFixture>()
        var matchNo = 1
        val totalSlotsPerDay = grounds.size * defaultTimeSlots.size

        for (r in 0 until rounds) {
            for (i in 0 until n / 2) {
                val t1 = slots[i]
                val t2 = slots[n - 1 - i]
                if (t1 != "BYE" && t2 != "BYE") {
                    val idx = matchNo - 1
                    val dayIdx = (idx / totalSlotsPerDay.coerceAtLeast(1)).coerceIn(0, dayConfigs.lastIndex)
                    val dayCfg = dayConfigs[dayIdx]
                    val timeIdx = (idx / grounds.size) % defaultTimeSlots.size
                    val timeLabel = if (firstTimeSlot.isBlank()) "" else defaultTimeSlots[timeIdx]
                    result += TournamentFixture(
                        id = UUID.randomUUID().toString(),
                        roundName = "League R${r + 1}",
                        matchNumber = matchNo++,
                        teamAName = t1,
                        teamBName = t2,
                        dateLabel = dayCfg.dateLabel.ifBlank { "Day ${dayCfg.dayNumber}" },
                        timeSlotLabel = timeLabel,
                        venue = grounds[idx % grounds.size],
                        roundIndex = r,
                        oversQuota = oversQuota,
                        dayNumber = dayCfg.dayNumber,
                        bracketColumn = r,
                        bracketOrder = idx,
                        status = FixtureStatus.UNASSIGNED,
                    )
                }
            }
            val last = slots.removeAt(n - 1)
            slots.add(1, last)
        }
        return result
    }

    private fun buildLeagueKnockoutFixtures(
        teamCount: Int,
        dayConfigs: List<TournamentDayConfig>,
        finalMatchDay: Int,
        oversQuota: Int,
        grounds: List<String>,
        firstTimeSlot: String,
    ): List<TournamentFixture> {
        if (teamCount <= 4) {
            val groupMatches = buildLeagueFixtures(
                teamCount = teamCount,
                dayConfigs = dayConfigs,
                oversQuota = oversQuota,
                grounds = grounds,
                firstTimeSlot = firstTimeSlot,
            ).map { it.copy(groupName = "Group A", roundName = it.roundName.replace("League", "Group A")) }
            val nextRoundIdx = (groupMatches.maxOfOrNull { it.roundIndex } ?: 0) + 1
            val finalDayCfg = dayConfigs.firstOrNull { it.dayNumber == finalMatchDay } ?: dayConfigs.last()
            return groupMatches + TournamentFixture(
                id = UUID.randomUUID().toString(),
                roundName = "Final",
                matchNumber = groupMatches.size + 1,
                teamAName = "Group A #1",
                teamBName = "Group A #2",
                teamASlotType = FixtureSlotType.GROUP_QUALIFIER,
                teamBSlotType = FixtureSlotType.GROUP_QUALIFIER,
                teamASourceLabel = "Group A #1",
                teamBSourceLabel = "Group A #2",
                teamASourceGroup = "Group A",
                teamBSourceGroup = "Group A",
                teamASourcePosition = 1,
                teamBSourcePosition = 2,
                dateLabel = finalDayCfg.dateLabel.ifBlank { "Day ${finalDayCfg.dayNumber}" },
                timeSlotLabel = firstTimeSlot.ifBlank { "04:00 PM" },
                venue = grounds.first(),
                roundIndex = nextRoundIdx,
                oversQuota = oversQuota,
                dayNumber = finalDayCfg.dayNumber,
                bracketColumn = nextRoundIdx,
                bracketOrder = groupMatches.size + 1,
                status = FixtureStatus.AWAITING_QUALIFICATION,
            )
        }

        val mid = ceil(teamCount / 2.0).toInt()
        val groupADayCount = (dayConfigs.size - 1).coerceAtLeast(1)
        val groupDayConfigs = dayConfigs.take(groupADayCount)
        val aMatches = buildRoundRobinRange(
            slotLabels = (1..mid).map { "Team Slot $it" },
            groupName = "Group A",
            oversQuota = oversQuota,
            dayConfigs = groupDayConfigs,
            grounds = grounds,
            firstTimeSlot = firstTimeSlot,
            startMatchNo = 1,
        )
        val bMatches = buildRoundRobinRange(
            slotLabels = ((mid + 1)..teamCount).map { "Team Slot $it" },
            groupName = "Group B",
            oversQuota = oversQuota,
            dayConfigs = groupDayConfigs,
            grounds = grounds,
            firstTimeSlot = firstTimeSlot,
            startMatchNo = aMatches.size + 1,
        )
        val koRoundBase = maxOf(
            aMatches.maxOfOrNull { it.roundIndex } ?: 0,
            bMatches.maxOfOrNull { it.roundIndex } ?: 0,
        ) + 1
        val finalDayCfg = dayConfigs.firstOrNull { it.dayNumber == finalMatchDay } ?: dayConfigs.last()
        val sf1Id = UUID.randomUUID().toString()
        val sf2Id = UUID.randomUUID().toString()
        val sf1No = aMatches.size + bMatches.size + 1
        val sf2No = sf1No + 1
        val finalNo = sf2No + 1

        val sf1 = TournamentFixture(
            id = sf1Id,
            roundName = "Semi-Final 1",
            matchNumber = sf1No,
            teamAName = "Group A #1",
            teamBName = "Group B #2",
            teamASlotType = FixtureSlotType.GROUP_QUALIFIER,
            teamBSlotType = FixtureSlotType.GROUP_QUALIFIER,
            teamASourceLabel = "Group A #1",
            teamBSourceLabel = "Group B #2",
            teamASourceGroup = "Group A",
            teamBSourceGroup = "Group B",
            teamASourcePosition = 1,
            teamBSourcePosition = 2,
            dateLabel = finalDayCfg.dateLabel.ifBlank { "Day ${finalDayCfg.dayNumber}" },
            timeSlotLabel = defaultTimeSlots.first(),
            venue = grounds.first(),
            roundIndex = koRoundBase,
            oversQuota = oversQuota,
            dayNumber = finalDayCfg.dayNumber,
            bracketColumn = koRoundBase,
            bracketOrder = 1,
            status = FixtureStatus.AWAITING_QUALIFICATION,
        )
        val sf2 = TournamentFixture(
            id = sf2Id,
            roundName = "Semi-Final 2",
            matchNumber = sf2No,
            teamAName = "Group B #1",
            teamBName = "Group A #2",
            teamASlotType = FixtureSlotType.GROUP_QUALIFIER,
            teamBSlotType = FixtureSlotType.GROUP_QUALIFIER,
            teamASourceLabel = "Group B #1",
            teamBSourceLabel = "Group A #2",
            teamASourceGroup = "Group B",
            teamBSourceGroup = "Group A",
            teamASourcePosition = 1,
            teamBSourcePosition = 2,
            dateLabel = finalDayCfg.dateLabel.ifBlank { "Day ${finalDayCfg.dayNumber}" },
            timeSlotLabel = defaultTimeSlots.getOrElse(1) { "10:30 AM" },
            venue = grounds.first(),
            roundIndex = koRoundBase,
            oversQuota = oversQuota,
            dayNumber = finalDayCfg.dayNumber,
            bracketColumn = koRoundBase,
            bracketOrder = 2,
            status = FixtureStatus.AWAITING_QUALIFICATION,
        )
        val fin = TournamentFixture(
            id = UUID.randomUUID().toString(),
            roundName = "Final",
            matchNumber = finalNo,
            teamAName = "Winner M$sf1No",
            teamBName = "Winner M$sf2No",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = sf1Id,
            teamBSourceFixtureId = sf2Id,
            teamASourceLabel = "Winner M$sf1No",
            teamBSourceLabel = "Winner M$sf2No",
            dateLabel = finalDayCfg.dateLabel.ifBlank { "Day ${finalDayCfg.dayNumber}" },
            timeSlotLabel = defaultTimeSlots.last(),
            venue = grounds.first(),
            roundIndex = koRoundBase + 1,
            oversQuota = oversQuota,
            dayNumber = finalDayCfg.dayNumber,
            bracketColumn = koRoundBase + 1,
            bracketOrder = 1,
            status = FixtureStatus.AWAITING_QUALIFICATION,
        )
        return aMatches + bMatches + listOf(sf1, sf2, fin)
    }

    private fun buildRoundRobinRange(
        slotLabels: List<String>,
        groupName: String,
        oversQuota: Int,
        dayConfigs: List<TournamentDayConfig>,
        grounds: List<String>,
        firstTimeSlot: String,
        startMatchNo: Int,
    ): List<TournamentFixture> {
        val list = slotLabels.toMutableList()
        if (list.size % 2 != 0) list.add("BYE")
        val n = list.size
        val rounds = n - 1
        val result = mutableListOf<TournamentFixture>()
        var matchNo = startMatchNo
        for (r in 0 until rounds) {
            for (i in 0 until n / 2) {
                val t1 = list[i]
                val t2 = list[n - 1 - i]
                if (t1 != "BYE" && t2 != "BYE") {
                    val idx = matchNo - 1
                    val dayCfg = dayConfigs[(idx / (grounds.size * 2).coerceAtLeast(1)).coerceIn(0, dayConfigs.lastIndex)]
                    result += TournamentFixture(
                        id = UUID.randomUUID().toString(),
                        roundName = "$groupName R${r + 1}",
                        matchNumber = matchNo++,
                        teamAName = t1,
                        teamBName = t2,
                        groupName = groupName,
                        roundIndex = r,
                        oversQuota = oversQuota,
                        dateLabel = dayCfg.dateLabel.ifBlank { "Day ${dayCfg.dayNumber}" },
                        timeSlotLabel = if (firstTimeSlot.isBlank()) "" else defaultTimeSlots[(idx / grounds.size) % defaultTimeSlots.size],
                        venue = grounds[idx % grounds.size],
                        dayNumber = dayCfg.dayNumber,
                        bracketColumn = r,
                        bracketOrder = idx,
                        status = FixtureStatus.UNASSIGNED,
                    )
                }
            }
            val last = list.removeAt(n - 1)
            list.add(1, last)
        }
        return result
    }

    private fun materializeDraftMatches(
        drafts: List<DraftMatch>,
        dayConfigs: List<TournamentDayConfig>,
        oversQuota: Int,
        grounds: List<String>,
        firstTimeSlot: String,
        startStatus: FixtureStatus,
    ): List<TournamentFixture> {
        val matchNoById = drafts.mapIndexed { idx, d -> d.id to (idx + 1) }.toMap()
        val draftById = drafts.associateBy { it.id }
        val dayCfgByNo = dayConfigs.associateBy { it.dayNumber }
        val availableSlots = buildExtendedTimeSlots(firstTimeSlot)
        val occupiedGroundSlots = mutableSetOf<Triple<Int, String, Int>>() // (day, groundLower, slotIdx)
        val slotIdxByDraftId = mutableMapOf<String, Int>()
        val dayByDraftId = mutableMapOf<String, Int>()

        return drafts.mapIndexed { idx, draft ->
            val matchNo = idx + 1
            val requestedDayCfg = dayCfgByNo[draft.dayNumber] ?: dayConfigs.first()

            // Topological constraint: any feeder must finish before this match (day AND slot)
            var minDay = requestedDayCfg.dayNumber
            var minSlotIdx = 0
            listOf(draft.leftNode, draft.rightNode).filterIsInstance<GenNode.MatchWinner>().forEach { winnerNode ->
                val feederDay = dayByDraftId[winnerNode.fixtureId] ?: draftById[winnerNode.fixtureId]?.dayNumber ?: 1
                val feederSlot = slotIdxByDraftId[winnerNode.fixtureId]
                if (feederDay > minDay) {
                    minDay = feederDay
                    minSlotIdx = (feederSlot ?: 0) + 1
                } else if (feederDay == minDay && feederSlot != null) {
                    minSlotIdx = maxOf(minSlotIdx, feederSlot + 1)
                }
            }
            val dayCfg = dayCfgByNo[minDay] ?: requestedDayCfg
            val safeDay = dayCfg.dayNumber

            // Pick earliest non-overlapping (slotIdx >= minSlotIdx, ground) on safeDay
            var chosenSlotIdx = minSlotIdx.coerceIn(0, availableSlots.lastIndex)
            var chosenGround = grounds.first()
            var foundFree = false
            for (slotCandidate in minSlotIdx until availableSlots.size) {
                for (g in grounds) {
                    val key = Triple(safeDay, g.trim().lowercase(), slotCandidate)
                    if (key !in occupiedGroundSlots) {
                        chosenSlotIdx = slotCandidate
                        chosenGround = g
                        occupiedGroundSlots += key
                        foundFree = true
                        break
                    }
                }
                if (foundFree) break
            }
            if (!foundFree) {
                chosenSlotIdx = availableSlots.lastIndex
                chosenGround = grounds[idx % grounds.size]
            }

            slotIdxByDraftId[draft.id] = chosenSlotIdx
            dayByDraftId[draft.id] = safeDay

            val timeSlot = if (firstTimeSlot.isBlank()) {
                ""
            } else {
                availableSlots[chosenSlotIdx]
            }

            fun resolveGenNode(node: GenNode): Triple<String, FixtureSlotType, Pair<String?, String?>> = when (node) {
                is GenNode.SlotLeaf -> Triple(node.label, FixtureSlotType.EXISTING_TEAM, null to null)
                is GenNode.MatchWinner -> {
                    val feederNo = matchNoById[node.fixtureId] ?: node.matchNumber
                    val label = "Winner M$feederNo"
                    Triple(label, FixtureSlotType.WINNER_OF_FIXTURE, node.fixtureId to label)
                }
            }

            val (nameA, typeA, srcPairA) = resolveGenNode(draft.leftNode)
            val (nameB, typeB, srcPairB) = resolveGenNode(draft.rightNode)
            val hasFeeders = srcPairA.first != null || srcPairB.first != null

            TournamentFixture(
                id = draft.id,
                roundName = draft.roundName,
                matchNumber = matchNo,
                teamAName = nameA,
                teamBName = nameB,
                dateLabel = dayCfg.dateLabel.ifBlank { "Day $safeDay" },
                timeSlotLabel = timeSlot,
                venue = chosenGround,
                groupName = draft.groupName,
                roundIndex = draft.roundIndex,
                teamASourceFixtureId = srcPairA.first,
                teamBSourceFixtureId = srcPairB.first,
                teamASourceLabel = srcPairA.second,
                teamBSourceLabel = srcPairB.second,
                oversQuota = oversQuota,
                dayNumber = safeDay,
                status = if (hasFeeders) FixtureStatus.AWAITING_QUALIFICATION else startStatus,
                teamASlotType = typeA,
                teamBSlotType = typeB,
                qualificationGroup = draft.qualificationGroup,
                bracketColumn = draft.bracketColumn,
                bracketOrder = draft.bracketOrder,
                playingOrder = matchNo,
            )
        }
    }

    private fun buildExtendedTimeSlots(firstTimeSlot: String): List<String> {
        val base = listOf(
            "08:00 AM", "09:30 AM", "11:00 AM", "12:30 PM",
            "02:00 PM", "03:30 PM", "05:00 PM", "06:30 PM", "08:00 PM",
        )
        val cleanFirst = firstTimeSlot.trim()
        if (cleanFirst.isBlank()) return base
        val startMins = TournamentEngine.parseTimeSlotMinutes(cleanFirst)
        if (startMins == null) {
            return (listOf(cleanFirst) + base).distinct()
        }
        val filtered = base.filter { slot ->
            (TournamentEngine.parseTimeSlotMinutes(slot) ?: 0) > startMins
        }
        return listOf(cleanFirst) + filtered.ifEmpty { base }
    }

    private fun knockoutStageLabel(slotsInRound: Int, ordinal: Int?): String {
        val base = when (slotsInRound) {
            2 -> "Final"
            4 -> "Semi-Final"
            8 -> "Quarter-Final"
            16 -> "Round of 16"
            else -> "Round of $slotsInRound"
        }
        return if (ordinal != null && slotsInRound > 2) "$base $ordinal" else base
    }

    fun populateFixturesWithTeams(
        fixtures: List<TournamentFixture>,
        candidateRegistrations: List<TournamentRegistration>,
        mode: TeamAssignmentMode = TeamAssignmentMode.AUTO_REGISTRATION_ORDER,
        dayConfigs: List<TournamentDayConfig> = emptyList(),
        overwriteUnlockedOnly: Boolean = true,
    ): List<TournamentFixture> = populateFixturesWithTeamsSummary(
        fixtures = fixtures,
        candidateRegistrations = candidateRegistrations,
        mode = mode,
        dayConfigs = dayConfigs,
        overwriteUnlockedOnly = overwriteUnlockedOnly,
    ).updatedFixtures

    fun populateFixturesWithTeamsSummary(
        fixtures: List<TournamentFixture>,
        candidateRegistrations: List<TournamentRegistration>,
        mode: TeamAssignmentMode = TeamAssignmentMode.AUTO_REGISTRATION_ORDER,
        dayConfigs: List<TournamentDayConfig> = emptyList(),
        overwriteUnlockedOnly: Boolean = true,
    ): AutoAssignSummary {
        if (fixtures.isEmpty()) {
            return AutoAssignSummary(fixtures, 0, 0, 0)
        }

        fun countVacantAssignableSlots(list: List<TournamentFixture>): Int {
            var vacant = 0
            list.forEach { fx ->
                if (!fx.isCompleted && !fx.isTerminalStatus && fx.linkedMatchId.isNullOrBlank()) {
                    if (fx.teamASlotType == FixtureSlotType.EXISTING_TEAM &&
                        fx.teamASourceFixtureId.isNullOrBlank() &&
                        fx.isTeamASlotPlaceholder
                    ) {
                        vacant++
                    }
                    if (fx.teamBSlotType == FixtureSlotType.EXISTING_TEAM &&
                        fx.teamBSourceFixtureId.isNullOrBlank() &&
                        fx.isTeamBSlotPlaceholder
                    ) {
                        vacant++
                    }
                }
            }
            return vacant
        }

        val vacantBefore = countVacantAssignableSlots(fixtures)
        val preservedCount = fixtures.count { fx ->
            fx.isCompleted || fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank() || fx.slotALocked || fx.slotBLocked
        }

        if (candidateRegistrations.isEmpty()) {
            return AutoAssignSummary(fixtures, 0, vacantBefore, preservedCount)
        }

        val orderedCandidates = when (mode) {
            TeamAssignmentMode.AUTO_RANDOM -> candidateRegistrations.shuffled()
            TeamAssignmentMode.AUTO_REGISTRATION_ORDER -> candidateRegistrations.sortedBy { it.registeredAtMillis }
            TeamAssignmentMode.AUTO_SEEDED,
            TeamAssignmentMode.AUTO_DAY_WISE,
            TeamAssignmentMode.MANUAL -> candidateRegistrations
        }

        // Handle League / Group stage named placeholders ("Team Slot 1", "Team Slot 2", ...)
        val slotPattern = Regex("^(?:Team )?Slot (\\d+)$", RegexOption.IGNORE_CASE)
        val hasNumberedSlots = fixtures.any {
            slotPattern.matches(it.teamAName.trim()) || slotPattern.matches(it.teamBName.trim())
        }
        val finalFixtures = if (hasNumberedSlots) {
            val mapped = fixtures.map { fx ->
                if (fx.isCompleted || fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) return@map fx
                var next = fx
                slotPattern.matchEntire(fx.teamAName.trim())?.let { m ->
                    val slotIdx = (m.groupValues[1].toIntOrNull() ?: 0) - 1
                    val team = orderedCandidates.getOrNull(slotIdx)
                    if (team != null && (!overwriteUnlockedOnly || !fx.slotALocked)) {
                        next = next.copy(teamAName = team.teamName, teamARegId = team.id)
                    }
                }
                slotPattern.matchEntire(fx.teamBName.trim())?.let { m ->
                    val slotIdx = (m.groupValues[1].toIntOrNull() ?: 0) - 1
                    val team = orderedCandidates.getOrNull(slotIdx)
                    if (team != null && (!overwriteUnlockedOnly || !fx.slotBLocked)) {
                        next = next.copy(teamBName = team.teamName, teamBRegId = team.id)
                    }
                }
                next
            }
            TournamentEngine.resolveFixtureProgression(
                fixtures = mapped,
                teams = orderedCandidates.map { it.teamName },
                registrations = orderedCandidates,
            )
        } else {
            // Knockout & custom leaf slots: preserve already assigned/locked teams and populate open leaf slots without duplicates
            val alreadyAssignedNames = mutableSetOf<String>()
            fixtures.forEach { fx ->
                if (!fx.isTeamASlotPlaceholder && fx.teamASlotType == FixtureSlotType.EXISTING_TEAM) {
                    if (overwriteUnlockedOnly || fx.slotALocked || fx.isCompleted || fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) {
                        alreadyAssignedNames += fx.teamAName.trim().lowercase()
                    }
                }
                if (!fx.isTeamBSlotPlaceholder && fx.teamBSlotType == FixtureSlotType.EXISTING_TEAM) {
                    if (overwriteUnlockedOnly || fx.slotBLocked || fx.isCompleted || fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) {
                        alreadyAssignedNames += fx.teamBName.trim().lowercase()
                    }
                }
            }

            val queue = ArrayDeque(
                orderedCandidates.filterNot { it.teamName.trim().lowercase() in alreadyAssignedNames }
            )

            val populated = fixtures.map { fx ->
                if (fx.isCompleted || fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) return@map fx
                var next = fx
                val canFillA = fx.teamASlotType == FixtureSlotType.EXISTING_TEAM &&
                    fx.teamASourceFixtureId.isNullOrBlank() &&
                    !fx.slotALocked &&
                    (!overwriteUnlockedOnly || fx.isTeamASlotPlaceholder)
                if (canFillA && queue.isNotEmpty()) {
                    val pick = queue.removeFirst()
                    next = next.copy(
                        teamAName = pick.teamName,
                        teamARegId = pick.id,
                        teamAReentryEventId = null,
                    )
                }
                val canFillB = fx.teamBSlotType == FixtureSlotType.EXISTING_TEAM &&
                    fx.teamBSourceFixtureId.isNullOrBlank() &&
                    !fx.slotBLocked &&
                    (!overwriteUnlockedOnly || fx.isTeamBSlotPlaceholder)
                if (canFillB && queue.isNotEmpty()) {
                    val pick = queue.removeFirst()
                    if (!pick.teamName.equals(next.teamAName, ignoreCase = true)) {
                        next = next.copy(
                            teamBName = pick.teamName,
                            teamBRegId = pick.id,
                            teamBReentryEventId = null,
                        )
                    } else {
                        queue.addLast(pick)
                    }
                }
                next
            }

            TournamentEngine.resolveFixtureProgression(
                fixtures = populated,
                teams = orderedCandidates.map { it.teamName },
                registrations = orderedCandidates,
            )
        }

        val vacantAfter = countVacantAssignableSlots(finalFixtures)
        var changedSlots = 0
        val beforeById = fixtures.associateBy { it.id }
        finalFixtures.forEach { after ->
            val before = beforeById[after.id] ?: return@forEach
            if (!after.teamAName.equals(before.teamAName, ignoreCase = true) && !after.isTeamASlotPlaceholder) {
                changedSlots++
            }
            if (!after.teamBName.equals(before.teamBName, ignoreCase = true) && !after.isTeamBSlotPlaceholder) {
                changedSlots++
            }
        }
        return AutoAssignSummary(
            updatedFixtures = finalFixtures,
            slotsFilledCount = changedSlots,
            slotsRemainingVacantCount = vacantAfter,
            preservedLockedOrStartedCount = preservedCount,
        )
    }

    fun getAttendanceStatus(
        records: List<TeamAttendanceRecord>,
        teamRegId: String,
        dayNumber: Int = 1,
    ): AttendanceStatus {
        return records.lastOrNull { it.teamRegId == teamRegId && it.dayNumber == dayNumber }?.status
            ?: AttendanceStatus.NOT_MARKED
    }

    fun findAffectedFixturesForTeam(
        fixtures: List<TournamentFixture>,
        teamRegId: String?,
        teamName: String,
        dayNumber: Int? = null,
    ): List<TournamentFixture> {
        val cleanName = teamName.trim()
        return fixtures.filter { fx ->
            val unstarted = !fx.isCompleted && !fx.isTerminalStatus && fx.linkedMatchId.isNullOrBlank()
            if (!unstarted) return@filter false
            if (dayNumber != null && fx.dayNumber != dayNumber) return@filter false
            val matchesA = (teamRegId != null && fx.teamARegId == teamRegId) ||
                (cleanName.isNotBlank() && fx.teamAName.equals(cleanName, ignoreCase = true))
            val matchesB = (teamRegId != null && fx.teamBRegId == teamRegId) ||
                (cleanName.isNotBlank() && fx.teamBName.equals(cleanName, ignoreCase = true))
            matchesA || matchesB
        }
    }

    fun isTeamBusyInOtherActiveFixture(
        fixtures: List<TournamentFixture>,
        candidateName: String,
        candidateRegId: String?,
        targetFixtureId: String,
    ): Boolean {
        val clean = candidateName.trim()
        return fixtures.any { fx ->
            if (fx.id == targetFixtureId) return@any false
            if (fx.isTerminalStatus) return@any false
            val matchesA = (candidateRegId != null && fx.teamARegId == candidateRegId) ||
                fx.teamAName.equals(clean, ignoreCase = true)
            val matchesB = (candidateRegId != null && fx.teamBRegId == candidateRegId) ||
                fx.teamBName.equals(clean, ignoreCase = true)
            matchesA || matchesB
        }
    }

    fun findEligibleReentryCandidates(
        fixtures: List<TournamentFixture>,
        registrations: List<TournamentRegistration>,
        reentryEvents: List<TournamentReentryEvent>,
        attendanceRecords: List<TeamAttendanceRecord>,
        targetFixtureId: String,
        allowReentry: Boolean,
        maxReentriesPerTeam: Int,
    ): List<ReentryCandidate> {
        if (!allowReentry || maxReentriesPerTeam <= 0) return emptyList()
        val targetFx = fixtures.firstOrNull { it.id == targetFixtureId } ?: return emptyList()
        val opponentNames = setOf(
            targetFx.teamAName.trim().lowercase(),
            targetFx.teamBName.trim().lowercase(),
        )

        val lossesByTeam = mutableMapOf<String, TournamentFixture>()
        fixtures.forEach { fx ->
            if (!fx.isTerminalStatus || fx.isBye || fx.effectiveStatus == FixtureStatus.ABANDONED ||
                fx.effectiveStatus == FixtureStatus.CANCELLED
            ) {
                return@forEach
            }
            val winner = fx.winnerName?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
            val loserName = when {
                fx.teamAName.equals(winner, ignoreCase = true) -> fx.teamBName
                fx.teamBName.equals(winner, ignoreCase = true) -> fx.teamAName
                else -> null
            } ?: return@forEach
            if (!TournamentFixture.isSlotPlaceholderName(loserName)) {
                lossesByTeam[loserName.trim().lowercase()] = fx
            }
        }

        return registrations.mapNotNull { reg ->
            if (reg.status == RegistrationStatus.WITHDRAWN || reg.status == RegistrationStatus.REJECTED) {
                return@mapNotNull null
            }
            val normalizedName = reg.teamName.trim().lowercase()
            if (normalizedName in opponentNames) return@mapNotNull null

            val attendance = getAttendanceStatus(attendanceRecords, reg.id, targetFx.dayNumber)
            if (attendance == AttendanceStatus.NOT_ARRIVED || attendance == AttendanceStatus.WITHDRAWN) {
                return@mapNotNull null
            }
            val eliminatedFrom = lossesByTeam[normalizedName] ?: return@mapNotNull null
            val priorCount = reentryEvents.count {
                it.teamRegId == reg.id || it.teamName.equals(reg.teamName, ignoreCase = true)
            }
            if (priorCount >= maxReentriesPerTeam) return@mapNotNull null
            if (isTeamBusyInOtherActiveFixture(fixtures, reg.teamName, reg.id, targetFixtureId)) {
                return@mapNotNull null
            }
            ReentryCandidate(
                registration = reg,
                eliminatedFromFixture = eliminatedFrom,
                attemptNumber = priorCount + 2,
                originalResultSummary = eliminatedFrom.resultSummary
                    ?: "Eliminated in Match ${eliminatedFrom.matchNumber} (${eliminatedFrom.roundName})",
            )
        }
    }

    fun previewRestructureOnRemoveFixture(
        fixtures: List<TournamentFixture>,
        vacantFixtureId: String,
    ): RestructureImpactPreview {
        val target = fixtures.firstOrNull { it.id == vacantFixtureId }
            ?: return RestructureImpactPreview(emptyList(), emptyList(), 0, 0, "Fixture not found.")
        val downstream = fixtures.filter {
            it.teamASourceFixtureId == vacantFixtureId || it.teamBSourceFixtureId == vacantFixtureId
        }
        return RestructureImpactPreview(
            removedFixtureNumbers = listOf(target.matchNumber),
            updatedFixtureNumbers = downstream.map { it.matchNumber },
            preservedStartedCount = fixtures.count { !it.isCompleted && !it.linkedMatchId.isNullOrBlank() },
            preservedCompletedCount = fixtures.count { it.isTerminalStatus },
            summary = if (downstream.isEmpty()) {
                "Removes unplayed Match ${target.matchNumber} (${target.roundName}). All completed and started matches stay untouched."
            } else {
                "Removes Match ${target.matchNumber} and updates feeder slots in Match ${downstream.joinToString { "M${it.matchNumber}" }}. Completed and started matches stay untouched."
            },
        )
    }

    fun applyMissingTeamResolution(
        fixtures: List<TournamentFixture>,
        registrations: List<TournamentRegistration>,
        reentryEvents: List<TournamentReentryEvent>,
        targetFixtureId: String,
        vacantSlot: String, // "A" or "B"
        action: VacantSlotResolutionAction,
        replacementTeamName: String? = null,
        replacementTeamRegId: String? = null,
        waitlistedRegId: String? = null,
        reentryCandidate: ReentryCandidate? = null,
        reason: String = "",
        actorUid: String? = null,
    ): Result<MissingTeamResolutionResult> {
        val target = fixtures.firstOrNull { it.id == targetFixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (target.isCompleted || !target.linkedMatchId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Cannot modify a fixture that has already started or completed."))
        }
        val cleanReason = reason.trim()
        val opponentName = if (vacantSlot == "A") target.teamBName else target.teamAName
        val opponentRegId = if (vacantSlot == "A") target.teamBRegId else target.teamARegId
        val opponentIsResolved = !TournamentFixture.isSlotPlaceholderName(
            opponentName,
            if (vacantSlot == "A") target.teamBSourceLabel else target.teamASourceLabel,
        )

        var nextRegs = registrations
        var nextReentries = reentryEvents
        val audits = mutableListOf<FixtureChangeAuditEntry>()

        val updatedFixtures = when (action) {
            VacantSlotResolutionAction.ASSIGN_REPLACEMENT -> {
                val pickName = replacementTeamName?.trim().orEmpty()
                if (pickName.isBlank()) {
                    return Result.failure(IllegalArgumentException("Select a replacement team."))
                }
                if (pickName.equals(opponentName, ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("Replacement team cannot face itself."))
                }
                if (isTeamBusyInOtherActiveFixture(fixtures, pickName, replacementTeamRegId, targetFixtureId)) {
                    return Result.failure(IllegalStateException("$pickName is already assigned to another active fixture."))
                }
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "REPLACEMENT_ASSIGNED",
                    reason = cleanReason.ifBlank { "Assigned replacement team" },
                    details = "M${target.matchNumber} Slot $vacantSlot -> $pickName",
                    actorUid = actorUid,
                )
                fixtures.map { fx ->
                    if (fx.id != target.id) fx
                    else if (vacantSlot == "A") {
                        fx.copy(
                            teamAName = pickName,
                            teamARegId = replacementTeamRegId,
                            teamASlotType = FixtureSlotType.EXISTING_TEAM,
                            teamASourceFixtureId = null,
                            teamASourceLabel = null,
                            teamAReentryEventId = null,
                            slotALocked = true,
                        )
                    } else {
                        fx.copy(
                            teamBName = pickName,
                            teamBRegId = replacementTeamRegId,
                            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                            teamBSourceFixtureId = null,
                            teamBSourceLabel = null,
                            teamBReentryEventId = null,
                            slotBLocked = true,
                        )
                    }
                }
            }

            VacantSlotResolutionAction.PROMOTE_WAITLIST -> {
                val waitlisted = registrations.firstOrNull {
                    it.id == waitlistedRegId && it.status == RegistrationStatus.WAITLISTED
                } ?: return Result.failure(IllegalArgumentException("Select a waitlisted team to promote."))
                if (waitlisted.teamName.equals(opponentName, ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("${waitlisted.teamName} is already the opponent in this match."))
                }
                nextRegs = registrations.map {
                    if (it.id == waitlisted.id) {
                        it.copy(status = RegistrationStatus.CONFIRMED, updatedAtMillis = System.currentTimeMillis())
                    } else it
                }
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "WAITLIST_PROMOTED",
                    reason = cleanReason.ifBlank { "Promoted waitlisted team" },
                    details = "${waitlisted.teamName} promoted to M${target.matchNumber} Slot $vacantSlot",
                    actorUid = actorUid,
                )
                fixtures.map { fx ->
                    if (fx.id != target.id) fx
                    else if (vacantSlot == "A") {
                        fx.copy(
                            teamAName = waitlisted.teamName,
                            teamARegId = waitlisted.id,
                            teamASlotType = FixtureSlotType.EXISTING_TEAM,
                            teamASourceFixtureId = null,
                            teamASourceLabel = null,
                            slotALocked = true,
                        )
                    } else {
                        fx.copy(
                            teamBName = waitlisted.teamName,
                            teamBRegId = waitlisted.id,
                            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                            teamBSourceFixtureId = null,
                            teamBSourceLabel = null,
                            slotBLocked = true,
                        )
                    }
                }
            }

            VacantSlotResolutionAction.ALLOW_REENTRY -> {
                val cand = reentryCandidate
                    ?: return Result.failure(IllegalArgumentException("Select an eligible eliminated team for re-entry."))
                if (cand.registration.teamName.equals(opponentName, ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("${cand.registration.teamName} cannot play against itself."))
                }
                if (isTeamBusyInOtherActiveFixture(fixtures, cand.registration.teamName, cand.registration.id, targetFixtureId)) {
                    return Result.failure(IllegalStateException("${cand.registration.teamName} is already active in another fixture."))
                }
                val event = TournamentReentryEvent(
                    teamRegId = cand.registration.id,
                    teamName = cand.registration.teamName,
                    eliminatedFromFixtureId = cand.eliminatedFromFixture.id,
                    assignedToFixtureId = target.id,
                    assignedSlot = vacantSlot,
                    entryAttemptNumber = cand.attemptNumber,
                    reason = cleanReason.ifBlank { "Second chance re-entry for vacant slot" },
                    authorizedByUid = actorUid,
                )
                nextReentries = reentryEvents + event
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "TEAM_REENTRY_AUTHORIZED",
                    reason = event.reason,
                    details = "${cand.registration.teamName} (Attempt #${cand.attemptNumber}) assigned to M${target.matchNumber} Slot $vacantSlot",
                    actorUid = actorUid,
                )
                fixtures.map { fx ->
                    if (fx.id != target.id) fx
                    else if (vacantSlot == "A") {
                        fx.copy(
                            teamAName = cand.registration.teamName,
                            teamARegId = cand.registration.id,
                            teamASlotType = FixtureSlotType.EXISTING_TEAM,
                            teamASourceFixtureId = null,
                            teamASourceLabel = null,
                            teamAReentryEventId = event.id,
                            slotALocked = true,
                        )
                    } else {
                        fx.copy(
                            teamBName = cand.registration.teamName,
                            teamBRegId = cand.registration.id,
                            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                            teamBSourceFixtureId = null,
                            teamBSourceLabel = null,
                            teamBReentryEventId = event.id,
                            slotBLocked = true,
                        )
                    }
                }
            }

            VacantSlotResolutionAction.AWARD_BYE -> {
                if (!opponentIsResolved) {
                    return Result.failure(IllegalStateException("Opponent must be resolved to award a bye."))
                }
                val updated = TournamentEngine.applyFixtureStatusOutcome(
                    fixture = target,
                    newStatus = FixtureStatus.BYE,
                    awardedWinnerName = opponentName,
                    note = cleanReason.ifBlank { "Bye awarded after team unavailability" },
                )
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "BYE_AWARDED",
                    reason = updated.statusNote,
                    details = "$opponentName advances via Bye from M${target.matchNumber}",
                    actorUid = actorUid,
                )
                fixtures.map { if (it.id == target.id) updated else it }
            }

            VacantSlotResolutionAction.RECORD_WALKOVER -> {
                if (!opponentIsResolved) {
                    return Result.failure(IllegalStateException("Opponent must be resolved to record a walkover."))
                }
                val updated = TournamentEngine.applyFixtureStatusOutcome(
                    fixture = target,
                    newStatus = FixtureStatus.WALKOVER,
                    awardedWinnerName = opponentName,
                    note = cleanReason.ifBlank { "$opponentName wins by walkover" },
                )
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "WALKOVER_RECORDED",
                    reason = updated.statusNote,
                    details = "$opponentName awarded walkover in M${target.matchNumber}",
                    actorUid = actorUid,
                )
                fixtures.map { if (it.id == target.id) updated else it }
            }

            VacantSlotResolutionAction.KEEP_PENDING -> {
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "SLOT_LEFT_PENDING",
                    reason = cleanReason.ifBlank { "Kept slot open for late arrival or replacement" },
                    details = "M${target.matchNumber} Slot $vacantSlot set to Assign Team",
                    actorUid = actorUid,
                )
                fixtures.map { fx ->
                    if (fx.id != target.id) fx
                    else if (vacantSlot == "A") {
                        fx.copy(
                            teamAName = "Assign Team",
                            teamARegId = null,
                            teamAReentryEventId = null,
                            slotALocked = false,
                        )
                    } else {
                        fx.copy(
                            teamBName = "Assign Team",
                            teamBRegId = null,
                            teamBReentryEventId = null,
                            slotBLocked = false,
                        )
                    }
                }
            }

            VacantSlotResolutionAction.RESTRUCTURE_REMAINING -> {
                val rewired = fixtures
                    .filterNot { it.id == target.id }
                    .map { fx ->
                        var next = fx
                        if (fx.teamASourceFixtureId == target.id) {
                            next = if (opponentIsResolved) {
                                next.copy(
                                    teamASourceFixtureId = null,
                                    teamASourceLabel = null,
                                    teamASlotType = FixtureSlotType.EXISTING_TEAM,
                                    teamAName = opponentName,
                                    teamARegId = opponentRegId,
                                )
                            } else {
                                next.copy(
                                    teamASourceFixtureId = null,
                                    teamASourceLabel = "Assign Team",
                                    teamASlotType = FixtureSlotType.EXISTING_TEAM,
                                    teamAName = "Assign Team",
                                    teamARegId = null,
                                )
                            }
                        }
                        if (fx.teamBSourceFixtureId == target.id) {
                            next = if (opponentIsResolved) {
                                next.copy(
                                    teamBSourceFixtureId = null,
                                    teamBSourceLabel = null,
                                    teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                                    teamBName = opponentName,
                                    teamBRegId = opponentRegId,
                                )
                            } else {
                                next.copy(
                                    teamBSourceFixtureId = null,
                                    teamBSourceLabel = "Assign Team",
                                    teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                                    teamBName = "Assign Team",
                                    teamBRegId = null,
                                )
                            }
                        }
                        next
                    }
                audits += FixtureChangeAuditEntry(
                    fixtureId = target.id,
                    matchNumber = target.matchNumber,
                    action = "FIXTURES_RESTRUCTURED",
                    reason = cleanReason.ifBlank { "Restructured unplayed fixture after missing team" },
                    details = "Removed vacant M${target.matchNumber}" +
                        if (opponentIsResolved) " and advanced $opponentName" else "",
                    actorUid = actorUid,
                )
                TournamentEngine.renumberFixtures(rewired)
            }
        }

        val resolved = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedFixtures,
            teams = nextRegs.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName },
            registrations = nextRegs,
            preserveStartedMatches = true,
        )
        return Result.success(
            MissingTeamResolutionResult(
                updatedFixtures = resolved,
                updatedRegistrations = nextRegs,
                updatedReentryEvents = nextReentries,
                auditEntries = audits,
                message = audits.lastOrNull()?.details ?: "Fixture updated.",
            )
        )
    }

    fun applySafeFixtureRestructure(
        existingFixtures: List<TournamentFixture>,
        newConfig: TournamentFixtureConfig,
        registrations: List<TournamentRegistration>,
        oversQuota: Int,
        defaultVenue: String,
        extraGrounds: List<String>,
        actorUid: String? = null,
        reason: String = "",
    ): Pair<List<TournamentFixture>, FixtureChangeAuditEntry> {
        val startedOrCompleted = existingFixtures.filter {
            it.isTerminalStatus || !it.linkedMatchId.isNullOrBlank()
        }
        val freshGenerated = generateTemplateFixtures(
            config = newConfig,
            registrations = registrations,
            oversQuota = oversQuota,
            defaultVenue = defaultVenue,
            extraGrounds = extraGrounds,
            autoAssignTeams = newConfig.autoPopulateFromConfirmed,
        )
        if (startedOrCompleted.isEmpty()) {
            val audit = FixtureChangeAuditEntry(
                action = "FIXTURES_GENERATED",
                reason = reason.ifBlank { "${newConfig.template.label} (${newConfig.expectedTeamCount} teams, ${newConfig.daysCount} day(s))" },
                details = "${freshGenerated.size} fixtures created",
                actorUid = actorUid,
            )
            return freshGenerated to audit
        }

        // Preserve started & completed fixtures; only append/fill remaining unplayed slots cleanly
        val highestNo = startedOrCompleted.maxOfOrNull { it.matchNumber } ?: 0
        val unplayedFromFresh = freshGenerated.drop(startedOrCompleted.size).mapIndexed { idx, fx ->
            fx.copy(matchNumber = highestNo + idx + 1)
        }
        val merged = TournamentEngine.resolveFixtureProgression(
            fixtures = startedOrCompleted + unplayedFromFresh,
            teams = registrations.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName },
            registrations = registrations,
            preserveStartedMatches = true,
        )
        val audit = FixtureChangeAuditEntry(
            action = "SAFE_RESTRUCTURE",
            reason = reason.ifBlank { "Restructured unplayed fixtures preserving ${startedOrCompleted.size} started/completed match(es)" },
            details = "Kept ${startedOrCompleted.size} started/completed, updated ${unplayedFromFresh.size} unplayed",
            actorUid = actorUid,
        )
        return merged to audit
    }
}
