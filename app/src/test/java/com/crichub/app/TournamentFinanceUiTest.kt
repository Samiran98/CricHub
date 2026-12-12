package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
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
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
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
class TournamentFinanceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun financeOverview(): TournamentOverview {
        val reg1 = TournamentRegistration(
            id = "reg-1",
            teamName = "Haldia Strikers",
            captainName = "Sourav Das",
            captainMobile = "+919876543210",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 5000,
        )
        val reg2 = TournamentRegistration(
            id = "reg-2",
            teamName = "Digha Warriors",
            captainName = "Arjun Roy",
            captainMobile = "+919876543212",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 5000,
        )
        val txs = listOf(
            TournamentTransaction(
                id = "tx-1",
                kind = TransactionKind.ENTRY_PAYMENT,
                amountInr = 5000,
                teamRegId = "reg-1",
                teamName = "Haldia Strikers",
                method = PaymentMethod.UPI,
                referenceNote = "GPay UTR 9988",
            ),
            TournamentTransaction(
                id = "tx-2",
                kind = TransactionKind.SPONSORSHIP,
                amountInr = 5000,
                category = "Title Sponsor",
                method = PaymentMethod.CASH,
                referenceNote = "Metro Sports",
            ),
        )
        val prizes = TournamentPrizeConfig(winnerCashInr = 30000, runnerUpCashInr = 20000)
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = listOf(reg1, reg2),
            transactions = txs,
            prizes = prizes,
            maxTeams = 8,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR123456",
                name = "Haldia Gramin League",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 6,
                cityRegion = "Haldia",
                venue = "Haldia Ground",
                startDateLabel = "10 Dec 2026",
                entryFeeInr = 5000,
                prizePoolInr = 50000,
                bannerUrl = null,
                status = TournamentStatus.REGISTRATION_OPEN.name,
                visibility = "PUBLIC",
                rulesSummary = "6 overs knockout",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
            ),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                prizes = prizes,
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.VILLAGE,
            teams = listOf("Haldia Strikers", "Digha Warriors"),
            fixtures = emptyList(),
            expenses = emptyList(),
            registrations = listOf(reg1, reg2),
            transactions = txs,
            financialSummary = summary,
        )
    }

    @Test
    fun `finance dashboard renders balance, budget planner comparison, and searchable ledger`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = financeOverview(),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "FINANCE",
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

        // Hero & Team Fees cards
        composeRule.onNodeWithTag("finance_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_available_balance").assertTextEquals("₹10,000") // 5000 + 5000 sponsor
        composeRule.onNodeWithTag("finance_team_fees_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Team entry fees").performScrollTo().assertIsDisplayed()

        // Tournament budget toggles between Full Capacity (40k + 5k sponsor - 50k prizes = -5k shortfall) and Confirmed (10k + 5k - 50k = -35k shortfall)
        composeRule.onNodeWithTag("finance_budget_planner_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Money still needed: ₹5,000").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("finance_planner_confirmed_mode").performScrollTo().performClick()
        composeRule.onNodeWithText("Money still needed: ₹35,000").performScrollTo().assertIsDisplayed()

        // Open searchable ledger and filter by query
        composeRule.onNodeWithTag("finance_ledger_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("finance_ledger_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_ledger_tx_tx-1").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_ledger_tx_tx-2").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_ledger_search_input").performTextInput("Metro")
        composeRule.onNodeWithTag("finance_ledger_tx_tx-2").assertIsDisplayed()
        composeRule.onAllNodesWithTag("finance_ledger_tx_tx-1").assertCountEquals(0)
    }
}
