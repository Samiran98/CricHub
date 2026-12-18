package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.CascadeScheduleShift
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ProgressionResolutionAction
import com.crichub.app.domain.scoring.TournamentDayConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentScheduleConfig
import com.crichub.app.domain.scoring.TournamentScheduleMode
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleConfigSheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onSave: suspend (FixtureSetupMode, TournamentScheduleConfig) -> Result<Unit>,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    var setupMode by remember { mutableStateOf(overview.config.fixtureSetupMode) }
    var scheduleMode by remember { mutableStateOf(overview.config.scheduleConfig.mode) }
    var autoDistribute by remember { mutableStateOf(overview.config.scheduleConfig.autoDistributeTeams) }

    val initialDays = remember(overview.entity.id) {
        overview.config.scheduleConfig.days.ifEmpty {
            TournamentSchedulePlanner.availableScheduleDays(overview.entity, overview.config)
        }
    }
    val days = remember { mutableStateListOf<TournamentDayConfig>().apply { addAll(initialDays) } }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Fixture Mode & Schedule",
                    onDismiss = onDismiss,
                )

                Text(
                    text = "Fixture creation option",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                FixtureSetupMode.entries.forEach { mode ->
                    val selected = setupMode == mode
                    Surface(
                        onClick = { setupMode = mode },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("schedule_setup_mode_${mode.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Text(
                    text = "Tournament schedule",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentScheduleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = scheduleMode == mode,
                            onClick = {
                                scheduleMode = mode
                                val targetCount = mode.defaultDaysCount.coerceAtLeast(1)
                                while (days.size < targetCount) {
                                    val nextNo = days.size + 1
                                    days.add(TournamentDayConfig(dayNumber = nextNo, dateLabel = "Day $nextNo"))
                                }
                                if (mode == TournamentScheduleMode.SINGLE_DAY && days.size > 1) {
                                    while (days.size > 1) days.removeAt(days.lastIndex)
                                }
                            },
                            label = { Text(mode.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tournament dates (${days.size} days)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    TextButton(
                        onClick = {
                            val nextNo = days.size + 1
                            days.add(TournamentDayConfig(dayNumber = nextNo, dateLabel = "Day $nextNo"))
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add date")
                    }
                }

                days.forEachIndexed { idx, day ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CricHubOutlinedTextField(
                            value = day.dateLabel,
                            onValueChange = { updated ->
                                days[idx] = day.copy(dayNumber = idx + 1, dateLabel = updated)
                            },
                            label = { Text("Day ${idx + 1} date label") },
                            placeholder = { Text("e.g. 14 Dec") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        if (days.size > 1) {
                            IconButton(
                                onClick = {
                                    days.removeAt(idx)
                                    for (i in days.indices) {
                                        days[i] = days[i].copy(dayNumber = i + 1)
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(CricHubIcons.Trash, contentDescription = "Remove day")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-distribute fixtures across dates", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("Leave off to place each match on specific dates manually.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = autoDistribute, onCheckedChange = { autoDistribute = it })
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                Button(
                    onClick = {
                        isSaving = true
                        errorMsg = null
                        scope.launch {
                            val cleanDays = days.mapIndexed { idx, d ->
                                d.copy(dayNumber = idx + 1, dateLabel = d.dateLabel.trim().ifBlank { "Day ${idx + 1}" })
                            }
                            onSave(
                                setupMode,
                                TournamentScheduleConfig(
                                    mode = scheduleMode,
                                    days = cleanDays,
                                    autoDistributeTeams = autoDistribute,
                                ),
                            ).fold(
                                onSuccess = {
                                    isSaving = false
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    isSaving = false
                                    errorMsg = err.message ?: "Unable to update schedule."
                                },
                            )
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_schedule_config_btn"),
                ) {
                    Text(if (isSaving) "Saving…" else "Save Schedule Settings")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RescheduleFixtureSheet(
    fixture: TournamentFixture,
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onSave: suspend (dayNumber: Int, dateLabel: String, timeSlotLabel: String, venue: String) -> Result<Unit>,
    onSaveWithCascade: (suspend (
        dayNumber: Int,
        dateLabel: String,
        timeSlotLabel: String,
        venue: String,
        cascadeShifts: List<CascadeScheduleShift>,
    ) -> Result<Unit>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val scheduleDays = remember(overview.entity.id, overview.config) {
        TournamentSchedulePlanner.availableScheduleDays(overview.entity, overview.config)
    }
    val availableGrounds = remember(overview.entity.venue, overview.config.location) {
        overview.config.location.allGrounds.ifEmpty {
            listOfNotNull(overview.entity.venue.takeIf { it.isNotBlank() })
        }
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
    var autoCascade by remember(fixture.id) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val endDateStr = remember(overview.entity.endDateLabel, overview.config.endDateLabel) {
        overview.config.endDateLabel.ifBlank { overview.entity.endDateLabel }
    }
    val validation = remember(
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("reschedule_fixture_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Edit Schedule · M${fixture.matchNumber}",
                    onDismiss = onDismiss,
                )
                Text(
                    text = "${fixture.roundName} · ${fixture.teamAName} vs ${fixture.teamBName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )

                if (scheduleDays.isNotEmpty()) {
                    Text("Tournament day", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        scheduleDays.forEach { d ->
                            val cleanDate = d.dateLabel.takeUnless {
                                it.isBlank() || it.equals("Day ${d.dayNumber}", ignoreCase = true)
                            }
                            FilterChip(
                                selected = selectedDay == d.dayNumber,
                                onClick = {
                                    selectedDay = d.dayNumber
                                    dateLabel = d.dateLabel
                                },
                                label = {
                                    Text(if (cleanDate != null) "Day ${d.dayNumber} · $cleanDate" else "Day ${d.dayNumber}")
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reschedule_day_chip_${d.dayNumber}"),
                            )
                        }
                    }
                }

                CricHubOutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Match date") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Time slot", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TournamentSchedulePlanner.standardTimeSlots.forEach { slot ->
                        FilterChip(
                            selected = timeSlot.equals(slot, ignoreCase = true),
                            onClick = { timeSlot = slot },
                            label = { Text(slot) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
                CricHubOutlinedTextField(
                    value = timeSlot,
                    onValueChange = { timeSlot = it },
                    label = { Text("Start time") },
                    placeholder = { Text("e.g. 10:30 AM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reschedule_time_input"),
                )

                if (availableGrounds.isNotEmpty()) {
                    Text("Ground / Venue", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableGrounds.forEach { g ->
                            FilterChip(
                                selected = venue.equals(g, ignoreCase = true),
                                onClick = { venue = g },
                                label = { Text(g) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }
                CricHubOutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it },
                    label = { Text("Ground / Venue") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                val hasIssues = validation.outOfRangeMessage != null ||
                    validation.groundConflicts.isNotEmpty() ||
                    validation.teamConflicts.isNotEmpty() ||
                    validation.dependencyWarnings.isNotEmpty()
                if (hasIssues) {
                    val isBlocking = !validation.isValid
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isBlocking) semantic.wicketBg else semantic.amberTint,
                        border = BorderStroke(
                            1.dp,
                            if (isBlocking) semantic.wicketBorder else semantic.gold.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reschedule_validation_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            validation.outOfRangeMessage?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = semantic.wicket)
                            }
                            validation.groundConflicts.forEach { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = semantic.wicket)
                            }
                            validation.teamConflicts.forEach { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = semantic.wicket)
                            }
                            validation.dependencyWarnings.forEach { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            if (validation.recommendedCascadeShifts.isNotEmpty() && onSaveWithCascade != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Shift ${validation.recommendedCascadeShifts.size} dependent match(es) later",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = autoCascade,
                                        onCheckedChange = { autoCascade = it },
                                        modifier = Modifier.testTag("reschedule_cascade_toggle"),
                                    )
                                }
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                Button(
                    onClick = {
                        isSaving = true
                        errorMsg = null
                        scope.launch {
                            val shifts = if (autoCascade) validation.recommendedCascadeShifts else emptyList()
                            val result = if (onSaveWithCascade != null) {
                                onSaveWithCascade(selectedDay, dateLabel.trim(), timeSlot.trim(), venue.trim(), shifts)
                            } else {
                                onSave(selectedDay, dateLabel.trim(), timeSlot.trim(), venue.trim())
                            }
                            result.fold(
                                onSuccess = {
                                    isSaving = false
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    isSaving = false
                                    errorMsg = err.message ?: "Could not reschedule."
                                },
                            )
                        }
                    },
                    enabled = !isSaving && validation.isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_reschedule_btn"),
                ) {
                    Text(if (isSaving) "Saving…" else "Save Schedule")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixtureStatusSheet(
    fixture: TournamentFixture,
    onDismiss: () -> Unit,
    onApplyStatus: suspend (
        status: FixtureStatus,
        awardedWinnerName: String?,
        note: String,
    ) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val selectableStatuses = listOf(
        FixtureStatus.SCHEDULED,
        FixtureStatus.POSTPONED,
        FixtureStatus.WALKOVER,
        FixtureStatus.WITHDRAWN,
        FixtureStatus.BYE,
        FixtureStatus.ABANDONED,
    )
    var selectedStatus by remember { mutableStateOf(fixture.effectiveStatus) }
    var awardedWinner by remember {
        mutableStateOf(
            fixture.winnerName ?: fixture.teamAName.takeIf { fixture.isTeamsResolved }
        )
    }
    var note by remember { mutableStateOf(fixture.statusNote) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Update Match ${fixture.matchNumber} Status",
                    onDismiss = onDismiss,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    selectableStatuses.forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (selectedStatus in setOf(FixtureStatus.WALKOVER, FixtureStatus.WITHDRAWN, FixtureStatus.BYE)) {
                    val candidates = listOf(fixture.teamAName, fixture.teamBName)
                        .map { it.trim() }
                        .filter { it.isNotBlank() && !it.equals("BYE", ignoreCase = true) && !it.equals("TBD", ignoreCase = true) }
                    if (candidates.isNotEmpty()) {
                        Text(
                            text = "Select advancing / awarded team",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            candidates.forEach { team ->
                                FilterChip(
                                    selected = awardedWinner.equals(team, ignoreCase = true),
                                    onClick = { awardedWinner = team },
                                    label = { Text(team) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                        }
                    }
                }

                CricHubOutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Status note / reason (optional)") },
                    placeholder = { Text("e.g. Rain delay / opponent withdrew") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = CricHubThemeTokens.colors.wicket)
                }

                Button(
                    onClick = {
                        isSaving = true
                        errorMsg = null
                        scope.launch {
                            val winnerToPass = if (selectedStatus in setOf(FixtureStatus.WALKOVER, FixtureStatus.WITHDRAWN, FixtureStatus.BYE)) {
                                awardedWinner
                            } else {
                                null
                            }
                            onApplyStatus(selectedStatus, winnerToPass, note.trim()).fold(
                                onSuccess = {
                                    isSaving = false
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    isSaving = false
                                    errorMsg = err.message ?: "Unable to update status."
                                },
                            )
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_fixture_status_btn"),
                ) {
                    Text(if (isSaving) "Updating…" else "Apply Status")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinkExistingMatchSheet(
    fixture: TournamentFixture,
    linkableMatches: List<MatchOverview>,
    onDismiss: () -> Unit,
    onLinkMatch: suspend (matchId: String) -> Result<Unit>,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    var isLinking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(
                title = "Link Completed Match",
                onDismiss = onDismiss,
            )
            Text(
                text = "Attach a completed quick or standard match to Match ${fixture.matchNumber} (${fixture.teamAName} vs ${fixture.teamBName}) without duplicating stats.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (errorMsg != null) {
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
            }

            if (linkableMatches.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No unlinked completed matches match ${fixture.teamAName} vs ${fixture.teamBName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                linkableMatches.forEach { m ->
                    val s = m.scoreState
                    Surface(
                        onClick = {
                            if (!isLinking) {
                                isLinking = true
                                errorMsg = null
                                scope.launch {
                                    onLinkMatch(m.entity.id).fold(
                                        onSuccess = {
                                            isLinking = false
                                            onDismiss()
                                        },
                                        onFailure = { err ->
                                            isLinking = false
                                            errorMsg = err.message ?: "Failed to link match."
                                        },
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("linkable_match_${m.entity.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${m.entity.teamAName} (${s.innings1.totalRuns}/${s.innings1.wickets}) vs ${m.entity.teamBName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = s.resultSummary?.resultText ?: "Completed · ${m.entity.overs} overs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressionConflictDialog(
    conflicts: List<ProgressionConflict>,
    onResolve: suspend (ProgressionConflict, ProgressionResolutionAction) -> Result<Unit>,
    onDismissAll: () -> Unit,
) {
    val active = conflicts.firstOrNull() ?: return
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismissAll() },
        title = { Text("Downstream Fixture Conflict") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Match ${active.downstreamMatchNumber} (${active.downstreamRoundName}) has status ${active.downstreamStatus.label} and already assigned ${active.currentAssignedTeam} in slot ${active.affectedSlot}, while the updated result advances ${active.incomingResolvedTeam}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Choose how to resolve this safely without silently discarding match history:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = {
                        isWorking = true
                        scope.launch {
                            onResolve(active, ProgressionResolutionAction.KEEP_EXISTING_DOWNSTREAM)
                            isWorking = false
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Keep ${active.currentAssignedTeam} (preserve result)")
                }
                OutlinedButton(
                    onClick = {
                        isWorking = true
                        scope.launch {
                            onResolve(active, ProgressionResolutionAction.UPDATE_DOWNSTREAM_TEAMS)
                            isWorking = false
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Update slot to ${active.incomingResolvedTeam}")
                }
                OutlinedButton(
                    onClick = {
                        isWorking = true
                        scope.launch {
                            onResolve(active, ProgressionResolutionAction.RESET_DOWNSTREAM_TO_SCHEDULED)
                            isWorking = false
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset Match ${active.downstreamMatchNumber} to Scheduled")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissAll, enabled = !isWorking) {
                Text("Dismiss")
            }
        },
    )
}
