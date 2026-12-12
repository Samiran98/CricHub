package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentWorkspaceShellTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `workspace renders compact header and five-item bottom navigation without tagline`() {
        var backCalled = false
        var publicOpened = false

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = sampleOverview(),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    onOpenPublicPage = { publicOpened = true },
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
                    onBack = { backCalled = true },
                )
            }
        }

        // Compact header & removed promotional tagline / eyebrow / trailing period
        composeRule.onNodeWithTag("workspace_compact_header").assertIsDisplayed()
        composeRule.onNodeWithTag("workspace_header_title").assertIsDisplayed()
        composeRule.onAllNodesWithText("ORGANIZER WORKSPACE").assertCountEquals(0)
        composeRule.onAllNodesWithText("Less organizing. More cricket.").assertCountEquals(0)
        composeRule.onAllNodesWithText("Haldia Gramin League.").assertCountEquals(0)

        // Five-item bottom navigation
        composeRule.onNodeWithTag("workspace_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_nav_overview").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_nav_teams").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_nav_matches").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_nav_finance").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_nav_more").assertIsDisplayed()

        // Overflow menu & Public shortcut
        composeRule.onNodeWithTag("organizer_to_public_button").performClick()
        assertTrue(publicOpened)

        composeRule.onNodeWithTag("organizer_overflow_menu_button").performClick()
        composeRule.onNodeWithTag("overflow_share_tournament").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_announcements").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_edit_tournament").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_settings").performClick()
        composeRule.onNodeWithText("Tournament settings").assertIsDisplayed()

        // Header back from More sub-page returns to More Hub
        composeRule.onNodeWithTag("organizer_back_button").performClick()
        composeRule.onNodeWithTag("more_item_standings").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_statistics").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_awards").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_poster_studio").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_announcements").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("more_item_settings").assertDoesNotExist()
        composeRule.onNodeWithTag("more_item_delete_tournament").assertExists()

        // Header back from More Hub returns to tournament listing
        composeRule.onNodeWithTag("organizer_back_button").performClick()
        assertTrue(backCalled)
    }

    @Test
    fun `initialTab fixtures opens matches and announcements empty state renders`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = sampleOverview(),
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

        // Matches screen rendered via initialTab = "FIXTURES"
        composeRule.onNodeWithTag("matches_summary_card").assertIsDisplayed()

        // Open More -> Announcements empty state
        composeRule.onNodeWithTag("organizer_nav_more").performClick()
        composeRule.onNodeWithTag("more_item_announcements").performClick()
        composeRule.onNodeWithTag("announcements_empty_card").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h900dp-xhdpi")
    fun `expanded tablet screen uses NavigationRail instead of bottom bar`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = sampleOverview(),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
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

        composeRule.onNodeWithTag("workspace_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("workspace_bottom_bar").assertDoesNotExist()
    }

    private fun sampleOverview(): TournamentOverview {
        val entity = TournamentEntity(
            id = "trn_test_1",
            name = "Haldia Gramin League",
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 6,
            cityRegion = "Purba Medinipur, WB",
            venue = "Haldia Cricket Ground",
            startDateLabel = "10 Dec",
            endDateLabel = "15 Dec",
            category = "VILLAGE",
            entryFeeInr = 5000,
            prizePoolInr = 50000,
            bannerUrl = null,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            visibility = "PUBLIC",
            rulesSummary = "6 overs · Hard Tennis",
            teamsJson = "[]",
            fixturesJson = "[]",
            expensesJson = "[]",
            extendedConfigJson = "{}",
            isDraft = false,
            isSavedBookmark = false,
            ownerUid = "owner_1",
            syncState = "SYNCED",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
        )
        val config = TournamentExtendedConfig(
            maxTeams = 8,
            prizes = TournamentPrizeConfig(winnerCashInr = 30000, runnerUpCashInr = 20000),
            registrations = listOf(
                TournamentRegistration(teamName = "Alpha XI", status = RegistrationStatus.REQUESTED)
            ),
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
            status = TournamentStatus.REGISTRATION_OPEN,
            category = com.crichub.app.domain.scoring.TournamentCategory.VILLAGE,
            teams = emptyList(),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = config,
            registrations = config.registrations,
            transactions = emptyList(),
            financialSummary = finance,
        )
    }
}
