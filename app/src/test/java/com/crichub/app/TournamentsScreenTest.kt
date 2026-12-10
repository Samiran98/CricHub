package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayerProfile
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
    fun `personal tournaments excludes unrelated public cups and renders single primary filter row`() {
        val ownedOverview = buildSampleOverview(
            id = "trn_owner_1",
            name = "Tamluk Premier League",
            ownerUid = "user_1",
            collectedInr = 15000,
            outstandingInr = 5000,
        )
        val participatingOverview = buildSampleOverview(
            id = "trn_part_1",
            name = "Midnipur Shield",
            ownerUid = "other_org",
            collectedInr = 25000,
            outstandingInr = 4000,
            registrations = listOf(
                TournamentRegistration(
                    teamName = "Bengal Strikers",
                    captainUid = "user_1",
                    status = RegistrationStatus.CONFIRMED,
                )
            ),
        )
        val unrelatedPublic = FirestoreTournament(
            id = "trn_public_unrelated",
            userId = "stranger_uid",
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
        )

        var explored = false
        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    currentAuthUid = "user_1",
                    hasSavedDraft = false,
                    localTournaments = listOf(ownedOverview, participatingOverview),
                    publicTournaments = listOf(unrelatedPublic),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onCreateTournament = {},
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = {},
                    onOpenOrganizerDashboard = {},
                    onExploreTournaments = { explored = true },
                )
            }
        }

        // Header + single primary filter row (All, Organizing, Participating)
        composeRule.onNodeWithTag("create_tournament_button").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_organizing").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_participating").assertIsDisplayed()
        composeRule.onAllNodesWithTag("quick_filter_nearby").assertCountEquals(0)

        // Personal tournaments shown; unrelated public tournament MUST NOT appear
        composeRule.onNodeWithTag("tournament_card_trn_owner_1").assertIsDisplayed()
        composeRule.onAllNodesWithText("Kolkata Corporate Cup").assertCountEquals(0)

        // Search filters down to participating cup
        composeRule.onNodeWithTag("tournaments_search_input").performTextInput("Midnipur")
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("tournament_card_trn_owner_1").assertCountEquals(0)
        composeRule.onNodeWithTag("tournament_participating_card_trn_part_1").assertIsDisplayed()

        // Discovery footer navigates to Explore -> Tournaments
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("explore_other_tournaments_cta"))
        composeRule.onNodeWithTag("explore_other_tournaments_cta").performClick()
        assertTrue(explored)
    }

    @Test
    fun `organizing card shows management metrics and 3-dot overflow menu while participant card hides financials`() {
        val ownedOverview = buildSampleOverview(
            id = "trn_owner_1",
            name = "Tamluk Premier League",
            ownerUid = "user_1",
            collectedInr = 15000,
            outstandingInr = 5000,
        )
        val participatingOverview = buildSampleOverview(
            id = "trn_part_2",
            name = "Howrah Floodlight Cup",
            ownerUid = "other_org",
            collectedInr = 45000,
            outstandingInr = 12000,
            registrations = listOf(
                TournamentRegistration(
                    teamName = "Salt Lake XI",
                    captainPermanentPlayerId = "player_self_1",
                    status = RegistrationStatus.CONFIRMED,
                )
            ),
        )
        var navigatedTab: String? = null
        var viewedPublicId: String? = null

        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    currentAuthUid = "user_1",
                    hasSavedDraft = false,
                    localTournaments = listOf(ownedOverview, participatingOverview),
                    selfPlayerProfile = PlayerProfile(
                        id = "player_self_1",
                        publicPlayerId = "CH-1001",
                        fullName = "Arijit Roy",
                    ),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onCreateTournament = {},
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = { viewedPublicId = it },
                    onOpenOrganizerDashboard = { navigatedTab = "DASHBOARD" },
                    onOpenOrganizerSection = { _, tab -> navigatedTab = tab },
                )
            }
        }

        // Organizing card has management metrics, Created by You, Manage tournament, and overflow menu
        composeRule.onNodeWithTag("tournament_card_trn_owner_1").assertIsDisplayed()
        composeRule.onNodeWithText("Created by You").assertIsDisplayed()
        composeRule.onNodeWithText("COLLECTED").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Tigers vs Royals · 12 Dec 9:00 AM").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_tournament_trn_owner_1").assertIsDisplayed()

        // Overflow menu opens Add team -> TEAMS
        composeRule.onNodeWithTag("tournament_overflow_trn_owner_1").performClick()
        composeRule.onNodeWithTag("overflow_add_team_trn_owner_1").performClick()
        assertEquals("TEAMS", navigatedTab)

        // Filter to Participating -> zero organizer financial metrics exposed
        composeRule.onNodeWithTag("filter_participating").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tournament_participating_card_trn_part_2").assertIsDisplayed()
        composeRule.onAllNodesWithText("COLLECTED").assertCountEquals(0)
        composeRule.onNodeWithTag("view_tournament_trn_part_2").performClick()
        assertEquals("trn_part_2", viewedPublicId)
    }

    @Test
    fun `empty personal tournaments renders create and explore CTAs`() {
        var created = false
        var explored = false

        composeRule.setContent {
            CricHubTheme {
                TournamentsScreen(
                    region = "Tamluk, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    currentAuthUid = "user_1",
                    hasSavedDraft = false,
                    localTournaments = emptyList(),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onCreateTournament = { created = true },
                    onContinueDraft = {},
                    onContinueSavedDraft = {},
                    onDiscardLocalDraft = {},
                    onOpenPublicTournament = {},
                    onOpenOrganizerDashboard = {},
                    onExploreTournaments = { explored = true },
                )
            }
        }

        composeRule.onNodeWithTag("tournaments_empty_create_cta").performClick()
        composeRule.onNodeWithTag("tournaments_empty_explore_cta").performClick()
        assertTrue(created)
        assertTrue(explored)
    }

    private fun buildSampleOverview(
        id: String,
        name: String,
        ownerUid: String,
        collectedInr: Int,
        outstandingInr: Int,
        registrations: List<TournamentRegistration> = listOf(
            TournamentRegistration(teamName = "Tigers", status = RegistrationStatus.CONFIRMED),
            TournamentRegistration(teamName = "Royals", status = RegistrationStatus.REQUESTED),
        ),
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
            registrations = registrations,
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
