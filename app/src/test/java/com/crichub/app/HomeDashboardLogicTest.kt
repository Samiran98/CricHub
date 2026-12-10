package com.crichub.app

import com.crichub.app.core.common.isStaleLiveMatch
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.ExtrasBreakdown
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.PublicTournamentSnapshot
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentLocationConfig
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.home.HomeDashboardMapper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardLogicTest {

    @Test
    fun `parseRemoteInningsSummary extracts runs wickets overs and run rate accurately`() {
        val parsed = HomeDashboardMapper.parseRemoteInningsSummary("74/3 (8.0 ov)", ballsPerOver = 6)
        assertNotNull(parsed)
        assertEquals(74, parsed!!.runs)
        assertEquals(3, parsed.wickets)
        assertEquals("8.0", parsed.oversFormatted)
        assertEquals(48, parsed.legalBalls)
        assertEquals(9.25, parsed.currentRunRate, 0.01)

        val midOver = HomeDashboardMapper.parseRemoteInningsSummary("45/2 (4.3 ov)", ballsPerOver = 6)
        assertNotNull(midOver)
        assertEquals(27, midOver!!.legalBalls)
        assertEquals(10.0, midOver.currentRunRate, 0.01)
    }

    @Test
    fun `parsePrizeText cleanly splits cash, trophies, gifts, and extra rewards without breaking layout`() {
        val cashPlusTrophy = com.crichub.app.feature.home.parsePrizeText("₹4,000 + Trophy", "Trophy")
        assertEquals("₹4,000", cashPlusTrophy.primaryText)
        assertEquals("+ Trophy", cashPlusTrophy.extraText)

        val trophyOnly = com.crichub.app.feature.home.parsePrizeText("Trophy", "Trophy")
        assertEquals("Trophy", trophyOnly.primaryText)
        assertNull(trophyOnly.extraText)

        val giftHamper = com.crichub.app.feature.home.parsePrizeText("Electric Scooter + Trophy", "Trophy")
        assertEquals("Electric Scooter", giftHamper.primaryText)
        assertEquals("+ Trophy", giftHamper.extraText)

        val multiExtra = com.crichub.app.feature.home.parsePrizeText("₹10,000 + Trophy + Medals", "Trophy")
        assertEquals("₹10,000", multiExtra.primaryText)
        assertEquals("+ Trophy, Medals", multiExtra.extraText)
    }

    @Test
    fun `buildPrioritizedLiveMatches prioritizes scorer, team, saved tournament, nearby, and caps at three`() {
        val myTeam = TeamEntity(
            id = "team_my",
            name = "Angel Garhbeta",
            shortName = "AG",
            city = "Medinipur",
            captainName = "Arijit",
            logoUrl = "https://res.cloudinary.com/demo/image/upload/v1/angel.png",
            playersJson = "[]",
        )

        val localScorerMatch = buildLocalLiveMatch(
            id = "m_scorer",
            ownerUid = "uid_me",
            teamA = "Tamluk XI",
            teamB = "Haldia Stars",
            tournamentId = "trn_local_1",
            currentInnings = 2,
            targetRuns = 98,
            runs = 74,
            wickets = 4,
            legalBalls = 48,
            oversFormatted = "8.0",
            totalOvers = 10,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
        )
        val completedLocalMatch = buildLocalLiveMatch(
            id = "m_done",
            ownerUid = "uid_me",
            teamA = "Done A",
            teamB = "Done B",
            status = MatchStatus.COMPLETED,
        )

        val remoteDistantPublic = FirestoreMatch(
            id = "m_distant",
            userId = "uid_other_1",
            title = "Delhi League",
            overs = 10,
            venue = "Delhi",
            teamAName = "North XI",
            teamBName = "South XI",
            status = "LIVE",
            battingTeamName = "North XI",
            inningsSummary = "40/1 (5.0 ov)",
        )
        val remoteFollowedTournament = FirestoreMatch(
            id = "m_followed",
            userId = "uid_other_2",
            title = "Followed Cup",
            tournamentId = "trn_saved",
            overs = 8,
            venue = "Kolkata",
            teamAName = "City Club",
            teamBName = "Town XI",
            status = "LIVE",
            battingTeamName = "City Club",
            inningsSummary = "52/2 (4.0 ov)",
        )
        val remoteMyTeamMatch = FirestoreMatch(
            id = "m_my_team",
            userId = "uid_other_3",
            title = "Medinipur Knock",
            overs = 10,
            venue = "Medinipur",
            teamAName = "Angel Garhbeta",
            teamBName = "Kharagpur XI",
            teamAId = "team_my",
            status = "LIVE",
            battingTeamName = "Angel Garhbeta",
            inningsSummary = "74/3 (8.0 ov)",
            targetRuns = 98,
            playingFormat = PlayingFormat.FULL_FAIR_ACTION.name,
        )
        val remoteNearby = FirestoreMatch(
            id = "m_nearby",
            userId = "uid_other_4",
            title = "Kharagpur Night Cup",
            overs = 8,
            venue = "Kharagpur",
            teamAName = "Kharagpur Reds",
            teamBName = "Railway XI",
            status = "LIVE",
            battingTeamName = "Kharagpur Reds",
            inningsSummary = "36/1 (3.0 ov)",
        )

        val localTournament = buildSampleTournamentOverview(
            id = "trn_local_1",
            name = "Purba Medinipur Cup",
        )
        val publicTournaments = listOf(
            FirestoreTournament(id = "trn_saved", name = "Bengal Premier Shield")
        )

        val result = HomeDashboardMapper.buildPrioritizedLiveMatches(
            localMatches = listOf(completedLocalMatch, localScorerMatch),
            remoteLiveMatches = listOf(
                remoteDistantPublic,
                remoteFollowedTournament,
                remoteMyTeamMatch,
                remoteNearby,
            ),
            teams = listOf(myTeam),
            localTournaments = listOf(localTournament),
            publicTournaments = publicTournaments,
            savedTournamentIds = setOf("trn_saved"),
            currentAuthUid = "uid_me",
            userLatitude = 22.4257,
            userLongitude = 87.3199,
            userRegion = "Medinipur, WB",
            maxCount = 3,
        )

        assertEquals(3, result.size)
        assertEquals(listOf("m_scorer", "m_my_team", "m_followed"), result.map { it.matchId })

        val scorerCard = result[0]
        assertTrue(scorerCard.canScore)
        assertEquals("Purba Medinipur Cup", scorerCard.tournamentName)
        assertEquals(PlayingFormat.SHORT_TO_LONG, scorerCard.playingConditions.format)
        assertEquals(98, scorerCard.targetRuns)
        assertEquals(24, scorerCard.runsNeeded)
        assertEquals(12, scorerCard.ballsRemaining)

        val myTeamCard = result[1]
        assertFalse(myTeamCard.canScore)
        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/angel.png", myTeamCard.bottomTeam.logoUrl)
        assertEquals(24, myTeamCard.runsNeeded)
        assertEquals(12, myTeamCard.ballsRemaining)
        assertEquals(PlayingFormat.FULL_FAIR_ACTION, myTeamCard.playingConditions.format)

        val followedCard = result[2]
        assertEquals("Bengal Premier Shield", followedCard.tournamentName)
        assertEquals("13.00", followedCard.currentRunRateFormatted)
        assertNull(followedCard.runsNeeded)
    }

    @Test
    fun `buildPrioritizedBoundaryTournaments resolves snapshot banners, prizes, format and sorts by open registration and proximity`() {
        val draftLocal = buildSampleTournamentOverview(
            id = "trn_draft",
            name = "Draft Cup",
            status = TournamentStatus.DRAFT,
            isDraft = true,
        )
        val openNearby = FirestoreTournament(
            id = "trn_open_near",
            name = "Medinipur Premier League",
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 8,
            cityRegion = "Medinipur, WB",
            venue = "College Ground",
            startDateLabel = "15 Dec",
            endDateLabel = "17 Dec",
            category = TournamentCategory.VILLAGE.name,
            entryFeeInr = 1500,
            maxTeams = 16,
            teamCount = 12,
            bannerUrl = null,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            playingFormat = PlayingFormat.SHORT_TO_LONG.name,
            publicConfigJson = Json.encodeToString(
                PublicTournamentSnapshot(
                    category = TournamentCategory.VILLAGE,
                    endDateLabel = "17 Dec",
                    bannerUrl = "http://res.cloudinary.com/demo/image/upload/v1/banner.jpg",
                    maxTeams = 16,
                    location = TournamentLocationConfig(
                        venueName = "College Ground",
                        city = "Medinipur",
                        latitude = 22.4260,
                        longitude = 87.3200,
                    ),
                    prizes = TournamentPrizeConfig(
                        winnerCashInr = 25000,
                        winnerTrophy = true,
                        winnerExtraLabel = "Gold Medals",
                        runnerUpCashInr = 10000,
                        runnerUpTrophy = true,
                    ),
                    playingFormat = PlayingFormat.SHORT_TO_LONG,
                    playingConditions = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG),
                )
            ),
        )
        val completedFar = FirestoreTournament(
            id = "trn_completed_far",
            name = "Mumbai Cup",
            status = TournamentStatus.COMPLETED.name,
            cityRegion = "Mumbai, MH",
            maxTeams = 8,
            teamCount = 8,
        )

        val result = HomeDashboardMapper.buildPrioritizedBoundaryTournaments(
            localTournaments = listOf(draftLocal),
            publicTournaments = listOf(completedFar, openNearby),
            userLatitude = 22.4257,
            userLongitude = 87.3199,
            userRegion = "Medinipur, WB",
            maxCount = 3,
        )

        assertEquals(2, result.size)
        val first = result.first()
        assertEquals("trn_open_near", first.id)
        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/banner.jpg", first.bannerUrl)
        assertEquals(PlayingFormat.SHORT_TO_LONG, first.playingConditions.format)
        assertEquals(4, first.remainingSlots)
        assertTrue(first.winnerPrizeText.contains("25,000"))
        assertTrue(first.winnerPrizeText.contains("Gold Medals"))
        assertNotNull(first.distanceKm)
        assertTrue(first.distanceKm!! < 1.0)
    }

    @Test
    fun `MediaUrlResolver default presets, normalization, and preset key extraction are deterministic`() {
        val villagePreset = com.crichub.app.core.common.MediaUrlResolver.defaultTournamentPresetUri(
            category = TournamentCategory.VILLAGE,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
        )
        assertEquals("preset://village_cricket", villagePreset)

        val boxPreset = com.crichub.app.core.common.MediaUrlResolver.defaultTournamentPresetUri(
            category = TournamentCategory.TURF,
            playingFormat = PlayingFormat.BOX_CRICKET,
        )
        assertEquals("preset://turf_box", boxPreset)

        val matchPreset = com.crichub.app.core.common.MediaUrlResolver.defaultMatchPresetUri(
            playingFormat = PlayingFormat.FULL_FAIR_ACTION,
            ballType = BallType.TENNIS_HARD,
        )
        assertEquals("preset://club_tournament", matchPreset)

        val leatherPreset = com.crichub.app.core.common.MediaUrlResolver.defaultMatchPresetUri(
            playingFormat = PlayingFormat.NOT_SPECIFIED,
            ballType = BallType.LEATHER,
        )
        assertEquals("preset://club_tournament", leatherPreset)

        val defaultGeneralPreset = com.crichub.app.core.common.MediaUrlResolver.defaultMatchPresetUri()
        assertEquals("preset://cricket_pitch", defaultGeneralPreset)

        // Normalization and case insensitivity
        val normalizedUpper = com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(" PRESET://VILLAGE_CRICKET ")
        assertEquals("preset://village_cricket", normalizedUpper)
        assertTrue(com.crichub.app.core.common.MediaUrlResolver.isPresetBanner(normalizedUpper))
        assertEquals("village_cricket", com.crichub.app.core.common.MediaUrlResolver.presetKeyOrNull(normalizedUpper))

        // Preset URIs must return null for external Cloudinary transforms
        assertNull(com.crichub.app.core.common.MediaUrlResolver.resolveBannerDisplayUrl(villagePreset))
        assertNull(com.crichub.app.core.common.MediaUrlResolver.resolveFullPreviewUrl(villagePreset))

        // Effective banner resolution
        val customMatch = "https://res.cloudinary.com/demo/image/upload/v1/match.jpg"
        val trnBanner = "https://res.cloudinary.com/demo/image/upload/v1/tournament.jpg"
        assertEquals(customMatch, com.crichub.app.core.common.MediaUrlResolver.resolveEffectiveMatchBanner(customMatch, trnBanner))
        assertEquals(trnBanner, com.crichub.app.core.common.MediaUrlResolver.resolveEffectiveMatchBanner(null, trnBanner))
        assertEquals(villagePreset, com.crichub.app.core.common.MediaUrlResolver.resolveEffectiveMatchBanner("  ", villagePreset))
    }

    @Test
    fun `mapLocalMatchOverviewToLiveCard creates uniform model with inherited tournament banner and correct scoring permissions`() {
        val matchWithTournament = buildLocalLiveMatch(
            id = "m_live_trn",
            ownerUid = "uid_scorer_1",
            teamA = "Garhbeta Royals",
            teamB = "Salboni Tigers",
            tournamentId = "trn_101",
            currentInnings = 2,
            targetRuns = 120,
            runs = 96,
            wickets = 3,
            legalBalls = 48,
            oversFormatted = "8.0",
            totalOvers = 10,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
        )

        val liveCard = HomeDashboardMapper.mapLocalMatchOverviewToLiveCard(
            overview = matchWithTournament,
            tournamentName = "Jangalmahal Cup",
            tournamentBannerUrl = "preset://village_cricket",
            currentAuthUid = "uid_scorer_1",
        )

        assertNotNull(liveCard)
        assertEquals("m_live_trn", liveCard!!.matchId)
        assertTrue(liveCard.canScore)
        assertEquals("preset://village_cricket", liveCard.bannerUrl)
        assertEquals("Jangalmahal Cup", liveCard.tournamentName)
        assertEquals(120, liveCard.targetRuns)
        assertEquals(24, liveCard.runsNeeded)
        assertEquals(12, liveCard.ballsRemaining)
        assertEquals("Salboni Tigers", liveCard.battingTeamName)
    }

    @Test
    fun `stale live matches after 6 hours are hidden from Home live feed and marked Inactive in Explore`() {
        val now = 1_750_000_000_000L
        val sevenHoursAgo = now - (7 * 3_600_000L)
        val oneHourAgo = now - (1 * 3_600_000L)

        assertTrue(isStaleLiveMatch(MatchStatus.LIVE, sevenHoursAgo, thresholdHours = 6, nowMillis = now))
        assertFalse(isStaleLiveMatch(MatchStatus.LIVE, oneHourAgo, thresholdHours = 6, nowMillis = now))
        assertFalse(isStaleLiveMatch(MatchStatus.COMPLETED, sevenHoursAgo, thresholdHours = 6, nowMillis = now))

        val staleMatch = buildLocalLiveMatch(
            id = "m_stale",
            ownerUid = "uid_other",
            teamA = "Stale XI",
            teamB = "Old XI",
            status = MatchStatus.LIVE,
        ).copy(lastDeliveryAtMillis = sevenHoursAgo)

        val freshMatch = buildLocalLiveMatch(
            id = "m_fresh",
            ownerUid = "uid_other",
            teamA = "Fresh XI",
            teamB = "New XI",
            status = MatchStatus.LIVE,
        ).copy(lastDeliveryAtMillis = oneHourAgo)

        val homeLive = HomeDashboardMapper.buildPrioritizedLiveMatches(
            localMatches = listOf(staleMatch, freshMatch),
            remoteLiveMatches = emptyList(),
            teams = emptyList(),
            localTournaments = emptyList(),
            publicTournaments = emptyList(),
            savedTournamentIds = emptySet(),
            currentAuthUid = "uid_viewer",
            userLatitude = null,
            userLongitude = null,
            userRegion = "Kolkata, West Bengal",
            staleThresholdHours = 6,
            nowMillis = now,
        )
        assertEquals(listOf("m_fresh"), homeLive.map { it.matchId })

        val exploreMatches = CricHubParticipationResolver.resolveExplorePublicMatches(
            localMatches = listOf(staleMatch, freshMatch),
            remotePublicMatches = emptyList(),
            teams = emptyList(),
            localTournaments = emptyList(),
            publicTournaments = emptyList(),
            currentAuthUid = "uid_viewer",
            userLatitude = null,
            userLongitude = null,
            userRegion = "Kolkata, West Bengal",
            staleThresholdHours = 6,
            nowMillis = now,
        )
        val staleExplore = exploreMatches.first { it.card.matchId == "m_stale" }
        assertFalse(staleExplore.isLive)
        assertTrue(staleExplore.isInactive)
        assertTrue(staleExplore.card.isInactive)

        val freshExplore = exploreMatches.first { it.card.matchId == "m_fresh" }
        assertTrue(freshExplore.isLive)
        assertFalse(freshExplore.isInactive)
    }

    private fun buildLocalLiveMatch(
        id: String,
        ownerUid: String?,
        teamA: String,
        teamB: String,
        tournamentId: String? = null,
        status: MatchStatus = MatchStatus.LIVE,
        currentInnings: Int = 1,
        targetRuns: Int = 0,
        runs: Int = 40,
        wickets: Int = 2,
        legalBalls: Int = 24,
        oversFormatted: String = "4.0",
        totalOvers: Int = 8,
        playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ): MatchOverview {
        val cond = PlayingConditions(format = playingFormat)
        val entity = MatchEntity(
            id = id,
            title = "$teamA vs $teamB",
            matchType = MatchType.QUICK.name,
            ballType = BallType.TENNIS_HARD.name,
            overs = totalOvers,
            playersPerTeam = 11,
            venue = "Local Ground",
            scheduledTimeLabel = "Now",
            bannerUrl = null,
            teamAName = teamA,
            teamBName = teamB,
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = teamA,
            tossDecision = "BAT",
            battingFirstTeam = teamA,
            tournamentId = tournamentId,
            status = status.name,
            visibility = "PUBLIC",
            rulesJson = "{}",
            playingFormat = playingFormat.name,
            ownerUid = ownerUid,
        )
        val inn1 = InningsScoreState(
            inningsNumber = 1,
            battingTeamName = teamA,
            bowlingTeamName = teamB,
            totalRuns = if (currentInnings == 2 && targetRuns > 0) targetRuns - 1 else runs,
            wickets = if (currentInnings == 2) 6 else wickets,
            legalBalls = if (currentInnings == 2) totalOvers * 6 else legalBalls,
            oversFormatted = if (currentInnings == 2) "$totalOvers.0" else oversFormatted,
            currentRunRate = 10.0,
            extras = ExtrasBreakdown(),
            batters = emptyList(),
            bowlers = emptyList(),
            fallOfWickets = emptyList(),
            currentPartnership = null,
            strikerName = "A",
            nonStrikerName = "B",
            currentBowlerName = "C",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = currentInnings == 2,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        val inn2 = if (currentInnings == 2) {
            inn1.copy(
                inningsNumber = 2,
                battingTeamName = teamB,
                bowlingTeamName = teamA,
                totalRuns = runs,
                wickets = wickets,
                legalBalls = legalBalls,
                oversFormatted = oversFormatted,
                currentRunRate = if (legalBalls > 0) (runs * 6.0) / legalBalls else 0.0,
                isCompleted = false,
            )
        } else null

        val scoreState = MatchScoreState(
            setup = MatchSetup(
                matchId = id,
                title = "$teamA vs $teamB",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = totalOvers,
                playersPerTeam = 11,
                venue = "Local Ground",
                teamAName = teamA,
                teamBName = teamB,
                tossWinner = teamA,
                battingFirstTeam = teamA,
                playingFormat = playingFormat,
                playingConditions = cond,
            ),
            status = status,
            currentInningsNumber = currentInnings,
            innings1 = inn1,
            innings2 = inn2,
            targetRuns = targetRuns,
            runsNeeded = if (currentInnings == 2 && targetRuns > 0) (targetRuns - runs).coerceAtLeast(0) else 0,
            ballsRemaining = if (currentInnings == 2) ((totalOvers * 6) - legalBalls).coerceAtLeast(0) else 0,
            requiredRunRate = 0.0,
            resultSummary = null,
            activePlayerOfMatch = null,
        )
        return MatchOverview(entity = entity, scoreState = scoreState)
    }

    private fun buildSampleTournamentOverview(
        id: String,
        name: String,
        status: TournamentStatus = TournamentStatus.REGISTRATION_OPEN,
        isDraft: Boolean = false,
    ): TournamentOverview {
        val entity = TournamentEntity(
            id = id,
            name = name,
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 8,
            cityRegion = "Medinipur, WB",
            venue = "Main Ground",
            startDateLabel = "12 Dec",
            entryFeeInr = 1000,
            prizePoolInr = 20000,
            bannerUrl = null,
            status = status.name,
            visibility = "PUBLIC",
            rulesSummary = "",
            teamsJson = "[]",
            fixturesJson = "[]",
            expensesJson = "[]",
            isDraft = isDraft,
        )
        val finance = TournamentFinancialSummary(
            expectedEntryFeesInr = 0,
            totalCollectedInr = 0,
            advancePortionInr = 0,
            totalWaivedInr = 0,
            totalRefundedInr = 0,
            outstandingEntryFeesInr = 0,
            sponsorshipAndIncomeInr = 0,
            totalExpensesInr = 0,
            plannedExpensesInr = 0,
            prizePayoutsInr = 0,
            availableCashBalanceInr = 0,
            projectedSurplusDeficitInr = 0,
            teamBreakdowns = emptyList(),
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = status,
            category = TournamentCategory.VILLAGE,
            teams = listOf("Team A", "Team B"),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = TournamentExtendedConfig(maxTeams = 8),
            registrations = emptyList(),
            transactions = emptyList(),
            financialSummary = finance,
        )
    }
}
