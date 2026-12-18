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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.CascadeScheduleShift
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnifiedMatchDetailSheet(
    overview: TournamentOverview,
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canEditFixtures: Boolean,
    canScore: Boolean,
    onDismiss: () -> Unit,
    onOpenSlotPicker: (String) -> Unit,
    onReschedule: suspend (dayNumber: Int, dateLabel: String, timeSlotLabel: String, venue: String) -> Result<Unit>,
    onApplyStatus: suspend (status: FixtureStatus, awardedWinnerName: String?, note: String) -> Result<List<ProgressionConflict>>,
    onCorrectResult: suspend (correctedWinnerName: String?, note: String) -> Result<List<ProgressionConflict>>,
    onOpenAdvancedEditor: () -> Unit,
    onLinkMatch: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onPrimaryAction: () -> Unit,
    onOpenManualResult: (() -> Unit)? = null,
    onRescheduleWithCascade: (suspend (
        dayNumber: Int,
        dateLabel: String,
        timeSlotLabel: String,
        venue: String,
        cascadeShifts: List<CascadeScheduleShift>,
    ) -> Result<Unit>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()

    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val hasRealScorecard = hasMatch && !fixture.isManualResult
    val setupPending = hasMatch && linkedMatch?.entity?.setupCompleted == false
    val displayStatus = fixture.resolvedDisplayStatus(linkedMatch?.entity?.setupCompleted)
    val isUnstarted = !fixture.isCompleted && !hasMatch && !fixture.isTerminalStatus

    val scheduleDays = remember(overview.entity.id, overview.config) {
        TournamentSchedulePlanner.availableScheduleDays(overview.entity, overview.config)
    }
    var selectedDay by remember(fixture.id) { mutableIntStateOf(fixture.dayNumber.coerceAtLeast(1)) }
    var dateLabel by remember(fixture.id) {
        mutableStateOf(
            fixture.dateLabel.ifBlank {
                scheduleDays.firstOrNull { it.dayNumber == fixture.dayNumber.coerceAtLeast(1) }?.dateLabel.orEmpty()
            }
        )
    }
    var timeSlot by remember(fixture.id) { mutableStateOf(fixture.timeSlotLabel) }
    var venue by remember(fixture.id) { mutableStateOf(fixture.venue.ifBlank { overview.entity.venue }) }
    var showResultCorrection by remember { mutableStateOf(false) }
    var correctedWinner by remember(fixture.id) { mutableStateOf(fixture.winnerName.orEmpty()) }
    var correctionNote by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    val endDateStr = remember(overview.entity.endDateLabel, overview.config.endDateLabel) {
        overview.config.endDateLabel.ifBlank { overview.entity.endDateLabel }
    }
    val scheduleValidation = remember(
        fixture,
        selectedDay,
        dateLabel,
        timeSlot,
        venue,
        overview.fixtures,
        scheduleDays,
        overview.entity.startDateLabel,
        endDateStr,
    ) {
        TournamentSchedulePlanner.validateScheduleChange(
            target = fixture,
            candidateDayNumber = selectedDay,
            candidateDateLabel = dateLabel,
            candidateTimeSlot = timeSlot,
            candidateVenue = venue,
            allFixtures = overview.fixtures,
            availableDays = scheduleDays,
            tournamentStartDate = overview.entity.startDateLabel,
            tournamentEndDate = endDateStr,
        )
    }
    val startEligibility = remember(fixture, overview.fixtures) {
        TournamentSchedulePlanner.evaluateMatchStartEligibility(fixture, overview.fixtures)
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
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Match ${fixture.matchNumber} · ${fixture.roundName}",
                    onDismiss = onDismiss,
                )

                // Status & Metadata strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = listOfNotNull(
                            "Day ${fixture.dayNumber.coerceAtLeast(1)}",
                            fixture.dateLabel.takeIf { it.isNotBlank() && !it.equals("Day ${fixture.dayNumber}", ignoreCase = true) },
                            fixture.timeSlotLabel.takeIf { it.isNotBlank() },
                            "${fixture.effectiveOversQuota} ov",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(shape = RoundedCornerShape(6.dp), color = semantic.mintTint) {
                        Text(
                            text = displayStatus.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Team Slots Section
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Matchup", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        listOf(
                            Triple("A", fixture.teamAName, fixture.teamASourceFixtureId.isNullOrBlank()),
                            Triple("B", fixture.teamBName, fixture.teamBSourceFixtureId.isNullOrBlank()),
                        ).forEach { (slot, name, isDirectEditable) ->
                            val isPlaceholder = TournamentFixture.isSlotPlaceholderName(name)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPlaceholder && isDirectEditable) "Slot $slot · Assign Team" else name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isPlaceholder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (canEditFixtures && isUnstarted && isDirectEditable) {
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenSlotPicker(slot)
                                        },
                                        modifier = Modifier.testTag("detail_assign_slot_${slot.lowercase()}"),
                                    ) {
                                        Text(if (isPlaceholder) "Assign" else "Change / Resolve")
                                    }
                                }
                            }
                        }
                    }
                }

                if (fixture.isManualResult) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.amberTint,
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_manual_result_notice"),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Manual Result · ${fixture.manualResultType?.label ?: "Official Declaration"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = semantic.gold,
                            )
                            Text(
                                text = fixture.resultSummary ?: "Submitted manually by organizer without fabricated ball-by-ball statistics.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (startEligibility.blockingReason != null && !fixture.isTerminalStatus && !hasMatch) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.amberTint,
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = startEligibility.blockingReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                // Primary Match CTA
                val showPrimaryButton = !(fixture.isCompleted && !hasRealScorecard)
                if (showPrimaryButton) {
                    val ctaLabel = when {
                        fixture.isCompleted && hasRealScorecard -> "View Scorecard"
                        setupPending && canScore -> "Continue Setup"
                        hasMatch && canScore -> "Resume Scoring"
                        hasMatch -> "Watch Live"
                        fixture.isStartable && canScore -> "Start Match"
                        !fixture.isTeamsResolved -> "Assign Teams to Start"
                        else -> displayStatus.label
                    }
                    val ctaEnabled = when {
                        fixture.isCompleted && hasRealScorecard -> true
                        hasMatch -> true
                        else -> fixture.isStartable && canScore
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onPrimaryAction()
                        },
                        enabled = ctaEnabled,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("unified_match_primary_cta"),
                    ) {
                        Text(ctaLabel)
                    }
                }

                if (canEditFixtures && onOpenManualResult != null && (fixture.isTeamsResolved || fixture.isTerminalStatus)) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenManualResult()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("detail_submit_manual_result_btn"),
                    ) {
                        Text(
                            if (fixture.isTerminalStatus || fixture.isManualResult) {
                                "Edit / Correct Manual Result"
                            } else {
                                "Submit Result Manually"
                            }
                        )
                    }
                }

                if (canEditFixtures && isUnstarted) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Text("Schedule & Ground", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    if (scheduleDays.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            scheduleDays.forEach { d ->
                                FilterChip(
                                    selected = selectedDay == d.dayNumber,
                                    onClick = {
                                        selectedDay = d.dayNumber
                                        dateLabel = d.dateLabel
                                    },
                                    label = { Text("Day ${d.dayNumber}") },
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CricHubOutlinedTextField(
                            value = dateLabel,
                            onValueChange = { dateLabel = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        CricHubOutlinedTextField(
                            value = timeSlot,
                            onValueChange = { timeSlot = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CricHubOutlinedTextField(
                        value = venue,
                        onValueChange = { venue = it },
                        label = { Text("Ground / Venue") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val hasScheduleProblems = scheduleValidation.outOfRangeMessage != null ||
                        scheduleValidation.groundConflicts.isNotEmpty() ||
                        scheduleValidation.teamConflicts.isNotEmpty() ||
                        scheduleValidation.dependencyWarnings.isNotEmpty()
                    if (hasScheduleProblems) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (!scheduleValidation.isValid) semantic.wicketBg else semantic.amberTint,
                            border = BorderStroke(1.dp, if (!scheduleValidation.isValid) semantic.wicketBorder else semantic.gold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                scheduleValidation.outOfRangeMessage?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                                }
                                scheduleValidation.groundConflicts.forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                                }
                                scheduleValidation.teamConflicts.forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                                }
                                scheduleValidation.dependencyWarnings.forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val res = if (onRescheduleWithCascade != null) {
                                    onRescheduleWithCascade(
                                        selectedDay,
                                        dateLabel,
                                        timeSlot,
                                        venue,
                                        scheduleValidation.recommendedCascadeShifts,
                                    )
                                } else {
                                    onReschedule(selectedDay, dateLabel, timeSlot, venue)
                                }
                                res.fold(
                                    onSuccess = {
                                        isSaving = false
                                        feedbackMsg = "Schedule updated."
                                    },
                                    onFailure = { err ->
                                        isSaving = false
                                        feedbackMsg = err.message
                                    },
                                )
                            }
                        },
                        enabled = !isSaving && scheduleValidation.isValid,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (isSaving) "Saving…" else "Save Schedule Changes")
                    }
                }

                // Completed Result Correction
                if (canEditFixtures && fixture.isCompleted) {
                    HorizontalDivider(color = semantic.cardBorder)
                    TextButton(
                        onClick = { showResultCorrection = !showResultCorrection },
                        modifier = Modifier.fillMaxWidth().testTag("toggle_result_correction"),
                    ) {
                        Text(if (showResultCorrection) "Hide result correction" else "Correct match result")
                    }
                    if (showResultCorrection) {
                        val winnerChoices = listOf(fixture.teamAName, fixture.teamBName)
                            .filter { it.isNotBlank() && !TournamentFixture.isSlotPlaceholderName(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            winnerChoices.forEach { team ->
                                FilterChip(
                                    selected = correctedWinner.equals(team, ignoreCase = true),
                                    onClick = { correctedWinner = team },
                                    label = { Text(team) },
                                )
                            }
                        }
                        CricHubOutlinedTextField(
                            value = correctionNote,
                            onValueChange = { correctionNote = it },
                            label = { Text("Reason for correction") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    isSaving = true
                                    scope.launch {
                                        onCorrectResult(correctedWinner.takeIf { it.isNotBlank() }, correctionNote).fold(
                                            onSuccess = {
                                                isSaving = false
                                                onDismiss()
                                            },
                                            onFailure = { err ->
                                                isSaving = false
                                                feedbackMsg = err.message
                                            },
                                        )
                                    }
                                },
                                enabled = !isSaving && correctedWinner.isNotBlank(),
                                modifier = Modifier.weight(1f).testTag("apply_result_correction_button"),
                            ) {
                                Text("Update Winner")
                            }
                            OutlinedButton(
                                onClick = {
                                    isSaving = true
                                    scope.launch {
                                        onCorrectResult(null, correctionNote).fold(
                                            onSuccess = {
                                                isSaving = false
                                                onDismiss()
                                            },
                                            onFailure = { err ->
                                                isSaving = false
                                                feedbackMsg = err.message
                                            },
                                        )
                                    }
                                },
                                enabled = !isSaving,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Clear Result")
                            }
                        }
                    }
                }

                if (feedbackMsg != null) {
                    Text(feedbackMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                // Utility footer links
                if (canEditFixtures && isUnstarted) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenAdvancedEditor()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Rules & Deps") }
                        if (fixture.isTeamsResolved) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onLinkMatch()
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("Link Match") }
                        }
                        Spacer(Modifier.width(2.dp))
                        TextButton(
                            onClick = {
                                onDismiss()
                                onDelete()
                            },
                        ) { Text("Delete", color = semantic.wicket) }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onShare()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Share Match Info") }
                }
            }
        }
    }
}
