package com.crichub.app.domain.scoring

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MatchPlayerAttribution(
    val matchPlayerId: String,
    val matchId: String,
    val teamId: String? = null,
    val teamName: String,
    val permanentPlayerId: String? = null,
    val displayName: String,
    val isCaptain: Boolean = false,
    val isWicketKeeper: Boolean = false,
    val teamPlayerId: String? = null,
)

data class MatchRecordForStats(
    val setup: MatchSetup,
    val status: MatchStatus,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val innings1Declared: Boolean = false,
    val innings2Declared: Boolean = false,
    val initialStrikerInnings1: String = "",
    val initialNonStrikerInnings1: String = "",
    val initialBowlerInnings1: String = "",
    val initialStrikerInnings2: String = "",
    val initialNonStrikerInnings2: String = "",
    val initialBowlerInnings2: String = "",
    val playerOfMatchOverride: String? = null,
    val initialStrikerInnings1MatchPlayerId: String? = null,
    val initialNonStrikerInnings1MatchPlayerId: String? = null,
    val initialBowlerInnings1MatchPlayerId: String? = null,
    val initialStrikerInnings2MatchPlayerId: String? = null,
    val initialNonStrikerInnings2MatchPlayerId: String? = null,
    val initialBowlerInnings2MatchPlayerId: String? = null,
    val playerOfMatchMatchPlayerId: String? = null,
    val playerOfMatchPermanentPlayerId: String? = null,
)

data class PlayerTeamMembershipInfo(
    val teamId: String,
    val teamName: String,
    val playerId: String,
    val teamRole: String,
    val status: String,
)

sealed interface MergeCheckResult {
    data object CanMerge : MergeCheckResult
    data class Conflict(val reason: String) : MergeCheckResult
}

object PlayerStatsEngine {

    fun checkMergeEligibility(
        canonicalPlayers: List<MatchPlayerAttribution>,
        duplicatePlayers: List<MatchPlayerAttribution>,
    ): MergeCheckResult {
        val dupByMatch = duplicatePlayers.groupBy { it.matchId }
        for (canon in canonicalPlayers) {
            val sameMatchDups = dupByMatch[canon.matchId].orEmpty()
            for (dup in sameMatchDups) {
                if (!canon.teamName.equals(dup.teamName, ignoreCase = true)) {
                    return MergeCheckResult.Conflict(
                        "Cannot auto-merge: both profiles appeared on opposing teams (${canon.teamName} vs ${dup.teamName}) in match ${canon.matchId}."
                    )
                }
            }
        }
        return MergeCheckResult.CanMerge
    }

    fun computeCareerStats(
        profile: PlayerProfile,
        allKnownPlayerIds: Set<String>,
        linkedMatchPlayers: List<MatchPlayerAttribution>,
        matches: List<MatchRecordForStats>,
        allDeliveries: List<DeliveryEvent>,
        memberships: List<PlayerTeamMembershipInfo>,
        formatFilter: StatsFormatFilter = StatsFormatFilter.ALL,
        teamFilter: String? = null,
    ): PlayerCareerStats {
        val targetIds = (allKnownPlayerIds + profile.id).filter { it.isNotBlank() }.toSet()
        val matchById = matches.distinctBy { it.setup.matchId }.associateBy { it.setup.matchId }
        val deliveriesByMatch = allDeliveries.filter { !it.undone }.groupBy { it.matchId }

        val mpByMatch = linkedMatchPlayers
            .filter { it.permanentPlayerId != null && it.permanentPlayerId in targetIds }
            .groupBy { it.matchId }

        val filteredMatchEntries = mpByMatch.entries.mapNotNull { (matchId, matchPlayerRows) ->
            val matchRecord = matchById[matchId] ?: return@mapNotNull null
            if (!matchesFormatFilter(matchRecord.setup, formatFilter)) return@mapNotNull null
            val teamMatchesFilter = teamFilter.isNullOrBlank() || matchPlayerRows.any {
                it.teamName.equals(teamFilter, ignoreCase = true)
            }
            if (!teamMatchesFilter) return@mapNotNull null
            matchRecord to matchPlayerRows
        }.sortedByDescending { it.first.updatedAtMillis }

        var completedMatches = 0
        var ongoingMatches = 0
        var inningsBatted = 0
        var totalRuns = 0
        var ballsFaced = 0
        var highestScore = 0
        var notOuts = 0
        var fours = 0
        var sixes = 0
        var ducks = 0
        var fifties = 0
        var hundreds = 0

        var bowlingInnings = 0
        var legalBallsBowled = 0
        var wicketsTaken = 0
        var runsConceded = 0
        var maidens = 0
        var bestBowlingWickets = 0
        var bestBowlingRuns = 0
        var hasBestBowling = false
        var threeWicketHauls = 0
        var fiveWicketHauls = 0

        var catches = 0
        var runOuts = 0
        var stumpings = 0
        var pomCount = 0

        val tournamentIds = mutableSetOf<String>()
        val recentBattingForm = mutableListOf<Int>()
        val recentBowlingForm = mutableListOf<Int>()
        val historyItems = mutableListOf<PlayerMatchHistoryItem>()
        val teamAgg = linkedMapOf<String, MutableTeamAgg>()

        for ((matchRecord, myPlayers) in filteredMatchEntries) {
            val setup = matchRecord.setup
            val matchId = setup.matchId
            val primaryMp = myPlayers.first()
            val myMpIds = myPlayers.map { it.matchPlayerId }.toSet()
            val myNames = myPlayers.map { it.displayName }.toSet()
            val myTeamName = primaryMp.teamName
            val opponentName = if (setup.teamAName.equals(myTeamName, ignoreCase = true)) {
                setup.teamBName
            } else {
                setup.teamAName
            }

            val matchDeliveries = deliveriesByMatch[matchId].orEmpty().sortedBy { it.sequence }
            val participantDir = myPlayers.associate { mp ->
                mp.matchPlayerId to MatchParticipantInfo(
                    matchPlayerId = mp.matchPlayerId,
                    displayName = mp.displayName,
                    teamName = mp.teamName,
                    teamId = mp.teamId,
                    teamPlayerId = mp.teamPlayerId,
                    permanentPlayerId = mp.permanentPlayerId,
                )
            }
            val state = CricketScoringEngine.computeMatchState(
                setup = setup,
                deliveries = matchDeliveries,
                persistedStatus = matchRecord.status,
                innings1Declared = matchRecord.innings1Declared,
                innings2Declared = matchRecord.innings2Declared,
                initialStrikerInnings1 = matchRecord.initialStrikerInnings1,
                initialNonStrikerInnings1 = matchRecord.initialNonStrikerInnings1,
                initialBowlerInnings1 = matchRecord.initialBowlerInnings1,
                initialStrikerInnings2 = matchRecord.initialStrikerInnings2,
                initialNonStrikerInnings2 = matchRecord.initialNonStrikerInnings2,
                initialBowlerInnings2 = matchRecord.initialBowlerInnings2,
                playerOfMatchOverride = matchRecord.playerOfMatchOverride,
                initialStrikerInnings1MatchPlayerId = matchRecord.initialStrikerInnings1MatchPlayerId,
                initialNonStrikerInnings1MatchPlayerId = matchRecord.initialNonStrikerInnings1MatchPlayerId,
                initialBowlerInnings1MatchPlayerId = matchRecord.initialBowlerInnings1MatchPlayerId,
                initialStrikerInnings2MatchPlayerId = matchRecord.initialStrikerInnings2MatchPlayerId,
                initialNonStrikerInnings2MatchPlayerId = matchRecord.initialNonStrikerInnings2MatchPlayerId,
                initialBowlerInnings2MatchPlayerId = matchRecord.initialBowlerInnings2MatchPlayerId,
                playerOfMatchMatchPlayerId = matchRecord.playerOfMatchMatchPlayerId,
                playerOfMatchPermanentPlayerId = matchRecord.playerOfMatchPermanentPlayerId,
                participantDirectory = participantDir,
            )

            val isCompleted = state.status == MatchStatus.COMPLETED
            val bpo = setup.rules.ballsPerOver.coerceAtLeast(1)

            // Determine batting / bowling / fielding contributions across innings
            var matchBatRuns: Int? = null
            var matchBatBalls: Int? = null
            var matchWasOut = false
            var matchBowlWickets: Int? = null
            var matchBowlRuns: Int? = null
            var matchBowlLegalBalls = 0
            var matchCatches = 0
            var matchRunOuts = 0
            var matchStumpings = 0

            val inningsStates = listOfNotNull(state.innings1, state.innings2)
            for (inn in inningsStates) {
                val innDeliveries = matchDeliveries.filter { it.inningsNumber == inn.inningsNumber }
                val isBattingInnings = inn.battingTeamName.equals(myTeamName, ignoreCase = true)
                val isBowlingInnings = inn.bowlingTeamName.equals(myTeamName, ignoreCase = true)

                if (isBattingInnings) {
                    var innRuns = 0
                    var innBalls = 0
                    var innFours = 0
                    var innSixes = 0
                    var batted = false
                    var dismissed = false

                    for (d in innDeliveries) {
                        val matchesBatter = matchesParticipant(d.batterMatchPlayerId, d.batterName, myMpIds, myNames)
                        val matchesNonStriker = matchesParticipant(d.nonStrikerMatchPlayerId, d.nonStrikerName, myMpIds, myNames)
                        val matchesDismissed = matchesParticipant(d.dismissedMatchPlayerId, d.dismissedBatterName, myMpIds, myNames)

                        if (matchesBatter) {
                            batted = true
                            if (d.extraType != ExtraType.WIDE && d.extraType != ExtraType.PENALTY) {
                                innBalls += 1
                            }
                            innRuns += d.runsOffBat
                            if (d.runsOffBat == 4) innFours += 1
                            if (d.runsOffBat == 6) innSixes += 1
                        }
                        if (matchesNonStriker) {
                            batted = true
                        }
                        if (matchesDismissed && d.wicketKind != null && d.wicketKind != WicketKind.RETIRED_HURT) {
                            batted = true
                            dismissed = true
                        }
                    }

                    // Also treat named opener in scorecard without deliveries yet as batted only if balls > 0 or innings deliveries exist & at crease
                    if (!batted && inn.batters.any { it.name in myNames && (it.ballsFaced > 0 || it.isOut) }) {
                        batted = true
                    }

                    if (batted) {
                        matchBatRuns = (matchBatRuns ?: 0) + innRuns
                        matchBatBalls = (matchBatBalls ?: 0) + innBalls
                        if (dismissed) matchWasOut = true

                        if (isCompleted) {
                            inningsBatted += 1
                            totalRuns += innRuns
                            ballsFaced += innBalls
                            fours += innFours
                            sixes += innSixes
                            if (!dismissed) notOuts += 1
                            if (innRuns > highestScore) highestScore = innRuns
                            if (dismissed && innRuns == 0) ducks += 1
                            if (innRuns in 50..99) fifties += 1
                            if (innRuns >= 100) hundreds += 1
                            if (recentBattingForm.size < 5) recentBattingForm.add(innRuns)
                        }
                    }
                }

                if (isBowlingInnings) {
                    var innBowlRuns = 0
                    var innBowlWickets = 0
                    var innBowlLegalBalls = 0
                    var innMaidens = 0
                    var bowled = false

                    // Track per-over maiden runs for this bowler
                    var innTotalLegalBalls = 0
                    var curOverRuns = 0
                    var curOverLegalByBowler = 0

                    for (d in innDeliveries) {
                        val isLegal = when (d.extraType) {
                            ExtraType.WIDE -> !setup.rules.rebowlWide
                            ExtraType.NO_BALL -> !setup.rules.rebowlNoBall
                            ExtraType.PENALTY -> false
                            ExtraType.NONE, ExtraType.BYE, ExtraType.LEG_BYE -> true
                        }
                        val bowlerConceded = when (d.extraType) {
                            ExtraType.NONE -> d.runsOffBat
                            ExtraType.WIDE -> d.extraRuns
                            ExtraType.NO_BALL -> d.runsOffBat + d.extraRuns
                            ExtraType.BYE, ExtraType.LEG_BYE, ExtraType.PENALTY -> 0
                        }
                        val matchesBowler = matchesParticipant(d.bowlerMatchPlayerId, d.bowlerName, myMpIds, myNames)
                        val matchesFielder = matchesParticipant(d.fielderMatchPlayerId, d.fielderName, myMpIds, myNames)

                        if (matchesBowler) {
                            bowled = true
                            innBowlRuns += bowlerConceded
                            curOverRuns += bowlerConceded
                            if (isLegal) {
                                innBowlLegalBalls += 1
                                curOverLegalByBowler += 1
                            }
                            if (d.wicketKind?.creditsBowler == true) {
                                innBowlWickets += 1
                            }
                        }

                        if (matchesFielder && d.wicketKind != null) {
                            when (d.wicketKind) {
                                WicketKind.CAUGHT -> matchCatches += 1
                                WicketKind.RUN_OUT -> matchRunOuts += 1
                                WicketKind.STUMPED -> matchStumpings += 1
                                else -> Unit
                            }
                        }

                        if (isLegal) {
                            innTotalLegalBalls += 1
                            if (innTotalLegalBalls % bpo == 0) {
                                if (curOverLegalByBowler == bpo && curOverRuns == 0) {
                                    innMaidens += 1
                                }
                                curOverRuns = 0
                                curOverLegalByBowler = 0
                            }
                        }
                    }

                    if (bowled) {
                        matchBowlWickets = (matchBowlWickets ?: 0) + innBowlWickets
                        matchBowlRuns = (matchBowlRuns ?: 0) + innBowlRuns
                        matchBowlLegalBalls += innBowlLegalBalls

                        if (isCompleted) {
                            bowlingInnings += 1
                            legalBallsBowled += innBowlLegalBalls
                            wicketsTaken += innBowlWickets
                            runsConceded += innBowlRuns
                            maidens += innMaidens
                            if (!hasBestBowling ||
                                innBowlWickets > bestBowlingWickets ||
                                (innBowlWickets == bestBowlingWickets && innBowlRuns < bestBowlingRuns)
                            ) {
                                hasBestBowling = true
                                bestBowlingWickets = innBowlWickets
                                bestBowlingRuns = innBowlRuns
                            }
                            if (innBowlWickets in 3..4) threeWicketHauls += 1
                            if (innBowlWickets >= 5) fiveWicketHauls += 1
                            if (recentBowlingForm.size < 5) recentBowlingForm.add(innBowlWickets)
                        }
                    }
                }
            }

            val isPom = isCompleted && (
                (state.activePlayerOfMatchId != null && state.activePlayerOfMatchId in myMpIds) ||
                    (state.activePlayerOfMatchPermanentId != null && state.activePlayerOfMatchPermanentId in targetIds) ||
                    (state.activePlayerOfMatchId == null &&
                        state.activePlayerOfMatchPermanentId == null &&
                        state.activePlayerOfMatch?.let { pom ->
                            myNames.any { it.equals(pom, ignoreCase = true) }
                        } == true)
                )

            if (isCompleted) {
                completedMatches += 1
                catches += matchCatches
                runOuts += matchRunOuts
                stumpings += matchStumpings
                if (isPom) pomCount += 1
                setup.tournamentId?.takeIf { it.isNotBlank() }?.let { tournamentIds.add(it) }

                val agg = teamAgg.getOrPut(myTeamName) {
                    MutableTeamAgg(teamName = myTeamName, teamId = primaryMp.teamId)
                }
                agg.matches += 1
                agg.runs += matchBatRuns ?: 0
                agg.wickets += matchBowlWickets ?: 0
            } else if (state.status != MatchStatus.ABANDONED) {
                ongoingMatches += 1
            }

            val resultText = state.resultSummary?.resultText
                ?: when (state.status) {
                    MatchStatus.SCHEDULED -> "Scheduled"
                    MatchStatus.INNINGS_BREAK -> "Innings Break"
                    MatchStatus.ABANDONED -> "Abandoned"
                    else -> "Live"
                }

            historyItems += PlayerMatchHistoryItem(
                matchId = matchId,
                title = setup.title,
                dateMillis = matchRecord.updatedAtMillis,
                dateLabel = formatDateLabel(matchRecord.updatedAtMillis),
                matchType = setup.matchType,
                ballType = setup.ballType,
                playingFormat = setup.playingFormat,
                teamRepresented = myTeamName,
                opponentTeam = opponentName,
                battingRuns = matchBatRuns,
                battingBalls = matchBatBalls,
                wasOut = matchWasOut,
                bowlingWickets = matchBowlWickets,
                bowlingRuns = matchBowlRuns,
                bowlingOvers = if (matchBowlLegalBalls > 0) CricketScoringEngine.formatOvers(matchBowlLegalBalls, bpo) else null,
                catches = matchCatches,
                runOuts = matchRunOuts,
                stumpings = matchStumpings,
                isPlayerOfMatch = isPom,
                resultText = resultText,
                isCompleted = isCompleted,
            )
        }

        // Merge active memberships into teamsRepresented so teams appear even before completed matches
        memberships.filter { it.status == "ACTIVE" }.forEach { mem ->
            val existing = teamAgg.values.firstOrNull {
                (it.teamId != null && it.teamId == mem.teamId) || it.teamName.equals(mem.teamName, ignoreCase = true)
            }
            if (existing != null) {
                existing.isActiveMembership = true
                existing.teamRole = mem.teamRole
                if (existing.teamId == null) existing.teamId = mem.teamId
            } else {
                teamAgg[mem.teamName] = MutableTeamAgg(
                    teamName = mem.teamName,
                    teamId = mem.teamId,
                    isActiveMembership = true,
                    teamRole = mem.teamRole,
                )
            }
        }

        val oversFormatted = CricketScoringEngine.formatOvers(legalBallsBowled, 6)
        val oversDouble = oversFormatted.toDoubleOrNull() ?: 0.0

        return PlayerCareerStats(
            playerProfile = profile,
            matchesPlayed = completedMatches,
            completedMatchesPlayed = completedMatches,
            ongoingMatchesPlayed = ongoingMatches,
            inningsBatated = inningsBatted,
            totalRuns = totalRuns,
            ballsFaced = ballsFaced,
            highestScore = highestScore,
            notOuts = notOuts,
            fours = fours,
            sixes = sixes,
            ducks = ducks,
            fifties = fifties,
            hundreds = hundreds,
            bowlingInnings = bowlingInnings,
            legalBallsBowled = legalBallsBowled,
            oversBowled = oversDouble,
            oversBowledFormatted = oversFormatted,
            wicketsTaken = wicketsTaken,
            runsConceded = runsConceded,
            maidens = maidens,
            bestBowlingWickets = bestBowlingWickets,
            bestBowlingRuns = bestBowlingRuns,
            threeWicketHauls = threeWicketHauls,
            fiveWicketHauls = fiveWicketHauls,
            catches = catches,
            runOuts = runOuts,
            stumpings = stumpings,
            playerOfMatchCount = pomCount,
            tournamentsPlayed = tournamentIds.size,
            recentBattingForm = recentBattingForm,
            recentBowlingForm = recentBowlingForm,
            teamsRepresented = teamAgg.values.map {
                PlayerTeamSummary(
                    teamName = it.teamName,
                    teamId = it.teamId,
                    matches = it.matches,
                    runs = it.runs,
                    wickets = it.wickets,
                    isActiveMembership = it.isActiveMembership,
                    teamRole = it.teamRole,
                )
            },
            matchHistory = historyItems,
        )
    }

    private fun matchesParticipant(
        deliveryMatchPlayerId: String?,
        deliveryName: String?,
        myMatchPlayerIds: Set<String>,
        myDisplayNames: Set<String>,
    ): Boolean {
        if (!deliveryMatchPlayerId.isNullOrBlank()) {
            return deliveryMatchPlayerId in myMatchPlayerIds
        }
        return !deliveryName.isNullOrBlank() && myDisplayNames.any { it.equals(deliveryName, ignoreCase = true) }
    }

    private fun matchesFormatFilter(setup: MatchSetup, filter: StatsFormatFilter): Boolean = when (filter) {
        StatsFormatFilter.ALL -> true
        StatsFormatFilter.SHORT_TO_LONG -> setup.playingFormat == PlayingFormat.SHORT_TO_LONG
        StatsFormatFilter.FULL_FAIR_ACTION -> setup.playingFormat == PlayingFormat.FULL_FAIR_ACTION
        StatsFormatFilter.BOX_CRICKET -> setup.playingFormat == PlayingFormat.BOX_CRICKET
        StatsFormatFilter.CUSTOM -> setup.playingFormat == PlayingFormat.CUSTOM
        StatsFormatFilter.TENNIS -> setup.ballType == BallType.TENNIS_HARD || setup.ballType == BallType.TENNIS_SOFT
        StatsFormatFilter.LEATHER -> setup.ballType == BallType.LEATHER
        StatsFormatFilter.TOURNAMENT -> setup.matchType == MatchType.TOURNAMENT || !setup.tournamentId.isNullOrBlank()
    }

    private fun formatDateLabel(millis: Long): String {
        if (millis <= 0L) return "Recent"
        return try {
            SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))
        } catch (_: Exception) {
            "Recent"
        }
    }

    private data class MutableTeamAgg(
        val teamName: String,
        var teamId: String? = null,
        var matches: Int = 0,
        var runs: Int = 0,
        var wickets: Int = 0,
        var isActiveMembership: Boolean = false,
        var teamRole: String? = null,
    )
}
