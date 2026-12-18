package com.crichub.app

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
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
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class TournamentSchedulePlannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildOverview(
        fixtures: List<TournamentFixture> = emptyList(),
        linkedMatches: List<MatchOverview> = emptyList(),
        fixturesPublished: Boolean = false,
        startDateLabel: String = "20 Dec 2026",
        endDateLabel: String = "21 Dec 2026",
        daysCount: Int = 2,
    ): TournamentOverview {
        val regs = (1..4).map { idx ->
            TournamentRegistration(
                id = "reg-$idx",
                teamName = "Team $idx",
                captainName = "Captain $idx",
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = 2000,
            )
        }
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 2000,
            registrations = regs,
            transactions = emptyList(),
            maxTeams = 8,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-PLANNER-1",
                name = "Garbeta Premier League",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 8,
                cityRegion = "Garbeta",
                venue = "Garbeta Ground",
                startDateLabel = startDateLabel,
                endDateLabel = endDateLabel,
                entryFeeInr = 2000,
                prizePoolInr = 15000,
                bannerUrl = null,
                status = TournamentStatus.ONGOING.name,
                visibility = "PUBLIC",
                rulesSummary = "8 overs tournament",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
                ownerUid = "org-uid",
            ),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                endDateLabel = endDateLabel,
                fixturesPublished = fixturesPublished,
                fixtureConfig = TournamentFixtureConfig(
                    template = FixtureTemplate.CLASSIC_KNOCKOUT,
                    expectedTeamCount = 8,
                    daysCount = daysCount,
                ),
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.ONGOING,
            category = TournamentCategory.VILLAGE,
            teams = regs.map { it.teamName },
            fixtures = fixtures,
            expenses = emptyList(),
            registrations = regs,
            transactions = emptyList(),
            financialSummary = summary,
        )
    }

    @Test
    fun `inclusive calendar duration and date range validation work accurately`() {
        assertEquals(1, TournamentSchedulePlanner.calculateInclusiveTournamentDays("20 Dec 2026", "20 Dec 2026"))
        assertEquals(2, TournamentSchedulePlanner.calculateInclusiveTournamentDays("20 Dec 2026", "21 Dec 2026"))
        assertNull(TournamentSchedulePlanner.validateTournamentDateRange("20 Dec 2026", "21 Dec 2026"))
        assertNotNull(TournamentSchedulePlanner.validateTournamentDateRange("21 Dec 2026", "20 Dec 2026"))
    }

    @Test
    fun `multi day bracket assigns non overlapping slots and schedules finals after feeders`() {
        val dayConfigs = TournamentSchedulePlanner.buildCalendarDayConfigs(
            startDateLabel = "20 Dec 2026",
            endDateLabel = "21 Dec 2026",
            expectedTeamCount = 8,
            explicitDaysCount = 2,
        )
        val config = TournamentFixtureConfig(
            template = FixtureTemplate.DAY_WISE_KNOCKOUT,
            expectedTeamCount = 8,
            daysCount = 2,
            dayConfigs = dayConfigs,
            schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION,
        )
        val fixtures = FlexibleFixtureEngine.generateTemplateFixtures(
            config = config,
            registrations = emptyList(),
            oversQuota = 8,
            defaultVenue = "Garbeta Ground",
            extraGrounds = listOf("Garbeta Ground"),
            autoAssignTeams = false,
            startDateLabel = "20 Dec 2026",
            endDateLabel = "21 Dec 2026",
        )
        val byId = fixtures.associateBy { it.id }

        // No overlapping same-ground, same-date, same-time fixtures
        val seenSlots = mutableSetOf<Triple<String, String, String>>()
        fixtures.forEach { fx ->
            val key = Triple(fx.dateLabel.trim(), fx.timeSlotLabel.trim(), fx.venue.trim())
            assertTrue("Duplicate schedule slot detected: $key", seenSlots.add(key))
        }

        // Dependent fixtures must appear strictly after their feeders in schedule
        fixtures.forEach { fx ->
            val targetOrder = fx.dayNumber * 2000 + (TournamentEngine.parseTimeSlotMinutes(fx.timeSlotLabel) ?: 0)
            listOfNotNull(fx.teamASourceFixtureId, fx.teamBSourceFixtureId).forEach { feederId ->
                val feeder = byId[feederId] ?: return@forEach
                val feederOrder = feeder.dayNumber * 2000 + (TournamentEngine.parseTimeSlotMinutes(feeder.timeSlotLabel) ?: 0)
                assertTrue(
                    "Fixture M${fx.matchNumber} ($targetOrder) must be after feeder M${feeder.matchNumber} ($feederOrder)",
                    targetOrder > feederOrder,
                )
            }
        }
    }

    @Test
    fun `reschedule validation flags ground conflict and proposes cascade shifts without changing match numbers`() {
        val m1 = TournamentFixture(
            id = "m1",
            matchNumber = 1,
            playingOrder = 1,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "08:00 AM",
            venue = "Ground A",
            teamAName = "Team 1",
            teamBName = "Team 2",
        )
        val m2 = TournamentFixture(
            id = "m2",
            matchNumber = 2,
            playingOrder = 2,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "10:30 AM",
            venue = "Ground A",
            teamAName = "Team 3",
            teamBName = "Team 4",
        )
        val m3 = TournamentFixture(
            id = "m3",
            matchNumber = 3,
            playingOrder = 3,
            roundName = "Final",
            roundIndex = 2,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "01:30 PM",
            venue = "Ground A",
            teamAName = "Winner M1",
            teamBName = "Winner M2",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "m1",
            teamASourceLabel = "Winner M1",
            teamBSlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamBSourceFixtureId = "m2",
            teamBSourceLabel = "Winner M2",
        )

        val days = TournamentSchedulePlanner.buildCalendarDayConfigs("20 Dec 2026", "21 Dec 2026", 4, 2)

        // Conflict when m1 moves onto m2's ground + time slot
        val conflictValidation = TournamentSchedulePlanner.validateScheduleChange(
            target = m1,
            candidateDayNumber = 1,
            candidateDateLabel = "20 Dec 2026",
            candidateTimeSlot = "10:30 AM",
            candidateVenue = "Ground A",
            allFixtures = listOf(m1, m2, m3),
            availableDays = days,
            tournamentStartDate = "20 Dec 2026",
            tournamentEndDate = "21 Dec 2026",
        )
        assertFalse(conflictValidation.isValid)
        assertTrue(conflictValidation.groundConflicts.isNotEmpty())

        // Moving m1 to 04:00 PM on Day 1 pushes Final m3 after 01:30 PM -> recommends cascade shift
        val cascadeValidation = TournamentSchedulePlanner.validateScheduleChange(
            target = m1,
            candidateDayNumber = 1,
            candidateDateLabel = "20 Dec 2026",
            candidateTimeSlot = "04:00 PM",
            candidateVenue = "Ground A",
            allFixtures = listOf(m1, m2, m3),
            availableDays = days,
            tournamentStartDate = "20 Dec 2026",
            tournamentEndDate = "21 Dec 2026",
        )
        assertTrue(cascadeValidation.isValid)
        assertEquals(1, cascadeValidation.recommendedCascadeShifts.size)
        assertEquals("m3", cascadeValidation.recommendedCascadeShifts.first().fixtureId)

        // Chronological reorder updates playingOrder while keeping structural matchNumber & labels intact
        val reordered = TournamentEngine.reorderFixturesChronologically(listOf(m2, m1, m3))
        assertEquals(1, reordered.first { it.id == "m1" }.matchNumber)
        assertEquals(2, reordered.first { it.id == "m1" }.playingOrder)
        assertEquals(1, reordered.first { it.id == "m2" }.playingOrder)
        assertEquals("Winner M1", reordered.first { it.id == "m3" }.teamASourceLabel)
    }

    @Test
    fun `match start eligibility blocks prerequisites and simultaneous teams while flagging future day`() {
        val m1 = TournamentFixture(
            id = "m1",
            matchNumber = 1,
            roundName = "Quarter-Final",
            dayNumber = 1,
            teamAName = "Team 1",
            teamBName = "Team 2",
            linkedMatchId = "live-match-1",
            status = FixtureStatus.LIVE,
        )
        val m2 = TournamentFixture(
            id = "m2",
            matchNumber = 2,
            roundName = "Quarter-Final",
            dayNumber = 2,
            dateLabel = "21 Dec 2026",
            teamAName = "Team 3",
            teamBName = "Team 4",
        )
        val sf1 = TournamentFixture(
            id = "m3",
            matchNumber = 3,
            roundName = "Semi-Final",
            dayNumber = 2,
            teamAName = "Winner M1",
            teamBName = "Team 3",
            teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
            teamASourceFixtureId = "m1",
            teamASourceLabel = "Winner M1",
        )
        val duplicateTeamMatch = TournamentFixture(
            id = "m4",
            matchNumber = 4,
            roundName = "Group Stage",
            dayNumber = 1,
            teamAName = "Team 1",
            teamBName = "Team 4",
        )

        val prereqCheck = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = sf1,
            allFixtures = listOf(m1, m2, sf1),
            linkedMatchStatusById = mapOf("live-match-1" to MatchStatus.LIVE),
        )
        assertFalse(prereqCheck.canStart)
        assertTrue(prereqCheck.incompletePrerequisites.isNotEmpty())

        val busyTeamCheck = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = duplicateTeamMatch,
            allFixtures = listOf(m1, duplicateTeamMatch),
            linkedMatchStatusById = mapOf("live-match-1" to MatchStatus.LIVE),
        )
        assertFalse(busyTeamCheck.canStart)
        assertTrue(busyTeamCheck.busyTeams.contains("Team 1"))

        val futureDayCheck = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = m2,
            allFixtures = listOf(m1, m2),
            linkedMatchStatusById = mapOf("live-match-1" to MatchStatus.LIVE),
        )
        assertTrue(futureDayCheck.canStart)
        assertTrue(futureDayCheck.isOutsideScheduledWindow)
    }

    @Test
    fun `empty fixtures workspace shows minimal generation CTA without toolbar clutter`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(fixtures = emptyList()),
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
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fixtures_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_fixtures_cta").assertIsDisplayed()
        composeRule.onAllNodesWithTag("fixtures_toolbar").assertCountEquals(0)
        composeRule.onAllNodesWithTag("open_configure_fixtures_button").assertCountEquals(0)
    }

    @Test
    fun `fixture visibility dialog in overflow updates fixturesPublished only, setup is excluded from Live, and X clears selection or slot`() {
        var latestFixturesPublished: Boolean? = null
        var settingsMutationCalled = false
        var savedFixture: TournamentFixture? = null

        val setupObj = MatchSetup(
            matchId = "m-setup-1",
            title = "Team 1 vs Team 2",
            matchType = MatchType.TOURNAMENT,
            ballType = BallType.TENNIS_HARD,
            overs = 8,
            playersPerTeam = 7,
            teamAName = "Team 1",
            teamBName = "Team 2",
            battingFirstTeam = "Team 1",
            tournamentId = "TOUR-PLANNER-1",
        )
        val setupScoreState = CricketScoringEngine.computeMatchState(
            setup = setupObj,
            deliveries = emptyList(),
            persistedStatus = MatchStatus.LIVE,
        )
        val setupMatch = MatchOverview(
            entity = MatchEntity(
                id = "m-setup-1",
                title = setupObj.title,
                matchType = MatchType.TOURNAMENT.name,
                ballType = BallType.TENNIS_HARD.name,
                overs = 8,
                playersPerTeam = 7,
                venue = "Garbeta Ground",
                scheduledTimeLabel = "08:00 AM",
                bannerUrl = null,
                teamAName = "Team 1",
                teamBName = "Team 2",
                teamAId = null,
                teamBId = null,
                teamASquadJson = "[]",
                teamBSquadJson = "[]",
                tossWinner = "",
                tossDecision = "",
                battingFirstTeam = "Team 1",
                tournamentId = "TOUR-PLANNER-1",
                status = MatchStatus.LIVE.name,
                visibility = "PUBLIC",
                rulesJson = "{}",
                setupCompleted = false,
            ),
            scoreState = setupScoreState,
        )
        val fx1 = TournamentFixture(
            id = "fx-1",
            matchNumber = 1,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "08:00 AM",
            venue = "Garbeta Ground",
            teamAName = "Team 1",
            teamBName = "Team 2",
            linkedMatchId = "m-setup-1",
            status = FixtureStatus.SETUP_IN_PROGRESS,
        )
        val fx2 = TournamentFixture(
            id = "fx-2",
            matchNumber = 2,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "10:30 AM",
            venue = "Garbeta Ground",
            teamAName = "Team 3",
            teamBName = "Team 4",
        )

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(
                        fixtures = listOf(fx1, fx2),
                        linkedMatches = listOf(setupMatch),
                        fixturesPublished = false,
                    ),
                    linkedMatches = listOf(setupMatch),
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
                    onSetFixturesPublished = { latestFixturesPublished = it },
                    onSaveManualFixture = { fx, _, _ ->
                        savedFixture = fx
                        Result.success(fx)
                    },
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ ->
                        settingsMutationCalled = true
                    },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Setup-in-progress fixture must NOT be counted as Live; both unstarted/setup fixtures count under Upcoming (2)
        composeRule.onNodeWithTag("counter_live").assertIsDisplayed().assert(hasAnyDescendant(hasText("0")))
        composeRule.onNodeWithTag("counter_upcoming").assertIsDisplayed().assert(hasAnyDescendant(hasText("2")))
        composeRule.onNodeWithTag("counter_done").assertIsDisplayed().assert(hasAnyDescendant(hasText("0")))

        // 2. Narrow 360dp toolbar fits cleanly and all 4 controls share equal height
        composeRule.onNodeWithTag("fixtures_toolbar").assertIsDisplayed()
        composeRule.onNodeWithTag("view_mode_bracket").assertIsDisplayed()
        composeRule.onNodeWithTag("view_mode_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_auto_assign_button").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_fixture_settings_button").assertIsDisplayed()
        val bracketHeight = composeRule.onNodeWithTag("view_mode_bracket").getBoundsInRoot().height
        val scheduleHeight = composeRule.onNodeWithTag("view_mode_schedule").getBoundsInRoot().height
        val autoHeight = composeRule.onNodeWithTag("toolbar_auto_assign_button").getBoundsInRoot().height
        val settingsHeight = composeRule.onNodeWithTag("toolbar_fixture_settings_button").getBoundsInRoot().height
        assertEquals(bracketHeight, scheduleHeight)
        assertEquals(bracketHeight, autoHeight)
        assertEquals(bracketHeight, settingsHeight)

        // 3. Overflow menu "Fixture visibility" updates fixturesPublished only
        composeRule.onNodeWithTag("organizer_overflow_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overflow_fixture_visibility").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fixture_visibility_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("fixture_visibility_option_public").performClick()
        composeRule.onNodeWithTag("save_fixture_visibility_button").performClick()
        composeRule.waitForIdle()
        assertEquals(true, latestFixturesPublished)
        assertFalse(settingsMutationCalled)

        // 4. Select match fx-1 to show contextual bar, then clear via X
        composeRule.onNodeWithTag("bracket_node_fx-1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bracket_contextual_action_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("bracket_clear_selection_button").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("bracket_contextual_action_bar").assertCountEquals(0)

        // 5. Inline X removes team from unstarted bracket slot fx-2 without deleting fixture
        composeRule.onNodeWithTag("bracket_remove_slot_a_fx-2").performClick()
        composeRule.waitForIdle()
        assertNotNull(savedFixture)
        assertEquals("TBD", savedFixture?.teamAName)
    }

    @Test
    fun `bracket card header play button follows schedule tab setup and confirmation flow without auto-starting live scoring`() {
        var startedFixtureId: String? = null
        var liveScoringOpened = false
        val resolvedFx = TournamentFixture(
            id = "fx-ready",
            matchNumber = 1,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 1,
            dateLabel = "20 Dec 2026",
            timeSlotLabel = "08:00 AM",
            venue = "Garbeta Ground",
            teamAName = "Team 1",
            teamBName = "Team 2",
        )
        val futureDayFx = TournamentFixture(
            id = "fx-day2",
            matchNumber = 2,
            roundName = "Semi-Final",
            roundIndex = 1,
            dayNumber = 2,
            dateLabel = "21 Dec 2026",
            timeSlotLabel = "10:30 AM",
            venue = "Garbeta Ground",
            teamAName = "Team 3",
            teamBName = "Team 4",
        )
        val unassignedFx = TournamentFixture(
            id = "fx-empty",
            matchNumber = 3,
            roundName = "Final",
            roundIndex = 2,
            dayNumber = 2,
            dateLabel = "21 Dec 2026",
            timeSlotLabel = "01:30 PM",
            venue = "Garbeta Ground",
            teamAName = "TBD",
            teamBName = "TBD",
        )

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(fixtures = listOf(resolvedFx, futureDayFx, unassignedFx)),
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
                    onBeginOrResumeSetup = { fxId ->
                        startedFixtureId = fxId
                        Result.success("match-created")
                    },
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onOpenLiveScoring = { liveScoringOpened = true },
                    onOpenSpectator = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bracket_play_match_fx-ready").assertIsDisplayed()
        composeRule.onNodeWithTag("bracket_play_match_fx-day2").assertIsDisplayed()
        composeRule.onAllNodesWithTag("bracket_play_match_fx-empty").assertCountEquals(0)

        // Future-day match follows Schedule tab outside-schedule confirmation before starting setup
        composeRule.onNodeWithTag("bracket_play_match_fx-day2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("match_start_outside_schedule_dialog").assertIsDisplayed()
        assertNull(startedFixtureId)
        assertFalse(liveScoringOpened)

        composeRule.onNodeWithTag("confirm_start_outside_schedule_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("fx-day2", startedFixtureId)
        assertFalse(liveScoringOpened)
    }
}
