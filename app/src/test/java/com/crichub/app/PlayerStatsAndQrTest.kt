package com.crichub.app

import com.crichub.app.core.common.QrCodeGenerator
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.MatchRecordForStats
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.MergeCheckResult
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerStatsEngine
import com.crichub.app.domain.scoring.PlayerTeamMembershipInfo
import com.crichub.app.domain.scoring.StatsFormatFilter
import com.crichub.app.domain.scoring.WicketKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsAndQrTest {

    private fun testProfile(id: String = "p1", publicId: String = "CH-8K29F4", name: String = "Virat Das") =
        PlayerProfile(
            id = id,
            publicPlayerId = publicId,
            fullName = name,
            city = "Kolkata",
        )

    @Test
    fun `qr code generator builds valid square matrix with three finder patterns`() {
        val matrix = QrCodeGenerator.encode("crichub://player/CH-8K29F4")
        val n = matrix.size
        assertTrue("Expected version 2+ matrix size >= 25, got $n", n >= 25)
        assertEquals(n, matrix[0].size)

        // Top-left finder pattern center (3,3) and outer ring (0,0..6) must be dark, inner ring (1,1) light
        assertTrue(matrix[3][3])
        assertTrue(matrix[0][0])
        assertFalse(matrix[1][1])

        // Top-right finder pattern center
        assertTrue(matrix[3][n - 4])
        assertFalse(matrix[1][n - 2])

        // Bottom-left finder pattern center
        assertTrue(matrix[n - 4][3])
        assertFalse(matrix[n - 2][1])
    }

    @Test
    fun `player stats engine separates completed vs ongoing and attributes by matchPlayerId and aliases`() {
        val profile = testProfile()
        val aliasId = "p1_dup"

        val match1 = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m1",
                title = "Belur vs Howrah",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = 2,
                playersPerTeam = 4,
                teamAName = "Belur",
                teamBName = "Howrah",
                battingFirstTeam = "Belur",
            ),
            status = MatchStatus.COMPLETED,
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
        )
        val match2Ongoing = MatchRecordForStats(
            setup = MatchSetup(
                matchId = "m2",
                title = "Belur vs Liluah",
                matchType = MatchType.TOURNAMENT,
                ballType = BallType.LEATHER,
                overs = 5,
                playersPerTeam = 6,
                teamAName = "Belur",
                teamBName = "Liluah",
                battingFirstTeam = "Belur",
                tournamentId = "trn_1",
            ),
            status = MatchStatus.LIVE,
            createdAtMillis = 3000L,
            updatedAtMillis = 4000L,
        )

        val mp1 = MatchPlayerAttribution(
            matchPlayerId = "mp_1",
            matchId = "m1",
            teamId = "t1",
            teamName = "Belur",
            permanentPlayerId = profile.id,
            displayName = "Virat D.", // renamed in match
        )
        val mp2 = MatchPlayerAttribution(
            matchPlayerId = "mp_2",
            matchId = "m2",
            teamId = "t1",
            teamName = "Belur",
            permanentPlayerId = aliasId,
            displayName = "Virat Das",
        )

        val deliveries = listOf(
            // Match 1 Innings 1 batting (6 runs off 2 balls, then caught)
            DeliveryEvent(
                id = "d1", matchId = "m1", inningsNumber = 1, sequence = 1,
                batterName = "Virat D.", nonStrikerName = "Subho", bowlerName = "B1",
                runsOffBat = 6, batterMatchPlayerId = "mp_1", nonStrikerMatchPlayerId = "mp_other", bowlerMatchPlayerId = "mp_b1",
            ),
            DeliveryEvent(
                id = "d2", matchId = "m1", inningsNumber = 1, sequence = 2,
                batterName = "Virat D.", nonStrikerName = "Subho", bowlerName = "B1",
                runsOffBat = 4, batterMatchPlayerId = "mp_1", nonStrikerMatchPlayerId = "mp_other", bowlerMatchPlayerId = "mp_b1",
            ),
            // Match 1 Innings 2 bowling (1 wicket, 2 runs conceded)
            DeliveryEvent(
                id = "d3", matchId = "m1", inningsNumber = 2, sequence = 3,
                batterName = "Opp1", nonStrikerName = "Opp2", bowlerName = "Virat D.",
                runsOffBat = 2, wicketKind = WicketKind.BOWLED, dismissedBatterName = "Opp1",
                bowlerMatchPlayerId = "mp_1",
            ),
            // Match 2 LIVE ongoing runs should NOT inflate official completed totals
            DeliveryEvent(
                id = "d4", matchId = "m2", inningsNumber = 1, sequence = 1,
                batterName = "Virat Das", nonStrikerName = "Rohan", bowlerName = "B2",
                runsOffBat = 50, batterMatchPlayerId = "mp_2",
            ),
        )

        val stats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id, aliasId),
            linkedMatchPlayers = listOf(mp1, mp2),
            matches = listOf(match1, match2Ongoing),
            allDeliveries = deliveries,
            memberships = listOf(
                PlayerTeamMembershipInfo("t1", "Belur", profile.id, "CAPTAIN", "ACTIVE")
            ),
            formatFilter = StatsFormatFilter.ALL,
        )

        assertEquals(1, stats.completedMatchesPlayed)
        assertEquals(1, stats.ongoingMatchesPlayed)
        assertEquals(10, stats.totalRuns)
        assertEquals(2, stats.ballsFaced)
        assertEquals(1, stats.fours)
        assertEquals(1, stats.sixes)
        assertEquals(1, stats.wicketsTaken)
        assertEquals(2, stats.runsConceded)
        assertEquals("1/2", stats.bestBowlingFormatted)
        assertEquals(2, stats.matchHistory.size)
        assertEquals(1, stats.teamsRepresented.size)
        assertTrue(stats.teamsRepresented.first().isActiveMembership)

        // Format filter LEATHER only sees match2Ongoing (0 completed matches)
        val leatherStats = PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = setOf(profile.id, aliasId),
            linkedMatchPlayers = listOf(mp1, mp2),
            matches = listOf(match1, match2Ongoing),
            allDeliveries = deliveries,
            memberships = emptyList(),
            formatFilter = StatsFormatFilter.LEATHER,
        )
        assertEquals(0, leatherStats.completedMatchesPlayed)
        assertEquals(1, leatherStats.ongoingMatchesPlayed)
    }

    @Test
    fun `merge check detects opposing team conflict in same match`() {
        val canon = listOf(
            MatchPlayerAttribution("mp1", "m_conflict", "tA", "Team A", "p1", "Arjun"),
        )
        val dupSameTeam = listOf(
            MatchPlayerAttribution("mp2", "m_other", "tA", "Team A", "p2", "Arjun K"),
        )
        val dupOpposingTeam = listOf(
            MatchPlayerAttribution("mp3", "m_conflict", "tB", "Team B", "p2", "Arjun K"),
        )

        assertTrue(PlayerStatsEngine.checkMergeEligibility(canon, dupSameTeam) is MergeCheckResult.CanMerge)
        assertTrue(PlayerStatsEngine.checkMergeEligibility(canon, dupOpposingTeam) is MergeCheckResult.Conflict)
    }
}
