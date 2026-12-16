package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentAnnouncement
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentWorkspaceAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun auditOverview(
        syncState: String = LocalSyncState.PENDING_SYNC.name,
        announcements: List<TournamentAnnouncement> = emptyList(),
    ): TournamentOverview {
        val reg1 = TournamentRegistration(
            id = "reg-1",
            teamName = "Haldia Strikers",
            captainName = "Sourav Das",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 4000,
        )
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 4000,
            registrations = listOf(reg1),
            transactions = emptyList(),
            prizes = TournamentPrizeConfig(winnerCashInr = 25000),
            maxTeams = 8,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-AUDIT-1",
                name = "Bengal Coastal Cup",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 8,
                cityRegion = "Haldia",
                venue = "Town Ground",
                startDateLabel = "25 Dec 2026",
                entryFeeInr = 4000,
                prizePoolInr = 25000,
                bannerUrl = null,
                status = TournamentStatus.REGISTRATION_OPEN.name,
                visibility = "PUBLIC",
                rulesSummary = "8 overs",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
                syncState = syncState,
            ),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                prizes = TournamentPrizeConfig(winnerCashInr = 25000),
                announcements = announcements,
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.VILLAGE,
            teams = listOf("Haldia Strikers"),
            fixtures = emptyList(),
            expenses = emptyList(),
            registrations = listOf(reg1),
            transactions = emptyList(),
            financialSummary = summary,
        )
    }

    @Test
    fun `dark mode workspace renders all primary sections and pending sync badge cleanly`() {
        composeRule.setContent {
            CricHubTheme(darkTheme = true) {
                TournamentOrganizerDashboardScreen(
                    overview = auditOverview(syncState = LocalSyncState.PENDING_SYNC.name),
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_sync_badge").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Sync pending").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_tournament_summary_card").assertIsDisplayed()

        // Navigate across all bottom bar tabs under dark theme
        composeRule.onNodeWithTag("organizer_nav_teams").performClick()
        composeRule.onNodeWithTag("teams_capacity_summary_card").assertIsDisplayed()

        composeRule.onNodeWithTag("organizer_nav_matches").performClick()
        composeRule.onNodeWithTag("matches_summary_card").assertIsDisplayed()

        composeRule.onNodeWithTag("organizer_nav_finance").performClick()
        composeRule.onNodeWithTag("finance_hero_card").assertIsDisplayed()

        composeRule.onNodeWithTag("organizer_overflow_menu_button").performClick()
        composeRule.onNodeWithTag("overflow_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_delete_tournament").assertExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h900dp-xhdpi")
    fun `tablet screen uses NavigationRail, constrained container, and hides sync badge when synced`() {
        composeRule.setContent {
            CricHubTheme(darkTheme = false) {
                TournamentOrganizerDashboardScreen(
                    overview = auditOverview(syncState = LocalSyncState.SYNCED.name),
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("workspace_content_container").assertIsDisplayed()
        composeRule.onAllNodesWithTag("workspace_sync_badge").assertCountEquals(0)
    }

    @Test
    fun `announcements supports posting and toggling pin state inline`() {
        val existing = TournamentAnnouncement(
            id = "ann-1",
            title = "Reporting Time",
            message = "Captains report at 7:30 AM sharp.",
            pinned = false,
            createdAtMillis = 1000L,
        )
        var savedList: List<TournamentAnnouncement> = emptyList()

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = auditOverview(announcements = listOf(existing)),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "ANNOUNCEMENTS",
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
                    onSaveAnnouncements = { savedList = it },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("announcement_pin_toggle_ann-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedList.size)
        assertTrue(savedList.first().pinned)

        // Open composer and publish new announcement
        composeRule.onNodeWithTag("announcements_new_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("announcement_title_input").performScrollTo().performTextInput("Match Balls")
        composeRule.onNodeWithTag("announcement_message_input").performScrollTo().performTextInput("Two new Vicky balls per match.")
        composeRule.onNodeWithTag("announcement_publish_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2, savedList.size)
        assertEquals("Match Balls", savedList.first().title)
    }
}
