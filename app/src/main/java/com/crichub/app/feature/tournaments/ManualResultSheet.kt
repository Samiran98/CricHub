package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.ManualResultType
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubmitMatchResultSheet(
    fixture: TournamentFixture,
    isCorrection: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: suspend (ManualResultSubmission) -> Result<Unit>,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()

    var resultType by remember(fixture.id) {
        mutableStateOf(fixture.manualResultType ?: ManualResultType.NORMAL_WIN)
    }
    var selectedWinner by remember(fixture.id) {
        mutableStateOf(
            fixture.winnerName?.takeIf {
                it.equals(fixture.teamAName, ignoreCase = true) || it.equals(fixture.teamBName, ignoreCase = true)
            } ?: ""
        )
    }
    var teamAScore by remember(fixture.id) { mutableStateOf("") }
    var teamAOvers by remember(fixture.id) { mutableStateOf("") }
    var teamBScore by remember(fixture.id) { mutableStateOf("") }
    var teamBOvers by remember(fixture.id) { mutableStateOf("") }
    var winningMargin by remember(fixture.id) { mutableStateOf(fixture.manualMargin) }
    var notes by remember(fixture.id) { mutableStateOf(fixture.manualNotes) }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var overrideDeliveryCount by remember { mutableStateOf<Int?>(null) }

    val requiresWinner = resultType != ManualResultType.ABANDONED
    val canConfirm = !isSubmitting && (!requiresWinner || selectedWinner.isNotBlank())

    fun performSubmit(overrideExistingDeliveries: Boolean) {
        if (isSubmitting) return
        if (requiresWinner && selectedWinner.isBlank()) {
            errorMsg = "Select the winning team before confirming."
            return
        }
        isSubmitting = true
        errorMsg = null
        val submission = ManualResultSubmission(
            fixtureId = fixture.id,
            resultType = resultType,
            winnerName = if (requiresWinner) selectedWinner else null,
            teamAScore = teamAScore.trim(),
            teamAOvers = teamAOvers.trim(),
            teamBScore = teamBScore.trim(),
            teamBOvers = teamBOvers.trim(),
            winningMargin = winningMargin.trim(),
            notes = notes.trim(),
            overrideExistingDeliveries = overrideExistingDeliveries,
        )
        scope.launch {
            onSubmit(submission).fold(
                onSuccess = {
                    isSubmitting = false
                    overrideDeliveryCount = null
                    onDismiss()
                },
                onFailure = { err ->
                    isSubmitting = false
                    val raw = err.message.orEmpty()
                    if (raw.startsWith("SCORED_MATCH_OVERRIDE_REQUIRED:")) {
                        overrideDeliveryCount = raw.substringAfter(":").toIntOrNull() ?: 1
                    } else {
                        errorMsg = raw.ifBlank { "Unable to submit match result." }
                    }
                },
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp)
                    .testTag("submit_manual_result_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = if (isCorrection) "Correct Match Result" else "Submit Match Result",
                    onDismiss = { if (!isSubmitting) onDismiss() },
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.mintTint.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Match ${fixture.matchNumber} · ${fixture.roundName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${fixture.teamAName} vs ${fixture.teamBName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Official manual declaration — advances winner without creating fake ball-by-ball statistics or scorecards.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Result type",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ManualResultType.entries.forEach { type ->
                        FilterChip(
                            selected = resultType == type,
                            onClick = { resultType = type },
                            label = { Text(type.label, maxLines = 1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("manual_result_type_${type.name.lowercase()}"),
                        )
                    }
                }

                if (requiresWinner) {
                    Text(
                        text = if (resultType == ManualResultType.TIE_RESOLVED) {
                            "Winning team (after Super Over / tie-breaker)"
                        } else {
                            "Winning team"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    listOf(
                        "manual_result_winner_a" to fixture.teamAName,
                        "manual_result_winner_b" to fixture.teamBName,
                    ).forEach { (tag, teamName) ->
                        val isSelected = selectedWinner.equals(teamName, ignoreCase = true)
                        Surface(
                            onClick = { selectedWinner = teamName },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag(tag),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RadioButton(selected = isSelected, onClick = null)
                                Text(
                                    text = teamName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Abandoned / No result closes the fixture cleanly without automatically advancing either team.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                Text(
                    text = "Optional score & margin",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Leave blank if you only want to declare the winning team.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CricHubOutlinedTextField(
                        value = teamAScore,
                        onValueChange = { teamAScore = it },
                        label = { Text("${fixture.teamAName} score") },
                        placeholder = { Text("118/5") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("manual_result_score_a"),
                    )
                    CricHubOutlinedTextField(
                        value = teamAOvers,
                        onValueChange = { teamAOvers = it },
                        label = { Text("Overs") },
                        placeholder = { Text("8.0") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("manual_result_overs_a"),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CricHubOutlinedTextField(
                        value = teamBScore,
                        onValueChange = { teamBScore = it },
                        label = { Text("${fixture.teamBName} score") },
                        placeholder = { Text("104/7") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("manual_result_score_b"),
                    )
                    CricHubOutlinedTextField(
                        value = teamBOvers,
                        onValueChange = { teamBOvers = it },
                        label = { Text("Overs") },
                        placeholder = { Text("8.0") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("manual_result_overs_b"),
                    )
                }

                CricHubOutlinedTextField(
                    value = winningMargin,
                    onValueChange = { winningMargin = it },
                    label = { Text("Winning margin (optional)") },
                    placeholder = { Text("e.g. 14 runs or 4 wickets") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_result_margin"),
                )

                CricHubOutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Result notes (optional)") },
                    placeholder = { Text("e.g. Verified on paper scoresheet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_result_notes"),
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.wicket,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { if (!isSubmitting) onDismiss() },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { performSubmit(overrideExistingDeliveries = false) },
                        enabled = canConfirm,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("manual_result_confirm_btn"),
                    ) {
                        Text(if (isSubmitting) "Submitting…" else "Confirm Result")
                    }
                }
            }
        }
    }

    overrideDeliveryCount?.let { count ->
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) overrideDeliveryCount = null },
            modifier = Modifier.testTag("manual_result_override_dialog"),
            title = {
                Text(
                    text = "Override scored session?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = "This fixture already has $count scored ball${if (count == 1) "" else "s"} recorded. " +
                        "Submitting a manual result overrides live progression with your official organizer decision.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { performSubmit(overrideExistingDeliveries = true) },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("manual_result_override_confirm_btn"),
                ) {
                    Text("Authorize Override")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { overrideDeliveryCount = null },
                    enabled = !isSubmitting,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
