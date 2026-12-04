package com.crichub.app

import com.crichub.app.domain.scoring.BatterStat
import com.crichub.app.domain.scoring.BowlerStat
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.ExtrasBreakdown
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.WicketKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentEngineTest {

    @Test
    fun `round robin generates all unique pair fixtures`() {
        val teams = listOf("Rampur", "Shibpur", "Maidan", "Howrah")
        val fixtures = TournamentEngine.generateFixtures(teams, TournamentFormat.LEAGUE, 8, "Maidan Ground")
        // 4 choose 2 = 6 matches
        assertEquals(6, fixtures.size)
        val pairs = fixtures.map { setOf(it.teamAName, it.teamBName) }.toSet()
        assertEquals(6, pairs.size)
    }

    @Test
    fun `knockout bracket for 5 and 6 teams generates correct match counts and byes`() {
        val fiveTeams = listOf("T1", "T2", "T3", "T4", "T5")
        val fiveFixtures = TournamentEngine.generateFixtures(fiveTeams, TournamentFormat.KNOCKOUT, 10, "Main Ground")
        // Single elimination of 5 teams always has 4 matches (1 prelim + 2 semis + 1 final)
        assertEquals(4, fiveFixtures.size)
        assertEquals(1, fiveFixtures.count { it.roundIndex == 0 })
        assertTrue(fiveFixtures.last().roundName == "Final")

        val sixTeams = listOf("T1", "T2", "T3", "T4", "T5", "T6")
        val sixFixtures = TournamentEngine.generateFixtures(sixTeams, TournamentFormat.KNOCKOUT, 10, "Main Ground")
        // Single elimination of 6 teams always has 5 matches (2 prelims + 2 semis + 1 final)
        assertEquals(5, sixFixtures.size)
        assertEquals(2, sixFixtures.count { it.roundIndex == 0 })
        assertTrue(sixFixtures.last().roundName == "Final")
    }

    @Test
    fun `knockout winner progression advances winner and resets on undo`() {
        val teams = listOf("Alpha", "Beta", "Gamma", "Delta")
        val generated = TournamentEngine.generateFixtures(teams, TournamentFormat.KNOCKOUT, 8, "Ground A")
        assertEquals(3, generated.size)

        val sf1 = generated[0]
        val sf2 = generated[1]
        val finalBefore = generated[2]
        assertFalse(finalBefore.isTeamsResolved)

        val afterSf1 = generated.map {
            if (it.id == sf1.id) it.copy(isCompleted = true, winnerName = sf1.teamAName) else it
        }
        val progressed1 = TournamentEngine.resolveFixtureProgression(afterSf1, teams)
        val finalMid = progressed1.first { it.id == finalBefore.id }
        assertEquals(sf1.teamAName, finalMid.teamAName)
        assertFalse(finalMid.isTeamsResolved) // SF2 still pending

        val afterBothSf = progressed1.map {
            if (it.id == sf2.id) it.copy(isCompleted = true, winnerName = sf2.teamBName) else it
        }
        val progressed2 = TournamentEngine.resolveFixtureProgression(afterBothSf, teams)
        val finalReady = progressed2.first { it.id == finalBefore.id }
        assertEquals(sf1.teamAName, finalReady.teamAName)
        assertEquals(sf2.teamBName, finalReady.teamBName)
        assertTrue(finalReady.isTeamsResolved)

        // Simulate match result undo on SF1
        val afterUndo = progressed2.map {
            if (it.id == sf1.id) it.copy(isCompleted = false, winnerName = null) else it
        }
        val reverted = TournamentEngine.resolveFixtureProgression(afterUndo, teams)
        val finalReverted = reverted.first { it.id == finalBefore.id }
        assertEquals(finalReverted.teamASourceLabel, finalReverted.teamAName)
        assertEquals(sf2.teamBName, finalReverted.teamBName)
        assertFalse(finalReverted.isTeamsResolved)
    }

    @Test
    fun `detect schedule conflicts catches ground and team double booking`() {
        val f1 = TournamentFixture(
            id = "f1",
            roundName = "R1",
            matchNumber = 1,
            teamAName = "Tigers",
            teamBName = "Lions",
            dateLabel = "15 Dec",
            timeSlotLabel = "09:00 AM",
            venue = "Ground A",
        )
        val f2SameGround = TournamentFixture(
            id = "f2",
            roundName = "R1",
            matchNumber = 2,
            teamAName = "Eagles",
            teamBName = "Hawks",
            dateLabel = "15 Dec",
            timeSlotLabel = "09:00 AM",
            venue = "Ground A",
        )
        val f3SameTeamOtherGround = TournamentFixture(
            id = "f3",
            roundName = "R2",
            matchNumber = 3,
            teamAName = "Tigers",
            teamBName = "Bulls",
            dateLabel = "15 Dec",
            timeSlotLabel = "09:00 AM",
            venue = "Ground B",
        )

        val conflicts = TournamentEngine.detectScheduleConflicts(listOf(f1, f2SameGround, f3SameTeamOtherGround))
        assertEquals(2, conflicts.size)
        assertTrue(conflicts.any { it.reason.contains("Ground conflict", ignoreCase = true) })
        assertTrue(conflicts.any { it.reason.contains("Team scheduled twice", ignoreCase = true) })
    }

    @Test
    fun `compute points table orders by points then net run rate`() {
        val teams = listOf("Team A", "Team B", "Team C")
        val fixtures = listOf(
            TournamentFixture(
                id = "f1",
                roundName = "R1",
                matchNumber = 1,
                teamAName = "Team A",
                teamBName = "Team B",
                winnerName = "Team A",
                teamARuns = 80,
                teamABallsFaced = 36, // 6 overs -> 13.33 rpo
                teamBRuns = 50,
                teamBBallsFaced = 36, // 6 overs -> 8.33 rpo
                isCompleted = true,
            ),
            TournamentFixture(
                id = "f2",
                roundName = "R2",
                matchNumber = 2,
                teamAName = "Team C",
                teamBName = "Team B",
                winnerName = "Team C",
                teamARuns = 70,
                teamABallsFaced = 36,
                teamBRuns = 65,
                teamBBallsFaced = 36,
                isCompleted = true,
            ),
        )

        val table = TournamentEngine.computePointsTable(teams, fixtures)
        assertEquals(3, table.size)
        assertEquals("Team A", table[0].teamName)
        assertEquals(2, table[0].points)
        assertTrue(table[0].nrr > table[1].nrr)
        assertEquals("Team C", table[1].teamName)
        assertEquals(2, table[1].points)
        assertEquals("Team B", table[2].teamName)
        assertEquals(0, table[2].points)
    }

    @Test
    fun `compute tournament statistics aggregates batting bowling fielding and mvp`() {
        val setup = MatchSetup(
            matchId = "m1",
            title = "Rampur vs Shibpur",
            matchType = MatchType.TOURNAMENT,
            overs = 8,
            teamAName = "Rampur",
            teamBName = "Shibpur",
            tournamentId = "t1",
        )
        val inn1 = InningsScoreState(
            inningsNumber = 1,
            battingTeamName = "Rampur",
            bowlingTeamName = "Shibpur",
            totalRuns = 92,
            wickets = 2,
            legalBalls = 48,
            oversFormatted = "8.0",
            currentRunRate = 11.5,
            extras = ExtrasBreakdown(),
            batters = listOf(
                BatterStat(name = "Rohan", runs = 62, ballsFaced = 30, fours = 6, sixes = 4, isOut = false),
                BatterStat(name = "Aman", runs = 25, ballsFaced = 18, fours = 2, sixes = 1, isOut = true),
            ),
            bowlers = listOf(
                BowlerStat(name = "Suman", legalBalls = 12, runsConceded = 18, wickets = 2),
                BowlerStat(name = "Deepak", legalBalls = 12, runsConceded = 28, wickets = 0),
            ),
            fallOfWickets = emptyList(),
            currentPartnership = null,
            strikerName = "Rohan",
            nonStrikerName = "Aman",
            currentBowlerName = "Suman",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = true,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        val inn2 = InningsScoreState(
            inningsNumber = 2,
            battingTeamName = "Shibpur",
            bowlingTeamName = "Rampur",
            totalRuns = 75,
            wickets = 4,
            legalBalls = 48,
            oversFormatted = "8.0",
            currentRunRate = 9.37,
            extras = ExtrasBreakdown(),
            batters = listOf(
                BatterStat(name = "Kunal", runs = 40, ballsFaced = 24, fours = 4, sixes = 2, isOut = true),
            ),
            bowlers = listOf(
                BowlerStat(name = "Vikram", legalBalls = 12, runsConceded = 14, wickets = 3),
            ),
            fallOfWickets = emptyList(),
            currentPartnership = null,
            strikerName = "Kunal",
            nonStrikerName = "Suman",
            currentBowlerName = "Vikram",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = true,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        val ms = MatchScoreState(
            setup = setup,
            status = MatchStatus.COMPLETED,
            currentInningsNumber = 2,
            innings1 = inn1,
            innings2 = inn2,
            targetRuns = 93,
            runsNeeded = 0,
            ballsRemaining = 0,
            requiredRunRate = 0.0,
            resultSummary = null,
            activePlayerOfMatch = "Rohan",
        )
        val deliveries = mapOf(
            "m1" to listOf(
                DeliveryEvent(
                    id = "d1",
                    matchId = "m1",
                    inningsNumber = 2,
                    sequence = 1,
                    batterName = "Kunal",
                    nonStrikerName = "Suman",
                    bowlerName = "Vikram",
                    wicketKind = WicketKind.CAUGHT,
                    dismissedBatterName = "Kunal",
                    fielderName = "Rohan",
                ),
                DeliveryEvent(
                    id = "d2",
                    matchId = "m1",
                    inningsNumber = 2,
                    sequence = 2,
                    batterName = "Suman",
                    nonStrikerName = "Deepak",
                    bowlerName = "Vikram",
                    wicketKind = WicketKind.CAUGHT,
                    dismissedBatterName = "Suman",
                    fielderName = "Rohan",
                ),
            )
        )

        val stats = TournamentEngine.computeTournamentStatistics(listOf(ms), deliveries)
        assertEquals("Rohan", stats.mostRuns.first().playerName)
        assertEquals(62, stats.mostRuns.first().runs)
        assertEquals(1, stats.mostRuns.first().fifties)
        assertEquals("Vikram", stats.mostWickets.first().playerName)
        assertEquals(3, stats.mostWickets.first().wickets)
        assertEquals("Rohan", stats.mostCatches.first().playerName)
        assertEquals(2, stats.mostCatches.first().catches)
        assertEquals("Rohan", stats.recommendedMvp?.playerName)
    }
}
