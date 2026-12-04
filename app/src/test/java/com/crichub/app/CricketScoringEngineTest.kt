package com.crichub.app

import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.domain.scoring.generateDefaultMatchSquad
import com.crichub.app.domain.scoring.generatePublicPlayerId
import com.crichub.app.domain.scoring.getShortTeamName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CricketScoringEngineTest {

    private fun baseSetup(
        overs: Int = 2,
        playersPerTeam: Int = 4,
        rules: MatchRules = MatchRules(),
    ) = MatchSetup(
        matchId = "m_test",
        title = "Rampur vs Shibpur",
        ballType = BallType.TENNIS_HARD,
        overs = overs,
        playersPerTeam = playersPerTeam,
        teamAName = "Rampur Royals",
        teamBName = "Shibpur Strikers",
        battingFirstTeam = "Rampur Royals",
        rules = rules,
    )

    private fun ball(
        seq: Int,
        innings: Int = 1,
        batter: String = "Arjun",
        nonStriker: String = "Kabir",
        bowler: String = "Rohan",
        runs: Int = 0,
        extraType: ExtraType = ExtraType.NONE,
        extraRuns: Int = 0,
        wicket: WicketKind? = null,
        dismissed: String? = null,
        undone: Boolean = false,
    ) = DeliveryEvent(
        id = "d_$seq",
        matchId = "m_test",
        inningsNumber = innings,
        sequence = seq,
        batterName = batter,
        nonStrikerName = nonStriker,
        bowlerName = bowler,
        runsOffBat = runs,
        extraType = extraType,
        extraRuns = extraRuns,
        wicketKind = wicket,
        dismissedBatterName = dismissed,
        undone = undone,
    )

    @Test
    fun `generateDefaultMatchSquad generates 11 default demo players with short team initials`() {
        assertEquals("MB", getShortTeamName("Mohun Bagan"))
        val squad1 = generateDefaultMatchSquad("Mohun Bagan", 11)
        assertEquals(11, squad1.size)
        assertEquals("MB Player 1", squad1[0])
        assertEquals("MB Player 11", squad1[10])

        assertEquals("RS", getShortTeamName("Royal Strikers"))
        val squad2 = generateDefaultMatchSquad("Royal Strikers", 11)
        assertEquals("RS Player 1", squad2[0])
    }

    @Test
    fun `generateMatchSquadForTeam resolves initials conflict when two teams have same short name`() {
        val squadA = com.crichub.app.domain.scoring.generateMatchSquadForTeam("Royal", "Royal", true, 3)
        val squadB = com.crichub.app.domain.scoring.generateMatchSquadForTeam("Royal", "Royal", false, 3)

        assertEquals("ROY1 Player 1", squadA[0])
        assertEquals("ROY2 Player 1", squadB[0])
    }

    @Test
    fun `getSmartShortTeamName uses differing character when initials conflict`() {
        val shortA = com.crichub.app.domain.scoring.getSmartShortTeamName("Mumbai Indians", "Mumbai Masters")
        val shortB = com.crichub.app.domain.scoring.getSmartShortTeamName("Mumbai Masters", "Mumbai Indians")

        assertTrue(shortA != shortB)
    }

    @Test
    fun `generatePublicPlayerId produces valid CH prefix format`() {
        val publicId = generatePublicPlayerId()
        assertTrue(publicId.startsWith("CH-"))
        assertEquals(9, publicId.length)
    }

    @Test
    fun `non-striker dismissal replaces non-striker without overwriting striker`() {
        val setup = baseSetup(overs = 2, playersPerTeam = 11)
        val d1 = ball(
            seq = 1,
            batter = "Team A Player 1",
            nonStriker = "Team A Player 2",
            bowler = "Team B Player 1",
            runs = 0,
            wicket = WicketKind.RUN_OUT,
            dismissed = "Team A Player 2", // non-striker out
        ).copy(manualNonStrikerAfter = "Team A Player 3")

        val state = CricketScoringEngine.computeMatchState(setup, listOf(d1))
        val inn1 = state.innings1
        assertEquals("Team A Player 1", inn1.strikerName) // Striker remains Team A Player 1!
        assertEquals("Team A Player 3", inn1.nonStrikerName) // Non-Striker is replaced by Team A Player 3!
        assertEquals(1, inn1.wickets)
    }

    @Test
    fun `legal ball counting over rollover and strike rotation`() {
        val setup = baseSetup(overs = 2)
        val deliveries = listOf(
            ball(1, batter = "Arjun", nonStriker = "Kabir", runs = 1), // strike -> Kabir
            ball(2, batter = "Kabir", nonStriker = "Arjun", runs = 4),
            ball(3, batter = "Kabir", nonStriker = "Arjun", runs = 0),
            ball(4, batter = "Kabir", nonStriker = "Arjun", runs = 6),
            ball(5, batter = "Kabir", nonStriker = "Arjun", runs = 0),
            ball(6, batter = "Kabir", nonStriker = "Arjun", runs = 0), // end of over 1 -> strike swaps to Arjun
        )
        val state = CricketScoringEngine.computeMatchState(setup, deliveries)
        val inn1 = state.innings1

        assertEquals(11, inn1.totalRuns)
        assertEquals(6, inn1.legalBalls)
        assertEquals("1.0", inn1.oversFormatted)
        assertEquals("Arjun", inn1.strikerName)
        assertEquals("Kabir", inn1.nonStrikerName)
        assertTrue(inn1.needsNextBowler)
    }

    @Test
    fun `custom local wide and no-ball rebowl and free hit rules`() {
        val customRules = MatchRules(
            wideRuns = 2,
            noBallRuns = 2,
            rebowlWide = false, // Village rule: wides count as legal ball
            rebowlNoBall = true,
            freeHitOnNoBall = true,
        )
        val setup = baseSetup(overs = 2, rules = customRules)
        val deliveries = listOf(
            ball(1, extraType = ExtraType.WIDE, extraRuns = 2), // legal when rebowlWide=false
            ball(2, runs = 4, extraType = ExtraType.NO_BALL, extraRuns = 2), // not legal -> triggers free hit
        )
        val state = CricketScoringEngine.computeMatchState(setup, deliveries)
        val inn1 = state.innings1

        assertEquals(8, inn1.totalRuns)
        assertEquals(1, inn1.legalBalls)
        assertEquals("0.1", inn1.oversFormatted)
        assertTrue(inn1.isFreeHitNext)
        assertEquals(2, inn1.extras.wides)
        assertEquals(2, inn1.extras.noBalls)
    }

    @Test
    fun `undo delivery recomputes state deterministically`() {
        val setup = baseSetup(overs = 2)
        val d1 = ball(1, runs = 6)
        val d2 = ball(2, wicket = WicketKind.BOWLED, undone = true) // undone wicket ball

        val state = CricketScoringEngine.computeMatchState(setup, listOf(d1, d2))
        assertEquals(6, state.innings1.totalRuns)
        assertEquals(0, state.innings1.wickets)
        assertEquals(1, state.innings1.legalBalls)
        assertFalse(state.innings1.needsNextBatter)
    }

    @Test
    fun `last man solo batting allows playing until final wicket falls`() {
        val setup = baseSetup(
            overs = 5,
            playersPerTeam = 3,
            rules = MatchRules(lastManBatting = true),
        )
        val deliveries = listOf(
            ball(1, batter = "A1", nonStriker = "A2", wicket = WicketKind.CAUGHT, dismissed = "A1"),
            ball(2, batter = "A3", nonStriker = "A2", wicket = WicketKind.BOWLED, dismissed = "A2"),
        )
        val state = CricketScoringEngine.computeMatchState(setup, deliveries)
        assertEquals(2, state.innings1.wickets)
        assertFalse(state.innings1.isCompleted)
        assertFalse(state.innings1.needsNextBatter)
        assertEquals("A3", state.innings1.strikerName)
        assertEquals("", state.innings1.nonStrikerName)

        // Third wicket ends innings
        val ended = CricketScoringEngine.computeMatchState(
            setup,
            deliveries + ball(3, batter = "A3", nonStriker = "", wicket = WicketKind.LBW, dismissed = "A3"),
        )
        assertTrue(ended.innings1.isCompleted)
        assertEquals(MatchStatus.INNINGS_BREAK, ended.status)
    }

    @Test
    fun `second innings chase completion calculates winner margin and player of match`() {
        val setup = baseSetup(overs = 1, playersPerTeam = 4)
        val inn1 = (1..6).map { seq ->
            ball(seq, innings = 1, batter = "Arjun", nonStriker = "Kabir", bowler = "Suman", runs = if (seq == 1) 6 else 1)
        } // 11/0 in 1.0 ov, target = 12
        val inn2 = listOf(
            ball(7, innings = 2, batter = "Dev", nonStriker = "Vikram", bowler = "Arjun", runs = 6),
            ball(8, innings = 2, batter = "Dev", nonStriker = "Vikram", bowler = "Arjun", runs = 6),
        ) // 12/0 -> won by 3 wickets

        val state = CricketScoringEngine.computeMatchState(setup, inn1 + inn2)
        assertEquals(MatchStatus.COMPLETED, state.status)
        assertEquals(12, state.targetRuns)
        assertEquals(0, state.runsNeeded)
        assertNotNull(state.resultSummary)
        assertEquals("Shibpur Strikers", state.resultSummary?.winnerTeamName)
        assertEquals("Shibpur Strikers won by 3 wickets", state.resultSummary?.resultText)
        assertNotNull(state.activePlayerOfMatch)
    }

    @Test
    fun `run out on odd runs keeps surviving batter at crossed end and replaces vacated end`() {
        val setup = baseSetup(overs = 2, playersPerTeam = 11)
        val d1 = ball(
            seq = 1,
            batter = "StrikerA",
            nonStriker = "NonStrikerB",
            bowler = "Bowler1",
            runs = 1,
            wicket = WicketKind.RUN_OUT,
            dismissed = "StrikerA",
        ).copy(manualStrikerAfter = "NewBatterC")

        // After 1 run, StrikerA rotated to non-striker end before being dismissed, so NonStrikerB moved to striker end!
        // Replacing dismissed StrikerA with NewBatterC should put NewBatterC at non-striker and keep NonStrikerB on strike.
        val state = CricketScoringEngine.computeMatchState(setup, listOf(d1))
        assertEquals("NonStrikerB", state.innings1.strikerName)
        assertEquals("NewBatterC", state.innings1.nonStrikerName)
    }

    @Test
    fun `custom ballsPerOver rolls overs correctly and calculates economy`() {
        val rules = MatchRules(ballsPerOver = 4)
        val setup = baseSetup(overs = 2, rules = rules)
        val deliveries = (1..4).map { seq ->
            ball(seq, batter = "Arjun", nonStriker = "Kabir", bowler = "Rohan", runs = if (seq == 1) 4 else 0)
        }
        val state = CricketScoringEngine.computeMatchState(setup, deliveries)
        assertEquals(4, state.innings1.legalBalls)
        assertEquals("1.0", state.innings1.oversFormatted)
        assertTrue(state.innings1.needsNextBowler)
        val bowler = state.innings1.bowlers.first { it.name == "Rohan" }
        assertEquals("1.0", bowler.oversFormatted)
        assertEquals(4.0, bowler.economy, 0.01)
    }

    @Test
    fun `getBowlerEligibility enforces maxOversPerBowler and consecutive over rule`() {
        val rules = MatchRules(maxOversPerBowler = 1)
        val setup = baseSetup(overs = 3, rules = rules)
        val deliveries = (1..6).map { seq ->
            ball(seq, batter = "Arjun", nonStriker = "Kabir", bowler = "Rohan", runs = 1)
        }
        val state = CricketScoringEngine.computeMatchState(setup, deliveries)
        val eligibility = CricketScoringEngine.getBowlerEligibility(
            innings = state.innings1,
            rules = rules,
            bowlingSquad = listOf("Rohan", "Sayan"),
        )
        val rohan = eligibility.first { it.bowlerName == "Rohan" }
        val sayan = eligibility.first { it.bowlerName == "Sayan" }
        assertTrue(rohan.reachedMaxOvers)
        assertFalse(rohan.isEligible)
        assertFalse(sayan.reachedMaxOvers)
        assertTrue(sayan.isEligible)
    }
}

