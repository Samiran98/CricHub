package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SquadPolicy
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentSettingsLifecycleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleOverview(
        status: TournamentStatus = TournamentStatus.REGISTRATION_OPEN,
        teams: List<String> = listOf("Haldia Strikers", "Digha Warriors"),
        fixtures: List<TournamentFixture> = emptyList(),
    ): TournamentOverview {
        val registrations = teams.mapIndexed { idx, name ->
            TournamentRegistration(
                id = "reg-${idx + 1}",
                teamName = name,
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = 2000,
            )
        }
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 2000,
            registrations = registrations,
            transactions = emptyList(),
            prizes = TournamentPrizeConfig(),
            maxTeams = 8,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-SET-1",
                name = "Haldia Premier Cup",
                format = TournamentFormat.LEAGUE.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 8,
                cityRegion = "Haldia",
                venue = "City Ground",
                startDateLabel = "20 Dec 2026",
                entryFeeInr = 2000,
                prizePoolInr = 0,
                bannerUrl = null,
                status = status.name,
                visibility = "PUBLIC",
                rulesSummary = "8 overs",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
            ),
            config = TournamentExtendedConfig(maxTeams = 8),
            format = TournamentFormat.LEAGUE,
            ballType = BallType.TENNIS_HARD,
            status = status,
            category = TournamentCategory.VILLAGE,
            teams = teams,
            fixtures = fixtures,
            expenses = emptyList(),
            registrations = registrations,
            transactions = emptyList(),
            financialSummary = summary,
        )
    }

    @Test
    fun `validateStatusTransition enforces match, team, and financial guardrails`() {
        val fxIncomplete = TournamentFixture(
            id = "fx1",
            roundName = "League Stage",
            matchNumber = 1,
            teamAName = "A",
            teamBName = "B",
            isCompleted = false,
        )
        val fxCompleted = fxIncomplete.copy(isCompleted = true, winnerName = "A")

        // Block Ongoing without fixtures
        val ongoingNoFx = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.REGISTRATION_OPEN,
            targetStatus = TournamentStatus.ONGOING,
            confirmedTeamCount = 2,
            fixtures = emptyList(),
            hasFinancialTransactions = false,
        )
        assertFalse(ongoingNoFx.allowed)

        // Block Ongoing with < 2 teams
        val ongoingLowTeams = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.REGISTRATION_OPEN,
            targetStatus = TournamentStatus.ONGOING,
            confirmedTeamCount = 1,
            fixtures = listOf(fxIncomplete),
            hasFinancialTransactions = false,
        )
        assertFalse(ongoingLowTeams.allowed)

        // Allow Ongoing cleanly when >= 2 teams & >= 1 fixture
        val ongoingValid = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.REGISTRATION_OPEN,
            targetStatus = TournamentStatus.ONGOING,
            confirmedTeamCount = 2,
            fixtures = listOf(fxIncomplete),
            hasFinancialTransactions = false,
        )
        assertTrue(ongoingValid.allowed)
        assertFalse(ongoingValid.requiresConfirmation)

        // Block Draft if transactions exist
        val draftWithTx = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.REGISTRATION_OPEN,
            targetStatus = TournamentStatus.DRAFT,
            confirmedTeamCount = 2,
            fixtures = emptyList(),
            hasFinancialTransactions = true,
        )
        assertFalse(draftWithTx.allowed)

        // Require confirmation for Completed when matches or fees remain
        val completeWithPending = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.ONGOING,
            targetStatus = TournamentStatus.COMPLETED,
            confirmedTeamCount = 2,
            fixtures = listOf(fxIncomplete),
            hasFinancialTransactions = true,
            outstandingEntryFeesInr = 2000,
        )
        assertTrue(completeWithPending.allowed)
        assertTrue(completeWithPending.requiresConfirmation)

        // Clean Completed when all fixtures finished & settled
        val completeClean = TournamentEngine.validateStatusTransition(
            currentStatus = TournamentStatus.ONGOING,
            targetStatus = TournamentStatus.COMPLETED,
            confirmedTeamCount = 2,
            fixtures = listOf(fxCompleted),
            hasFinancialTransactions = true,
            outstandingEntryFeesInr = 0,
            outstandingPrizeObligationsInr = 0,
        )
        assertTrue(completeClean.allowed)
        assertFalse(completeClean.requiresConfirmation)
    }

    @Test
    fun `settings tab filters categories, blocks invalid ongoing, and confirms guarded completion`() {
        val fx = TournamentFixture(
            id = "fx-1",
            roundName = "League Stage",
            matchNumber = 1,
            teamAName = "Haldia Strikers",
            teamBName = "Digha Warriors",
            isCompleted = false,
        )
        var savedStatus: TournamentStatus? = null
        var savedRegOpen: Boolean? = null
        var savedSquadPolicy: SquadPolicy? = null

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = sampleOverview(
                        status = TournamentStatus.REGISTRATION_OPEN,
                        fixtures = listOf(fx),
                    ),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "SETTINGS",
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
                    onSaveSettings = { _, status, _, _, squadPolicy, regOpen, _, _, _, _, _, _, _, _, _ ->
                        savedStatus = status
                        savedSquadPolicy = squadPolicy
                        savedRegOpen = regOpen
                    },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Category filtering hides non-selected cards
        composeRule.onNodeWithTag("settings_cat_danger").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_danger_card").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("settings_general_card").assertCountEquals(0)

        // Select Registration category and change squad policy
        composeRule.onNodeWithTag("settings_cat_registration").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_squad_policy_registered_squad").performScrollTo().performClick()

        // Back to All and verify guarded transition to Completed shows confirmation dialog
        composeRule.onNodeWithTag("settings_cat_all").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_status_completed").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_transition_confirm").assertIsDisplayed().performClick()

        // Blank name disables Save button, restoring name enables and saves updated state
        composeRule.onNodeWithTag("settings_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("save_tournament_settings_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_name_input").performScrollTo().performTextInput("Haldia Super Cup")
        composeRule.onNodeWithTag("save_tournament_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(TournamentStatus.COMPLETED, savedStatus)
        assertEquals(false, savedRegOpen)
        assertEquals(SquadPolicy.REGISTERED_SQUAD, savedSquadPolicy)
    }

    @Test
    fun `settings tab displays inline validation error when trying to start tournament with no fixtures`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = sampleOverview(
                        status = TournamentStatus.REGISTRATION_OPEN,
                        fixtures = emptyList(),
                    ),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "SETTINGS",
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

        composeRule.onNodeWithTag("settings_status_ongoing").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_transition_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Schedule at least 1 fixture", substring = true).performScrollTo().assertIsDisplayed()
    }
}
