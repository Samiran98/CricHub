package com.crichub.app.feature.tournaments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectEntryFeeSheet(
    overview: TournamentOverview,
    initialRegId: String?,
    onDismiss: () -> Unit,
    onSubmit: (TransactionKind, Int, String, PaymentMethod, String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val activeRegs = remember(overview.registrations) {
        overview.registrations.filter { it.status == RegistrationStatus.CONFIRMED || it.status == RegistrationStatus.PENDING_CONFIRMATION }
            .ifEmpty { overview.registrations }
    }
    val breakdownsById = remember(overview.financialSummary) {
        overview.financialSummary.teamBreakdowns.associateBy { it.registration.id }
    }

    var regId by remember(initialRegId) { mutableStateOf(initialRegId ?: activeRegs.firstOrNull()?.id.orEmpty()) }
    val selectedBreakdown = breakdownsById[regId]
    val selectedReg = activeRegs.firstOrNull { it.id == regId }

    val totalFee = selectedBreakdown?.agreedFeeInr ?: selectedReg?.agreedFeeInr ?: overview.entity.entryFeeInr
    val alreadyPaid = selectedBreakdown?.netReceivedInr ?: 0
    val remainingFee = (totalFee - alreadyPaid).coerceAtLeast(0)

    var amountInput by remember(regId) {
        mutableStateOf(if (remainingFee > 0) remainingFee.toString() else "")
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var selectedFeeKind by remember { mutableStateOf(TransactionKind.ENTRY_PAYMENT) }

    val enteredAmount = amountInput.toIntOrNull() ?: 0
    val remainingAfterPayment = if (selectedFeeKind == TransactionKind.ENTRY_PAYMENT) {
        (remainingFee - enteredAmount).coerceAtLeast(0)
    } else {
        remainingFee
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = "Collect team payment", onDismiss = onDismiss)

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        TransactionKind.ENTRY_PAYMENT to "Entry fee",
                        TransactionKind.REENTRY_FEE to "Re-entry fee",
                        TransactionKind.SECURITY_DEPOSIT to "Security deposit",
                    ).forEach { (kindOpt, labelOpt) ->
                        FilterChip(
                            selected = selectedFeeKind == kindOpt,
                            onClick = {
                                selectedFeeKind = kindOpt
                                if (kindOpt != TransactionKind.ENTRY_PAYMENT) {
                                    amountInput = ""
                                }
                            },
                            label = { Text(labelOpt) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (activeRegs.isEmpty()) {
                    Text("No teams registered yet. Add a team first in the Teams tab.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = "Team",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Team selector chips / dropdown
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeRegs.forEach { reg ->
                            FilterChip(
                                selected = regId == reg.id,
                                onClick = { regId = reg.id },
                                label = { Text(reg.teamName) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    // Green summary box
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.mintTint,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Entry fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("₹${formatInr(totalFee)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Already paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("₹${formatInr(alreadyPaid)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold))
                            }
                            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Remaining fee", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "₹${formatInr(remainingFee)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (remainingFee > 0) semantic.wicket else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    // Amount received input
                    CricHubOutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter(Char::isDigit).take(7) },
                        label = { Text("Amount received") },
                        singleLine = true,
                        leadingIcon = {
                            Text(
                                text = "₹",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("collect_fee_amount_input"),
                    )

                    // Quick amount shortcut buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val quickAmounts = listOf(200, 500)
                        quickAmounts.forEach { amt ->
                            OutlinedButton(
                                onClick = { amountInput = amt.toString() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Text("₹$amt")
                            }
                        }
                        OutlinedButton(
                            onClick = { amountInput = remainingFee.toString() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Full amount")
                        }
                    }

                    // Payment method radio options
                    Text(
                        text = "Payment method",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.OTHER).forEach { pm ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                RadioButton(
                                    selected = method == pm,
                                    onClick = { method = pm },
                                )
                                Text(
                                    text = pm.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            }
                        }
                    }

                    // Note input
                    CricHubOutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. Advance received from captain") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Remaining after payment
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Remaining after payment",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "₹${formatInr(remainingAfterPayment)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (remainingAfterPayment == 0) MaterialTheme.colorScheme.primary else semantic.wicket,
                        )
                    }

                    // Save payment action
                    Button(
                        onClick = {
                            if (enteredAmount > 0 && regId.isNotBlank()) {
                                val kind = when (selectedFeeKind) {
                                    TransactionKind.REENTRY_FEE -> TransactionKind.REENTRY_FEE
                                    TransactionKind.SECURITY_DEPOSIT -> TransactionKind.SECURITY_DEPOSIT
                                    else -> if (alreadyPaid == 0 && enteredAmount < totalFee) {
                                        TransactionKind.ADVANCE_PAYMENT
                                    } else {
                                        TransactionKind.ENTRY_PAYMENT
                                    }
                                }
                                onSubmit(kind, enteredAmount, regId, method, note)
                            }
                        },
                        enabled = enteredAmount > 0 && regId.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("collect_fee_save_btn"),
                    ) {
                        Text("Save payment", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }

                    Text(
                        text = "Records money already received. No online payment is processed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TeamTransactionSheet(
    title: String,
    overview: TournamentOverview,
    initialRegId: String?,
    allowedKinds: List<TransactionKind>,
    onDismiss: () -> Unit,
    onSubmit: (TransactionKind, Int, String, PaymentMethod, String) -> Unit,
) {
    if (allowedKinds.contains(TransactionKind.ENTRY_PAYMENT) || allowedKinds.contains(TransactionKind.ADVANCE_PAYMENT)) {
        CollectEntryFeeSheet(
            overview = overview,
            initialRegId = initialRegId,
            onDismiss = onDismiss,
            onSubmit = onSubmit,
        )
        return
    }

    val semantic = CricHubThemeTokens.colors
    val activeRegs = remember(overview.registrations) { overview.registrations }
    val breakdownsById = remember(overview.financialSummary) {
        overview.financialSummary.teamBreakdowns.associateBy { it.registration.id }
    }
    var regId by remember(initialRegId) { mutableStateOf(initialRegId ?: activeRegs.firstOrNull()?.id.orEmpty()) }
    var kind by remember { mutableStateOf(allowedKinds.first()) }
    val selectedBreakdown = breakdownsById[regId]

    var amountInput by remember(regId, kind) {
        mutableStateOf(
            when {
                kind == TransactionKind.REFUND -> (selectedBreakdown?.netReceivedInr ?: 0).takeIf { it > 0 }?.toString().orEmpty()
                (selectedBreakdown?.outstandingInr ?: 0) > 0 -> selectedBreakdown?.outstandingInr.toString()
                overview.entity.entryFeeInr > 0 -> overview.entity.entryFeeInr.toString()
                else -> ""
            },
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = title, onDismiss = onDismiss)
                if (activeRegs.isEmpty()) {
                    Text("No teams registered yet. Add a team first.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    if (allowedKinds.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            allowedKinds.forEach { k ->
                                FilterChip(
                                    selected = kind == k,
                                    onClick = { kind = k },
                                    label = { Text(k.label) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                        }
                    }

                    Text("Select team", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeRegs.forEach { reg ->
                            FilterChip(
                                selected = regId == reg.id,
                                onClick = { regId = reg.id },
                                label = { Text(reg.teamName) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    selectedBreakdown?.let { tb ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.subtleSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Paid ₹${formatInr(tb.netReceivedInr)} / ₹${formatInr(tb.agreedFeeInr)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (tb.outstandingInr > 0) "Due ₹${formatInr(tb.outstandingInr)}" else "Settled",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (tb.outstandingInr > 0) semantic.wicket else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    CricHubOutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter(Char::isDigit).take(7) },
                        label = { Text("Amount (₹) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = method == pm,
                                onClick = { method = pm },
                                label = { Text(pm.label) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                    CricHubOutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Reason / reference note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val amt = amountInput.toIntOrNull() ?: 0
                            if (amt > 0 && regId.isNotBlank()) onSubmit(kind, amt, regId, method, note)
                        },
                        enabled = (amountInput.toIntOrNull() ?: 0) > 0 && regId.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize(),
                    ) { Text("Save entry") }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeneralLedgerSheet(
    title: String,
    categories: List<String>,
    allowPlannedToggle: Boolean,
    plannedToggleTitle: String = "Planned budget item",
    plannedToggleSubtitle: String = "Include in projected budget without changing actual cash yet.",
    kinds: List<TransactionKind>,
    onDismiss: () -> Unit,
    onSubmit: (TransactionKind, String, Int, PaymentMethod, String, Boolean) -> Unit,
) {
    var kind by remember { mutableStateOf(kinds.first()) }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var customCategory by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var isPlanned by remember { mutableStateOf(false) }

    val finalCategory = if (selectedCategory == "Other" && customCategory.isNotBlank()) {
        customCategory.trim()
    } else {
        selectedCategory
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = title, onDismiss = onDismiss)
                if (kinds.size > 1) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        kinds.forEach { k ->
                            FilterChip(
                                selected = kind == k,
                                onClick = { kind = k },
                                label = { Text(k.label) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (selectedCategory == "Other") {
                    CricHubOutlinedTextField(
                        value = customCategory,
                        onValueChange = { customCategory = it },
                        label = { Text("Specify category name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                CricHubOutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter(Char::isDigit).take(7) },
                    label = { Text("Amount (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (allowPlannedToggle) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plannedToggleTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = plannedToggleSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = isPlanned, onCheckedChange = { isPlanned = it })
                    }
                }

                CricHubOutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / payee / sponsor name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val amt = amountInput.toIntOrNull() ?: 0
                        if (amt > 0) onSubmit(kind, finalCategory, amt, method, note, isPlanned)
                    },
                    enabled = (amountInput.toIntOrNull() ?: 0) > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize(),
                ) { Text("Save entry") }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LedgerHistorySheet(
    transactions: List<TournamentTransaction>,
    onDismiss: () -> Unit,
    onReverse: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var confirmReverseId by remember { mutableStateOf<String?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val reversedIds = remember(transactions) { transactions.mapNotNull { it.reversesTxId }.toSet() }
    val filtered = remember(transactions, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        transactions.sortedByDescending { it.timestampMillis }.filter { tx ->
            val matchesFilter = when (filter) {
                "Income" -> !tx.isPlanned && tx.kind in listOf(
                    TransactionKind.ENTRY_PAYMENT,
                    TransactionKind.ADVANCE_PAYMENT,
                    TransactionKind.REENTRY_FEE,
                    TransactionKind.SECURITY_DEPOSIT,
                    TransactionKind.SPONSORSHIP,
                    TransactionKind.OTHER_INCOME,
                )
                "Expenses" -> !tx.isPlanned && tx.kind in listOf(
                    TransactionKind.EXPENSE,
                    TransactionKind.PRIZE_PAYOUT,
                    TransactionKind.REFUND,
                    TransactionKind.DEPOSIT_REFUND,
                )
                "Planned" -> tx.isPlanned
                "Prizes" -> tx.kind == TransactionKind.PRIZE_PAYOUT || tx.category.contains("prize", ignoreCase = true)
                else -> true
            }
            val matchesSearch = q.isBlank() ||
                tx.category.lowercase().contains(q) ||
                (tx.teamName?.lowercase()?.contains(q) == true) ||
                tx.referenceNote.lowercase().contains(q) ||
                tx.kind.label.lowercase().contains(q) ||
                tx.method.label.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CricHubBottomSheetHeader(title = "Transactions (${transactions.size})", onDismiss = onDismiss)

            CricHubOutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search team, category, or note...") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = CricHubIcons.Search,
                        contentDescription = "Search transactions",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(CricHubIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finance_ledger_search_input"),
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Income", "Expenses", "Planned", "Prizes").forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }

            if (filtered.isEmpty()) {
                Text(
                    text = if (searchQuery.isNotBlank()) "No transactions matching \"$searchQuery\"." else "No transactions recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                filtered.forEach { tx ->
                    val isReversed = tx.id in reversedIds || tx.reversesTxId != null
                    val isInflow = tx.kind in listOf(
                        TransactionKind.ENTRY_PAYMENT,
                        TransactionKind.ADVANCE_PAYMENT,
                        TransactionKind.REENTRY_FEE,
                        TransactionKind.SECURITY_DEPOSIT,
                        TransactionKind.SPONSORSHIP,
                        TransactionKind.OTHER_INCOME,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finance_ledger_tx_${tx.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = listOfNotNull(tx.category.ifBlank { tx.kind.label }, tx.teamName).joinToString(" · "),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    if (tx.isPlanned) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = semantic.gold.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = "Planned",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                color = semantic.gold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(dateFormat.format(Date(tx.timestampMillis)))
                                        append(" · ${tx.method.label}")
                                        if (tx.referenceNote.isNotBlank()) append(" · ${tx.referenceNote}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (isInflow) "+" else "-"}₹${formatInr(tx.amountInr)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = when {
                                        isReversed -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isInflow -> MaterialTheme.colorScheme.primary
                                        else -> semantic.wicket
                                    },
                                )
                                if (!isReversed) {
                                    TextButton(
                                        onClick = { confirmReverseId = tx.id },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Reverse", color = semantic.wicket, style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    Text(
                                        text = "Reversed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    confirmReverseId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmReverseId = null },
            title = { Text("Reverse transaction?") },
            text = { Text("This adds a permanent reversal entry so financial totals update accurately while preserving audit history.") },
            confirmButton = {
                TextButton(onClick = { onReverse(id); confirmReverseId = null }) { Text("Reverse entry") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReverseId = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinancialSummarySheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onShare: (String) -> Unit,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val s = overview.financialSummary

    val reportText = remember(overview, s) {
        buildString {
            append("${overview.entity.name} — Tournament Finance Report\n")
            append("Confirmed Teams: ${overview.registrations.count { it.status.name == "CONFIRMED" }} / ${overview.config.maxTeams}\n\n")
            append("MONEY SUMMARY\n")
            append("• Money in hand: ₹${formatInr(s.availableCashBalanceInr)}\n")
            append("• Money received: ₹${formatInr(s.actualIncomeReceivedInr)}\n")
            append("  - Entry fees collected: ₹${formatInr(s.totalCollectedInr)}\n")
            append("  - Sponsor money: ₹${formatInr(s.sponsorshipAndIncomeInr)}\n")
            append("• Money spent: ₹${formatInr(s.totalExpensesInr)} (Prize money paid: ₹${formatInr(s.prizePayoutsInr)})\n\n")
            append("TOURNAMENT BUDGET\n")
            append("• Confirmed team entry fees: ₹${formatInr(s.expectedEntryFeesInr)} (Fees still due: ₹${formatInr(s.outstandingEntryFeesInr)})\n")
            append("• Full-capacity entry fees: ₹${formatInr(s.fullCapacityEntryFeesInr)}\n")
            append("• Planned sponsor money: ₹${formatInr(s.plannedSponsorshipAndIncomeInr)}\n")
            append("• Planned expenses: ₹${formatInr(s.plannedExpensesInr)}\n")
            append("• Prize money to pay: ₹${formatInr(s.outstandingPrizeObligationsInr)}\n")
            append("• Expected money left (Confirmed): ₹${formatInr(s.projectedSurplusDeficitInr)}\n")
            append("• Expected money left (Full Capacity): ₹${formatInr(s.fullCapacityProjectedSurplusDeficitInr)}")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CricHubBottomSheetHeader(title = "Downloadable finance report", onDismiss = onDismiss)

            Text(
                text = "MONEY SUMMARY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = MaterialTheme.colorScheme.primary,
            )
            SummaryLine("Money received", "₹${formatInr(s.actualIncomeReceivedInr)}", bold = true)
            SummaryLine("  Entry fees collected", "₹${formatInr(s.totalCollectedInr)}")
            if (s.reentryFeesCollectedInr > 0) {
                SummaryLine("  Re-entry fees collected", "₹${formatInr(s.reentryFeesCollectedInr)}")
            }
            SummaryLine("  Sponsor money", "₹${formatInr(s.sponsorshipAndIncomeInr)}")
            SummaryLine("  Refunds issued", "₹${formatInr(s.totalRefundedInr)}")
            SummaryLine("Money spent", "₹${formatInr(s.totalExpensesInr)}")
            SummaryLine("Money in hand", "₹${formatInr(s.availableCashBalanceInr)}", bold = true)
            if (s.securityDepositsHeldInr > 0) {
                SummaryLine("Security deposits held (separate)", "₹${formatInr(s.securityDepositsHeldInr)}")
            }

            HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "TOURNAMENT BUDGET (PROJECTION — NOT GUARANTEED)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = MaterialTheme.colorScheme.primary,
            )
            SummaryLine("Confirmed team fees", "₹${formatInr((s.expectedEntryFeesInr - s.totalWaivedInr).coerceAtLeast(0))}")
            SummaryLine("Full-capacity entry fees", "₹${formatInr(s.fullCapacityEntryFeesInr)}")
            SummaryLine("Fees still due", "₹${formatInr(s.outstandingEntryFeesInr)}")
            SummaryLine("Planned sponsor money", "₹${formatInr(s.plannedSponsorshipAndIncomeInr)}")
            SummaryLine("Planned expenses", "₹${formatInr(s.plannedExpensesInr)}")
            SummaryLine("Prize money to pay", "₹${formatInr(s.outstandingPrizeObligationsInr)}")
            HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(vertical = 4.dp))
            SummaryLine("Projected surplus/deficit (Confirmed)", "₹${formatInr(s.projectedSurplusDeficitInr)}", bold = true)
            SummaryLine("Projected surplus/deficit (Full Capacity)", "₹${formatInr(s.fullCapacityProjectedSurplusDeficitInr)}", bold = true)

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Tournament Finance Report", reportText))
                        Toast.makeText(context, "Report copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("finance_copy_report_btn"),
                ) {
                    Icon(CricHubIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy report")
                }
                Button(
                    onClick = { onShare(reportText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("finance_share_report_btn"),
                ) {
                    Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export report")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PaymentReminderSheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onSend: (teamName: String, captainMobile: String?, amountDue: Int) -> Unit,
) {
    val dueTeams = remember(overview.financialSummary) {
        overview.financialSummary.teamBreakdowns.filter { it.outstandingInr > 0 }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CricHubBottomSheetHeader(title = "Remind teams", onDismiss = onDismiss)
            if (dueTeams.isEmpty()) {
                Text("All confirmed teams are paid in full!", style = MaterialTheme.typography.bodyMedium)
            } else {
                dueTeams.forEach { tb ->
                    CricHubCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tb.registration.teamName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "Fees still due ₹${formatInr(tb.outstandingInr)} · ${tb.registration.captainMobile.ifBlank { "Share via app" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    onSend(
                                        tb.registration.teamName,
                                        tb.registration.captainMobile.takeIf { it.isNotBlank() },
                                        tb.outstandingInr,
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(CricHubIcons.MessageCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Remind")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
