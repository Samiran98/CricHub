package com.crichub.app

import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.MatchRecordForStats
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerStatsEngine
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.StatsFormatFilter
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentDraft
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayingFormatIntegrationTest {

    @Test
    fun `playing format fromCode handles regional, custom, and legacy unspecified codes safely`() {
        assertEquals(PlayingFormat.SHORT_TO_LONG, PlayingFormat.fromCode("SHORT_TO_LONG"))
        assertEquals(PlayingFormat.FULL_FAIR_ACTION, PlayingFormat.fromCode("full_fair_action"))
        assertEquals(PlayingFormat.BOX_CRICKET, PlayingFormat.fromCode("BOX_CRICKET"))
        assertEquals(PlayingFormat.CUSTOM, PlayingFormat.fromCode("CUSTOM"))
        assertEquals(PlayingFormat.NOT_SPECIFIED, PlayingFormat.fromCode(null))
        assertEquals(PlayingFormat.NOT_SPECIFIED, PlayingFormat.fromCode(""))
        assertEquals(PlayingFormat.NOT_SPECIFIED, PlayingFormat.fromCode("UNKNOWN_LEGACY"))
    }

    @Test
    fun `playing conditions custom name and summary remain independent of ball type and scheduling format`() {
        val cond = PlayingConditions(
            format = PlayingFormat.CUSTOM,
            customFormatName = "Riverbank 6-a-side",
            customFormatDescription = "One-hand catch off wall counts out",
            pitchLengthYards = 17,
            bowlingDeliveryStyle = "Underarm standing",
            runUpRestrictions = "No run-up",
            customRules = listOf("Last man runs allowed"),
        )
        assertEquals("Riverbank 6-a-side", cond.displayFormatLabel)
        assertTrue(cond.displaySummary.contains("17 yds pitch"))
        assertTrue(cond.displaySummary.contains("Underarm standing"))

        val config = TournamentExtendedConfig(
            category = TournamentCategory.VILLAGE,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            playingConditions = cond.copy(format = PlayingFormat.SHORT_TO_LONG),
        )
        val encoded = CricHubJson.json.encodeToString(TournamentExtendedConfig.serializer(), config)
        val decoded = CricHubJson.json.decodeFromString(TournamentExtendedConfig.serializer(), encoded)
        assertEquals(PlayingFormat.SHORT_TO_LONG, decoded.playingFormat)
        assertEquals(17, decoded.playingConditions.pitchLengthYards)
        assertEquals(TournamentCategory.VILLAGE, decoded.category)

        // Independent attributes: Short-to-Long works with Knockout + Leather or League + Hard Tennis
        val draft = TournamentDraft(
            name = "Pathrisole Super Cup",
            category = TournamentCategory.VILLAGE,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
        )
        assertTrue(draft.hasUserContent())
        assertNotEquals(PlayingFormat.NOT_SPECIFIED, draft.playingFormat)
    }

    @Test
    fun `scoring engine calculations do not change solely based on playing format`() {
        val baseRules = MatchRules(wideRuns = 1, noBallRuns = 1, rebowlWide = true, rebowlNoBall = true)
        val deliveries = listOf(
            DeliveryEvent(
                id = "d1", matchId = "m1", inningsNumber = 1, sequence = 1,
                batterName = "A1", nonStrikerName = "A2", bowlerName = "B1", runsOffBat = 4,
            ),
            DeliveryEvent(
                id = "d2", matchId = "m1", inningsNumber = 1, sequence = 2,
                batterName = "A1", nonStrikerName = "A2", bowlerName = "B1", runsOffBat = 6,
            ),
        )

        val shortToLongSetup = MatchSetup(
            matchId = "m1",
            title = "Match STL",
            ballType = BallType.TENNIS_HARD,
            overs = 6,
            playersPerTeam = 8,
            teamAName = "Team A",
            teamBName = "Team B",
            rules = baseRules,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            playingConditions = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG, pitchLengthYards = 16),
        )
        val fullFairSetup = shortToLongSetup.copy(
            playingFormat = PlayingFormat.FULL_FAIR_ACTION,
            playingConditions = PlayingConditions(format = PlayingFormat.FULL_FAIR_ACTION, pitchLengthYards = 22),
        )

        val stlState = CricketScoringEngine.computeMatchState(shortToLongSetup, deliveries, MatchStatus.LIVE)
        val ffaState = CricketScoringEngine.computeMatchState(fullFairSetup, deliveries, MatchStatus.LIVE)

        assertEquals(stlState.innings1.totalRuns, ffaState.innings1.totalRuns)
        assertEquals(stlState.innings1.legalBalls, ffaState.innings1.legalBalls)
        assertEquals(stlState.innings1.wickets, ffaState.innings1.wickets)
        assertEquals(PlayingFormat.SHORT_TO_LONG, stlState.setup.playingFormat)
        assertEquals(PlayingFormat.FULL_FAIR_ACTION, ffaState.setup.playingFormat)
    }

    @Test
    fun `career stats filters accurately by playing format while preserving single player identity and legacy records`() {
        val profile = PlayerProfile(
            id = "player_single_1",
            publicPlayerId = "CH-WB2026",
            fullName = "Subham Mondal",
            city = "Bankura",
        )

        // Legacy tennis-ball match must remain NOT_SPECIFIED (never auto-classified)
        val legacyMatch = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m_legacy",
                title = "Legacy Tennis Cup",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = 6,
                playersPerTeam = 8,
                teamAName = "Bankura XI",
                teamBName = "Bishnupur XI",
                playingFormat = PlayingFormat.NOT_SPECIFIED,
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 1000L,
            updatedAtMillis = 1000L,
        )
        val stlMatch = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m_stl",
                title = "Pathrisole Super Cup",
                matchType = MatchType.TOURNAMENT,
                ballType = BallType.TENNIS_HARD,
                overs = 8,
                playersPerTeam = 9,
                teamAName = "Bankura XI",
                teamBName = "Sonamukhi XI",
                tournamentId = "trn_1",
                playingFormat = PlayingFormat.SHORT_TO_LONG,
                playingConditions = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG, pitchLengthYards = 16),
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 2000L,
            updatedAtMillis = 2000L,
        )
        val ffaMatch = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m_ffa",
                title = "Durgapur Fair Action Shield",
                matchType = MatchType.STANDARD,
                ballType = BallType.TENNIS_HARD,
                overs = 10,
                playersPerTeam = 11,
                teamAName = "Bankura XI",
                teamBName = "Durgapur XI",
                playingFormat = PlayingFormat.FULL_FAIR_ACTION,
                playingConditions = PlayingConditions(format = PlayingFormat.FULL_FAIR_ACTION, pitchLengthYards = 22),
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 3000L,
            updatedAtMillis = 3000L,
        )
        val boxMatch = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m_box",
                title = "Salt Lake Box Night",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_SOFT,
                overs = 6,
                playersPerTeam = 6,
                teamAName = "Bankura XI",
                teamBName = "Kolkata Box",
                playingFormat = PlayingFormat.BOX_CRICKET,
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 4000L,
            updatedAtMillis = 4000L,
        )
        val customMatch = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m_custom",
                title = "Village Special Cup",
                matchType = MatchType.STANDARD,
                ballType = BallType.TENNIS_HARD,
                overs = 8,
                playersPerTeam = 8,
                teamAName = "Bankura XI",
                teamBName = "Onda XI",
                playingFormat = PlayingFormat.CUSTOM,
                playingConditions = PlayingConditions(format = PlayingFormat.CUSTOM, customFormatName = "6-Ball Overarm"),
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 5000L,
            updatedAtMillis = 5000L,
        )

        val linkedPlayers = listOf(
            MatchPlayerAttribution("mp_leg", "m_legacy", "t1", "Bankura XI", profile.id, "Subham"),
            MatchPlayerAttribution("mp_stl", "m_stl", "t1", "Bankura XI", profile.id, "Subham"),
            MatchPlayerAttribution("mp_ffa", "m_ffa", "t1", "Bankura XI", profile.id, "Subham"),
            MatchPlayerAttribution("mp_box", "m_box", "t1", "Bankura XI", profile.id, "Subham"),
            MatchPlayerAttribution("mp_cus", "m_custom", "t1", "Bankura XI", profile.id, "Subham"),
        )
        val deliveries = listOf(
            DeliveryEvent("d_leg", "m_legacy", 1, 1, "Subham", "P2", "B1", runsOffBat = 4, batterMatchPlayerId = "mp_leg"),
            DeliveryEvent("d_stl", "m_stl", 1, 1, "Subham", "P2", "B2", runsOffBat = 6, batterMatchPlayerId = "mp_stl"),
            DeliveryEvent("d_ffa", "m_ffa", 1, 1, "Subham", "P2", "B3", runsOffBat = 12, batterMatchPlayerId = "mp_ffa"),
            DeliveryEvent("d_box", "m_box", 1, 1, "Subham", "P2", "B4", runsOffBat = 8, batterMatchPlayerId = "mp_box"),
            DeliveryEvent("d_cus", "m_custom", 1, 1, "Subham", "P2", "B5", runsOffBat = 10, batterMatchPlayerId = "mp_cus"),
        )
        val allMatches = listOf(legacyMatch, stlMatch, ffaMatch, boxMatch, customMatch)

        val allStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id),
            linkedMatchPlayers = linkedPlayers,
            matches = allMatches,
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.ALL,
        )
        assertEquals(profile.id, allStats.playerProfile.id)
        assertEquals(5, allStats.completedMatchesPlayed)
        assertEquals(40, allStats.totalRuns)
        assertEquals(PlayingFormat.NOT_SPECIFIED, allStats.matchHistory.first { it.matchId == "m_legacy" }.playingFormat)

        val stlStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id),
            linkedMatchPlayers = linkedPlayers,
            matches = allMatches,
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.SHORT_TO_LONG,
        )
        assertEquals(1, stlStats.completedMatchesPlayed)
        assertEquals(6, stlStats.totalRuns)
        assertFalse(stlStats.matchHistory.any { it.matchId == "m_legacy" })

        val ffaStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id),
            linkedMatchPlayers = linkedPlayers,
            matches = allMatches,
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.FULL_FAIR_ACTION,
        )
        assertEquals(1, ffaStats.completedMatchesPlayed)
        assertEquals(12, ffaStats.totalRuns)

        val boxStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id),
            linkedMatchPlayers = linkedPlayers,
            matches = allMatches,
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.BOX_CRICKET,
        )
        assertEquals(1, boxStats.completedMatchesPlayed)
        assertEquals(8, boxStats.totalRuns)

        val customStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id),
            linkedMatchPlayers = linkedPlayers,
            matches = allMatches,
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.CUSTOM,
        )
        assertEquals(1, customStats.completedMatchesPlayed)
        assertEquals(10, customStats.totalRuns)
    }
}
