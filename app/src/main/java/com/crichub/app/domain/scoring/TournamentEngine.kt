package com.crichub.app.domain.scoring

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.ceil

@Serializable
enum class TournamentFormat(val label: String) {
    LEAGUE("League"),
    KNOCKOUT("Knockout"),
    GROUP_KNOCKOUT("Groups + Knockout"),
    CUSTOM("Custom Fixtures"),
}

@Serializable
enum class TournamentStatus(val label: String) {
    DRAFT("Draft"),
    REGISTRATION_OPEN("Registration Open"),
    ONGOING("Ongoing"),
    COMPLETED("Completed"),
}

@Serializable
data class TournamentFixture(
    val id: String,
    val roundName: String,
    val matchNumber: Int,
    val teamAName: String,
    val teamBName: String,
    val dateLabel: String = "TBD",
    val timeSlotLabel: String = "",
    val venue: String = "",
    val groupName: String? = null,
    val roundIndex: Int = 0,
    val teamARegId: String? = null,
    val teamBRegId: String? = null,
    val teamASourceFixtureId: String? = null,
    val teamBSourceFixtureId: String? = null,
    val teamASourceLabel: String? = null,
    val teamBSourceLabel: String? = null,
    val isBye: Boolean = false,
    val linkedMatchId: String? = null,
    val resultSummary: String? = null,
    val winnerName: String? = null,
    val teamAScore: String? = null,
    val teamBScore: String? = null,
    val teamARuns: Int = 0,
    val teamABallsFaced: Int = 0,
    val teamBRuns: Int = 0,
    val teamBBallsFaced: Int = 0,
    val oversQuota: Int = 8,
    val isCompleted: Boolean = false,
) {
    val isTeamsResolved: Boolean
        get() = teamAName.isNotBlank() && teamBName.isNotBlank() &&
            !teamAName.equals(teamASourceLabel, ignoreCase = true) &&
            !teamBName.equals(teamBSourceLabel, ignoreCase = true) &&
            !teamAName.startsWith("Winner ", ignoreCase = true) &&
            !teamBName.startsWith("Winner ", ignoreCase = true) &&
            !teamAName.startsWith("Group ", ignoreCase = true) &&
            !teamBName.startsWith("Group ", ignoreCase = true) &&
            !teamAName.startsWith("Table Topper", ignoreCase = true) &&
            !teamBName.startsWith("Table Topper", ignoreCase = true)
}

@Serializable
enum class ExpenseCategory(val label: String, val isIncome: Boolean) {
    ENTRY_FEE("Team Entry Fee", true),
    SPONSORSHIP("Sponsorship", true),
    PRIZE_MONEY("Prize Money", false),
    GROUND_RENT("Ground & Pitch", false),
    BALLS_EQUIPMENT("Balls & Kit", false),
    UMPIRES_SCORERS("Umpires & Scorers", false),
    REFRESHMENTS("Refreshments", false),
    OTHER("Other", false),
}

@Serializable
data class TournamentExpenseItem(
    val id: String,
    val title: String,
    val category: ExpenseCategory,
    val amountInr: Int,
    val isPaid: Boolean = true,
    val teamOrParty: String = "",
)

data class PointsTableRow(
    val position: Int,
    val teamName: String,
    val played: Int,
    val won: Int,
    val lost: Int,
    val tied: Int,
    val points: Int,
    val nrr: Double,
    val runsFor: Int = 0,
    val ballsFaced: Int = 0,
    val runsAgainst: Int = 0,
    val ballsBowled: Int = 0,
)

data class TournamentLeaderboardEntry(
    val playerName: String,
    val teamName: String,
    val runs: Int = 0,
    val wickets: Int = 0,
    val mvpPoints: Double = 0.0,
)

object TournamentEngine {

    private val defaultTimeSlots = listOf(
        "08:00 AM",
        "10:30 AM",
        "01:30 PM",
        "04:00 PM",
    )

    fun generateFixtures(
        teams: List<String>,
        format: TournamentFormat,
        oversQuota: Int,
        defaultVenue: String,
    ): List<TournamentFixture> = generateFixtures(
        teams = teams,
        format = format,
        oversQuota = oversQuota,
        defaultVenue = defaultVenue,
        registrations = emptyList(),
        startDateLabel = "TBD",
        firstTimeSlot = "",
        extraGrounds = emptyList(),
        randomizeSeeding = false,
    )

    fun generateFixtures(
        teams: List<String>,
        format: TournamentFormat,
        oversQuota: Int,
        defaultVenue: String,
        registrations: List<TournamentRegistration> = emptyList(),
        startDateLabel: String = "TBD",
        firstTimeSlot: String = "",
        extraGrounds: List<String> = emptyList(),
        randomizeSeeding: Boolean = false,
    ): List<TournamentFixture> {
        val rawTeams = teams.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (rawTeams.size < 2 || format == TournamentFormat.CUSTOM) return emptyList()

        val cleanTeams = if (randomizeSeeding) rawTeams.shuffled() else rawTeams
        val regByName = registrations.associateBy { it.teamName.trim().lowercase() }
        val grounds = (listOf(defaultVenue) + extraGrounds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { listOf("") }

        val rawFixtures = when (format) {
            TournamentFormat.LEAGUE -> generateRoundRobin(
                teams = cleanTeams,
                roundName = "League",
                groupName = null,
                oversQuota = oversQuota,
                venue = grounds.first(),
                regByName = regByName,
            )
            TournamentFormat.KNOCKOUT -> generateKnockoutTree(
                teams = cleanTeams,
                oversQuota = oversQuota,
                venue = grounds.first(),
                regByName = regByName,
            )
            TournamentFormat.GROUP_KNOCKOUT -> {
                if (cleanTeams.size <= 4) {
                    val groupFixtures = generateRoundRobin(
                        teams = cleanTeams,
                        roundName = "Group Stage",
                        groupName = "Group A",
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                        regByName = regByName,
                    )
                    groupFixtures + TournamentFixture(
                        id = UUID.randomUUID().toString(),
                        roundName = "Final",
                        matchNumber = groupFixtures.size + 1,
                        teamAName = "Group A #1",
                        teamBName = "Group A #2",
                        teamASourceLabel = "Group A #1",
                        teamBSourceLabel = "Group A #2",
                        roundIndex = (groupFixtures.maxOfOrNull { it.roundIndex } ?: 0) + 1,
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                    )
                } else {
                    val mid = ceil(cleanTeams.size / 2.0).toInt()
                    val groupA = cleanTeams.subList(0, mid)
                    val groupB = cleanTeams.subList(mid, cleanTeams.size)
                    val aFixtures = generateRoundRobin(
                        teams = groupA,
                        roundName = "Group A",
                        groupName = "Group A",
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                        regByName = regByName,
                        startMatchNo = 1,
                    )
                    val bFixtures = generateRoundRobin(
                        teams = groupB,
                        roundName = "Group B",
                        groupName = "Group B",
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                        regByName = regByName,
                        startMatchNo = aFixtures.size + 1,
                    )
                    val koRoundBase = maxOf(
                        aFixtures.maxOfOrNull { it.roundIndex } ?: 0,
                        bFixtures.maxOfOrNull { it.roundIndex } ?: 0,
                    ) + 1
                    val sf1Id = UUID.randomUUID().toString()
                    val sf2Id = UUID.randomUUID().toString()
                    val sf1 = TournamentFixture(
                        id = sf1Id,
                        roundName = "Semi-Final 1",
                        matchNumber = aFixtures.size + bFixtures.size + 1,
                        teamAName = "Group A #1",
                        teamBName = "Group B #2",
                        teamASourceLabel = "Group A #1",
                        teamBSourceLabel = "Group B #2",
                        roundIndex = koRoundBase,
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                    )
                    val sf2 = TournamentFixture(
                        id = sf2Id,
                        roundName = "Semi-Final 2",
                        matchNumber = aFixtures.size + bFixtures.size + 2,
                        teamAName = "Group B #1",
                        teamBName = "Group A #2",
                        teamASourceLabel = "Group B #1",
                        teamBSourceLabel = "Group A #2",
                        roundIndex = koRoundBase,
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                    )
                    val fin = TournamentFixture(
                        id = UUID.randomUUID().toString(),
                        roundName = "Final",
                        matchNumber = aFixtures.size + bFixtures.size + 3,
                        teamAName = "Winner M${sf1.matchNumber}",
                        teamBName = "Winner M${sf2.matchNumber}",
                        teamASourceFixtureId = sf1Id,
                        teamBSourceFixtureId = sf2Id,
                        teamASourceLabel = "Winner M${sf1.matchNumber}",
                        teamBSourceLabel = "Winner M${sf2.matchNumber}",
                        roundIndex = koRoundBase + 1,
                        oversQuota = oversQuota,
                        venue = grounds.first(),
                    )
                    aFixtures + bFixtures + listOf(sf1, sf2, fin)
                }
            }
            TournamentFormat.CUSTOM -> emptyList()
        }

        val cleanDate = startDateLabel.trim().ifBlank { "TBD" }
        val cleanStartTime = firstTimeSlot.trim()
        val startSlotIdx = if (cleanStartTime.isNotBlank()) {
            defaultTimeSlots.indexOfFirst { it.equals(cleanStartTime, ignoreCase = true) }.let { if (it >= 0) it else 0 }
        } else {
            0
        }

        return rawFixtures.mapIndexed { idx, fx ->
            val ground = grounds[idx % grounds.size]
            val slot = when {
                cleanStartTime.isBlank() -> ""
                idx == 0 -> cleanStartTime
                else -> {
                    val slotIdx = (startSlotIdx + (idx / grounds.size)) % defaultTimeSlots.size
                    defaultTimeSlots[slotIdx]
                }
            }
            fx.copy(
                dateLabel = cleanDate,
                timeSlotLabel = slot,
                venue = ground.ifBlank { fx.venue },
            )
        }
    }

    private fun generateRoundRobin(
        teams: List<String>,
        roundName: String,
        groupName: String?,
        oversQuota: Int,
        venue: String,
        regByName: Map<String, TournamentRegistration>,
        startMatchNo: Int = 1,
    ): List<TournamentFixture> {
        val list = teams.toMutableList()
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
                    result.add(
                        TournamentFixture(
                            id = UUID.randomUUID().toString(),
                            roundName = "$roundName R${r + 1}",
                            matchNumber = matchNo++,
                            teamAName = t1,
                            teamBName = t2,
                            teamARegId = regByName[t1.lowercase()]?.id,
                            teamBRegId = regByName[t2.lowercase()]?.id,
                            groupName = groupName,
                            roundIndex = r,
                            oversQuota = oversQuota,
                            venue = venue,
                        )
                    )
                }
            }
            val last = list.removeAt(n - 1)
            list.add(1, last)
        }
        return result
    }

    private sealed interface BracketNode {
        data class TeamLeaf(val name: String, val regId: String?) : BracketNode
        data class WinnerRef(val fixtureId: String, val matchNumber: Int) : BracketNode
    }

    private fun generateKnockoutTree(
        teams: List<String>,
        oversQuota: Int,
        venue: String,
        regByName: Map<String, TournamentRegistration>,
    ): List<TournamentFixture> {
        val n = teams.size
        if (n < 2) return emptyList()

        var bracketSize = 2
        while (bracketSize < n) bracketSize *= 2

        val fixtures = mutableListOf<TournamentFixture>()
        var matchNo = 1

        // Byes count = bracketSize - n.
        // Round 0 plays (n - byes) teams = 2 * preliminaryMatches.
        val byesCount = bracketSize - n
        val prelimMatchCount = (n - byesCount) / 2

        val round0Nodes = mutableListOf<BracketNode>()
        var teamIdx = 0

        if (prelimMatchCount > 0) {
            val round0Label = knockoutRoundLabel(bracketSize)
            repeat(prelimMatchCount) {
                val tA = teams[teamIdx++]
                val tB = teams[teamIdx++]
                val fxId = UUID.randomUUID().toString()
                val mNo = matchNo++
                fixtures += TournamentFixture(
                    id = fxId,
                    roundName = round0Label,
                    matchNumber = mNo,
                    teamAName = tA,
                    teamBName = tB,
                    teamARegId = regByName[tA.lowercase()]?.id,
                    teamBRegId = regByName[tB.lowercase()]?.id,
                    roundIndex = 0,
                    oversQuota = oversQuota,
                    venue = venue,
                )
                round0Nodes += BracketNode.WinnerRef(fxId, mNo)
            }
        }

        // Remaining teams receive a Round-1 bye and enter directly in the next round.
        while (teamIdx < teams.size) {
            val byeTeam = teams[teamIdx++]
            round0Nodes += BracketNode.TeamLeaf(byeTeam, regByName[byeTeam.lowercase()]?.id)
        }

        var currentNodes = round0Nodes.toList()
        var roundIdx = if (prelimMatchCount > 0) 1 else 0
        var remainingRoundSlots = currentNodes.size

        while (currentNodes.size >= 2) {
            val label = knockoutRoundLabel(remainingRoundSlots)
            val nextNodes = mutableListOf<BracketNode>()
            var i = 0
            while (i + 1 < currentNodes.size) {
                val left = currentNodes[i]
                val right = currentNodes[i + 1]
                val fxId = UUID.randomUUID().toString()
                val mNo = matchNo++

                val (aName, aRegId, aSrcId, aSrcLabel) = when (left) {
                    is BracketNode.TeamLeaf -> Quad(left.name, left.regId, null, null)
                    is BracketNode.WinnerRef -> Quad("Winner M${left.matchNumber}", null, left.fixtureId, "Winner M${left.matchNumber}")
                }
                val (bName, bRegId, bSrcId, bSrcLabel) = when (right) {
                    is BracketNode.TeamLeaf -> Quad(right.name, right.regId, null, null)
                    is BracketNode.WinnerRef -> Quad("Winner M${right.matchNumber}", null, right.fixtureId, "Winner M${right.matchNumber}")
                }

                fixtures += TournamentFixture(
                    id = fxId,
                    roundName = label,
                    matchNumber = mNo,
                    teamAName = aName,
                    teamBName = bName,
                    teamARegId = aRegId,
                    teamBRegId = bRegId,
                    teamASourceFixtureId = aSrcId,
                    teamBSourceFixtureId = bSrcId,
                    teamASourceLabel = aSrcLabel,
                    teamBSourceLabel = bSrcLabel,
                    roundIndex = roundIdx,
                    oversQuota = oversQuota,
                    venue = venue,
                )
                nextNodes += BracketNode.WinnerRef(fxId, mNo)
                i += 2
            }
            if (i < currentNodes.size) {
                nextNodes += currentNodes[i]
            }
            currentNodes = nextNodes
            remainingRoundSlots = currentNodes.size
            roundIdx++
        }

        return fixtures
    }

    private data class Quad(
        val name: String,
        val regId: String?,
        val sourceFixtureId: String?,
        val sourceLabel: String?,
    )

    private fun knockoutRoundLabel(slotsInRound: Int): String = when (slotsInRound) {
        2 -> "Final"
        4 -> "Semi-Final"
        8 -> "Quarter-Final"
        16 -> "Round of 16"
        else -> "Round of $slotsInRound"
    }

    fun resolveFixtureProgression(
        fixtures: List<TournamentFixture>,
        teams: List<String>,
        registrations: List<TournamentRegistration> = emptyList(),
    ): List<TournamentFixture> {
        if (fixtures.isEmpty()) return fixtures
        val regByName = registrations.associateBy { it.teamName.trim().lowercase() }
        var working = fixtures.toList()

        // Run 2 passes to handle multi-round propagation cleanly.
        repeat(2) {
            val byId = working.associateBy { it.id }
            val byMatchNo = working.associateBy { it.matchNumber }

            // Compute group stage standings if all matches in a group are completed
            val groupRankings = mutableMapOf<String, List<PointsTableRow>>()
            val groups = working.mapNotNull { it.groupName?.takeIf { g -> g.isNotBlank() } }.distinct()
            groups.forEach { groupName ->
                val groupFixtures = working.filter { it.groupName == groupName }
                if (groupFixtures.isNotEmpty() && groupFixtures.all { it.isCompleted }) {
                    val groupTeams = (groupFixtures.flatMap { listOf(it.teamAName, it.teamBName) })
                        .filter { it.isNotBlank() }
                        .distinct()
                    groupRankings[groupName] = computePointsTable(groupTeams, groupFixtures)
                }
            }

            working = working.map { fx ->
                val resolvedA = resolveSlot(
                    currentName = fx.teamAName,
                    currentRegId = fx.teamARegId,
                    sourceFixtureId = fx.teamASourceFixtureId,
                    sourceLabel = fx.teamASourceLabel,
                    byId = byId,
                    byMatchNo = byMatchNo,
                    groupRankings = groupRankings,
                    regByName = regByName,
                    allTeams = teams,
                    allFixtures = working,
                )
                val resolvedB = resolveSlot(
                    currentName = fx.teamBName,
                    currentRegId = fx.teamBRegId,
                    sourceFixtureId = fx.teamBSourceFixtureId,
                    sourceLabel = fx.teamBSourceLabel,
                    byId = byId,
                    byMatchNo = byMatchNo,
                    groupRankings = groupRankings,
                    regByName = regByName,
                    allTeams = teams,
                    allFixtures = working,
                )
                fx.copy(
                    teamAName = resolvedA.first,
                    teamARegId = resolvedA.second,
                    teamBName = resolvedB.first,
                    teamBRegId = resolvedB.second,
                )
            }
        }
        return working
    }

    private fun resolveSlot(
        currentName: String,
        currentRegId: String?,
        sourceFixtureId: String?,
        sourceLabel: String?,
        byId: Map<String, TournamentFixture>,
        byMatchNo: Map<Int, TournamentFixture>,
        groupRankings: Map<String, List<PointsTableRow>>,
        regByName: Map<String, TournamentRegistration>,
        allTeams: List<String>,
        allFixtures: List<TournamentFixture>,
    ): Pair<String, String?> {
        // 1. Feeder fixture dependency (Winner M1 / SF1)
        if (!sourceFixtureId.isNullOrBlank()) {
            val feeder = byId[sourceFixtureId]
            return if (feeder != null && feeder.isCompleted && !feeder.winnerName.isNullOrBlank()) {
                val winner = feeder.winnerName
                winner to regByName[winner.lowercase()]?.id
            } else {
                val placeholder = sourceLabel ?: currentName
                placeholder to null
            }
        }

        // 2. Label-based Winner Mx fallback for legacy fixtures
        val labelToCheck = sourceLabel ?: currentName
        val winnerMatchRegex = Regex("^Winner M(\\d+)$", RegexOption.IGNORE_CASE)
        winnerMatchRegex.matchEntire(labelToCheck.trim())?.let { match ->
            val mNo = match.groupValues[1].toIntOrNull()
            val feeder = mNo?.let { byMatchNo[it] }
            if (feeder != null && feeder.isCompleted && !feeder.winnerName.isNullOrBlank()) {
                val winner = feeder.winnerName
                return winner to regByName[winner.lowercase()]?.id
            } else if (!sourceLabel.isNullOrBlank()) {
                return sourceLabel to null
            }
        }

        // 3. Group topper dependency ("Group A #1", "Group B #2")
        val groupRegex = Regex("^(Group [A-Z]) #(\\d+)$", RegexOption.IGNORE_CASE)
        groupRegex.matchEntire(labelToCheck.trim())?.let { match ->
            val gName = match.groupValues[1]
            val pos = match.groupValues[2].toIntOrNull() ?: 1
            val table = groupRankings.entries.firstOrNull { it.key.equals(gName, ignoreCase = true) }?.value
            val team = table?.getOrNull(pos - 1)?.teamName
            return if (!team.isNullOrBlank()) {
                team to regByName[team.lowercase()]?.id
            } else {
                labelToCheck to null
            }
        }

        // 4. Table Topper dependency (league + final)
        val topperRegex = Regex("^Table Topper (\\d+)$", RegexOption.IGNORE_CASE)
        topperRegex.matchEntire(labelToCheck.trim())?.let { match ->
            val pos = match.groupValues[1].toIntOrNull() ?: 1
            val leagueFixtures = allFixtures.filter { !it.roundName.equals("Final", ignoreCase = true) }
            if (leagueFixtures.isNotEmpty() && leagueFixtures.all { it.isCompleted }) {
                val team = computePointsTable(allTeams, leagueFixtures).getOrNull(pos - 1)?.teamName
                if (!team.isNullOrBlank()) {
                    return team to regByName[team.lowercase()]?.id
                }
            }
            return labelToCheck to null
        }

        return currentName to (currentRegId ?: regByName[currentName.lowercase()]?.id)
    }

    fun detectScheduleConflicts(fixtures: List<TournamentFixture>): List<ScheduleConflict> {
        val active = fixtures.filter { !it.isCompleted }
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in active.indices) {
            for (j in i + 1 until active.size) {
                val a = active[i]
                val b = active[j]
                val sameDate = a.dateLabel.isNotBlank() &&
                    !a.dateLabel.equals("TBD", ignoreCase = true) &&
                    a.dateLabel.equals(b.dateLabel, ignoreCase = true)
                val sameTime = a.timeSlotLabel.isNotBlank() &&
                    b.timeSlotLabel.isNotBlank() &&
                    a.timeSlotLabel.equals(b.timeSlotLabel, ignoreCase = true)

                if (sameDate && sameTime) {
                    val sameGround = a.venue.isNotBlank() &&
                        b.venue.isNotBlank() &&
                        a.venue.equals(b.venue, ignoreCase = true)
                    if (sameGround) {
                        conflicts += ScheduleConflict(
                            fixtureAId = a.id,
                            fixtureBId = b.id,
                            reason = "Ground conflict on ${a.venue} at ${a.dateLabel} · ${a.timeSlotLabel} (M${a.matchNumber} & M${b.matchNumber})",
                        )
                    } else {
                        val teamsA = setOf(a.teamAName.lowercase(), a.teamBName.lowercase())
                            .filterNot { it.startsWith("winner ") || it.startsWith("group ") || it.startsWith("table topper") }
                            .toSet()
                        val teamsB = setOf(b.teamAName.lowercase(), b.teamBName.lowercase())
                            .filterNot { it.startsWith("winner ") || it.startsWith("group ") || it.startsWith("table topper") }
                            .toSet()
                        val overlap = teamsA.intersect(teamsB)
                        if (overlap.isNotEmpty()) {
                            conflicts += ScheduleConflict(
                                fixtureAId = a.id,
                                fixtureBId = b.id,
                                reason = "Team scheduled twice at ${a.dateLabel} · ${a.timeSlotLabel} (M${a.matchNumber} & M${b.matchNumber})",
                            )
                        }
                    }
                }
            }
        }
        return conflicts
    }

    fun computePointsTable(
        teams: List<String>,
        fixtures: List<TournamentFixture>,
    ): List<PointsTableRow> {
        data class Acc(
            var played: Int = 0,
            var won: Int = 0,
            var lost: Int = 0,
            var tied: Int = 0,
            var runsFor: Int = 0,
            var ballsFaced: Int = 0,
            var runsAgainst: Int = 0,
            var ballsBowled: Int = 0,
        )

        val map = linkedMapOf<String, Acc>()
        teams.forEach { if (it.isNotBlank()) map[it] = Acc() }

        for (fx in fixtures.filter { it.isCompleted }) {
            val a = map.getOrPut(fx.teamAName) { Acc() }
            val b = map.getOrPut(fx.teamBName) { Acc() }
            a.played++
            b.played++
            when (fx.winnerName) {
                fx.teamAName -> {
                    a.won++
                    b.lost++
                }
                fx.teamBName -> {
                    b.won++
                    a.lost++
                }
                else -> {
                    a.tied++
                    b.tied++
                }
            }
            a.runsFor += fx.teamARuns
            a.ballsFaced += fx.teamABallsFaced.coerceAtLeast(1)
            a.runsAgainst += fx.teamBRuns
            a.ballsBowled += fx.teamBBallsFaced.coerceAtLeast(1)

            b.runsFor += fx.teamBRuns
            b.ballsFaced += fx.teamBBallsFaced.coerceAtLeast(1)
            b.runsAgainst += fx.teamARuns
            b.ballsBowled += fx.teamABallsFaced.coerceAtLeast(1)
        }

        return map.entries.map { (name, acc) ->
            val pts = acc.won * 2 + acc.tied
            val forRate = if (acc.ballsFaced > 0) (acc.runsFor * 6.0) / acc.ballsFaced else 0.0
            val againstRate = if (acc.ballsBowled > 0) (acc.runsAgainst * 6.0) / acc.ballsBowled else 0.0
            val nrr = if (acc.played == 0) 0.0 else forRate - againstRate
            PointsTableRow(
                position = 0,
                teamName = name,
                played = acc.played,
                won = acc.won,
                lost = acc.lost,
                tied = acc.tied,
                points = pts,
                nrr = nrr,
                runsFor = acc.runsFor,
                ballsFaced = acc.ballsFaced,
                runsAgainst = acc.runsAgainst,
                ballsBowled = acc.ballsBowled,
            )
        }.sortedWith(
            compareByDescending<PointsTableRow> { it.points }
                .thenByDescending { it.nrr }
                .thenByDescending { it.won }
                .thenBy { it.teamName }
        ).mapIndexed { idx, row -> row.copy(position = idx + 1) }
    }

    fun computeFinancialSummary(
        entryFeeInr: Int,
        registrations: List<TournamentRegistration>,
        transactions: List<TournamentTransaction>,
        prizes: TournamentPrizeConfig = TournamentPrizeConfig(),
        maxTeams: Int = 0,
    ): TournamentFinancialSummary {
        // Reversed entries and their reversal markers cancel out in totals while remaining in ledger history.
        val reversedIds = transactions.mapNotNull { it.reversesTxId }.toSet()
        val effectiveTransactions = transactions.filter { it.id !in reversedIds && it.reversesTxId == null }

        val activeRegs = registrations.filter { it.status != RegistrationStatus.REJECTED }
        val confirmedRegs = activeRegs.filter { it.status == RegistrationStatus.CONFIRMED }

        val breakdowns = activeRegs.map { reg ->
            val teamTx = effectiveTransactions.filter { tx ->
                (!tx.teamRegId.isNullOrBlank() && tx.teamRegId == reg.id) ||
                    (tx.teamRegId.isNullOrBlank() && tx.teamName.equals(reg.teamName, ignoreCase = true))
            }
            val agreedFee = reg.agreedFeeInr.coerceAtLeast(0)
            val entryPaid = teamTx.filter { it.kind == TransactionKind.ENTRY_PAYMENT }.sumOf { it.amountInr }
            val advancePaid = teamTx.filter { it.kind == TransactionKind.ADVANCE_PAYMENT }.sumOf { it.amountInr }
            val grossReceived = entryPaid + advancePaid
            val waived = teamTx.filter { it.kind == TransactionKind.WAIVER }.sumOf { it.amountInr }
            val refunded = teamTx.filter { it.kind == TransactionKind.REFUND }.sumOf { it.amountInr }
            val netReceived = (grossReceived - refunded).coerceAtLeast(0)

            val isWithdrawnOrWaitlisted = reg.status == RegistrationStatus.WITHDRAWN || reg.status == RegistrationStatus.WAITLISTED
            val outstanding = if (isWithdrawnOrWaitlisted) {
                0
            } else {
                (agreedFee - netReceived - waived).coerceAtLeast(0)
            }

            val status = when {
                refunded > 0 && netReceived == 0 -> TeamPaymentStatus.REFUNDED
                waived > 0 && (netReceived + waived >= agreedFee) -> TeamPaymentStatus.WAIVED
                agreedFee == 0 -> TeamPaymentStatus.PAID
                netReceived + waived >= agreedFee -> TeamPaymentStatus.PAID
                advancePaid > 0 && netReceived <= advancePaid -> TeamPaymentStatus.ADVANCE_PAID
                netReceived > 0 -> TeamPaymentStatus.PARTIAL
                else -> TeamPaymentStatus.UNPAID
            }

            TeamFinanceBreakdown(
                registration = reg,
                agreedFeeInr = agreedFee,
                grossReceivedInr = grossReceived,
                advanceReceivedInr = advancePaid,
                waivedInr = waived,
                refundedInr = refunded,
                netReceivedInr = netReceived,
                outstandingInr = outstanding,
                paymentStatus = status,
            )
        }

        val confirmedIds = confirmedRegs.map { it.id }.toSet()
        val expectedEntryFees = confirmedRegs.sumOf { it.agreedFeeInr.coerceAtLeast(0) }
        val totalGrossEntry = effectiveTransactions
            .filter { it.kind == TransactionKind.ENTRY_PAYMENT || it.kind == TransactionKind.ADVANCE_PAYMENT }
            .sumOf { it.amountInr }
        val advancePortion = effectiveTransactions
            .filter { it.kind == TransactionKind.ADVANCE_PAYMENT }
            .sumOf { it.amountInr }
        val totalWaived = breakdowns
            .filter { it.registration.id in confirmedIds }
            .sumOf { it.waivedInr }
        val totalRefunded = effectiveTransactions
            .filter { it.kind == TransactionKind.REFUND }
            .sumOf { it.amountInr }
        val totalCollectedNet = totalGrossEntry - totalRefunded
        val outstandingConfirmed = breakdowns
            .filter { it.registration.id in confirmedIds }
            .sumOf { it.outstandingInr }

        val sponsorshipAndIncome = effectiveTransactions
            .filter { !it.isPlanned && (it.kind == TransactionKind.SPONSORSHIP || it.kind == TransactionKind.OTHER_INCOME) }
            .sumOf { it.amountInr }
        val plannedSponsorshipAndIncome = effectiveTransactions
            .filter { it.isPlanned && (it.kind == TransactionKind.SPONSORSHIP || it.kind == TransactionKind.OTHER_INCOME) }
            .sumOf { it.amountInr }

        fun isPrizeTransaction(tx: TournamentTransaction): Boolean =
            tx.kind == TransactionKind.PRIZE_PAYOUT || tx.category.contains("prize", ignoreCase = true)

        val totalActualExpenses = effectiveTransactions
            .filter { !it.isPlanned && (it.kind == TransactionKind.EXPENSE || it.kind == TransactionKind.PRIZE_PAYOUT) }
            .sumOf { it.amountInr }
        val actualPrizePaid = effectiveTransactions
            .filter { !it.isPlanned && isPrizeTransaction(it) }
            .sumOf { it.amountInr }
        val plannedPrizeTx = effectiveTransactions
            .filter { it.isPlanned && isPrizeTransaction(it) }
            .sumOf { it.amountInr }
        val nonPrizePlannedExpenses = effectiveTransactions
            .filter { it.isPlanned && !isPrizeTransaction(it) && (it.kind == TransactionKind.EXPENSE || it.kind == TransactionKind.PRIZE_PAYOUT) }
            .sumOf { it.amountInr }

        // Automatically include configured cash prizes without double-counting when prize obligations/payouts exist.
        val configuredPrizePool = (prizes.winnerCashInr.coerceAtLeast(0) + prizes.runnerUpCashInr.coerceAtLeast(0))
        val outstandingPrizeObligations = (configuredPrizePool - actualPrizePaid).coerceAtLeast(0)
        val totalCommittedPrizeCost = maxOf(configuredPrizePool, actualPrizePaid + plannedPrizeTx)
        val plannedPrizeContribution = (totalCommittedPrizeCost - actualPrizePaid).coerceAtLeast(0)
        val totalPlannedExpenses = nonPrizePlannedExpenses + plannedPrizeContribution

        val actualIncomeReceived = totalCollectedNet + sponsorshipAndIncome
        val cashBalance = actualIncomeReceived - totalActualExpenses

        val totalExpectedSponsorship = sponsorshipAndIncome + plannedSponsorshipAndIncome
        val totalProjectedExpenditure = totalActualExpenses + totalPlannedExpenses

        val projectedSurplus = (expectedEntryFees - totalWaived) + totalExpectedSponsorship - totalProjectedExpenditure

        val effectiveMaxTeams = maxOf(maxTeams.coerceAtLeast(0), confirmedRegs.size)
        val openSlots = (effectiveMaxTeams - confirmedRegs.size).coerceAtLeast(0)
        val fullCapacityEntryFees = expectedEntryFees + (openSlots * entryFeeInr.coerceAtLeast(0))
        val fullCapacityProjectedSurplus = (fullCapacityEntryFees - totalWaived) + totalExpectedSponsorship - totalProjectedExpenditure

        return TournamentFinancialSummary(
            expectedEntryFeesInr = expectedEntryFees,
            totalCollectedInr = totalCollectedNet,
            advancePortionInr = advancePortion,
            totalWaivedInr = totalWaived,
            totalRefundedInr = totalRefunded,
            outstandingEntryFeesInr = outstandingConfirmed,
            sponsorshipAndIncomeInr = sponsorshipAndIncome,
            totalExpensesInr = totalActualExpenses,
            plannedExpensesInr = totalPlannedExpenses,
            prizePayoutsInr = actualPrizePaid,
            availableCashBalanceInr = cashBalance,
            projectedSurplusDeficitInr = projectedSurplus,
            teamBreakdowns = breakdowns,
            actualIncomeReceivedInr = actualIncomeReceived,
            plannedSponsorshipAndIncomeInr = plannedSponsorshipAndIncome,
            configuredPrizePoolInr = configuredPrizePool,
            outstandingPrizeObligationsInr = outstandingPrizeObligations,
            nonPrizePlannedExpensesInr = nonPrizePlannedExpenses,
            fullCapacityEntryFeesInr = fullCapacityEntryFees,
            fullCapacityProjectedSurplusDeficitInr = fullCapacityProjectedSurplus,
        )
    }

    fun computeTournamentStatistics(
        matchStates: List<MatchScoreState>,
        allDeliveriesByMatch: Map<String, List<DeliveryEvent>> = emptyMap(),
        matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
    ): TournamentStatisticsBundle {
        data class BatAcc(
            var playerName: String,
            var teamName: String,
            val playerId: String? = null,
            val matchIds: MutableSet<String> = mutableSetOf(),
            var innings: Int = 0,
            var runs: Int = 0,
            var balls: Int = 0,
            var highest: Int = 0,
            var fours: Int = 0,
            var sixes: Int = 0,
            var fifties: Int = 0,
            var hundreds: Int = 0,
        )

        data class BowlAcc(
            var playerName: String,
            var teamName: String,
            val playerId: String? = null,
            val matchIds: MutableSet<String> = mutableSetOf(),
            var legalBalls: Int = 0,
            var wickets: Int = 0,
            var runsConceded: Int = 0,
            var bestWickets: Int = 0,
            var bestRuns: Int = Int.MAX_VALUE,
            var bpo: Int = 6,
        )

        data class FieldAcc(
            var playerName: String,
            var teamName: String,
            val playerId: String? = null,
            var catches: Int = 0,
            var runOuts: Int = 0,
            var stumpings: Int = 0,
        )

        fun resolveIdentity(
            matchId: String,
            matchPlayerId: String?,
            permanentPlayerId: String?,
            rawName: String,
            teamName: String,
        ): Triple<String, String, String?> {
            val matchAttrs = matchPlayersByMatch[matchId].orEmpty()
            val attr = matchPlayerId?.takeIf { it.isNotBlank() }?.let { id ->
                matchAttrs.firstOrNull { it.matchPlayerId == id }
            }
            val permId = permanentPlayerId?.takeIf { it.isNotBlank() }
                ?: attr?.permanentPlayerId?.takeIf { it.isNotBlank() }
            val teamPid = attr?.teamPlayerId?.takeIf { it.isNotBlank() }
            val mpId = matchPlayerId?.takeIf { it.isNotBlank() } ?: attr?.matchPlayerId?.takeIf { it.isNotBlank() }

            val key = when {
                permId != null -> "perm::$permId"
                teamPid != null -> "team::${attr?.teamId ?: teamName.trim().lowercase()}::$teamPid"
                mpId != null -> "mp::$mpId"
                else -> "name::${rawName.trim().lowercase()}::${teamName.trim().lowercase()}"
            }
            val displayName = attr?.displayName?.takeIf { it.isNotBlank() } ?: rawName.trim()
            val canonicalId = permId ?: teamPid ?: mpId
            return Triple(key, displayName, canonicalId)
        }

        val batMap = linkedMapOf<String, BatAcc>()
        val bowlMap = linkedMapOf<String, BowlAcc>()
        val fieldMap = linkedMapOf<String, FieldAcc>()
        val pomMap = linkedMapOf<String, Int>()

        for (ms in matchStates) {
            val matchId = ms.setup.matchId
            val pomName = ms.activePlayerOfMatch?.trim()?.takeIf { it.isNotBlank() }
            if (pomName != null || !ms.activePlayerOfMatchId.isNullOrBlank() || !ms.activePlayerOfMatchPermanentId.isNullOrBlank()) {
                val pomAttr = ms.activePlayerOfMatchId?.let { id ->
                    matchPlayersByMatch[matchId]?.firstOrNull { it.matchPlayerId == id }
                }
                val (pomKey, _, _) = resolveIdentity(
                    matchId = matchId,
                    matchPlayerId = ms.activePlayerOfMatchId,
                    permanentPlayerId = ms.activePlayerOfMatchPermanentId,
                    rawName = pomName ?: "",
                    teamName = pomAttr?.teamName ?: "",
                )
                val normalizedPomKey = if (pomKey.startsWith("name::")) {
                    "name::${(pomName ?: "").lowercase()}"
                } else {
                    pomKey
                }
                pomMap[normalizedPomKey] = (pomMap[normalizedPomKey] ?: 0) + 1
            }

            listOfNotNull(ms.innings1, ms.innings2).forEach { inn ->
                inn.batters.filter { it.ballsFaced > 0 || it.runs > 0 || it.isOut }.forEach { b ->
                    val (key, resolvedName, canonicalId) = resolveIdentity(
                        matchId = matchId,
                        matchPlayerId = b.matchPlayerId,
                        permanentPlayerId = b.permanentPlayerId,
                        rawName = b.name,
                        teamName = inn.battingTeamName,
                    )
                    val acc = batMap.getOrPut(key) {
                        BatAcc(
                            playerName = resolvedName,
                            teamName = inn.battingTeamName.trim(),
                            playerId = canonicalId,
                        )
                    }
                    acc.playerName = resolvedName
                    acc.matchIds += matchId
                    acc.innings += 1
                    acc.runs += b.runs
                    acc.balls += b.ballsFaced
                    if (b.runs > acc.highest) acc.highest = b.runs
                    acc.fours += b.fours
                    acc.sixes += b.sixes
                    if (b.runs >= 100) acc.hundreds += 1 else if (b.runs >= 50) acc.fifties += 1
                }

                inn.bowlers.filter { it.legalBalls > 0 || it.wickets > 0 }.forEach { bw ->
                    val (key, resolvedName, canonicalId) = resolveIdentity(
                        matchId = matchId,
                        matchPlayerId = bw.matchPlayerId,
                        permanentPlayerId = bw.permanentPlayerId,
                        rawName = bw.name,
                        teamName = inn.bowlingTeamName,
                    )
                    val acc = bowlMap.getOrPut(key) {
                        BowlAcc(
                            playerName = resolvedName,
                            teamName = inn.bowlingTeamName.trim(),
                            playerId = canonicalId,
                            bpo = bw.ballsPerOver,
                        )
                    }
                    acc.playerName = resolvedName
                    acc.matchIds += matchId
                    acc.legalBalls += bw.legalBalls
                    acc.wickets += bw.wickets
                    acc.runsConceded += bw.runsConceded
                    if (bw.wickets > acc.bestWickets || (bw.wickets == acc.bestWickets && bw.runsConceded < acc.bestRuns)) {
                        acc.bestWickets = bw.wickets
                        acc.bestRuns = bw.runsConceded
                    }
                }
            }

            // Aggregate fielding dismissals from deliveries
            val deliveries = allDeliveriesByMatch[matchId].orEmpty().filter { !it.undone }
            deliveries.forEach { d ->
                val fldRaw = d.fielderName?.trim()?.takeIf { it.isNotBlank() }
                if (fldRaw == null && d.fielderMatchPlayerId.isNullOrBlank()) return@forEach
                val fldTeam = if (d.inningsNumber == 1) ms.innings1.bowlingTeamName else (ms.innings2?.bowlingTeamName ?: ms.setup.teamBName)
                val (key, resolvedName, canonicalId) = resolveIdentity(
                    matchId = matchId,
                    matchPlayerId = d.fielderMatchPlayerId,
                    permanentPlayerId = null,
                    rawName = fldRaw ?: "",
                    teamName = fldTeam,
                )
                if (resolvedName.isBlank()) return@forEach
                val acc = fieldMap.getOrPut(key) {
                    FieldAcc(
                        playerName = resolvedName,
                        teamName = fldTeam.trim(),
                        playerId = canonicalId,
                    )
                }
                acc.playerName = resolvedName
                when (d.wicketKind) {
                    WicketKind.CAUGHT -> acc.catches += 1
                    WicketKind.RUN_OUT -> acc.runOuts += 1
                    WicketKind.STUMPED -> acc.stumpings += 1
                    else -> Unit
                }
            }
        }

        val batters = batMap.entries.map { (key, it) ->
            key to TournamentBatterStat(
                playerName = it.playerName,
                teamName = it.teamName,
                matches = it.matchIds.size,
                innings = it.innings,
                runs = it.runs,
                balls = it.balls,
                highestScore = it.highest,
                fours = it.fours,
                sixes = it.sixes,
                fifties = it.fifties,
                hundreds = it.hundreds,
                playerId = it.playerId,
            )
        }

        val bowlers = bowlMap.entries.map { (key, it) ->
            key to TournamentBowlerStat(
                playerName = it.playerName,
                teamName = it.teamName,
                matches = it.matchIds.size,
                legalBalls = it.legalBalls,
                wickets = it.wickets,
                runsConceded = it.runsConceded,
                bestWickets = it.bestWickets,
                bestRuns = if (it.bestRuns == Int.MAX_VALUE) 0 else it.bestRuns,
                ballsPerOver = it.bpo,
                playerId = it.playerId,
            )
        }

        val fielders = fieldMap.entries.map { (key, it) ->
            key to TournamentFieldingStat(
                playerName = it.playerName,
                teamName = it.teamName,
                catches = it.catches,
                runOuts = it.runOuts,
                stumpings = it.stumpings,
                playerId = it.playerId,
            )
        }

        // MVP aggregation per canonical identity key
        data class MvpAcc(
            val key: String,
            var playerName: String,
            val teamName: String,
            val playerId: String? = null,
            var runs: Int = 0,
            var fours: Int = 0,
            var sixes: Int = 0,
            var wickets: Int = 0,
            var dismissals: Int = 0,
        )

        val mvpMap = linkedMapOf<String, MvpAcc>()
        batters.forEach { (key, b) ->
            val acc = mvpMap.getOrPut(key) { MvpAcc(key, b.playerName, b.teamName, b.playerId) }
            acc.playerName = b.playerName
            acc.runs += b.runs
            acc.fours += b.fours
            acc.sixes += b.sixes
        }
        bowlers.forEach { (key, bw) ->
            val acc = mvpMap.getOrPut(key) { MvpAcc(key, bw.playerName, bw.teamName, bw.playerId) }
            acc.playerName = bw.playerName
            acc.wickets += bw.wickets
        }
        fielders.forEach { (key, f) ->
            val acc = mvpMap.getOrPut(key) { MvpAcc(key, f.playerName, f.teamName, f.playerId) }
            acc.playerName = f.playerName
            acc.dismissals += f.totalDismissals
        }

        val mvpList = mvpMap.values.map { m ->
            val pomCount = pomMap[m.key] ?: pomMap["name::${m.playerName.lowercase()}"] ?: 0
            val pomBonus = pomCount * 15.0
            val pts = m.runs * 1.0 + m.fours * 1.0 + m.sixes * 2.0 + m.wickets * 25.0 + m.dismissals * 10.0 + pomBonus
            TournamentMvpEntry(
                playerName = m.playerName,
                teamName = m.teamName,
                runs = m.runs,
                wickets = m.wickets,
                catches = m.dismissals,
                mvpPoints = pts,
                playerId = m.playerId,
            )
        }.sortedByDescending { it.mvpPoints }

        val batterStats = batters.map { it.second }
        val bowlerStats = bowlers.map { it.second }
        val fielderStats = fielders.map { it.second }

        val minSrBalls = if (batterStats.any { it.balls >= 10 }) 10 else 1
        val minEcoBalls = if (bowlerStats.any { it.legalBalls >= 12 }) 12 else 1

        val mostRuns = batterStats.sortedWith(compareByDescending<TournamentBatterStat> { it.runs }.thenByDescending { it.strikeRate })
        val highestScores = batterStats.sortedWith(compareByDescending<TournamentBatterStat> { it.highestScore }.thenByDescending { it.runs })
        val bestStrikeRates = batterStats.filter { it.balls >= minSrBalls }.sortedByDescending { it.strikeRate }
        val mostFours = batterStats.filter { it.fours > 0 }.sortedByDescending { it.fours }
        val mostSixes = batterStats.filter { it.sixes > 0 }.sortedByDescending { it.sixes }

        val mostWickets = bowlerStats.sortedWith(compareByDescending<TournamentBowlerStat> { it.wickets }.thenBy { it.economy })
        val bestBowling = bowlerStats.filter { it.wickets > 0 || it.legalBalls > 0 }
            .sortedWith(compareByDescending<TournamentBowlerStat> { it.bestWickets }.thenBy { it.bestRuns })
        val bestEconomies = bowlerStats.filter { it.legalBalls >= minEcoBalls }.sortedBy { it.economy }
        val mostCatches = fielderStats.filter { it.totalDismissals > 0 }.sortedByDescending { it.totalDismissals }

        return TournamentStatisticsBundle(
            mostRuns = mostRuns,
            highestScores = highestScores,
            bestStrikeRates = bestStrikeRates,
            mostFours = mostFours,
            mostSixes = mostSixes,
            mostWickets = mostWickets,
            bestBowlingFigures = bestBowling,
            bestEconomies = bestEconomies,
            mostCatches = mostCatches,
            mvpStandings = mvpList,
            recommendedMvp = mvpList.firstOrNull(),
            recommendedBestBatter = mostRuns.firstOrNull(),
            recommendedBestBowler = mostWickets.firstOrNull(),
        )
    }

    fun validateStatusTransition(
        currentStatus: TournamentStatus,
        targetStatus: TournamentStatus,
        confirmedTeamCount: Int,
        fixtures: List<TournamentFixture>,
        hasFinancialTransactions: Boolean,
        outstandingEntryFeesInr: Int = 0,
        outstandingPrizeObligationsInr: Int = 0,
    ): StatusTransitionValidation {
        if (currentStatus == targetStatus) {
            return StatusTransitionValidation(allowed = true)
        }

        val hasStartedMatches = fixtures.any { it.isCompleted || !it.linkedMatchId.isNullOrBlank() }
        val incompleteCount = fixtures.count { !it.isCompleted }

        return when (targetStatus) {
            TournamentStatus.DRAFT -> when {
                hasStartedMatches || hasFinancialTransactions -> StatusTransitionValidation(
                    allowed = false,
                    message = "Cannot revert to Draft after matches or financial transactions have been recorded.",
                )
                confirmedTeamCount > 0 -> StatusTransitionValidation(
                    allowed = true,
                    requiresConfirmation = true,
                    message = "Moving back to Draft will hide the tournament publicly from $confirmedTeamCount confirmed team(s).",
                )
                else -> StatusTransitionValidation(allowed = true)
            }

            TournamentStatus.REGISTRATION_OPEN -> when {
                currentStatus == TournamentStatus.COMPLETED && fixtures.any { it.isCompleted } -> StatusTransitionValidation(
                    allowed = true,
                    requiresConfirmation = true,
                    message = "Re-opening registration on a tournament with completed matches will make team signups public again.",
                )
                else -> StatusTransitionValidation(allowed = true)
            }

            TournamentStatus.ONGOING -> when {
                confirmedTeamCount < 2 -> StatusTransitionValidation(
                    allowed = false,
                    message = "Confirm at least 2 teams in the Teams tab before setting status to Ongoing.",
                )
                fixtures.isEmpty() -> StatusTransitionValidation(
                    allowed = false,
                    message = "Schedule at least 1 fixture in the Matches tab before marking the tournament Ongoing.",
                )
                else -> StatusTransitionValidation(allowed = true)
            }

            TournamentStatus.COMPLETED -> when {
                fixtures.isEmpty() -> StatusTransitionValidation(
                    allowed = false,
                    message = "Schedule and score tournament matches before marking the tournament Completed.",
                )
                incompleteCount > 0 || outstandingEntryFeesInr > 0 || outstandingPrizeObligationsInr > 0 -> {
                    val reasons = buildList {
                        if (incompleteCount > 0) add("$incompleteCount incomplete match${if (incompleteCount == 1) "" else "es"}")
                        if (outstandingEntryFeesInr > 0) add("₹${formatInr(outstandingEntryFeesInr)} uncollected entry fees")
                        if (outstandingPrizeObligationsInr > 0) add("₹${formatInr(outstandingPrizeObligationsInr)} pending cash prizes")
                    }.joinToString(", ")
                    StatusTransitionValidation(
                        allowed = true,
                        requiresConfirmation = true,
                        message = "This tournament still has $reasons. Mark as Completed anyway?",
                    )
                }
                else -> StatusTransitionValidation(allowed = true)
            }
        }
    }
}
