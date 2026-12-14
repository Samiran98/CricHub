package com.crichub.app.domain.scoring

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure Kotlin, deterministic, event-sourced cricket scoring engine.
 * Computes all match, innings, batter, bowler, partnership, FoW, and award statistics
 * strictly from ordered DeliveryEvents and MatchRules (zero floating-point over math).
 */
object CricketScoringEngine {

    fun formatOvers(legalBalls: Int, ballsPerOver: Int = 6): String {
        val safe = legalBalls.coerceAtLeast(0)
        val bpo = ballsPerOver.coerceAtLeast(1)
        return "${safe / bpo}.${safe % bpo}"
    }

    fun formatRate(rate: Double): String = String.format(Locale.US, "%.2f", rate)

    fun computeMatchState(
        setup: MatchSetup,
        deliveries: List<DeliveryEvent>,
        persistedStatus: MatchStatus = MatchStatus.LIVE,
        innings1Declared: Boolean = false,
        innings2Declared: Boolean = false,
        initialStrikerInnings1: String = "",
        initialNonStrikerInnings1: String = "",
        initialBowlerInnings1: String = "",
        initialStrikerInnings2: String = "",
        initialNonStrikerInnings2: String = "",
        initialBowlerInnings2: String = "",
        playerOfMatchOverride: String? = null,
        initialStrikerInnings1MatchPlayerId: String? = null,
        initialNonStrikerInnings1MatchPlayerId: String? = null,
        initialBowlerInnings1MatchPlayerId: String? = null,
        initialStrikerInnings2MatchPlayerId: String? = null,
        initialNonStrikerInnings2MatchPlayerId: String? = null,
        initialBowlerInnings2MatchPlayerId: String? = null,
        playerOfMatchMatchPlayerId: String? = null,
        playerOfMatchPermanentPlayerId: String? = null,
        participantDirectory: Map<String, MatchParticipantInfo> = emptyMap(),
    ): MatchScoreState {
        val activeDeliveries = deliveries
            .filter { !it.undone }
            .sortedBy { it.sequence }

        val ballsPerOver = setup.rules.ballsPerOver.coerceAtLeast(1)
        val battingFirst = setup.battingFirstTeam.ifBlank { setup.teamAName }
        val bowlingFirst = if (battingFirst == setup.teamAName) setup.teamBName else setup.teamAName

        fun resolveInitName(id: String?, rawName: String, fallback: String): String {
            val cleanId = id?.trim()?.takeIf { it.isNotBlank() }
            if (cleanId != null) {
                participantDirectory[cleanId]?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return rawName.ifBlank { fallback }
        }

        val inn1Deliveries = activeDeliveries.filter { it.inningsNumber == 1 }
        val inn1 = computeInnings(
            inningsNumber = 1,
            battingTeamName = battingFirst,
            bowlingTeamName = bowlingFirst,
            setup = setup,
            deliveries = inn1Deliveries,
            targetRuns = null,
            declared = innings1Declared,
            defaultStriker = resolveInitName(
                initialStrikerInnings1MatchPlayerId,
                initialStrikerInnings1,
                defaultBatter(setup, battingFirst, 0, "Striker"),
            ),
            defaultNonStriker = resolveInitName(
                initialNonStrikerInnings1MatchPlayerId,
                initialNonStrikerInnings1,
                defaultBatter(setup, battingFirst, 1, "Non-Striker"),
            ),
            defaultBowler = resolveInitName(
                initialBowlerInnings1MatchPlayerId,
                initialBowlerInnings1,
                defaultBowler(setup, bowlingFirst),
            ),
            defaultStrikerId = initialStrikerInnings1MatchPlayerId,
            defaultNonStrikerId = initialNonStrikerInnings1MatchPlayerId,
            defaultBowlerId = initialBowlerInnings1MatchPlayerId,
            participantDirectory = participantDirectory,
        )

        val inn2Deliveries = activeDeliveries.filter { it.inningsNumber == 2 }
        val target = inn1.totalRuns + 1
        val hasInit2 = initialStrikerInnings2.isNotBlank() || !initialStrikerInnings2MatchPlayerId.isNullOrBlank()
        val showInnings2 = inn2Deliveries.isNotEmpty() || persistedStatus == MatchStatus.COMPLETED ||
            (inn1.isCompleted && persistedStatus == MatchStatus.LIVE && hasInit2)

        val inn2 = if (showInnings2 || inn1.isCompleted) {
            computeInnings(
                inningsNumber = 2,
                battingTeamName = bowlingFirst,
                bowlingTeamName = battingFirst,
                setup = setup,
                deliveries = inn2Deliveries,
                targetRuns = target,
                declared = innings2Declared,
                defaultStriker = resolveInitName(
                    initialStrikerInnings2MatchPlayerId,
                    initialStrikerInnings2,
                    defaultBatter(setup, bowlingFirst, 0, "Opener 1"),
                ),
                defaultNonStriker = resolveInitName(
                    initialNonStrikerInnings2MatchPlayerId,
                    initialNonStrikerInnings2,
                    defaultBatter(setup, bowlingFirst, 1, "Opener 2"),
                ),
                defaultBowler = resolveInitName(
                    initialBowlerInnings2MatchPlayerId,
                    initialBowlerInnings2,
                    defaultBowler(setup, battingFirst),
                ),
                defaultStrikerId = initialStrikerInnings2MatchPlayerId,
                defaultNonStrikerId = initialNonStrikerInnings2MatchPlayerId,
                defaultBowlerId = initialBowlerInnings2MatchPlayerId,
                participantDirectory = participantDirectory,
            )
        } else {
            null
        }

        val currentInningsNumber = when {
            inn2Deliveries.isNotEmpty() -> 2
            inn1.isCompleted && hasInit2 -> 2
            else -> 1
        }

        val resolvedStatus = when {
            persistedStatus == MatchStatus.ABANDONED -> MatchStatus.ABANDONED
            persistedStatus == MatchStatus.INTERRUPTED -> MatchStatus.INTERRUPTED
            persistedStatus == MatchStatus.SCHEDULED && activeDeliveries.isEmpty() -> MatchStatus.SCHEDULED
            inn2 != null && inn2.isCompleted -> MatchStatus.COMPLETED
            persistedStatus == MatchStatus.COMPLETED -> MatchStatus.COMPLETED
            inn1.isCompleted && inn2Deliveries.isEmpty() && !hasInit2 -> MatchStatus.INNINGS_BREAK
            else -> MatchStatus.LIVE
        }

        val runsNeeded = if (inn2 != null) (target - inn2.totalRuns).coerceAtLeast(0) else 0
        val ballsRemaining = if (inn2 != null) {
            (setup.overs * ballsPerOver - inn2.legalBalls).coerceAtLeast(0)
        } else {
            setup.overs * ballsPerOver
        }
        val rrr = if (inn2 != null && runsNeeded > 0 && ballsRemaining > 0) {
            (runsNeeded * ballsPerOver.toDouble()) / ballsRemaining
        } else {
            0.0
        }

        val resultSummary = if (resolvedStatus == MatchStatus.COMPLETED && inn2 != null) {
            computeResultSummary(setup, inn1, inn2)
        } else {
            null
        }

        val resolvedPomFromMpId = playerOfMatchMatchPlayerId?.takeIf { it.isNotBlank() }?.let { mpId ->
            participantDirectory[mpId]?.displayName?.takeIf { it.isNotBlank() }
        }
        val resolvedPomFromPermId = if (resolvedPomFromMpId == null && !playerOfMatchPermanentPlayerId.isNullOrBlank()) {
            participantDirectory.values.firstOrNull { it.permanentPlayerId == playerOfMatchPermanentPlayerId }?.displayName
        } else {
            null
        }
        val activePom = resolvedPomFromMpId
            ?: resolvedPomFromPermId
            ?: playerOfMatchOverride?.takeIf { it.isNotBlank() }
            ?: resultSummary?.recommendedPlayerOfMatch?.playerName
        val hasExplicitOverride = !playerOfMatchMatchPlayerId.isNullOrBlank() ||
            !playerOfMatchPermanentPlayerId.isNullOrBlank() ||
            !playerOfMatchOverride.isNullOrBlank()
        val activePomId = playerOfMatchMatchPlayerId?.takeIf { it.isNotBlank() }
            ?: if (!hasExplicitOverride) resultSummary?.recommendedPlayerOfMatch?.matchPlayerId else null
        val activePomPermId = playerOfMatchPermanentPlayerId?.takeIf { it.isNotBlank() }
            ?: activePomId?.let { participantDirectory[it]?.permanentPlayerId }
            ?: if (!hasExplicitOverride) resultSummary?.recommendedPlayerOfMatch?.permanentPlayerId else null

        return MatchScoreState(
            setup = setup,
            status = resolvedStatus,
            currentInningsNumber = currentInningsNumber,
            innings1 = inn1,
            innings2 = inn2,
            targetRuns = if (inn1.isCompleted || inn2Deliveries.isNotEmpty()) target else 0,
            runsNeeded = runsNeeded,
            ballsRemaining = ballsRemaining,
            requiredRunRate = rrr,
            resultSummary = resultSummary,
            activePlayerOfMatch = activePom,
            activePlayerOfMatchId = activePomId,
            activePlayerOfMatchPermanentId = activePomPermId,
        )
    }

    fun getBowlerEligibility(
        innings: InningsScoreState,
        rules: MatchRules,
        bowlingSquad: List<String>,
    ): List<BowlerEligibility> {
        val bpo = rules.ballsPerOver.coerceAtLeast(1)
        val maxOvers = rules.maxOversPerBowler.coerceAtLeast(0)
        val bowlerMap = innings.bowlers.associateBy { it.name }
        val candidates = (bowlingSquad + innings.bowlers.map { it.name })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val lastCompletedBowler = when {
            innings.needsNextBowler && innings.currentBowlerName.isNotBlank() -> innings.currentBowlerName
            else -> innings.lastOverBowlerName
        }
        val checkConsecutive = innings.needsNextBowler ||
            (innings.legalBalls > 0 && innings.legalBalls % bpo == 0)

        return candidates.map { name ->
            val stat = bowlerMap[name]
            val legalBalls = stat?.legalBalls ?: 0
            val completedOvers = legalBalls / bpo
            val reachedMax = maxOvers > 0 && legalBalls >= maxOvers * bpo
            val bowledPrev = checkConsecutive &&
                lastCompletedBowler.isNotBlank() &&
                name.equals(lastCompletedBowler, ignoreCase = true)
            BowlerEligibility(
                bowlerName = name,
                legalBallsBowled = legalBalls,
                oversFormatted = formatOvers(legalBalls, bpo),
                completedOvers = completedOvers,
                maxOversPerBowler = maxOvers,
                bowledPreviousOver = bowledPrev,
                reachedMaxOvers = reachedMax,
                matchPlayerId = stat?.matchPlayerId,
            )
        }
    }

    fun validateBowlerCanBowl(
        innings: InningsScoreState,
        rules: MatchRules,
        bowlerName: String,
        bowlerMatchPlayerId: String? = null,
    ): String? {
        val maxOvers = rules.maxOversPerBowler.coerceAtLeast(0)
        if (maxOvers <= 0) return null
        val bpo = rules.ballsPerOver.coerceAtLeast(1)
        val cleanName = bowlerName.trim()
        if (cleanName.isBlank() && bowlerMatchPlayerId.isNullOrBlank()) return null

        val stat = if (!bowlerMatchPlayerId.isNullOrBlank()) {
            innings.bowlers.firstOrNull { it.matchPlayerId == bowlerMatchPlayerId }
                ?: innings.bowlers.firstOrNull { it.name.trim().equals(cleanName, ignoreCase = true) }
        } else {
            val byName = innings.bowlers.filter { it.name.trim().equals(cleanName, ignoreCase = true) }
            byName.maxByOrNull { it.legalBalls }
        }
        val legalBalls = stat?.legalBalls ?: 0
        return if (legalBalls >= maxOvers * bpo) {
            val display = stat?.name?.takeIf { it.isNotBlank() } ?: cleanName
            "$display has already bowled the maximum $maxOvers over(s) allowed."
        } else {
            null
        }
    }

    fun getBowlerEligibilityByParticipants(
        innings: InningsScoreState,
        rules: MatchRules,
        bowlingSquad: List<MatchParticipantInfo>,
    ): List<BowlerEligibility> {
        val bpo = rules.ballsPerOver.coerceAtLeast(1)
        val maxOvers = rules.maxOversPerBowler.coerceAtLeast(0)
        val bowlerById = innings.bowlers.mapNotNull { stat ->
            stat.matchPlayerId?.let { it to stat }
        }.toMap()
        val bowlerByName = innings.bowlers.groupBy { it.name.trim().lowercase() }

        val lastCompletedBowlerId = when {
            innings.needsNextBowler -> innings.currentBowlerMatchPlayerId
            else -> innings.lastOverBowlerMatchPlayerId
        }
        val lastCompletedBowlerName = when {
            innings.needsNextBowler && innings.currentBowlerName.isNotBlank() -> innings.currentBowlerName
            else -> innings.lastOverBowlerName
        }
        val checkConsecutive = innings.needsNextBowler ||
            (innings.legalBalls > 0 && innings.legalBalls % bpo == 0)

        val seenIds = mutableSetOf<String>()
        val result = mutableListOf<BowlerEligibility>()

        bowlingSquad.forEach { participant ->
            seenIds.add(participant.matchPlayerId)
            val stat = bowlerById[participant.matchPlayerId]
                ?: bowlerByName[participant.displayName.trim().lowercase()]?.singleOrNull()
            val legalBalls = stat?.legalBalls ?: 0
            val completedOvers = legalBalls / bpo
            val reachedMax = maxOvers > 0 && legalBalls >= maxOvers * bpo
            val bowledPrev = checkConsecutive && when {
                !lastCompletedBowlerId.isNullOrBlank() -> participant.matchPlayerId == lastCompletedBowlerId
                lastCompletedBowlerName.isNotBlank() -> participant.displayName.equals(lastCompletedBowlerName, ignoreCase = true)
                else -> false
            }
            result += BowlerEligibility(
                bowlerName = participant.displayName,
                legalBallsBowled = legalBalls,
                oversFormatted = formatOvers(legalBalls, bpo),
                completedOvers = completedOvers,
                maxOversPerBowler = maxOvers,
                bowledPreviousOver = bowledPrev,
                reachedMaxOvers = reachedMax,
                matchPlayerId = participant.matchPlayerId,
            )
        }

        // Also include any historical bowlers in innings not in current bowlingSquad list
        innings.bowlers.forEach { stat ->
            val mpId = stat.matchPlayerId
            if (mpId != null && mpId !in seenIds) {
                seenIds.add(mpId)
                val legalBalls = stat.legalBalls
                val completedOvers = legalBalls / bpo
                val reachedMax = maxOvers > 0 && legalBalls >= maxOvers * bpo
                val bowledPrev = checkConsecutive && when {
                    !lastCompletedBowlerId.isNullOrBlank() -> mpId == lastCompletedBowlerId
                    lastCompletedBowlerName.isNotBlank() -> stat.name.equals(lastCompletedBowlerName, ignoreCase = true)
                    else -> false
                }
                result += BowlerEligibility(
                    bowlerName = stat.name,
                    legalBallsBowled = legalBalls,
                    oversFormatted = formatOvers(legalBalls, bpo),
                    completedOvers = completedOvers,
                    maxOversPerBowler = maxOvers,
                    bowledPreviousOver = bowledPrev,
                    reachedMaxOvers = reachedMax,
                    matchPlayerId = mpId,
                )
            }
        }
        return result
    }

    private fun computeInnings(
        inningsNumber: Int,
        battingTeamName: String,
        bowlingTeamName: String,
        setup: MatchSetup,
        deliveries: List<DeliveryEvent>,
        targetRuns: Int?,
        declared: Boolean,
        defaultStriker: String,
        defaultNonStriker: String,
        defaultBowler: String,
        defaultStrikerId: String? = null,
        defaultNonStrikerId: String? = null,
        defaultBowlerId: String? = null,
        participantDirectory: Map<String, MatchParticipantInfo> = emptyMap(),
    ): InningsScoreState {
        val rules = setup.rules
        val ballsPerOver = rules.ballsPerOver.coerceAtLeast(1)
        val maxLegalBalls = setup.overs * ballsPerOver
        val maxWickets = if (rules.lastManBatting) setup.playersPerTeam else (setup.playersPerTeam - 1).coerceAtLeast(1)

        var totalRuns = 0
        var wickets = 0
        var legalBalls = 0
        var wides = 0
        var noBalls = 0
        var byes = 0
        var legByes = 0
        var penalties = 0

        val batterOrder = mutableListOf<String>()
        val batterMap = linkedMapOf<String, BatterMutable>()
        val bowlerOrder = mutableListOf<String>()
        val bowlerMap = linkedMapOf<String, BowlerMutable>()
        val fowList = mutableListOf<FallOfWicket>()
        val ballItems = mutableListOf<BallDisplayItem>()

        fun idFromKey(key: String): String? =
            if (key.startsWith("id::")) key.removePrefix("id::") else null

        fun resolveUniqueIdByName(teamName: String, rawName: String): String? {
            if (participantDirectory.isEmpty() || rawName.isBlank()) return null
            val clean = rawName.trim()
            return participantDirectory.values
                .filter {
                    (it.teamName.isBlank() || it.teamName.equals(teamName, ignoreCase = true)) &&
                        it.displayName.equals(clean, ignoreCase = true)
                }
                .singleOrNull()
                ?.matchPlayerId
        }

        fun resolveKey(id: String?, rawName: String, teamNameForLookup: String): String {
            val cid = id?.trim()?.takeIf { it.isNotBlank() }
                ?: resolveUniqueIdByName(teamNameForLookup, rawName)
            if (!cid.isNullOrBlank()) return "id::$cid"
            val clean = rawName.trim()
            return if (clean.isBlank()) "" else "name::$clean"
        }

        fun resolveDisplayName(id: String?, fallbackName: String): String {
            val cid = id?.trim()?.takeIf { it.isNotBlank() }
            if (cid != null) {
                participantDirectory[cid]?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return fallbackName.trim()
        }

        fun resolveKeyDisplayName(key: String, fallbackName: String = ""): String {
            val id = idFromKey(key)
            if (id != null) {
                participantDirectory[id]?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
                batterMap[key]?.name?.takeIf { it.isNotBlank() }?.let { return it }
                bowlerMap[key]?.name?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return fallbackName.trim().ifBlank {
                if (key.startsWith("name::")) key.removePrefix("name::") else ""
            }
        }

        fun ensureBatter(id: String?, fallbackName: String): Pair<String, BatterMutable> {
            val k = resolveKey(id, fallbackName, battingTeamName)
            if (k.isBlank()) return "" to BatterMutable("")
            val mpId = idFromKey(k)
            val resolvedName = resolveDisplayName(mpId, fallbackName)
            val existing = batterMap[k]
            if (existing != null) {
                if (resolvedName.isNotBlank()) existing.name = resolvedName
                return k to existing
            }
            val permId = mpId?.let { participantDirectory[it]?.permanentPlayerId }
            val created = BatterMutable(
                name = resolvedName,
                matchPlayerId = mpId,
                permanentPlayerId = permId,
            )
            batterMap[k] = created
            batterOrder.add(k)
            return k to created
        }

        fun ensureBowler(id: String?, fallbackName: String): Pair<String, BowlerMutable> {
            val k = resolveKey(id, fallbackName, bowlingTeamName)
            if (k.isBlank()) return "" to BowlerMutable("", ballsPerOver)
            val mpId = idFromKey(k)
            val resolvedName = resolveDisplayName(mpId, fallbackName)
            val existing = bowlerMap[k]
            if (existing != null) {
                if (resolvedName.isNotBlank()) existing.name = resolvedName
                return k to existing
            }
            val permId = mpId?.let { participantDirectory[it]?.permanentPlayerId }
            val created = BowlerMutable(
                name = resolvedName,
                ballsPerOver = ballsPerOver,
                matchPlayerId = mpId,
                permanentPlayerId = permId,
            )
            bowlerMap[k] = created
            bowlerOrder.add(k)
            return k to created
        }

        var strikerKey = resolveKey(defaultStrikerId, defaultStriker, battingTeamName)
        var nonStrikerKey = resolveKey(defaultNonStrikerId, defaultNonStriker, battingTeamName)
        if (nonStrikerKey == strikerKey) nonStrikerKey = ""
        var currentBowlerKey = resolveKey(defaultBowlerId, defaultBowler, bowlingTeamName)

        var striker = resolveKeyDisplayName(strikerKey, defaultStriker)
        var nonStriker = if (nonStrikerKey.isBlank()) "" else resolveKeyDisplayName(nonStrikerKey, defaultNonStriker)
        var currentBowler = resolveKeyDisplayName(currentBowlerKey, defaultBowler)

        var freeHitNext = false
        var needsNextBatter = false
        var needsNextBowler = false
        var lastOverBowlerName = ""
        var lastOverBowlerKey = ""

        if (strikerKey.isNotBlank()) ensureBatter(idFromKey(strikerKey), striker)
        if (nonStrikerKey.isNotBlank()) ensureBatter(idFromKey(nonStrikerKey), nonStriker)
        if (currentBowlerKey.isNotBlank()) ensureBowler(idFromKey(currentBowlerKey), currentBowler)

        var partnershipRuns = 0
        var partnershipBalls = 0
        var currentOverRunsConcededByBowler = 0
        var currentOverBowlerKey = currentBowlerKey
        var overHadLegalBalls = 0

        for (event in deliveries) {
            val evBatterName = resolveDisplayName(event.batterMatchPlayerId, event.batterName)
            val evNonStrikerName = resolveDisplayName(event.nonStrikerMatchPlayerId, event.nonStrikerName)
            val evBowlerName = resolveDisplayName(event.bowlerMatchPlayerId, event.bowlerName)
            val evDismissedName = event.dismissedBatterName?.let {
                resolveDisplayName(event.dismissedMatchPlayerId, it)
            }
            val evFielderName = event.fielderName?.let {
                resolveDisplayName(event.fielderMatchPlayerId, it)
            }
            val resolvedEvent = event.copy(
                batterName = evBatterName,
                nonStrikerName = evNonStrikerName,
                bowlerName = evBowlerName,
                dismissedBatterName = evDismissedName,
                fielderName = evFielderName,
            )

            val (evBatterKey, batter) = ensureBatter(event.batterMatchPlayerId, evBatterName)
            val evNonStrikerKey = if (evNonStrikerName.isNotBlank() || !event.nonStrikerMatchPlayerId.isNullOrBlank()) {
                ensureBatter(event.nonStrikerMatchPlayerId, evNonStrikerName).first
            } else {
                ""
            }
            val (evBowlerKey, bowler) = ensureBowler(event.bowlerMatchPlayerId, evBowlerName)

            if (currentOverBowlerKey != evBowlerKey && overHadLegalBalls == 0) {
                currentOverBowlerKey = evBowlerKey
            }

            val isLegal = when (event.extraType) {
                ExtraType.WIDE -> !rules.rebowlWide
                ExtraType.NO_BALL -> !rules.rebowlNoBall
                ExtraType.PENALTY -> false
                ExtraType.NONE, ExtraType.BYE, ExtraType.LEG_BYE -> true
            }

            val ballTotalRuns = event.runsOffBat + event.extraRuns
            totalRuns += ballTotalRuns
            partnershipRuns += ballTotalRuns

            // Batter stats
            if (event.extraType != ExtraType.WIDE && event.extraType != ExtraType.PENALTY) {
                batter.ballsFaced += 1
                partnershipBalls += 1
            } else if (isLegal) {
                partnershipBalls += 1
            }

            if (event.runsOffBat > 0) {
                batter.runs += event.runsOffBat
                if (event.runsOffBat == 4) batter.fours += 1
                if (event.runsOffBat == 6) batter.sixes += 1
            }

            // Extras accounting
            when (event.extraType) {
                ExtraType.WIDE -> {
                    wides += event.extraRuns
                    bowler.wides += 1
                }
                ExtraType.NO_BALL -> {
                    noBalls += event.extraRuns
                    bowler.noBalls += 1
                }
                ExtraType.BYE -> byes += event.extraRuns
                ExtraType.LEG_BYE -> legByes += event.extraRuns
                ExtraType.PENALTY -> penalties += event.extraRuns
                ExtraType.NONE -> Unit
            }

            // Bowler runs conceded (byes/leg-byes/penalties do NOT count against bowler)
            val bowlerConceded = when (event.extraType) {
                ExtraType.NONE -> event.runsOffBat
                ExtraType.WIDE -> event.extraRuns
                ExtraType.NO_BALL -> event.runsOffBat + event.extraRuns
                ExtraType.BYE, ExtraType.LEG_BYE, ExtraType.PENALTY -> 0
            }
            bowler.runsConceded += bowlerConceded
            currentOverRunsConcededByBowler += bowlerConceded

            val overIndexBeforeBall = legalBalls / ballsPerOver
            val ballInOverBefore = legalBalls % ballsPerOver

            if (isLegal) {
                legalBalls += 1
                bowler.legalBalls += 1
                overHadLegalBalls += 1
            }

            // Maiden over check at end of over
            if (isLegal && legalBalls % ballsPerOver == 0) {
                if (currentOverRunsConcededByBowler == 0 && overHadLegalBalls == ballsPerOver) {
                    bowler.maidens += 1
                }
                lastOverBowlerKey = evBowlerKey
                lastOverBowlerName = bowler.name.ifBlank { evBowlerName }
                currentOverRunsConcededByBowler = 0
                overHadLegalBalls = 0
            }

            // Free hit state update
            freeHitNext = when {
                event.extraType == ExtraType.NO_BALL && rules.freeHitOnNoBall -> true
                !isLegal && freeHitNext -> true
                else -> false
            }

            // Wicket processing
            val wk = event.wicketKind
            var isTeamWicket = false
            val victimId = event.dismissedMatchPlayerId?.takeIf { it.isNotBlank() } ?: idFromKey(evBatterKey)
            val victimFallbackName = evDismissedName?.takeIf { it.isNotBlank() } ?: evBatterName
            var victimKey = evBatterKey
            if (wk != null) {
                val pair = ensureBatter(victimId, victimFallbackName)
                victimKey = pair.first
                val victim = pair.second
                val dismissalDesc = buildDismissalText(wk, bowler.name.ifBlank { evBowlerName }, evFielderName)
                victim.outStatus = dismissalDesc

                if (wk == WicketKind.RETIRED_HURT) {
                    victim.isRetiredHurt = true
                } else {
                    victim.isOut = true
                    if (wk.countsAsTeamWicket) {
                        wickets += 1
                        isTeamWicket = true
                        fowList.add(
                            FallOfWicket(
                                wicketNumber = wickets,
                                scoreAtFall = totalRuns,
                                oversAtFall = formatOvers(legalBalls, ballsPerOver),
                                batterName = victim.name.ifBlank { victimFallbackName },
                                dismissalText = dismissalDesc,
                                matchPlayerId = victim.matchPlayerId,
                            )
                        )
                    }
                    if (wk.creditsBowler) {
                        bowler.wickets += 1
                    }
                }
                partnershipRuns = 0
                partnershipBalls = 0
            }

            // Strike rotation
            var nextStrikerKey = evBatterKey
            var nextNonStrikerKey = if (evNonStrikerKey == evBatterKey) "" else evNonStrikerKey

            val runningRuns = when (event.extraType) {
                ExtraType.WIDE -> (event.extraRuns - rules.wideRuns).coerceAtLeast(0)
                ExtraType.NO_BALL -> event.runsOffBat + (event.extraRuns - rules.noBallRuns).coerceAtLeast(0)
                ExtraType.BYE, ExtraType.LEG_BYE -> event.extraRuns
                ExtraType.NONE -> event.runsOffBat
                ExtraType.PENALTY -> 0
            }
            if (runningRuns % 2 == 1 && nextNonStrikerKey.isNotBlank()) {
                val tmp = nextStrikerKey
                nextStrikerKey = nextNonStrikerKey
                nextNonStrikerKey = tmp
            }

            if (isLegal && legalBalls % ballsPerOver == 0 && nextNonStrikerKey.isNotBlank()) {
                val tmp = nextStrikerKey
                nextStrikerKey = nextNonStrikerKey
                nextNonStrikerKey = tmp
            }

            // Handle wicket vacancy & manual replacement after rotation so the surviving batter's end is never overwritten
            val inningsEndedByWicket = wickets >= maxWickets
            val inningsEndedByOvers = legalBalls >= maxLegalBalls
            val inningsEndedByTarget = targetRuns != null && totalRuns >= targetRuns

            if (wk != null && !inningsEndedByWicket) {
                val soloLastMan = rules.lastManBatting && wickets == setup.playersPerTeam - 1
                if (soloLastMan) {
                    val survivorKey = if (victimKey == nextStrikerKey) nextNonStrikerKey else nextStrikerKey
                    nextStrikerKey = survivorKey
                    nextNonStrikerKey = ""
                    needsNextBatter = false
                } else {
                    if (victimKey == nextStrikerKey) nextStrikerKey = ""
                    if (victimKey == nextNonStrikerKey) nextNonStrikerKey = ""

                    val manualSName = event.manualStrikerAfter?.takeIf { it.isNotBlank() } ?: ""
                    val manualNSName = event.manualNonStrikerAfter?.takeIf { it.isNotBlank() } ?: ""
                    val hasManualS = manualSName.isNotBlank() || !event.manualStrikerAfterMatchPlayerId.isNullOrBlank()
                    val hasManualNS = manualNSName.isNotBlank() || !event.manualNonStrikerAfterMatchPlayerId.isNullOrBlank()

                    if (hasManualS && hasManualNS) {
                        val (sKey, _) = ensureBatter(event.manualStrikerAfterMatchPlayerId, manualSName)
                        val (nsKey, _) = ensureBatter(event.manualNonStrikerAfterMatchPlayerId, manualNSName)
                        nextStrikerKey = sKey
                        nextNonStrikerKey = if (nsKey == sKey) "" else nsKey
                    } else if (hasManualS || hasManualNS) {
                        val repId = if (hasManualS) event.manualStrikerAfterMatchPlayerId else event.manualNonStrikerAfterMatchPlayerId
                        val repName = if (hasManualS) manualSName else manualNSName
                        val repKey = resolveKey(repId, repName, battingTeamName)
                        if (repKey.isNotBlank()) {
                            when {
                                nextStrikerKey.isBlank() && repKey != nextNonStrikerKey -> {
                                    nextStrikerKey = ensureBatter(repId, repName).first
                                }
                                nextNonStrikerKey.isBlank() && repKey != nextStrikerKey -> {
                                    nextNonStrikerKey = ensureBatter(repId, repName).first
                                }
                                nextStrikerKey.isBlank() && nextNonStrikerKey.isBlank() -> {
                                    nextStrikerKey = ensureBatter(repId, repName).first
                                }
                            }
                        }
                    }

                    needsNextBatter = nextStrikerKey.isBlank() ||
                        (nextNonStrikerKey.isBlank() && wickets < setup.playersPerTeam - 1)
                }
            } else {
                needsNextBatter = false
                if (!event.manualStrikerAfter.isNullOrBlank() || !event.manualStrikerAfterMatchPlayerId.isNullOrBlank()) {
                    nextStrikerKey = ensureBatter(event.manualStrikerAfterMatchPlayerId, event.manualStrikerAfter.orEmpty()).first
                }
                if (event.manualNonStrikerAfter != null || !event.manualNonStrikerAfterMatchPlayerId.isNullOrBlank()) {
                    val nsRaw = event.manualNonStrikerAfter.orEmpty()
                    nextNonStrikerKey = if (nsRaw.isNotBlank() || !event.manualNonStrikerAfterMatchPlayerId.isNullOrBlank()) {
                        ensureBatter(event.manualNonStrikerAfterMatchPlayerId, nsRaw).first
                    } else {
                        ""
                    }
                }
                if (nextStrikerKey.isNotBlank() && nextNonStrikerKey == nextStrikerKey) {
                    nextNonStrikerKey = ""
                }
            }

            strikerKey = nextStrikerKey
            nonStrikerKey = nextNonStrikerKey
            striker = resolveKeyDisplayName(strikerKey)
            nonStriker = if (nonStrikerKey.isBlank()) "" else resolveKeyDisplayName(nonStrikerKey)

            val hasManualBowler = !event.manualBowlerAfter.isNullOrBlank() || !event.manualBowlerAfterMatchPlayerId.isNullOrBlank()
            if (hasManualBowler) {
                val (bKey, bMut) = ensureBowler(event.manualBowlerAfterMatchPlayerId, event.manualBowlerAfter.orEmpty())
                currentBowlerKey = bKey
                currentBowler = bMut.name
            } else {
                currentBowlerKey = evBowlerKey
                currentBowler = bowler.name.ifBlank { evBowlerName }
            }

            needsNextBowler = isLegal && legalBalls % ballsPerOver == 0 &&
                !inningsEndedByOvers && !inningsEndedByWicket && !inningsEndedByTarget && !declared &&
                !hasManualBowler

            val dismissalTextForBall = if (wk != null) {
                buildDismissalText(wk, bowler.name.ifBlank { evBowlerName }, evFielderName)
            } else {
                null
            }
            val dismissedBatterForBall = if (wk != null) {
                evDismissedName?.takeIf { it.isNotBlank() } ?: batter.name.ifBlank { evBatterName }
            } else {
                null
            }
            val badge = buildBallBadge(resolvedEvent)
            val commentary = resolvedEvent.commentaryOverride?.takeIf { it.isNotBlank() }
                ?: generateCommentary(resolvedEvent, overIndexBeforeBall, if (isLegal) (ballInOverBefore + 1) else ballInOverBefore)

            ballItems.add(
                BallDisplayItem(
                    deliveryId = resolvedEvent.id,
                    overNumber = overIndexBeforeBall,
                    ballInOverLabel = "${overIndexBeforeBall}.${if (isLegal) (ballInOverBefore + 1) else ballInOverBefore}",
                    shortBadge = badge,
                    commentary = commentary,
                    isWicket = isTeamWicket || wk == WicketKind.RETIRED_HURT,
                    isFour = resolvedEvent.runsOffBat == 4,
                    isSix = resolvedEvent.runsOffBat == 6,
                    isExtra = resolvedEvent.extraType != ExtraType.NONE,
                    isLegal = isLegal,
                    totalBallRuns = ballTotalRuns,
                    batterName = batter.name.ifBlank { evBatterName },
                    nonStrikerName = evNonStrikerName,
                    bowlerName = bowler.name.ifBlank { evBowlerName },
                    runsOffBat = resolvedEvent.runsOffBat,
                    extraType = resolvedEvent.extraType,
                    dismissedBatterName = dismissedBatterForBall,
                    dismissalText = dismissalTextForBall,
                    batterRunsAfterBall = batter.runs,
                    batterBallsAfterBall = batter.ballsFaced,
                    bowlerWicketsAfterBall = bowler.wickets,
                    scoreAfterBall = totalRuns,
                    wicketsAfterBall = wickets,
                )
            )
        }

        val isCompleted = declared ||
            wickets >= maxWickets ||
            legalBalls >= maxLegalBalls ||
            (targetRuns != null && totalRuns >= targetRuns)

        val currentOverIdx = if (legalBalls > 0 && legalBalls % ballsPerOver == 0 && !needsNextBowler) {
            legalBalls / ballsPerOver
        } else if (legalBalls > 0 && legalBalls % ballsPerOver == 0) {
            (legalBalls / ballsPerOver) - 1
        } else {
            legalBalls / ballsPerOver
        }

        val currentOverBalls = if (ballItems.isEmpty()) {
            emptyList()
        } else {
            ballItems.filter { it.overNumber == currentOverIdx }
        }

        val crr = if (legalBalls == 0) 0.0 else (totalRuns * ballsPerOver.toDouble()) / legalBalls
        val partnership = if (striker.isNotBlank()) {
            PartnershipStat(
                batterOne = striker,
                batterTwo = nonStriker,
                runs = partnershipRuns,
                balls = partnershipBalls,
                batterOneMatchPlayerId = idFromKey(strikerKey),
                batterTwoMatchPlayerId = idFromKey(nonStrikerKey),
            )
        } else {
            null
        }

        return InningsScoreState(
            inningsNumber = inningsNumber,
            battingTeamName = battingTeamName,
            bowlingTeamName = bowlingTeamName,
            totalRuns = totalRuns,
            wickets = wickets,
            legalBalls = legalBalls,
            oversFormatted = formatOvers(legalBalls, ballsPerOver),
            currentRunRate = crr,
            extras = ExtrasBreakdown(wides, noBalls, byes, legByes, penalties),
            batters = batterOrder.map { batterMap.getValue(it).toImmutable() },
            bowlers = bowlerOrder.map { bowlerMap.getValue(it).toImmutable() },
            fallOfWickets = fowList,
            currentPartnership = partnership,
            strikerName = striker,
            nonStrikerName = nonStriker,
            currentBowlerName = currentBowler,
            isFreeHitNext = freeHitNext,
            needsNextBatter = needsNextBatter && !isCompleted,
            needsNextBowler = needsNextBowler && !isCompleted,
            isCompleted = isCompleted,
            isDeclared = declared,
            currentOverBalls = currentOverBalls,
            recentBalls = ballItems.takeLast(12),
            allBallHistory = ballItems.reversed(),
            lastOverBowlerName = lastOverBowlerName,
            ballsPerOver = ballsPerOver,
            strikerMatchPlayerId = idFromKey(strikerKey),
            nonStrikerMatchPlayerId = idFromKey(nonStrikerKey),
            currentBowlerMatchPlayerId = idFromKey(currentBowlerKey),
            lastOverBowlerMatchPlayerId = idFromKey(lastOverBowlerKey),
        )
    }

    private fun computeResultSummary(
        setup: MatchSetup,
        inn1: InningsScoreState,
        inn2: InningsScoreState,
    ): MatchResultSummary {
        val (winner, text) = when {
            inn2.totalRuns > inn1.totalRuns -> {
                val maxWickets = if (setup.rules.lastManBatting) setup.playersPerTeam else (setup.playersPerTeam - 1).coerceAtLeast(1)
                val wicketsRemaining = (maxWickets - inn2.wickets).coerceAtLeast(1)
                inn2.battingTeamName to "${inn2.battingTeamName} won by $wicketsRemaining wicket${if (wicketsRemaining == 1) "" else "s"}"
            }
            inn1.totalRuns > inn2.totalRuns -> {
                val margin = inn1.totalRuns - inn2.totalRuns
                inn1.battingTeamName to "${inn1.battingTeamName} won by $margin run${if (margin == 1) "" else "s"}"
            }
            else -> null to "Match Tied (${inn1.totalRuns} - ${inn2.totalRuns})"
        }

        val ballsPerOver = setup.rules.ballsPerOver.coerceAtLeast(1)
        val candidates = computePlayerOfMatchCandidates(inn1, inn2, winner, ballsPerOver)
        return MatchResultSummary(
            winnerTeamName = winner,
            resultText = text,
            recommendedPlayerOfMatch = candidates.firstOrNull(),
            topCandidates = candidates.take(4),
        )
    }

    fun computePlayerOfMatchCandidates(
        inn1: InningsScoreState,
        inn2: InningsScoreState,
        winnerTeamName: String?,
        ballsPerOver: Int = 6,
    ): List<PlayerOfMatchCandidate> {
        val bpo = ballsPerOver.coerceAtLeast(1)
        data class Acc(
            var name: String,
            var team: String,
            var matchPlayerId: String? = null,
            var permanentPlayerId: String? = null,
            var runs: Int = 0,
            var balls: Int = 0,
            var fours: Int = 0,
            var sixes: Int = 0,
            var wickets: Int = 0,
            var runsConceded: Int = 0,
            var ballsBowled: Int = 0,
            var maidens: Int = 0,
        )

        val map = linkedMapOf<String, Acc>()

        fun keyFor(mpId: String?, name: String, team: String): String {
            return if (!mpId.isNullOrBlank()) {
                "id::$mpId"
            } else {
                "name::${name.trim().lowercase()}::${team.trim().lowercase()}"
            }
        }

        fun processInnings(inn: InningsScoreState) {
            inn.batters.forEach { b ->
                val k = keyFor(b.matchPlayerId, b.name, inn.battingTeamName)
                val acc = map.getOrPut(k) {
                    Acc(
                        name = b.name,
                        team = inn.battingTeamName,
                        matchPlayerId = b.matchPlayerId,
                        permanentPlayerId = b.permanentPlayerId,
                    )
                }
                acc.runs += b.runs
                acc.balls += b.ballsFaced
                acc.fours += b.fours
                acc.sixes += b.sixes
            }
            inn.bowlers.forEach { bw ->
                val k = keyFor(bw.matchPlayerId, bw.name, inn.bowlingTeamName)
                val acc = map.getOrPut(k) {
                    Acc(
                        name = bw.name,
                        team = inn.bowlingTeamName,
                        matchPlayerId = bw.matchPlayerId,
                        permanentPlayerId = bw.permanentPlayerId,
                    )
                }
                acc.wickets += bw.wickets
                acc.runsConceded += bw.runsConceded
                acc.ballsBowled += bw.legalBalls
                acc.maidens += bw.maidens
            }
        }

        processInnings(inn1)
        processInnings(inn2)

        return map.values.map { acc ->
            var pts = acc.runs * 1.0 + acc.fours * 1.0 + acc.sixes * 2.0 + acc.wickets * 22.0 + acc.maidens * 10.0
            if (acc.runs >= 30) pts += 10.0
            if (acc.runs >= 50) pts += 15.0
            if (acc.wickets >= 3) pts += 15.0
            if (acc.ballsBowled >= bpo) {
                val econ = (acc.runsConceded * bpo.toDouble()) / acc.ballsBowled
                if (econ < 6.0) pts += 8.0
            }
            if (winnerTeamName != null && acc.team == winnerTeamName) pts += 6.0

            val parts = mutableListOf<String>()
            if (acc.runs > 0 || acc.balls > 0) parts.add("${acc.runs}(${acc.balls})")
            if (acc.wickets > 0 || acc.ballsBowled > 0) parts.add("${acc.wickets}/${acc.runsConceded} (${formatOvers(acc.ballsBowled, bpo)} ov)")
            PlayerOfMatchCandidate(
                playerName = acc.name,
                teamName = acc.team,
                summary = parts.joinToString(" • ").ifBlank { "Played" },
                points = (pts * 10.0).roundToInt() / 10.0,
                matchPlayerId = acc.matchPlayerId,
                permanentPlayerId = acc.permanentPlayerId,
            )
        }.sortedByDescending { it.points }
    }

    fun buildBallBadge(event: DeliveryEvent): String {
        val wPrefix = if (event.wicketKind != null && event.wicketKind != WicketKind.RETIRED_HURT) "W" else ""
        return when (event.extraType) {
            ExtraType.WIDE -> if (event.extraRuns > 1) "${event.extraRuns}Wd$wPrefix" else "Wd$wPrefix"
            ExtraType.NO_BALL -> {
                val total = event.runsOffBat + event.extraRuns
                if (total > 1) "${total}NB$wPrefix" else "NB$wPrefix"
            }
            ExtraType.BYE -> "${event.extraRuns}B$wPrefix"
            ExtraType.LEG_BYE -> "${event.extraRuns}LB$wPrefix"
            ExtraType.PENALTY -> "${event.extraRuns}P"
            ExtraType.NONE -> {
                if (wPrefix.isNotEmpty()) {
                    if (event.runsOffBat > 0) "${event.runsOffBat}+W" else "W"
                } else {
                    event.runsOffBat.toString()
                }
            }
        }
    }

    fun generateCommentary(event: DeliveryEvent, overNumber: Int, ballNumber: Int): String {
        val prefix = "${overNumber}.${ballNumber} ${event.bowlerName} to ${event.batterName}"
        val wk = event.wicketKind
        if (wk != null) {
            return when (wk) {
                WicketKind.BOWLED -> "$prefix, OUT! Clean bowled! Timber disturbed."
                WicketKind.CAUGHT -> "$prefix, OUT! Caught${event.fielderName?.takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""}!"
                WicketKind.LBW -> "$prefix, OUT! Plumb LBW in front of the stumps."
                WicketKind.RUN_OUT -> "$prefix, OUT! Run out${event.fielderName?.takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""} after ${event.runsOffBat} run(s)!"
                WicketKind.STUMPED -> "$prefix, OUT! Sharp stumping${event.fielderName?.takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""}!"
                WicketKind.HIT_WICKET -> "$prefix, OUT! Hit wicket!"
                WicketKind.RETIRED_OUT -> "$prefix, ${event.dismissedBatterName ?: event.batterName} retired out."
                WicketKind.RETIRED_HURT -> "$prefix, ${event.dismissedBatterName ?: event.batterName} retired hurt."
            }
        }
        return when (event.extraType) {
            ExtraType.WIDE -> "$prefix, Wide ball (+${event.extraRuns} extra)."
            ExtraType.NO_BALL -> "$prefix, NO BALL! ${if (event.runsOffBat > 0) "${event.runsOffBat} off the bat + " else ""}${event.extraRuns} extra."
            ExtraType.BYE -> "$prefix, ${event.extraRuns} bye(s) taken."
            ExtraType.LEG_BYE -> "$prefix, ${event.extraRuns} leg-bye(s)."
            ExtraType.PENALTY -> "$prefix, ${event.extraRuns} penalty run(s) awarded."
            ExtraType.NONE -> when (event.runsOffBat) {
                0 -> "$prefix, dot ball, solid defense."
                1 -> "$prefix, 1 run, pushed into the gap for a quick single."
                2 -> "$prefix, 2 runs, good running between the wickets."
                3 -> "$prefix, 3 runs, chased down near the boundary."
                4 -> "$prefix, FOUR! Driven crisply to the fence!"
                6 -> "$prefix, SIX! Launched high over the boundary!"
                else -> "$prefix, ${event.runsOffBat} runs."
            }
        }
    }

    private fun buildDismissalText(kind: WicketKind, bowlerName: String, fielderName: String?): String {
        val f = fielderName?.takeIf { it.isNotBlank() }
        return when (kind) {
            WicketKind.BOWLED -> "b $bowlerName"
            WicketKind.CAUGHT -> if (f != null) "c $f b $bowlerName" else "c & b $bowlerName"
            WicketKind.LBW -> "lbw b $bowlerName"
            WicketKind.RUN_OUT -> if (f != null) "run out ($f)" else "run out"
            WicketKind.STUMPED -> if (f != null) "st $f b $bowlerName" else "st b $bowlerName"
            WicketKind.HIT_WICKET -> "hit wicket b $bowlerName"
            WicketKind.RETIRED_OUT -> "retired out"
            WicketKind.RETIRED_HURT -> "retired hurt"
        }
    }

    private fun defaultBatter(setup: MatchSetup, teamName: String, idx: Int, fallback: String): String {
        val squad = if (teamName == setup.teamAName) setup.teamASquad else setup.teamBSquad
        return squad.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "$teamName $fallback"
    }

    private fun defaultBowler(setup: MatchSetup, teamName: String): String {
        val squad = if (teamName == setup.teamAName) setup.teamASquad else setup.teamBSquad
        return squad.lastOrNull()?.takeIf { it.isNotBlank() } ?: "$teamName Bowler 1"
    }

    private class BatterMutable(
        var name: String,
        val matchPlayerId: String? = null,
        val permanentPlayerId: String? = null,
    ) {
        var runs: Int = 0
        var ballsFaced: Int = 0
        var fours: Int = 0
        var sixes: Int = 0
        var outStatus: String = "not out"
        var isOut: Boolean = false
        var isRetiredHurt: Boolean = false

        fun toImmutable() = BatterStat(
            name = name,
            runs = runs,
            ballsFaced = ballsFaced,
            fours = fours,
            sixes = sixes,
            outStatus = outStatus,
            isOut = isOut,
            isRetiredHurt = isRetiredHurt,
            matchPlayerId = matchPlayerId,
            permanentPlayerId = permanentPlayerId,
        )
    }

    private class BowlerMutable(
        var name: String,
        val ballsPerOver: Int = 6,
        val matchPlayerId: String? = null,
        val permanentPlayerId: String? = null,
    ) {
        var legalBalls: Int = 0
        var maidens: Int = 0
        var runsConceded: Int = 0
        var wickets: Int = 0
        var wides: Int = 0
        var noBalls: Int = 0

        fun toImmutable() = BowlerStat(
            name = name,
            legalBalls = legalBalls,
            maidens = maidens,
            runsConceded = runsConceded,
            wickets = wickets,
            wides = wides,
            noBalls = noBalls,
            ballsPerOver = ballsPerOver,
            matchPlayerId = matchPlayerId,
            permanentPlayerId = permanentPlayerId,
        )
    }
}

