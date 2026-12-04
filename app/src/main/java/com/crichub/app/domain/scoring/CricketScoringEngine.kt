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
    ): MatchScoreState {
        val activeDeliveries = deliveries
            .filter { !it.undone }
            .sortedBy { it.sequence }

        val ballsPerOver = setup.rules.ballsPerOver.coerceAtLeast(1)
        val battingFirst = setup.battingFirstTeam.ifBlank { setup.teamAName }
        val bowlingFirst = if (battingFirst == setup.teamAName) setup.teamBName else setup.teamAName

        val inn1Deliveries = activeDeliveries.filter { it.inningsNumber == 1 }
        val inn1 = computeInnings(
            inningsNumber = 1,
            battingTeamName = battingFirst,
            bowlingTeamName = bowlingFirst,
            setup = setup,
            deliveries = inn1Deliveries,
            targetRuns = null,
            declared = innings1Declared,
            defaultStriker = initialStrikerInnings1.ifBlank { defaultBatter(setup, battingFirst, 0, "Striker") },
            defaultNonStriker = initialNonStrikerInnings1.ifBlank { defaultBatter(setup, battingFirst, 1, "Non-Striker") },
            defaultBowler = initialBowlerInnings1.ifBlank { defaultBowler(setup, bowlingFirst) },
        )

        val inn2Deliveries = activeDeliveries.filter { it.inningsNumber == 2 }
        val target = inn1.totalRuns + 1
        val showInnings2 = inn2Deliveries.isNotEmpty() || persistedStatus == MatchStatus.COMPLETED ||
            (inn1.isCompleted && persistedStatus == MatchStatus.LIVE && initialStrikerInnings2.isNotBlank())

        val inn2 = if (showInnings2 || inn1.isCompleted) {
            computeInnings(
                inningsNumber = 2,
                battingTeamName = bowlingFirst,
                bowlingTeamName = battingFirst,
                setup = setup,
                deliveries = inn2Deliveries,
                targetRuns = target,
                declared = innings2Declared,
                defaultStriker = initialStrikerInnings2.ifBlank { defaultBatter(setup, bowlingFirst, 0, "Opener 1") },
                defaultNonStriker = initialNonStrikerInnings2.ifBlank { defaultBatter(setup, bowlingFirst, 1, "Opener 2") },
                defaultBowler = initialBowlerInnings2.ifBlank { defaultBowler(setup, battingFirst) },
            )
        } else {
            null
        }

        val currentInningsNumber = when {
            inn2Deliveries.isNotEmpty() -> 2
            inn1.isCompleted && initialStrikerInnings2.isNotBlank() -> 2
            else -> 1
        }

        val resolvedStatus = when {
            persistedStatus == MatchStatus.ABANDONED -> MatchStatus.ABANDONED
            persistedStatus == MatchStatus.INTERRUPTED -> MatchStatus.INTERRUPTED
            persistedStatus == MatchStatus.SCHEDULED && activeDeliveries.isEmpty() -> MatchStatus.SCHEDULED
            inn2 != null && inn2.isCompleted -> MatchStatus.COMPLETED
            persistedStatus == MatchStatus.COMPLETED -> MatchStatus.COMPLETED
            inn1.isCompleted && inn2Deliveries.isEmpty() && initialStrikerInnings2.isBlank() -> MatchStatus.INNINGS_BREAK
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

        val activePom = playerOfMatchOverride?.takeIf { it.isNotBlank() }
            ?: resultSummary?.recommendedPlayerOfMatch?.playerName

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
            )
        }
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

        fun ensureBatter(name: String): BatterMutable {
            if (name.isBlank()) return BatterMutable("")
            return batterMap.getOrPut(name) {
                batterOrder.add(name)
                BatterMutable(name)
            }
        }

        fun ensureBowler(name: String): BowlerMutable {
            if (name.isBlank()) return BowlerMutable("", ballsPerOver)
            return bowlerMap.getOrPut(name) {
                bowlerOrder.add(name)
                BowlerMutable(name, ballsPerOver)
            }
        }

        var striker = defaultStriker
        var nonStriker = if (defaultNonStriker == defaultStriker) "" else defaultNonStriker
        var currentBowler = defaultBowler
        var freeHitNext = false
        var needsNextBatter = false
        var needsNextBowler = false
        var lastOverBowlerName = ""

        if (striker.isNotBlank()) ensureBatter(striker)
        if (nonStriker.isNotBlank()) ensureBatter(nonStriker)
        if (currentBowler.isNotBlank()) ensureBowler(currentBowler)

        var partnershipRuns = 0
        var partnershipBalls = 0
        var currentOverRunsConcededByBowler = 0
        var currentOverBowler = currentBowler
        var overHadLegalBalls = 0

        for (event in deliveries) {
            val batter = ensureBatter(event.batterName)
            if (event.nonStrikerName.isNotBlank()) ensureBatter(event.nonStrikerName)
            val bowler = ensureBowler(event.bowlerName)

            if (currentOverBowler != event.bowlerName && overHadLegalBalls == 0) {
                currentOverBowler = event.bowlerName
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
                lastOverBowlerName = event.bowlerName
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
            if (wk != null) {
                val victimName = event.dismissedBatterName?.takeIf { it.isNotBlank() } ?: event.batterName
                val victim = ensureBatter(victimName)
                val dismissalDesc = buildDismissalText(wk, event.bowlerName, event.fielderName)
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
                                batterName = victimName,
                                dismissalText = dismissalDesc,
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
            var nextStriker = event.batterName
            var nextNonStriker = if (event.nonStrikerName == event.batterName) "" else event.nonStrikerName

            val runningRuns = when (event.extraType) {
                ExtraType.WIDE -> (event.extraRuns - rules.wideRuns).coerceAtLeast(0)
                ExtraType.NO_BALL -> event.runsOffBat + (event.extraRuns - rules.noBallRuns).coerceAtLeast(0)
                ExtraType.BYE, ExtraType.LEG_BYE -> event.extraRuns
                ExtraType.NONE -> event.runsOffBat
                ExtraType.PENALTY -> 0
            }
            if (runningRuns % 2 == 1 && nextNonStriker.isNotBlank()) {
                val tmp = nextStriker
                nextStriker = nextNonStriker
                nextNonStriker = tmp
            }

            if (isLegal && legalBalls % ballsPerOver == 0 && nextNonStriker.isNotBlank()) {
                val tmp = nextStriker
                nextStriker = nextNonStriker
                nextNonStriker = tmp
            }

            // Handle wicket vacancy & manual replacement after rotation so the surviving batter's end is never overwritten
            val inningsEndedByWicket = wickets >= maxWickets
            val inningsEndedByOvers = legalBalls >= maxLegalBalls
            val inningsEndedByTarget = targetRuns != null && totalRuns >= targetRuns

            if (wk != null && !inningsEndedByWicket) {
                val victimName = event.dismissedBatterName?.takeIf { it.isNotBlank() } ?: event.batterName
                val soloLastMan = rules.lastManBatting && wickets == setup.playersPerTeam - 1
                if (soloLastMan) {
                    val survivor = if (victimName == nextStriker) nextNonStriker else nextStriker
                    nextStriker = survivor
                    nextNonStriker = ""
                    needsNextBatter = false
                } else {
                    if (victimName == nextStriker) nextStriker = ""
                    if (victimName == nextNonStriker) nextNonStriker = ""

                    val manualS = event.manualStrikerAfter?.takeIf { it.isNotBlank() }
                    val manualNS = event.manualNonStrikerAfter?.takeIf { it.isNotBlank() }

                    if (manualS != null && manualNS != null) {
                        nextStriker = manualS
                        nextNonStriker = if (manualNS == manualS) "" else manualNS
                        ensureBatter(nextStriker)
                        if (nextNonStriker.isNotBlank()) ensureBatter(nextNonStriker)
                    } else {
                        val replacement = manualS ?: manualNS
                        if (replacement != null) {
                            when {
                                nextStriker.isBlank() && replacement != nextNonStriker -> {
                                    nextStriker = replacement
                                    ensureBatter(nextStriker)
                                }
                                nextNonStriker.isBlank() && replacement != nextStriker -> {
                                    nextNonStriker = replacement
                                    ensureBatter(nextNonStriker)
                                }
                                nextStriker.isBlank() && nextNonStriker.isBlank() -> {
                                    nextStriker = replacement
                                    ensureBatter(nextStriker)
                                }
                            }
                        }
                    }

                    needsNextBatter = nextStriker.isBlank() ||
                        (nextNonStriker.isBlank() && wickets < setup.playersPerTeam - 1)
                }
            } else {
                needsNextBatter = false
                if (!event.manualStrikerAfter.isNullOrBlank()) {
                    nextStriker = event.manualStrikerAfter
                    ensureBatter(nextStriker)
                }
                if (event.manualNonStrikerAfter != null) {
                    nextNonStriker = event.manualNonStrikerAfter
                    if (nextNonStriker.isNotBlank()) ensureBatter(nextNonStriker)
                }
                if (nextStriker.isNotBlank() && nextNonStriker == nextStriker) {
                    nextNonStriker = ""
                }
            }

            striker = nextStriker
            nonStriker = nextNonStriker
            currentBowler = event.manualBowlerAfter?.takeIf { it.isNotBlank() } ?: event.bowlerName

            needsNextBowler = isLegal && legalBalls % ballsPerOver == 0 &&
                !inningsEndedByOvers && !inningsEndedByWicket && !inningsEndedByTarget && !declared &&
                event.manualBowlerAfter.isNullOrBlank()

            val badge = buildBallBadge(event)
            val commentary = event.commentaryOverride?.takeIf { it.isNotBlank() }
                ?: generateCommentary(event, overIndexBeforeBall, if (isLegal) (ballInOverBefore + 1) else ballInOverBefore)

            ballItems.add(
                BallDisplayItem(
                    deliveryId = event.id,
                    overNumber = overIndexBeforeBall,
                    ballInOverLabel = "${overIndexBeforeBall}.${if (isLegal) (ballInOverBefore + 1) else ballInOverBefore}",
                    shortBadge = badge,
                    commentary = commentary,
                    isWicket = isTeamWicket || wk == WicketKind.RETIRED_HURT,
                    isFour = event.runsOffBat == 4,
                    isSix = event.runsOffBat == 6,
                    isExtra = event.extraType != ExtraType.NONE,
                    isLegal = isLegal,
                    totalBallRuns = ballTotalRuns,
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
            var team: String,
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

        fun processInnings(inn: InningsScoreState) {
            inn.batters.forEach { b ->
                val acc = map.getOrPut(b.name) { Acc(inn.battingTeamName) }
                acc.runs += b.runs
                acc.balls += b.ballsFaced
                acc.fours += b.fours
                acc.sixes += b.sixes
            }
            inn.bowlers.forEach { bw ->
                val acc = map.getOrPut(bw.name) { Acc(inn.bowlingTeamName) }
                acc.wickets += bw.wickets
                acc.runsConceded += bw.runsConceded
                acc.ballsBowled += bw.legalBalls
                acc.maidens += bw.maidens
            }
        }

        processInnings(inn1)
        processInnings(inn2)

        return map.entries.map { (name, acc) ->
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
                playerName = name,
                teamName = acc.team,
                summary = parts.joinToString(" • ").ifBlank { "Played" },
                points = (pts * 10.0).roundToInt() / 10.0,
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

    private class BatterMutable(val name: String) {
        var runs: Int = 0
        var ballsFaced: Int = 0
        var fours: Int = 0
        var sixes: Int = 0
        var outStatus: String = "not out"
        var isOut: Boolean = false
        var isRetiredHurt: Boolean = false

        fun toImmutable() = BatterStat(name, runs, ballsFaced, fours, sixes, outStatus, isOut, isRetiredHurt)
    }

    private class BowlerMutable(val name: String, val ballsPerOver: Int = 6) {
        var legalBalls: Int = 0
        var maidens: Int = 0
        var runsConceded: Int = 0
        var wickets: Int = 0
        var wides: Int = 0
        var noBalls: Int = 0

        fun toImmutable() = BowlerStat(name, legalBalls, maidens, runsConceded, wickets, wides, noBalls, ballsPerOver)
    }
}

