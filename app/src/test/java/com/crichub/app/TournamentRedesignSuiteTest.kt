package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.FixtureSchedulingMethod
import com.crichub.app.domain.scoring.FixtureSlotType
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.ProgressionResolutionAction
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TeamAttendanceRecord
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.feature.tournaments.PublicTournamentDetailScreen
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.feature.tournaments.computeBracketGraph
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentRedesignSuiteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildRegistrations(count: Int, status: RegistrationStatus = RegistrationStatus.CONFIRMED): List<TournamentRegistration> =
        (1..count).map { idx ->
            TournamentRegistration(
                id = "reg-$idx",
                teamName = "Team $idx",
                captainName = "Captain $idx",
                captainMobile = "98000000${10 + idx}",
                status = status,
                agreedFeeInr = 2500,
            )
        }

    private fun buildOverview(
        fixtures: List<TournamentFixture> = emptyList(),
        registrations: List<TournamentRegistration> = emptyList(),
        transactions: List<TournamentTransaction> = emptyList(),
        attendanceRecords: List<TeamAttendanceRecord> = emptyList(),
        fixtureConfig: TournamentFixtureConfig = TournamentFixtureConfig(),
        maxTeams: Int = 8,
        fixturesPublished: Boolean = true,
        status: TournamentStatus = TournamentStatus.ONGOING,
    ): TournamentOverview {
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 2500,
            registrations = registrations,
            transactions = transactions,
            maxTeams = maxTeams,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-REDESIGN-1",
                name = "Midnapore Premier Cup",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 8,
                cityRegion = "Midnapore",
                venue = "Town Club Ground",
                startDateLabel = "20 Dec 2026",
                entryFeeInr = 2500,
                prizePoolInr = 30000,
                bannerUrl = null,
                status = status.name,
                visibility = "PUBLIC",
                rulesSummary = "8 overs knockouts",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
            ),
            config = TournamentExtendedConfig(
                maxTeams = maxTeams,
                fixturesPublished = fixturesPublished,
                fixtureConfig = fixtureConfig,
                attendanceRecords = attendanceRecords,
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = status,
            category = TournamentCategory.VILLAGE,
            teams = registrations.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName },
            fixtures = fixtures,
            expenses = emptyList(),
            registrations = registrations,
            transactions = transactions,
            financialSummary = summary,
        )
    }

    private fun buildSetupPendingMatch(matchId: String, teamA: String, teamB: String): MatchOverview {
        val setup = MatchSetup(
            matchId = matchId,
            title = "$teamA vs $teamB",
            matchType = MatchType.TOURNAMENT,
            ballType = BallType.TENNIS_HARD,
            overs = 8,
            playersPerTeam = 7,
            teamAName = teamA,
            teamBName = teamB,
            battingFirstTeam = teamA,
            tournamentId = "TOUR-REDESIGN-1",
        )
        val scoreState = CricketScoringEngine.computeMatchState(
            setup = setup,
            deliveries = emptyList(),
            persistedStatus = MatchStatus.SCHEDULED,
        )
        val entity = MatchEntity(
            id = matchId,
            title = setup.title,
            matchType = MatchType.TOURNAMENT.name,
            ballType = BallType.TENNIS_HARD.name,
            overs = 8,
            playersPerTeam = 7,
            venue = "Town Club Ground",
            scheduledTimeLabel = "08:00 AM",
            bannerUrl = null,
            teamAName = teamA,
            teamBName = teamB,
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = "",
            tossDecision = "",
            battingFirstTeam = teamA,
            tournamentId = "TOUR-REDESIGN-1",
            status = MatchStatus.SCHEDULED.name,
            visibility = "PUBLIC",
            rulesJson = "{}",
            setupCompleted = false,
        )
        return MatchOverview(entity = entity, scoreState = scoreState)
    }

    // 1. 0-team bracket creation (Decoupled registration & fixtures)
    @Test
    fun `create 8-team knockout bracket before any teams register`() {
        val config = TournamentFixtureConfig(
            template = FixtureTemplate.CLASSIC_KNOCKOUT,
            expectedTeamCount = 8,
            daysCount = 1,
            schedulingMethod = FixtureSchedulingMethod.STANDARD_ROUND_WISE,
            autoPopulateFromConfirmed = false,
        )
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = config,
            registrations = emptyList(),
            oversQuota = 8,
            defaultVenue = "Town Ground",
            autoAssignTeams = false,
        )

        assertEquals(7, fixtures.size)
        val round1 = fixtures.filter { it.roundIndex == 0 }
        assertEquals(4, round1.size)
        round1.forEach { fx ->
            assertFalse(fx.isTeamsResolved)
            assertFalse(fx.isStartable)
            assertTrue(TournamentFixture.isSlotPlaceholderName(fx.teamAName))
            assertTrue(TournamentFixture.isSlotPlaceholderName(fx.teamBName))
        }
        assertTrue(fixtures.all { it.dayNumber == 1 })
    }

    // 2. Scenario A — Single-day 8-team knockout & auto-advancement
    @Test
    fun `scenario A single-day 8-team knockout wires dependencies and auto-advances winners`() {
        val regs = buildRegistrations(8)
        val config = TournamentFixtureConfig(
            template = FixtureTemplate.CLASSIC_KNOCKOUT,
            expectedTeamCount = 8,
            daysCount = 1,
            schedulingMethod = FixtureSchedulingMethod.STANDARD_ROUND_WISE,
            autoPopulateFromConfirmed = true,
        )
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = config,
            registrations = regs,
            oversQuota = 8,
            defaultVenue = "Town Ground",
            teamAssignmentMode = TeamAssignmentMode.AUTO_SEEDED,
            autoAssignTeams = true,
        )

        assertEquals(7, fixtures.size)
        assertTrue(fixtures.all { it.dayNumber == 1 })

        val m1 = fixtures.first { it.matchNumber == 1 }
        val m2 = fixtures.first { it.matchNumber == 2 }
        val m5 = fixtures.first { it.teamASourceFixtureId == m1.id || it.teamBSourceFixtureId == m1.id }
        val m7 = fixtures.first { it.roundName.equals("Final", ignoreCase = true) }

        assertNotNull(m5.teamASourceFixtureId)
        assertNotNull(m5.teamBSourceFixtureId)
        assertTrue(setOf(m5.teamASourceFixtureId, m5.teamBSourceFixtureId) == setOf(m1.id, m2.id))
        assertTrue(m7.teamASourceFixtureId != null && m7.teamBSourceFixtureId != null)

        // Complete M1 and verify Team 1 auto-advances into M5
        val completed = fixtures.map { fx ->
            if (fx.id == m1.id) {
                fx.copy(isCompleted = true, status = FixtureStatus.COMPLETED, winnerName = fx.teamAName)
            } else fx
        }
        val propagated = TournamentEngine.resolveFixtureProgression(
            fixtures = completed,
            teams = regs.map { it.teamName },
            registrations = regs,
        )
        val updatedM5 = propagated.first { it.id == m5.id }
        assertEquals(m1.teamAName, updatedM5.teamAName)
        assertTrue(TournamentFixture.isSlotPlaceholderName(updatedM5.teamBName))
    }

    // 3. Scenario B — Two-day & three-day Day-wise knockout dependency scheduling
    @Test
    fun `scenario B two-day 8-team knockout puts 3 matches on Day 1 producing finalist and 4 on Day 2`() {
        val config = TournamentFixtureConfig(
            template = FixtureTemplate.DAY_WISE_KNOCKOUT,
            expectedTeamCount = 8,
            daysCount = 2,
            qualifiersPerDay = 1,
            finalMatchDay = 2,
            schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION,
        )
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = config,
            registrations = emptyList(),
            oversQuota = 8,
            defaultVenue = "Town Ground",
            autoAssignTeams = false,
        )

        assertEquals(7, fixtures.size)
        val day1 = fixtures.filter { it.dayNumber == 1 }
        val day2 = fixtures.filter { it.dayNumber == 2 }
        assertEquals(3, day1.size)
        assertEquals(4, day2.size)

        // Day 1 qualifier feeds directly into Grand Final on Day 2
        val grandFinal = day2.first { it.roundName.equals("Final", ignoreCase = true) }
        val day1Final = day1.maxBy { it.matchNumber }
        assertTrue(
            grandFinal.teamASourceFixtureId == day1Final.id ||
                grandFinal.teamBSourceFixtureId == day1Final.id,
        )
        assertEquals(2, grandFinal.dayNumber)
        // Feeder depth constraint: graph lays out left-to-right cleanly
        val graph = computeBracketGraph(fixtures)
        assertEquals(7, graph.nodes.size)
        assertEquals(6, graph.edges.size)
        graph.edges.forEach { edge ->
            assertTrue(edge.startXDp < edge.endXDp)
        }
    }

    @Test
    fun `three-day 12-team day-wise knockout generates valid DAG across 3 days with N-1 played matches`() {
        val config = TournamentFixtureConfig(
            template = FixtureTemplate.DAY_WISE_KNOCKOUT,
            expectedTeamCount = 12,
            daysCount = 3,
            qualifiersPerDay = 1,
            finalMatchDay = 3,
            schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION,
        )
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = config,
            registrations = buildRegistrations(12),
            oversQuota = 8,
            defaultVenue = "Ground A",
            teamAssignmentMode = TeamAssignmentMode.AUTO_SEEDED,
            autoAssignTeams = true,
        )

        assertEquals(11, fixtures.size) // strictly N - 1 played matches
        assertTrue(fixtures.any { it.dayNumber == 1 })
        assertTrue(fixtures.any { it.dayNumber == 2 })
        val day3 = fixtures.filter { it.dayNumber == 3 }
        assertTrue(day3.any { it.roundName.equals("Final", ignoreCase = true) })
    }

    // 4. Arbitrary team counts (4..16) & all templates
    @Test
    fun `standard knockout supports arbitrary team counts 4 to 16 with N-1 played matches and League templates`() {
        listOf(4, 5, 6, 7, 8, 9, 10, 11, 12, 16).forEach { count ->
            val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
                config = TournamentFixtureConfig(
                    template = FixtureTemplate.CLASSIC_KNOCKOUT,
                    expectedTeamCount = count,
                    daysCount = 1,
                ),
                registrations = buildRegistrations(count),
                oversQuota = 6,
                defaultVenue = "Stadium",
                autoAssignTeams = true,
            )
            assertEquals("Expected ${count - 1} matches for $count teams", count - 1, fixtures.size)
            val graph = computeBracketGraph(fixtures)
            assertEquals(count - 1, graph.nodes.size)
        }

        // League 4 teams = 6 round-robin fixtures
        val leagueFx = FlexibleFixtureEngine.generateTemplateFixtures(
            config = TournamentFixtureConfig(
                template = FixtureTemplate.LEAGUE,
                expectedTeamCount = 4,
                daysCount = 2,
            ),
            registrations = buildRegistrations(4),
            oversQuota = 8,
            defaultVenue = "Ground 1",
            autoAssignTeams = true,
        )
        assertEquals(6, leagueFx.size)

        // League + Knockout 6 teams generates group/league + semi/final knockout matches
        val hybridFx = FlexibleFixtureEngine.generateTemplateFixtures(
            config = TournamentFixtureConfig(
                template = FixtureTemplate.LEAGUE_KNOCKOUT,
                expectedTeamCount = 6,
                daysCount = 2,
                finalMatchDay = 2,
            ),
            registrations = buildRegistrations(6),
            oversQuota = 8,
            defaultVenue = "Ground 1",
            autoAssignTeams = true,
        )
        assertTrue(hybridFx.size > 6)
        assertTrue(hybridFx.any { it.roundName.equals("Final", ignoreCase = true) })
    }

    // 5. Lock-preserving auto-population
    @Test
    fun `auto-populate preserves manually locked slots and fills remaining open slots without duplicates`() {
        val regs = buildRegistrations(4)
        val generated = FlexibleFixtureEngine.generateTemplateFixtures(
            config = TournamentFixtureConfig(template = FixtureTemplate.CLASSIC_KNOCKOUT, expectedTeamCount = 4),
            registrations = emptyList(),
            oversQuota = 6,
            defaultVenue = "Ground",
            autoAssignTeams = false,
        )
        // Lock Team 4 manually into Match 1 Slot A
        val withManualLock = generated.map { fx ->
            if (fx.matchNumber == 1) {
                fx.copy(teamAName = "Team 4", teamARegId = "reg-4", slotALocked = true)
            } else fx
        }
        val populated = FlexibleFixtureEngine.populateFixturesWithTeams(
            fixtures = withManualLock,
            candidateRegistrations = regs,
            mode = TeamAssignmentMode.AUTO_SEEDED,
            overwriteUnlockedOnly = true,
        )
        val m1 = populated.first { it.matchNumber == 1 }
        val m2 = populated.first { it.matchNumber == 2 }
        assertEquals("Team 4", m1.teamAName)
        assertTrue(m1.slotALocked)
        assertNotEquals(m1.teamAName, m1.teamBName)
        assertNotEquals(m2.teamAName, m2.teamBName)
        val round1Teams = listOf(m1.teamAName, m1.teamBName, m2.teamAName, m2.teamBName)
        assertEquals(4, round1Teams.distinct().size)
    }

    // 6. Setup-in-progress vs Live separation
    @Test
    fun `resolvedDisplayStatus distinguishes SETUP_IN_PROGRESS from LIVE`() {
        val fx = TournamentFixture(
            id = "fx-setup",
            matchNumber = 1,
            roundName = "Match 1",
            teamAName = "Team 1",
            teamBName = "Team 2",
            linkedMatchId = "m-1",
            isCompleted = false,
        )
        assertEquals(FixtureStatus.SETUP_IN_PROGRESS, fx.resolvedDisplayStatus(setupCompleted = false))
        assertEquals(FixtureStatus.LIVE, fx.resolvedDisplayStatus(setupCompleted = true))
    }

    // 7 & 8. Attendance, Missing Teams, Second Chance Re-entry & Finance isolation
    @Test
    fun `scenario C missing team second-chance re-entry preserves defeat, prevents duplicates, and isolates re-entry finance`() {
        val regs = buildRegistrations(8).toMutableList()
        val waitlistReg = TournamentRegistration(
            id = "reg-wait-9",
            teamName = "Waitlist Warriors",
            captainName = "Waitlist Cap",
            status = RegistrationStatus.WAITLISTED,
            agreedFeeInr = 2500,
        )
        val allRegs = regs + waitlistReg

        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = TournamentFixtureConfig(
                template = FixtureTemplate.DAY_WISE_KNOCKOUT,
                expectedTeamCount = 8,
                daysCount = 2,
                allowTeamReentry = true,
                maxReentriesPerTeam = 1,
                schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION,
            ),
            registrations = allRegs,
            oversQuota = 8,
            defaultVenue = "Ground A",
            teamAssignmentMode = TeamAssignmentMode.AUTO_SEEDED,
            autoAssignTeams = true,
        )
        val m1 = fixtures.first { it.matchNumber == 1 } // Team 1 vs Team 2 on Day 1
        val afterM1 = fixtures.map { fx ->
            if (fx.id == m1.id) {
                fx.copy(isCompleted = true, status = FixtureStatus.COMPLETED, winnerName = m1.teamAName, resultSummary = "${m1.teamAName} won")
            } else fx
        }
        val m4 = afterM1.first { it.matchNumber == 4 } // On Day 2: Team 7 vs Team 8
        val team8Name = m4.teamBName
        val team8Reg = allRegs.first { it.teamName == team8Name }

        // Mark Team 8 NOT_ARRIVED on Day 2 — does not delete team or affect M1
        val attendance = listOf(TeamAttendanceRecord(teamRegId = team8Reg.id, dayNumber = m4.dayNumber, status = AttendanceStatus.NOT_ARRIVED))
        val affected = FlexibleFixtureEngine.findAffectedFixturesForTeam(afterM1, team8Reg.id, team8Reg.teamName, m4.dayNumber)
        assertEquals(listOf(m4.id), affected.map { it.id })

        // Find eligible re-entry candidates for M4 -> Team 2 (loser of M1) must appear
        val candidates = FlexibleFixtureEngine.findEligibleReentryCandidates(
            fixtures = afterM1,
            registrations = allRegs,
            reentryEvents = emptyList(),
            attendanceRecords = attendance,
            targetFixtureId = m4.id,
            allowReentry = true,
            maxReentriesPerTeam = 1,
        )
        val team2Candidate = candidates.firstOrNull { it.registration.teamName == m1.teamBName }
        assertNotNull("Eliminated Team 2 should be eligible for Second Chance in M4", team2Candidate)

        // Apply Second Chance re-entry to M4 Slot B
        val res = FlexibleFixtureEngine.applyMissingTeamResolution(
            fixtures = afterM1,
            registrations = allRegs,
            reentryEvents = emptyList(),
            targetFixtureId = m4.id,
            vacantSlot = "B",
            action = VacantSlotResolutionAction.ALLOW_REENTRY,
            reentryCandidate = team2Candidate,
            reason = "Team 8 did not arrive at ground",
        ).getOrThrow()

        val updatedM4 = res.updatedFixtures.first { it.id == m4.id }
        val untouchedM1 = res.updatedFixtures.first { it.id == m1.id }
        assertEquals(m1.teamBName, updatedM4.teamBName) // Team 2 now faces Team 7 in M4
        assertEquals(m1.teamAName, untouchedM1.winnerName) // M1 defeat preserved
        assertEquals(allRegs.size, res.updatedRegistrations.size) // No duplicate registration profile
        assertEquals(1, res.updatedReentryEvents.size)
        assertEquals(m4.id, res.updatedReentryEvents.first().assignedToFixtureId)

        // Team 2 cannot re-enter again when maxReentriesPerTeam = 1 or face itself
        val candidatesAfterUse = FlexibleFixtureEngine.findEligibleReentryCandidates(
            fixtures = res.updatedFixtures,
            registrations = res.updatedRegistrations,
            reentryEvents = res.updatedReentryEvents,
            attendanceRecords = attendance,
            targetFixtureId = m4.id,
            allowReentry = true,
            maxReentriesPerTeam = 1,
        )
        assertTrue(candidatesAfterUse.none { it.registration.id == team2Candidate!!.registration.id })

        // Finance: explicit REENTRY_FEE + SECURITY_DEPOSIT isolated cleanly from surplus
        val txs = listOf(
            TournamentTransaction(
                id = "tx-entry",
                kind = TransactionKind.ENTRY_PAYMENT,
                amountInr = 2500,
                teamRegId = "reg-1",
                method = PaymentMethod.UPI,
            ),
            TournamentTransaction(
                id = "tx-reentry",
                kind = TransactionKind.REENTRY_FEE,
                amountInr = 1000,
                teamRegId = team2Candidate!!.registration.id,
                method = PaymentMethod.CASH,
            ),
            TournamentTransaction(
                id = "tx-dep",
                kind = TransactionKind.SECURITY_DEPOSIT,
                amountInr = 3000,
                teamRegId = "reg-1",
                method = PaymentMethod.CASH,
            ),
        )
        val finSummary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 2500,
            registrations = allRegs,
            transactions = txs,
            maxTeams = 8,
        )
        assertEquals(2500, finSummary.totalCollectedInr)
        assertEquals(1000, finSummary.reentryFeesCollectedInr)
        assertEquals(3000, finSummary.securityDepositsHeldInr)
        // Refundable security deposit is held separately and does not inflate money-in-hand or surplus
        assertEquals(3500, finSummary.availableCashBalanceInr)
        assertEquals(3500, finSummary.actualIncomeReceivedInr)
        assertEquals(21000, finSummary.projectedSurplusDeficitInr)

        // Waitlist promotion & Walkover verification on separate match
        val m3 = afterM1.first { it.matchNumber == 3 }
        val waitlistRes = FlexibleFixtureEngine.applyMissingTeamResolution(
            fixtures = res.updatedFixtures,
            registrations = res.updatedRegistrations,
            reentryEvents = res.updatedReentryEvents,
            targetFixtureId = m3.id,
            vacantSlot = "B",
            action = VacantSlotResolutionAction.PROMOTE_WAITLIST,
            waitlistedRegId = waitlistReg.id,
            reason = "Promoting waitlisted squad",
        ).getOrThrow()
        assertEquals(waitlistReg.teamName, waitlistRes.updatedFixtures.first { it.id == m3.id }.teamBName)
        assertEquals(
            RegistrationStatus.CONFIRMED,
            waitlistRes.updatedRegistrations.first { it.id == waitlistReg.id }.status,
        )

        val walkoverRes = FlexibleFixtureEngine.applyMissingTeamResolution(
            fixtures = waitlistRes.updatedFixtures,
            registrations = waitlistRes.updatedRegistrations,
            reentryEvents = waitlistRes.updatedReentryEvents,
            targetFixtureId = m3.id,
            vacantSlot = "B",
            action = VacantSlotResolutionAction.RECORD_WALKOVER,
            reason = "Opponent forfeit",
        ).getOrThrow()
        assertEquals(FixtureStatus.WALKOVER, walkoverRes.updatedFixtures.first { it.id == m3.id }.status)
    }

    // 9. Safe Restructure & Downstream Result Conflict Detection
    @Test
    fun `downstream progression conflict detection catches already-started dependent fixture`() {
        val m1 = TournamentFixture(
            id = "m1",
            matchNumber = 1,
            roundName = "Semi-Final 1",
            teamAName = "Team 1",
            teamBName = "Team 2",
            isCompleted = true,
            status = FixtureStatus.COMPLETED,
            winnerName = "Team 1",
        )
        val m2 = TournamentFixture(
            id = "m2",
            matchNumber = 2,
            roundName = "Final",
            teamAName = "Team 2", // mismatch with current M1 winner ("Team 1")
            teamBName = "Team 3",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "m1",
            teamASourceLabel = "Winner of M1",
            linkedMatchId = "started-match-2",
        )
        val conflicts = TournamentEngine.detectDownstreamProgressionConflicts(
            upstreamFixtureId = "m1",
            fixtures = listOf(m1, m2),
            teams = listOf("Team 1", "Team 2", "Team 3"),
        )
        assertEquals(1, conflicts.size)
        assertEquals("Team 1", conflicts.first().incomingResolvedTeam)
        assertEquals("Team 2", conflicts.first().currentAssignedTeam)

        val resolved = TournamentEngine.applyProgressionConflictResolution(
            fixtures = listOf(m1, m2),
            conflict = conflicts.first(),
            action = ProgressionResolutionAction.UPDATE_DOWNSTREAM_TEAMS,
            teams = listOf("Team 1", "Team 2", "Team 3"),
        )
        assertEquals("Team 1", resolved.first { it.id == "m2" }.teamAName)
    }

    // 10. UI & Theme Tests: Organizer Fixtures Bracket Canvas, Dark Theme, Public View
    @Test
    fun `fixtures tab toggles Bracket canvas, shows clean action labels without Auto, and respects dark theme`() {
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = TournamentFixtureConfig(
                template = FixtureTemplate.DAY_WISE_KNOCKOUT,
                expectedTeamCount = 8,
                daysCount = 2,
                schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION,
            ),
            registrations = emptyList(),
            oversQuota = 8,
            defaultVenue = "Town Club Ground",
            autoAssignTeams = false,
        )
        val overview = buildOverview(
            fixtures = fixtures,
            registrations = buildRegistrations(4),
            fixtureConfig = TournamentFixtureConfig(
                template = FixtureTemplate.DAY_WISE_KNOCKOUT,
                expectedTeamCount = 8,
                daysCount = 2,
            ),
        )

        composeRule.setContent {
            CricHubTheme(darkTheme = true) {
                TournamentOrganizerDashboardScreen(
                    overview = overview,
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "FIXTURES",
                    onOpenPublicPage = {},
                    onEditDetails = {},
                    onOpenPosterStudio = {},
                    onAddTeam = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onUpdateRegistrationStatus = { _, _, _ -> Result.success(Unit) },
                    onProcessRemoteRequest = { _, _, _ -> Result.success(Unit) },
                    onUpdateTeamSquad = { _, _ -> },
                    onRecordTransaction = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onReverseTransaction = { Result.success(Unit) },
                    onGenerateFixtures = { _, _, _, _, _ -> Result.success(emptyList()) },
                    onSaveFixture = { _, _ -> },
                    onSetFixturesPublished = {},
                    onDeleteFixture = {},
                    onStartFixtureMatch = { _, _, _ -> "" },
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Confirm top tab label is FIXTURES, single compact toolbar uses icon-only secondary controls, Bracket is default
        composeRule.onNodeWithText("FIXTURES").assertIsDisplayed()
        composeRule.onNodeWithTag("fixtures_toolbar").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_auto_assign_button").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_fixture_settings_button").assertIsDisplayed()
        composeRule.onAllNodesWithTag("open_configure_fixtures_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("open_assign_teams_button").assertCountEquals(0)
        composeRule.onAllNodesWithText("Auto").assertCountEquals(0)
        composeRule.onNodeWithTag("tournament_bracket_container").assertIsDisplayed()

        // Toggle Schedule view and back to interactive Bracket Canvas
        composeRule.onNodeWithTag("view_mode_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Day 1 · Day 1").assertCountEquals(0)
        composeRule.onNodeWithTag("view_mode_bracket").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tournament_bracket_container").assertIsDisplayed()
    }

    @Test
    fun `public fixtures view supports Bracket switcher, separates Setup from Live, and hides private data`() {
        val fixtures = listOf(
            TournamentFixture(
                id = "pub-fx-setup",
                matchNumber = 1,
                roundName = "Day 1 · Quarter Final",
                dayNumber = 1,
                teamAName = "Team 1",
                teamBName = "Team 2",
                linkedMatchId = "m-setup",
                isCompleted = false,
            ),
            TournamentFixture(
                id = "pub-fx-final",
                matchNumber = 2,
                roundName = "Final",
                dayNumber = 2,
                teamAName = "Winner of M1",
                teamBName = "Team 3",
                teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
                teamASourceFixtureId = "pub-fx-setup",
                teamASourceLabel = "Winner of M1",
            ),
        )
        val regs = buildRegistrations(4)
        val attendance = listOf(TeamAttendanceRecord(teamRegId = "reg-1", dayNumber = 1, status = AttendanceStatus.NOT_ARRIVED, note = "Private organizer note"))
        val overview = buildOverview(
            fixtures = fixtures,
            registrations = regs,
            attendanceRecords = attendance,
            fixturesPublished = true,
        )
        val setupMatch = buildSetupPendingMatch("m-setup", "Team 1", "Team 2")

        composeRule.setContent {
            CricHubTheme {
                PublicTournamentDetailScreen(
                    overview = overview,
                    linkedMatches = listOf(setupMatch),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    isBookmarked = false,
                    initialSection = "FIXTURES",
                    onToggleBookmark = {},
                    onSubmitParticipationRequest = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onOpenSpectator = {},
                    onOpenMatchResult = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Match setup in progress is clearly labeled SETUP, never LIVE
        composeRule.onNodeWithText("SETUP").assertIsDisplayed()
        composeRule.onAllNodesWithText("LIVE").assertCountEquals(0)
        // Private organizer notes & finance are never shown publicly
        composeRule.onAllNodesWithText("Private organizer note").assertCountEquals(0)
        composeRule.onAllNodesWithText("Money in hand").assertCountEquals(0)

        // Bracket switcher displays public read-only bracket
        composeRule.onNodeWithTag("public_fixtures_mode_bracket").performClick()
        composeRule.onNodeWithTag("tournament_bracket_container").assertIsDisplayed()
    }
}
