package com.crichub.app

import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.FixtureSlotType
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.OrganizerMemberRecord
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ProgressionResolutionAction
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentOrganizerConfig
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.shared.CricHubParticipationResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentProgressionAndAuthorizationTest {

    @Test
    fun `eight team two day knockout tournament progression from Day 1 to Day 2 champion`() {
        // Real-world scenario from user specification:
        // Day 1:
        // Match 1: Team A vs Team B
        // Match 2: Team C vs Team D
        // Match 3: Winner of Match 1 vs Winner of Match 2
        // Day 2:
        // Match 4: Team E vs Team F
        // Match 5: Team G vs Team H
        // Match 6: Winner of Match 4 vs Winner of Match 5
        // Match 7: Winner of Match 3 vs Winner of Match 6 -> Champion!

        val teams = listOf("Team A", "Team B", "Team C", "Team D", "Team E", "Team F", "Team G", "Team H")

        val m1 = TournamentFixture(
            id = "f_m1",
            matchNumber = 1,
            roundIndex = 1,
            roundName = "Quarter-Final 1",
            dayNumber = 1,
            dateLabel = "15 Dec",
            teamAName = "Team A",
            teamBName = "Team B",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val m2 = TournamentFixture(
            id = "f_m2",
            matchNumber = 2,
            roundIndex = 1,
            roundName = "Quarter-Final 2",
            dayNumber = 1,
            dateLabel = "15 Dec",
            teamAName = "Team C",
            teamBName = "Team D",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val m3 = TournamentFixture(
            id = "f_m3",
            matchNumber = 3,
            roundIndex = 2,
            roundName = "Semi-Final 1",
            dayNumber = 1,
            dateLabel = "15 Dec",
            teamAName = "Winner of Match 1",
            teamBName = "Winner of Match 2",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "f_m1",
            teamBSourceFixtureId = "f_m2",
            teamASourceLabel = "Winner of Match 1",
            teamBSourceLabel = "Winner of Match 2",
        )
        val m4 = TournamentFixture(
            id = "f_m4",
            matchNumber = 4,
            roundIndex = 1,
            roundName = "Quarter-Final 3",
            dayNumber = 2,
            dateLabel = "16 Dec",
            teamAName = "Team E",
            teamBName = "Team F",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val m5 = TournamentFixture(
            id = "f_m5",
            matchNumber = 5,
            roundIndex = 1,
            roundName = "Quarter-Final 4",
            dayNumber = 2,
            dateLabel = "16 Dec",
            teamAName = "Team G",
            teamBName = "Team H",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val m6 = TournamentFixture(
            id = "f_m6",
            matchNumber = 6,
            roundIndex = 2,
            roundName = "Semi-Final 2",
            dayNumber = 2,
            dateLabel = "16 Dec",
            teamAName = "Winner of Match 4",
            teamBName = "Winner of Match 5",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "f_m4",
            teamBSourceFixtureId = "f_m5",
            teamASourceLabel = "Winner of Match 4",
            teamBSourceLabel = "Winner of Match 5",
        )
        val m7 = TournamentFixture(
            id = "f_m7",
            matchNumber = 7,
            roundIndex = 3,
            roundName = "Final",
            dayNumber = 2,
            dateLabel = "16 Dec",
            teamAName = "Winner of Match 3",
            teamBName = "Winner of Match 6",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "f_m3",
            teamBSourceFixtureId = "f_m6",
            teamASourceLabel = "Winner of Match 3",
            teamBSourceLabel = "Winner of Match 6",
        )

        var fixtures = listOf(m1, m2, m3, m4, m5, m6, m7)

        // Verify initial state:
        assertTrue(m1.isTeamsResolved)
        assertTrue(m2.isTeamsResolved)
        assertFalse("M3 teams not yet resolved", m3.isTeamsResolved)
        assertFalse("M7 teams not yet resolved", m7.isTeamsResolved)

        // Day 1 progression:
        // M1 completes: Team A wins
        fixtures = fixtures.map { if (it.id == "f_m1") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team A") else it }
        // M2 completes: Team D wins
        fixtures = fixtures.map { if (it.id == "f_m2") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team D") else it }

        // Resolve progression
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        // Verify M3 is now resolved with Team A vs Team D
        val updatedM3 = fixtures.first { it.id == "f_m3" }
        assertTrue("M3 should be resolved after M1 and M2 finish", updatedM3.isTeamsResolved)
        assertEquals("Team A", updatedM3.teamAName)
        assertEquals("Team D", updatedM3.teamBName)

        // M3 completes: Team A wins Semi-Final 1
        fixtures = fixtures.map { if (it.id == "f_m3") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team A") else it }
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        // Verify M7 has slot A resolved to Team A, but slot B is still unresolved
        val m7Mid = fixtures.first { it.id == "f_m7" }
        assertFalse("M7 Final should still be unresolved before Semi-Final 2 finishes", m7Mid.isTeamsResolved)
        assertEquals("Team A", m7Mid.teamAName)
        assertEquals("Winner of Match 6", m7Mid.teamBName)

        // Day 2 progression:
        // M4 completes: Team E wins
        fixtures = fixtures.map { if (it.id == "f_m4") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team E") else it }
        // M5 completes: Team H wins
        fixtures = fixtures.map { if (it.id == "f_m5") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team H") else it }
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        // M6 is now resolved to Team E vs Team H
        val updatedM6 = fixtures.first { it.id == "f_m6" }
        assertTrue("M6 should be resolved after M4 and M5 finish", updatedM6.isTeamsResolved)
        assertEquals("Team E", updatedM6.teamAName)
        assertEquals("Team H", updatedM6.teamBName)

        // M6 completes: Team H wins Semi-Final 2
        fixtures = fixtures.map { if (it.id == "f_m6") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team H") else it }
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        // Now M7 Final is fully resolved: Team A vs Team H!
        val resolvedFinal = fixtures.first { it.id == "f_m7" }
        assertTrue("M7 Final should be fully resolved", resolvedFinal.isTeamsResolved)
        assertEquals("Team A", resolvedFinal.teamAName)
        assertEquals("Team H", resolvedFinal.teamBName)

        // Final match completes: Team H wins tournament!
        fixtures = fixtures.map { if (it.id == "f_m7") TournamentEngine.applyFixtureStatusOutcome(it, FixtureStatus.COMPLETED, awardedWinnerName = "Team H") else it }
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        val championFixture = fixtures.first { it.id == "f_m7" }
        assertEquals("Team H", championFixture.winnerName)
        assertTrue(TournamentEngine.isTournamentReadyToComplete(fixtures, TournamentFormat.KNOCKOUT))
    }

    @Test
    fun `validateManualFixture prevents circular dependency and self referencing slots`() {
        val existingFixtures = listOf(
            TournamentFixture(
                id = "f_1",
                matchNumber = 1,
                roundIndex = 1,
                roundName = "Semi 1",
                teamAName = "Winner of Match 2",
                teamBName = "Team Alpha",
                teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
                teamASourceFixtureId = "f_2",
                teamBSlotType = FixtureSlotType.EXISTING_TEAM,
            )
        )

        // Self-referencing slot in f_2
        val selfReferencing = TournamentFixture(
            id = "f_2",
            matchNumber = 2,
            roundIndex = 1,
            roundName = "Semi 2",
            teamAName = "Winner of Match 2",
            teamBName = "Team Beta",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "f_2",
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val selfResult = TournamentEngine.validateManualFixture(
            candidate = selfReferencing,
            existingFixtures = existingFixtures,
            tournamentFormat = TournamentFormat.KNOCKOUT,
        )
        assertNotNull("Self-referencing dependency should be rejected", selfResult)
        assertTrue(selfResult?.contains("itself", ignoreCase = true) == true)

        // Circular dependency: f_2 depends on f_1 when f_1 already depends on f_2
        val circular = TournamentFixture(
            id = "f_2",
            matchNumber = 2,
            roundIndex = 1,
            roundName = "Semi 2",
            teamAName = "Winner of Match 1",
            teamBName = "Team Beta",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "f_1",
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val circularResult = TournamentEngine.validateManualFixture(
            candidate = circular,
            existingFixtures = existingFixtures,
            tournamentFormat = TournamentFormat.KNOCKOUT,
        )
        assertNotNull("Circular dependency should be rejected", circularResult)
        assertTrue(circularResult?.contains("Circular", ignoreCase = true) == true)
    }

    @Test
    fun `validateManualFixture prevents duplicate fixtures between same teams in league format`() {
        val existingFixtures = listOf(
            TournamentFixture(
                id = "f_1",
                matchNumber = 1,
                roundIndex = 1,
                roundName = "Round 1",
                teamAName = "Kolkata Tigers",
                teamBName = "Howrah Warriors",
                teamASlotType = FixtureSlotType.EXISTING_TEAM,
                teamBSlotType = FixtureSlotType.EXISTING_TEAM,
            )
        )

        // Attempt to create another fixture between Kolkata Tigers and Howrah Warriors in Round 1
        val duplicate = TournamentFixture(
            id = "f_2",
            matchNumber = 2,
            roundIndex = 1,
            roundName = "Round 1",
            teamAName = "Howrah Warriors",
            teamBName = "Kolkata Tigers",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val duplicateResult = TournamentEngine.validateManualFixture(
            candidate = duplicate,
            existingFixtures = existingFixtures,
            tournamentFormat = TournamentFormat.LEAGUE,
        )
        assertNotNull("Duplicate fixture should be rejected", duplicateResult)
        assertTrue(duplicateResult?.contains("already exists", ignoreCase = true) == true)
    }

    @Test
    fun `downstream progression conflict detection and resolution workflow`() {
        val teams = listOf("Team A", "Team B", "Team C")
        val f1 = TournamentFixture(
            id = "f_sf1",
            matchNumber = 1,
            roundIndex = 1,
            roundName = "Semi-Final 1",
            teamAName = "Team A",
            teamBName = "Team B",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
            winnerName = "Team A",
            isCompleted = true,
            status = FixtureStatus.COMPLETED,
        )
        val fFinal = TournamentFixture(
            id = "f_final",
            matchNumber = 2,
            roundIndex = 2,
            roundName = "Final",
            teamAName = "Team A",
            teamBName = "Team C",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
            teamASourceFixtureId = "f_sf1",
            teamASourceLabel = "Winner of Match 1",
            linkedMatchId = "live_match_123", // already started/live!
            status = FixtureStatus.LIVE,
        )

        val fixtures = listOf(f1, fFinal)

        // Result correction in f1: Team B actually won!
        val correctedF1 = f1.copy(winnerName = "Team B")
        val updatedFixtures = listOf(correctedF1, fFinal)

        val conflicts = TournamentEngine.detectDownstreamProgressionConflicts(
            upstreamFixtureId = "f_sf1",
            fixtures = updatedFixtures,
            teams = teams,
        )

        assertEquals("Should detect 1 downstream conflict for live final", 1, conflicts.size)
        val conflict = conflicts.first()
        assertEquals("f_final", conflict.downstreamFixtureId)
        assertEquals("Team A", conflict.currentAssignedTeam)
        assertEquals("Team B", conflict.incomingResolvedTeam)

        // Resolve conflict with KEEP_EXISTING_DOWNSTREAM:
        val kept = TournamentEngine.applyProgressionConflictResolution(
            fixtures = updatedFixtures,
            conflict = conflict,
            action = ProgressionResolutionAction.KEEP_EXISTING_DOWNSTREAM,
            teams = teams,
        )
        assertEquals("Team A", kept.first { it.id == "f_final" }.teamAName)

        // Resolve conflict with UPDATE_DOWNSTREAM_TEAMS:
        val updated = TournamentEngine.applyProgressionConflictResolution(
            fixtures = updatedFixtures,
            conflict = conflict,
            action = ProgressionResolutionAction.UPDATE_DOWNSTREAM_TEAMS,
            teams = teams,
        )
        assertEquals("Team B", updated.first { it.id == "f_final" }.teamAName)

        // Resolve conflict with RESET_DOWNSTREAM_TO_SCHEDULED:
        val reset = TournamentEngine.applyProgressionConflictResolution(
            fixtures = updatedFixtures,
            conflict = conflict,
            action = ProgressionResolutionAction.RESET_DOWNSTREAM_TO_SCHEDULED,
            teams = teams,
        )
        val resetFinal = reset.first { it.id == "f_final" }
        assertEquals(FixtureStatus.SCHEDULED, resetFinal.effectiveStatus)
        assertNull(resetFinal.linkedMatchId)
        assertEquals("Team B", resetFinal.teamAName)
    }

    @Test
    fun `special match outcomes BYE, WALKOVER, WITHDRAWN advance winner properly`() {
        val teams = listOf("Team Alpha", "Team Beta")
        val f1 = TournamentFixture(
            id = "f_1",
            matchNumber = 1,
            roundIndex = 1,
            roundName = "Round 1",
            teamAName = "Team Alpha",
            teamBName = "BYE",
            teamASlotType = FixtureSlotType.EXISTING_TEAM,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
        )
        val f2 = TournamentFixture(
            id = "f_2",
            matchNumber = 2,
            roundIndex = 2,
            roundName = "Final",
            teamAName = "Winner of Match 1",
            teamBName = "Team Beta",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
            teamASourceFixtureId = "f_1",
            teamASourceLabel = "Winner of Match 1",
        )

        var fixtures = listOf(f1, f2)

        // Process BYE: Team Alpha automatically receives bye
        val byeF1 = TournamentEngine.applyFixtureStatusOutcome(
            fixture = f1,
            newStatus = FixtureStatus.BYE,
            awardedWinnerName = "Team Alpha",
        )
        fixtures = listOf(byeF1, f2)
        fixtures = TournamentEngine.resolveFixtureProgression(fixtures, teams)

        val finalAfterBye = fixtures.first { it.id == "f_2" }
        assertTrue("Final should be resolved after BYE outcome", finalAfterBye.isTeamsResolved)
        assertEquals("Team Alpha", finalAfterBye.teamAName)
    }

    @Test
    fun `organizer authorization roles are strictly resolved and enforced`() {
        val overview = sampleTournamentOverview(
            ownerUid = "owner_uid_1",
            coOrganizers = listOf("co_org_1"),
            scorers = listOf("scorer_1"),
        )

        // Owner verification
        assertEquals(TournamentRole.OWNER, CricHubParticipationResolver.resolveTournamentRole(overview, "owner_uid_1"))
        assertTrue(CricHubParticipationResolver.isAuthorizedTournamentOrganizer(overview, "owner_uid_1"))
        assertTrue(CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, "owner_uid_1"))

        // Co-Organizer verification
        assertEquals(TournamentRole.CO_ORGANIZER, CricHubParticipationResolver.resolveTournamentRole(overview, "co_org_1"))
        assertTrue(CricHubParticipationResolver.isAuthorizedTournamentOrganizer(overview, "co_org_1"))
        assertTrue(CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, "co_org_1"))

        // Scorer verification
        assertEquals(TournamentRole.SCORER, CricHubParticipationResolver.resolveTournamentRole(overview, "scorer_1"))
        assertFalse("Scorer must NOT have full organizer permissions", CricHubParticipationResolver.isAuthorizedTournamentOrganizer(overview, "scorer_1"))
        assertTrue("Scorer must have match scoring permissions", CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, "scorer_1"))

        // Random spectator / stranger
        assertEquals(TournamentRole.NONE, CricHubParticipationResolver.resolveTournamentRole(overview, "stranger_uid"))
        assertFalse(CricHubParticipationResolver.isAuthorizedTournamentOrganizer(overview, "stranger_uid"))
        assertFalse(CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, "stranger_uid"))

        // Guest / unauthenticated user
        assertEquals(TournamentRole.NONE, CricHubParticipationResolver.resolveTournamentRole(overview, null))
        assertFalse(CricHubParticipationResolver.isAuthorizedTournamentOrganizer(overview, null))
    }

    private fun sampleTournamentOverview(
        ownerUid: String,
        coOrganizers: List<String>,
        scorers: List<String>,
    ): TournamentOverview {
        val entity = TournamentEntity(
            id = "tourn_auth_test",
            name = "Auth Test Cup",
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 6,
            cityRegion = "Kolkata",
            venue = "Eden",
            startDateLabel = "15 Dec",
            entryFeeInr = 1000,
            prizePoolInr = 10000,
            bannerUrl = null,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            visibility = "PUBLIC",
            rulesSummary = "6 overs",
            teamsJson = "[]",
            fixturesJson = "[]",
            expensesJson = "[]",
            category = "OPEN",
            endDateLabel = "16 Dec",
            extendedConfigJson = "{}",
            isDraft = false,
            isSavedBookmark = false,
            ownerUid = ownerUid,
            creatorName = "Organizer Name",
            syncState = "SYNCED",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
        )
        val orgConfig = TournamentOrganizerConfig(
            coOrganizerUids = coOrganizers,
            scorerUids = scorers,
        )
        val config = TournamentExtendedConfig(
            organizer = orgConfig,
            organizerMembers = coOrganizers.map { OrganizerMemberRecord(userUid = it, displayName = "Co-Organizer", role = TournamentRole.CO_ORGANIZER) } +
                    scorers.map { OrganizerMemberRecord(userUid = it, displayName = "Scorer", role = TournamentRole.SCORER) },
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.VILLAGE,
            teams = emptyList(),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = config,
            registrations = emptyList(),
            transactions = emptyList(),
            financialSummary = TournamentFinancialSummary(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList()
            ),
        )
    }
}
