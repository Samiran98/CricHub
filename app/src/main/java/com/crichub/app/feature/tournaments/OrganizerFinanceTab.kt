package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamPaymentStatus
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

enum class FinanceModalKind {
    RECORD_PAYMENT,
    RECORD_REFUND,
    RECORD_EXPENSE,
    ADD_INCOME,
    LEDGER_HISTORY,
    FINANCIAL_SUMMARY,
    PAYMENT_REMINDER,
}

private enum class BudgetScenarioMode {
    CONFIRMED_TEAMS,
    FULL_CAPACITY,
}

private enum class TeamFeeFilter {
    ALL,
    UNPAID,
    PARTIAL,
    PAID,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerFinanceTab(
    overview: TournamentOverview,
    preselectedTeamRegId: String? = null,
    initialModal: FinanceModalKind? = null,
    onConsumeInitialModal: () -> Unit = {},
    onRecordTransaction: suspend (
        kind: TransactionKind,
        amountInr: Int,
        teamRegId: String?,
        category: String,
        method: PaymentMethod,
        referenceNote: String,
        isPlanned: Boolean,
    ) -> Result<TournamentTransaction>,
    onReverseTransaction: suspend (originalTxId: String) -> Result<Unit>,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val summary = overview.financialSummary

    var activeModal by remember(initialModal) { mutableStateOf(initialModal) }
    var selectedRegId by remember(preselectedTeamRegId) { mutableStateOf(preselectedTeamRegId) }
    var plannerMode by remember { mutableStateOf(BudgetScenarioMode.FULL_CAPACITY) }
    var budgetExpanded by remember { mutableStateOf(true) }
    var feeFilter by remember { mutableStateOf(TeamFeeFilter.ALL) }

    val confirmedCount = remember(overview.registrations) {
        overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
    }
    val fullyPaidCount = remember(summary.teamBreakdowns) {
        summary.teamBreakdowns.count { it.paymentStatus == TeamPaymentStatus.PAID || it.paymentStatus == TeamPaymentStatus.WAIVED }
    }
    val recentTransactions = remember(overview.transactions) {
        overview.transactions.sortedByDescending { it.timestampMillis }.take(5)
    }

    fun closeModal() {
        activeModal = null
        onConsumeInitialModal()
    }

    fun launchTeamReminder(teamName: String, captainMobile: String?, amountDue: Int) {
        val msg = "Hi $teamName, quick fee reminder for ${overview.entity.name}: pending entry fee balance is ₹${formatInr(amountDue)}. Please clear the dues with organizer ${overview.config.organizer.contactName} (${overview.config.organizer.primaryMobile})."
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true, phoneForWhatsApp = captainMobile)
    }

    val filteredTeamBreakdowns = remember(summary.teamBreakdowns, feeFilter) {
        when (feeFilter) {
            TeamFeeFilter.ALL -> summary.teamBreakdowns
            TeamFeeFilter.UNPAID -> summary.teamBreakdowns.filter { it.outstandingInr > 0 && it.netReceivedInr == 0 }
            TeamFeeFilter.PARTIAL -> summary.teamBreakdowns.filter { it.outstandingInr > 0 && it.netReceivedInr > 0 }
            TeamFeeFilter.PAID -> summary.teamBreakdowns.filter { it.outstandingInr == 0 }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // 1. Compact Cricbuzz-style Money Summary
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_hero_card"),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(semantic.mintTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FINANCIAL SUMMARY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Cash ledger",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = semantic.cardBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Money in hand",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "₹${formatInr(summary.availableCashBalanceInr)}",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("finance_available_balance"),
                            )
                        }

                        if (summary.securityDepositsHeldInr > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.subtleSurface,
                                modifier = Modifier.testTag("finance_deposits_held_badge"),
                            ) {
                                Text(
                                    text = "Deposits held: ₹${formatInr(summary.securityDepositsHeldInr)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Actual received",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "₹${formatInr(summary.actualIncomeReceivedInr)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Money spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "₹${formatInr(summary.totalExpensesInr)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = semantic.wicket,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Still due",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "₹${formatInr(summary.outstandingEntryFeesInr)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if (summary.outstandingEntryFeesInr > 0) semantic.gold else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (summary.reentryFeesCollectedInr > 0 || summary.withdrawnRetainedInr > 0) {
                        Text(
                            text = listOfNotNull(
                                summary.reentryFeesCollectedInr.takeIf { it > 0 }?.let { "Re-entry fees: ₹${formatInr(it)}" },
                                summary.withdrawnRetainedInr.takeIf { it > 0 }?.let { "Withdrawn retained: ₹${formatInr(it)}" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 2. Primary financial actions (3 side-by-side equal-width actions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    selectedRegId = null
                    activeModal = FinanceModalKind.RECORD_PAYMENT
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_record_payment_btn"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Collect fee", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = { activeModal = FinanceModalKind.RECORD_EXPENSE },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_record_expense_btn"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(CricHubIcons.Wallet, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Add expense", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = { activeModal = FinanceModalKind.ADD_INCOME },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_add_income_btn"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Add income", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }
        }

        // Secondary actions bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { activeModal = FinanceModalKind.RECORD_REFUND },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_record_refund_btn"),
            ) { Text("Refund", maxLines = 1, style = MaterialTheme.typography.labelMedium) }

            OutlinedButton(
                onClick = { activeModal = FinanceModalKind.LEDGER_HISTORY },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1.2f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_ledger_btn"),
            ) { Text("Transactions (${overview.transactions.size})", maxLines = 1, style = MaterialTheme.typography.labelMedium) }

            OutlinedButton(
                onClick = { activeModal = FinanceModalKind.FINANCIAL_SUMMARY },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("finance_export_report_btn"),
            ) { Text("Report", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
        }

        // 3. Team entry fees section
        CricHubCard(modifier = Modifier.testTag("finance_team_fees_card")) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Team entry fees",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    TextButton(
                        onClick = {
                            selectedRegId = null
                            activeModal = FinanceModalKind.RECORD_PAYMENT
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) { Text("Collect fee") }
                }

                // Sub-metrics row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricCell(
                        label = "Collected",
                        value = "₹${formatInr(summary.totalCollectedInr)}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell(
                        label = "Still due",
                        value = "₹${formatInr(summary.outstandingEntryFeesInr)}",
                        accent = if (summary.outstandingEntryFeesInr > 0) semantic.wicket else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Collection progress bar (strictly 0f when collected or expected is 0)
                val collectionProgress = if (summary.expectedEntryFeesInr <= 0 || summary.totalCollectedInr <= 0) {
                    0f
                } else {
                    (summary.totalCollectedInr.toFloat() / summary.expectedEntryFeesInr).coerceIn(0f, 1f)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { collectionProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .testTag("finance_collection_progress"),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = semantic.subtleSurface,
                    )
                    Text(
                        text = "$fullyPaidCount of $confirmedCount confirmed teams paid in full",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Filter chips
                if (summary.teamBreakdowns.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TeamFeeFilter.entries.forEach { f ->
                            FilterChip(
                                selected = feeFilter == f,
                                onClick = { feeFilter = f },
                                label = {
                                    Text(
                                        text = when (f) {
                                            TeamFeeFilter.ALL -> "All (${summary.teamBreakdowns.size})"
                                            TeamFeeFilter.UNPAID -> "Unpaid"
                                            TeamFeeFilter.PARTIAL -> "Partial"
                                            TeamFeeFilter.PAID -> "Paid"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                // Team-wise payment status list
                if (summary.teamBreakdowns.isEmpty()) {
                    Text(
                        text = "No teams added yet. Add teams in the Teams tab to track entry fee collections.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (filteredTeamBreakdowns.isEmpty()) {
                    Text(
                        text = "No teams matching selected payment filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filteredTeamBreakdowns.forEachIndexed { idx, tb ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = semantic.subtleSurface,
                                ) {
                                    Text(
                                        text = TeamSelectionEngine.deriveShortName(tb.registration.teamName).take(3),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = ScoreMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tb.registration.teamName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "₹${formatInr(tb.netReceivedInr)} / ₹${formatInr(tb.agreedFeeInr)} paid",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (tb.outstandingInr == 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = semantic.mintTint,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = CricHubIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = "Paid",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "₹${formatInr(tb.outstandingInr)} due",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = ScoreMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = semantic.gold,
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                selectedRegId = tb.registration.id
                                                activeModal = FinanceModalKind.RECORD_PAYMENT
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("finance_team_pay_${tb.registration.id}"),
                                        ) {
                                            Text("Collect fee", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        if (idx < filteredTeamBreakdowns.lastIndex) {
                            HorizontalDivider(color = semantic.cardBorder)
                        }
                    }
                }

                if (summary.outstandingEntryFeesInr > 0) {
                    OutlinedButton(
                        onClick = { activeModal = FinanceModalKind.PAYMENT_REMINDER },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("finance_remind_btn"),
                    ) {
                        Icon(CricHubIcons.MessageCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantic.live)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remind teams")
                    }
                }
            }
        }

        // 4. Tournament budget section
        val isFullCapacity = plannerMode == BudgetScenarioMode.FULL_CAPACITY
        val entryRevenue = if (isFullCapacity) {
            (summary.fullCapacityEntryFeesInr - summary.totalWaivedInr).coerceAtLeast(0)
        } else {
            (summary.expectedEntryFeesInr - summary.totalWaivedInr).coerceAtLeast(0)
        }
        val expectedSponsorships = summary.sponsorshipAndIncomeInr + summary.plannedSponsorshipAndIncomeInr
        val totalExpectedRevenue = entryRevenue + expectedSponsorships
        val activeSurplusDeficit = if (isFullCapacity) {
            summary.fullCapacityProjectedSurplusDeficitInr
        } else {
            summary.projectedSurplusDeficitInr
        }

        CricHubCard(modifier = Modifier.testTag("finance_budget_planner_card")) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tournament budget",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Will you have enough money for the tournament?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { budgetExpanded = !budgetExpanded },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.ChevronDown,
                            contentDescription = "Toggle budget details",
                            modifier = Modifier.clip(CircleShape),
                        )
                    }
                }

                // Scenario toggle pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = { plannerMode = BudgetScenarioMode.CONFIRMED_TEAMS },
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isFullCapacity) semantic.mintTint else semantic.subtleSurface,
                        border = BorderStroke(1.dp, if (!isFullCapacity) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("finance_planner_confirmed_mode"),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = "Confirmed teams ($confirmedCount)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (!isFullCapacity) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Surface(
                        onClick = { plannerMode = BudgetScenarioMode.FULL_CAPACITY },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFullCapacity) semantic.mintTint else semantic.subtleSurface,
                        border = BorderStroke(1.dp, if (isFullCapacity) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("finance_planner_capacity_mode"),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = "All ${overview.config.maxTeams} teams",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isFullCapacity) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = budgetExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = semantic.cardBorder)

                        PlannerRow(
                            label = "Expected entry fees",
                            value = "₹${formatInr(entryRevenue)}",
                        )
                        PlannerRow(
                            label = "Sponsor money",
                            value = "₹${formatInr(expectedSponsorships)}",
                        )
                        PlannerRow(
                            label = "Total expected money",
                            value = "₹${formatInr(totalExpectedRevenue)}",
                            emphasized = true,
                        )

                        HorizontalDivider(color = semantic.cardBorder)

                        PlannerRow(
                            label = "Prize money",
                            value = "₹${formatInr(summary.configuredPrizePoolInr)}",
                        )
                        PlannerRow(
                            label = "Other expenses",
                            value = "₹${formatInr((summary.totalExpensesInr - summary.prizePayoutsInr).coerceAtLeast(0) + summary.nonPrizePlannedExpensesInr)}",
                        )

                        HorizontalDivider(color = semantic.cardBorder)

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (activeSurplusDeficit < 0) semantic.gold.copy(alpha = 0.14f) else semantic.mintTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("finance_planner_projection_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (activeSurplusDeficit < 0) {
                                            "Money still needed: ₹${formatInr(-activeSurplusDeficit)}"
                                        } else {
                                            "Expected money left: ₹${formatInr(activeSurplusDeficit)}"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (activeSurplusDeficit < 0) semantic.gold else MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = if (activeSurplusDeficit < 0) {
                                            "Projected shortfall (not guaranteed) — collect fees or add sponsor."
                                        } else {
                                            "Projection only (if all planned fees and sponsors realize)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (activeSurplusDeficit < 0) {
                                    TextButton(
                                        onClick = { activeModal = FinanceModalKind.ADD_INCOME },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) { Text("+ Sponsor") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Recent transactions section
        CricHubCard(modifier = Modifier.testTag("finance_recent_transactions_card")) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recent transactions",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    TextButton(
                        onClick = { activeModal = FinanceModalKind.LEDGER_HISTORY },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) { Text("View all >") }
                }
                if (recentTransactions.isEmpty()) {
                    Text(
                        text = "No transactions recorded yet. Collect an entry fee or log an expense above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    recentTransactions.forEachIndexed { idx, tx ->
                        val isInflow = tx.kind in listOf(
                            TransactionKind.ENTRY_PAYMENT,
                            TransactionKind.ADVANCE_PAYMENT,
                            TransactionKind.REENTRY_FEE,
                            TransactionKind.SECURITY_DEPOSIT,
                            TransactionKind.SPONSORSHIP,
                            TransactionKind.OTHER_INCOME,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = listOfNotNull(tx.category.ifBlank { tx.kind.label }, tx.teamName).joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(tx.method.label)
                                        if (tx.isPlanned) append(" · Planned")
                                        if (tx.reversesTxId != null) append(" · Reversal")
                                        if (tx.referenceNote.isNotBlank()) append(" · ${tx.referenceNote}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${if (isInflow) "+" else "-"}₹${formatInr(tx.amountInr)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (isInflow) MaterialTheme.colorScheme.primary else semantic.wicket,
                            )
                        }
                        if (idx < recentTransactions.lastIndex) {
                            HorizontalDivider(color = semantic.cardBorder)
                        }
                    }
                }
            }
        }
    }

    when (activeModal) {
        FinanceModalKind.RECORD_PAYMENT -> TeamTransactionSheet(
            title = "Collect team fee / deposit",
            overview = overview,
            initialRegId = selectedRegId,
            allowedKinds = listOf(
                TransactionKind.ENTRY_PAYMENT,
                TransactionKind.ADVANCE_PAYMENT,
                TransactionKind.REENTRY_FEE,
                TransactionKind.SECURITY_DEPOSIT,
                TransactionKind.WAIVER,
            ),
            onDismiss = ::closeModal,
            onSubmit = { kind, amount, regId, method, note ->
                scope.launch {
                    val res = onRecordTransaction(kind, amount, regId, kind.label, method, note, false)
                    res.fold(
                        onSuccess = {
                            closeModal()
                            Toast.makeText(context, "Payment saved", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() },
                    )
                }
            },
        )

        FinanceModalKind.RECORD_REFUND -> TeamTransactionSheet(
            title = "Record refund / deposit return",
            overview = overview,
            initialRegId = selectedRegId,
            allowedKinds = listOf(TransactionKind.REFUND, TransactionKind.DEPOSIT_REFUND),
            onDismiss = ::closeModal,
            onSubmit = { kind, amount, regId, method, note ->
                scope.launch {
                    val res = onRecordTransaction(kind, amount, regId, kind.label, method, note, false)
                    res.fold(
                        onSuccess = {
                            closeModal()
                            Toast.makeText(context, "Refund saved", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() },
                    )
                }
            },
        )

        FinanceModalKind.RECORD_EXPENSE -> GeneralLedgerSheet(
            title = "Add expense",
            categories = listOf("Prize money", "Trophies", "Ground preparation or rent", "Cricket equipment and balls", "Umpires", "Food and water", "Sound system", "Lighting", "Other"),
            allowPlannedToggle = true,
            plannedToggleTitle = "Planned expense",
            plannedToggleSubtitle = "Include in tournament budget forecast without deducting cash yet.",
            kinds = listOf(TransactionKind.EXPENSE, TransactionKind.PRIZE_PAYOUT),
            onDismiss = ::closeModal,
            onSubmit = { kind, category, amount, method, note, isPlanned ->
                scope.launch {
                    val res = onRecordTransaction(kind, amount, null, category, method, note, isPlanned)
                    res.fold(
                        onSuccess = {
                            closeModal()
                            Toast.makeText(context, if (isPlanned) "Planned expense saved" else "Expense saved", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() },
                    )
                }
            },
        )

        FinanceModalKind.ADD_INCOME -> GeneralLedgerSheet(
            title = "Add income",
            categories = listOf("Sponsorship", "Donations", "Other income"),
            allowPlannedToggle = true,
            plannedToggleTitle = "Promised sponsor money / pledge",
            plannedToggleSubtitle = "Include in expected budget forecast before receiving funds.",
            kinds = listOf(TransactionKind.SPONSORSHIP, TransactionKind.OTHER_INCOME),
            onDismiss = ::closeModal,
            onSubmit = { kind, category, amount, method, note, isPlanned ->
                scope.launch {
                    val res = onRecordTransaction(kind, amount, null, category, method, note, isPlanned)
                    res.fold(
                        onSuccess = {
                            closeModal()
                            Toast.makeText(context, if (isPlanned) "Promised income saved" else "Income saved", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() },
                    )
                }
            },
        )

        FinanceModalKind.LEDGER_HISTORY -> LedgerHistorySheet(
            transactions = overview.transactions,
            onDismiss = ::closeModal,
            onReverse = { txId ->
                scope.launch {
                    val res = onReverseTransaction(txId)
                    res.fold(
                        onSuccess = { Toast.makeText(context, "Reversal entry recorded", Toast.LENGTH_SHORT).show() },
                        onFailure = { Toast.makeText(context, it.message ?: "Unable to reverse", Toast.LENGTH_SHORT).show() },
                    )
                }
            },
        )

        FinanceModalKind.FINANCIAL_SUMMARY -> FinancialSummarySheet(
            overview = overview,
            onDismiss = ::closeModal,
            onShare = { reportText -> CardShareManager.launchTextShare(context, reportText) },
        )

        FinanceModalKind.PAYMENT_REMINDER -> PaymentReminderSheet(
            overview = overview,
            onDismiss = ::closeModal,
            onSend = { teamName, captainMobile, amountDue ->
                launchTeamReminder(teamName, captainMobile, amountDue)
                closeModal()
            },
        )

        null -> Unit
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CricHubThemeTokens.colors.subtleSurface,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                color = accent,
            )
        }
    }
}

@Composable
private fun PlannerRow(
    label: String,
    value: String,
    emphasized: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (emphasized) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
