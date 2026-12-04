package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.TournamentOverview
import kotlinx.serialization.json.Json
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PublicTournamentSnapshot
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentLocationConfig
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentsScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `distance helper computes reasonable city distance and formatting`() {
        val kolkata = TournamentDistanceHelper.knownCoordinatesForPlace("Kolkata, WB")
        val howrah = TournamentDistanceHelper.knownCoordinatesForPlace("Howrah, WB")
        assertNotNull(kolkata)
        assertNotNull(howrah)
        val km = TournamentDistanceHelper.distanceKm(kolkata!!.first, kolkata.second, howrah!!.first, howrah.second)
        assertTrue(km in 2.0..25.0)
        assertEquals("< 1 km", TournamentDistanceHelper.formatDistanceKm(0.4))
        assertEquals("4.5 km", TournamentDistanceHelper.formatDistanceKm(4.5))
        assertEquals("24 km", TournamentDistanceHelper.formatDistanceKm(24.3))
    }

    @Test
    fun `explore hides private financials and displays single title and prizes`() {
        val ownedOverview = buildSampleOverview(
            id = "trn_owner_1",
            name = "Tamluk Premier League",
            ownerUid = "user_1",
            collectedInr = 15000,
            outstandingInr = 5000,
        )
        val remotePublic = FirestoreTournament(
            id = "trn_remote_2",
            userId = "other_user",
            name = "Kolkata Corporate Cup",
            format = TournamentFormat.LEAGUE.name,
            ballType = BallType.LEATHER.name,
            oversPerMatch = 20,
            maxTeams = 8,
            teamCount = 4,
            cityRegion = "Kolkata, WB",
            venue = "Eden Club Ground",
            startDateLabel = "18 Dec",
            endDateLabel = "20 Dec",
            category = TournamentCategory.CORPORATE.name,
            entryFeeInr = 4000,
            prizePoolInr = 80000,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            publicConfigJson = Json.encodeToString(
                PublicTournamentSnapshot(
                    category = TournamentCategory.CORPORATE,
                    endDateLabel = "20 Dec",
                    maxTeams = 8,
                    registrationDeadlineLabel = "15 Dec",
                    prizes = TournamentPrizeConfig(winnerCashInr = 80000, runnerUpCashInr = 30000),
                )
            ),
        )

        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    isOnline = false,
                    syncVisualState = SyncVisualState.OFFLINE_DEVICE,
                    pendingSyncCount = 0,
                    isGuest = false,
                    currentAuthUid = "user_1",
                    savedTournamentIds = setOf("trn_remote_2"),
                    hasSavedDraft = false,
                    localTournaments = listOf(ownedOverview),
                    publicTournaments = listOf(remotePublic),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onCreateTournament = {},
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = {},
                    onOpenOrganizerDashboard = {},
                    onToggleBookmark = {},
                    onOpenAuthUpgrade = {},
                )
            }
        }

        // Compact header & quick filters
        composeRule.onNodeWithTag("create_tournament_button").assertIsDisplayed()
        composeRule.onNodeWithTag("tournament_secondary_action_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_filter_nearby").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_filter_registration_open").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_filter_live").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_filter_upcoming").assertIsDisplayed()

        // Offline banner visible
        composeRule.onNodeWithText("Offline mode · Showing saved & local cups").assertIsDisplayed()

        // Zero duplication: tournament name appears once in Explore
        composeRule.onAllNodesWithText("Tamluk Premier League").assertCountEquals(1)

        // Scroll to second tournament card and verify zero duplication + real deadline badge
        composeRule.onNodeWithTag("tournaments_lazy_list")
            .performScrollToNode(hasTestTag("tournament_card_trn_remote_2"))
        composeRule.onAllNodesWithText("Kolkata Corporate Cup").assertCountEquals(1)
        composeRule.onNodeWithText("Closes 15 Dec").assertIsDisplayed()

        // Private organizer financials MUST NOT appear on Explore tab
        composeRule.onAllNodesWithText("COLLECTED").assertCountEquals(0)
        composeRule.onAllNodesWithText("DUE").assertCountEquals(0)
    }

    @Test
    fun `explore card click opens public tournament and error banner retries`() {
        var openedPublicId: String? = null
        var retried = false
        val remotePublic = FirestoreTournament(
            id = "trn_remote_3",
            userId = "other_user",
            name = "Howrah Floodlight Cup",
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_SOFT.name,
            oversPerMatch = 8,
            maxTeams = 16,
            teamCount = 10,
            cityRegion = "Howrah, WB",
            venue = "Dumurjala Stadium",
            startDateLabel = "22 Dec",
            endDateLabel = "24 Dec",
            category = TournamentCategory.CLUB.name,
            entryFeeInr = 2000,
            prizePoolInr = 40000,
            status = TournamentStatus.ONGOING.name,
        )

        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    isOnline = true,
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    isGuest = false,
                    currentAuthUid = "user_1",
                    savedTournamentIds = setOf("trn_remote_3"),
                    hasSavedDraft = false,
                    localTournaments = emptyList(),
                    publicTournaments = listOf(remotePublic),
                    publicErrorMessage = "Network timeout",
                    onChangeRegion = {},
                    onSyncClick = {},
                    onRefreshTournaments = { retried = true },
                    onCreateTournament = {},
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = { openedPublicId = it },
                    onOpenOrganizerDashboard = {},
                    onToggleBookmark = {},
                    onOpenAuthUpgrade = {},
                )
            }
        }

        composeRule.onNodeWithText("Couldn't refresh public tournaments").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)

        composeRule.onNodeWithTag("tournament_card_trn_remote_3").performClick()
        assertEquals("trn_remote_3", openedPublicId)

        // Switching to My Tournaments -> Saved renders saved cup without private organizer metrics
        composeRule.onNodeWithTag("tab_my_tournaments").performClick()
        composeRule.onNodeWithTag("my_filter_saved").performClick()
        composeRule.onNodeWithText("Howrah Floodlight Cup").assertIsDisplayed()
        composeRule.onAllNodesWithText("COLLECTED").assertCountEquals(0)
    }

    @Test
    fun `my tournaments shows organizing financials and quick actions strictly for owner`() {
        val ownedOverview = buildSampleOverview(
            id = "trn_owner_1",
            name = "Tamluk Premier League",
            ownerUid = "user_1",
            collectedInr = 15000,
            outstandingInr = 5000,
        )
        var navigatedTab: String? = null

        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    isGuest = false,
                    currentAuthUid = "user_1",
                    savedTournamentIds = emptySet(),
                    hasSavedDraft = false,
                    localTournaments = listOf(ownedOverview),
                    publicTournaments = emptyList(),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onCreateTournament = {},
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = {},
                    onOpenOrganizerDashboard = { navigatedTab = "CARD_CLICKED" },
                    onOpenOrganizerSection = { _, tab -> navigatedTab = tab },
                    onToggleBookmark = {},
                    onOpenAuthUpgrade = {},
                )
            }
        }

        composeRule.onNodeWithTag("tab_my_tournaments").performClick()
        composeRule.onNodeWithTag("my_filter_organizing").assertIsDisplayed()
        composeRule.onAllNodesWithText("Organizing").assertCountEquals(2)
        composeRule.onNodeWithTag("tournaments_lazy_list")
            .performScrollToNode(hasTestTag("org_quick_add_team_trn_owner_1"))
        composeRule.onNodeWithText("COLLECTED").assertIsDisplayed()
        composeRule.onNodeWithText("DUE").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Tigers vs Royals · 12 Dec 9:00 AM").assertIsDisplayed()

        composeRule.onNodeWithTag("org_quick_add_team_trn_owner_1").performClick()
        assertEquals("TEAMS", navigatedTab)
    }

    private fun buildSampleOverview(
        id: String,
        name: String,
        ownerUid: String,
        collectedInr: Int,
        outstandingInr: Int,
    ): TournamentOverview {
        val entity = TournamentEntity(
            id = id,
            name = name,
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 12,
            cityRegion = "Tamluk, WB",
            venue = "Tamluk Sporting Ground",
            startDateLabel = "11 Dec",
            endDateLabel = "13 Dec",
            category = TournamentCategory.VILLAGE.name,
            entryFeeInr = 2500,
            prizePoolInr = 70000,
            bannerUrl = null,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            visibility = "PUBLIC",
            rulesSummary = "12 overs · Hard Tennis",
            teamsJson = "[\"Tigers\",\"Royals\",\"Eagles\"]",
            fixturesJson = "[]",
            expensesJson = "[]",
            extendedConfigJson = "{}",
            isDraft = false,
            isSavedBookmark = false,
            ownerUid = ownerUid,
            syncState = "SYNCED",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
        )
        val config = TournamentExtendedConfig(
            category = TournamentCategory.VILLAGE,
            endDateLabel = "13 Dec",
            maxTeams = 16,
            registrationDeadlineLabel = "9 Dec",
            location = TournamentLocationConfig(
                venueName = "Tamluk Sporting Ground",
                city = "Tamluk",
                state = "WB",
            ),
            prizes = TournamentPrizeConfig(
                winnerCashInr = 50000,
                winnerTrophy = true,
                runnerUpCashInr = 20000,
                runnerUpTrophy = true,
            ),
            registrations = listOf(
                TournamentRegistration(teamName = "Tigers", status = RegistrationStatus.CONFIRMED),
                TournamentRegistration(teamName = "Royals", status = RegistrationStatus.REQUESTED),
            ),
        )
        val fixtures = listOf(
            TournamentFixture(
                id = "fx_1",
                roundName = "Round 1",
                matchNumber = 1,
                teamAName = "Tigers",
                teamBName = "Royals",
                dateLabel = "12 Dec",
                timeSlotLabel = "9:00 AM",
                isCompleted = false,
            )
        )
        val finance = TournamentFinancialSummary(
            expectedEntryFeesInr = 20000,
            totalCollectedInr = collectedInr,
            advancePortionInr = 0,
            totalWaivedInr = 0,
            totalRefundedInr = 0,
            outstandingEntryFeesInr = outstandingInr,
            sponsorshipAndIncomeInr = 0,
            totalExpensesInr = 0,
            plannedExpensesInr = 0,
            prizePayoutsInr = 0,
            availableCashBalanceInr = collectedInr,
            projectedSurplusDeficitInr = collectedInr,
            teamBreakdowns = emptyList(),
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.VILLAGE,
            teams = listOf("Tigers", "Royals", "Eagles"),
            fixtures = fixtures,
            expenses = emptyList(),
            config = config,
            registrations = config.registrations,
            transactions = emptyList(),
            financialSummary = finance,
        )
    }
}
