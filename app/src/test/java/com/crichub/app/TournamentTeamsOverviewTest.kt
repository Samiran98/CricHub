package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamFinanceBreakdown
import com.crichub.app.domain.scoring.TeamPaymentStatus
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentTeamsOverviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleOverview(
        status: TournamentStatus = TournamentStatus.REGISTRATION_OPEN,
        isDraft: Boolean = false,
        outstandingInr: Int = 0,
        fixtures: List<TournamentFixture> = emptyList(),
        awards: TournamentAwardsConfig = TournamentAwardsConfig(),
    ): TournamentOverview {
        val reg1 = TournamentRegistration(
            id = "reg-1",
            teamName = "Haldia Strikers",
            captainName = "Sourav Das",
            captainMobile = "+919876543210",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 5000,
            squadNames = listOf("Sourav Das", "Rohan Sen", "Amit Roy"),
            isExistingTeam = true,
        )
        val reg2 = TournamentRegistration(
            id = "reg-2",
            teamName = "Tamluk Titans",
            captainName = "Bikram Pal",
            captainMobile = "+919876543211",
            status = RegistrationStatus.WAITLISTED,
            agreedFeeInr = 5000,
            squadNames = emptyList(),
            isExistingTeam = false,
        )
        val reg3 = TournamentRegistration(
            id = "reg-3",
            teamName = "Digha Warriors",
            captainName = "Arjun Roy",
            captainMobile = "+919876543212",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 5000,
            squadNames = emptyList(),
            isExistingTeam = false,
        )
        val tx1 = TournamentTransaction(
            id = "tx-1",
            kind = TransactionKind.ENTRY_PAYMENT,
            amountInr = 5000,
            teamRegId = "reg-1",
            teamName = "Haldia Strikers",
            method = PaymentMethod.UPI,
            referenceNote = "GPay Ref 12345",
        )
        val breakdown1 = TeamFinanceBreakdown(
            registration = reg1,
            agreedFeeInr = 5000,
            grossReceivedInr = 5000,
            advanceReceivedInr = 0,
            waivedInr = 0,
            refundedInr = 0,
            netReceivedInr = 5000,
            outstandingInr = 0,
            paymentStatus = TeamPaymentStatus.PAID,
        )
        val breakdown3 = TeamFinanceBreakdown(
            registration = reg3,
            agreedFeeInr = 5000,
            grossReceivedInr = 0,
            advanceReceivedInr = 0,
            waivedInr = 0,
            refundedInr = 0,
            netReceivedInr = 0,
            outstandingInr = 5000,
            paymentStatus = TeamPaymentStatus.UNPAID,
        )
        val fin = TournamentFinancialSummary(
            expectedEntryFeesInr = 40000,
            totalCollectedInr = 5000,
            advancePortionInr = 0,
            totalWaivedInr = 0,
            totalRefundedInr = 0,
            outstandingEntryFeesInr = outstandingInr,
            sponsorshipAndIncomeInr = 0,
            totalExpensesInr = 0,
            plannedExpensesInr = 0,
            prizePayoutsInr = 0,
            availableCashBalanceInr = 5000,
            projectedSurplusDeficitInr = -45000,
            teamBreakdowns = listOf(breakdown1, breakdown3),
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR123456",
                name = "Haldia Gramin League",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 6,
                cityRegion = "Haldia, Purba Medinipur",
                venue = "Haldia Cricket Ground",
                startDateLabel = "10 Dec 2026",
                entryFeeInr = 5000,
                prizePoolInr = 50000,
                bannerUrl = null,
                status = status.name,
                visibility = if (isDraft) "PRIVATE" else "PUBLIC",
                rulesSummary = "6 overs per side knockout",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
                isDraft = isDraft,
            ),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                prizes = TournamentPrizeConfig(
                    winnerCashInr = 30000,
                    winnerTrophy = true,
                    runnerUpCashInr = 20000,
                    runnerUpTrophy = true,
                ),
                awards = awards,
                fixturesPublished = false,
                registrationOpen = status == TournamentStatus.REGISTRATION_OPEN,
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = status,
            category = TournamentCategory.VILLAGE,
            teams = emptyList(),
            fixtures = fixtures,
            expenses = emptyList(),
            registrations = listOf(reg1, reg2, reg3),
            transactions = listOf(tx1),
            financialSummary = fin,
        )
    }

    private fun renderDashboard(
        overview: TournamentOverview,
        initialTab: String = "OVERVIEW",
    ) {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = overview,
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = initialTab,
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
    }

    @Test
    fun `overview displays command centre summary, financial insight, and setup checklist`() {
        renderDashboard(sampleOverview())

        composeRule.onNodeWithTag("overview_tournament_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_hero_add_team_button").assertIsDisplayed()
        composeRule.onNodeWithText("Entry fees collected").assertIsDisplayed()
        composeRule.onNodeWithText("Money in hand").assertIsDisplayed()
        composeRule.onNodeWithText("Matches completed").assertIsDisplayed()
        composeRule.onNodeWithText("Pending requests").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_financial_insight").assertIsDisplayed()
        composeRule.onNodeWithText("Review budget →").assertIsDisplayed()

        composeRule.onNodeWithTag("overview_setup_checklist_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tournament readiness").assertIsDisplayed()
        composeRule.onNodeWithText("RECOMMENDED NEXT STEP").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_readiness_toggle").performScrollTo().performClick()
        composeRule.onNodeWithText("1. Publish tournament").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("overview_quick_actions_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("overview_captain_code_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `overview lifecycle ongoing shows next match and dues alert`() {
        val fixture = TournamentFixture(
            id = "fix-1",
            matchNumber = 1,
            roundName = "Quarter Final 1",
            teamAName = "Haldia Strikers",
            teamBName = "Digha Warriors",
            oversQuota = 6,
            dateLabel = "10 Dec",
            timeSlotLabel = "09:00 AM",
            venue = "Main Ground",
        )
        renderDashboard(
            sampleOverview(
                status = TournamentStatus.ONGOING,
                outstandingInr = 5000,
                fixtures = listOf(fixture),
            ),
        )

        composeRule.onNodeWithTag("overview_start_next_match").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_ongoing_dues_alert").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `overview lifecycle completed shows champions, prize settlement, and financial report`() {
        renderDashboard(
            sampleOverview(
                status = TournamentStatus.COMPLETED,
                awards = TournamentAwardsConfig(
                    championTeam = "Haldia Strikers",
                    runnerUpTeam = "Digha Warriors",
                    awardsFinalized = true,
                ),
            ),
        )

        composeRule.onNodeWithTag("overview_completed_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("Haldia Strikers").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_completed_financial_report").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `teams tab renders capacity, join code, search filtering, and team payment history`() {
        renderDashboard(sampleOverview(), initialTab = "TEAMS")

        // Capacity & Join Code
        composeRule.onNodeWithTag("teams_capacity_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("teams_capacity_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("teams_join_code_banner").assertIsDisplayed()

        // Search filters confirmed teams
        composeRule.onNodeWithTag("organizer_team_card_reg-1").assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_team_card_reg-3").assertIsDisplayed()
        composeRule.onNodeWithTag("teams_search_input").performTextInput("Haldia")
        composeRule.onNodeWithTag("organizer_team_card_reg-1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("organizer_team_card_reg-3").assertCountEquals(0)

        // Open Team Detail sheet and verify payment history transaction note
        composeRule.onNodeWithTag("organizer_team_card_reg-1").performClick()
        composeRule.onNodeWithText("Payment history (1)").assertIsDisplayed()
        composeRule.onNodeWithText("10 Dec, 12:00 AM", substring = true) // Date formatted
        composeRule.onNodeWithText("GPay Ref 12345", substring = true).assertIsDisplayed()
    }
}
