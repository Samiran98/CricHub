package com.crichub.app.feature.tournaments

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.AutoAssignSummary
import com.crichub.app.domain.scoring.ByeHandlingMode
import com.crichub.app.domain.scoring.FixtureSchedulingMethod
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TournamentDayConfig
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixtureConfigSheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onGenerateFromConfig: suspend (
        config: TournamentFixtureConfig,
        autoAssignMode: TeamAssignmentMode,
        publishImmediately: Boolean,
    ) -> Result<List<TournamentFixture>>,
    isInitialGenerationMode: Boolean = false,
    onAddCustomFixture: (() -> Unit)? = null,
    onEditUnstartedFixture: ((TournamentFixture) -> Unit)? = null,
    onOpenScheduleSettings: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val confirmedRegsCount = remember(overview.registrations) {
        overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
    }
    val existingCfg = remember(overview.entity.id, isInitialGenerationMode, overview.fixtures.size) {
        if (isInitialGenerationMode || overview.fixtures.isEmpty()) {
            TournamentSchedulePlanner.deriveDefaultFixtureConfig(
                entity = overview.entity,
                format = overview.format,
                config = overview.config,
                confirmedTeamsCount = confirmedRegsCount,
                existingTeamsCount = overview.teams.size,
            )
        } else {
            overview.config.fixtureConfig
        }
    }

    var template by remember { mutableStateOf(existingCfg.template) }
    var expectedTeamsText by remember {
        mutableStateOf(
            (existingCfg.expectedTeamCount.takeIf { it >= 2 } ?: overview.config.maxTeams.coerceAtLeast(4)).toString()
        )
    }
    var daysCount by remember { mutableIntStateOf(existingCfg.daysCount.coerceIn(1, 14)) }
    val dayConfigs = remember {
        mutableStateListOf<TournamentDayConfig>().apply {
            val seedDays = existingCfg.dayConfigs.ifEmpty {
                TournamentSchedulePlanner.availableScheduleDays(overview.entity, overview.config)
            }
            addAll(seedDays)
        }
    }
    var schedulingMethod by remember { mutableStateOf(existingCfg.schedulingMethod) }
    var autoPopulate by remember {
        mutableStateOf(existingCfg.autoPopulateFromConfirmed || overview.teams.size >= 2)
    }
    var assignMode by remember { mutableStateOf(TeamAssignmentMode.AUTO_REGISTRATION_ORDER) }
    val publishImmediately = overview.config.fixturesPublished

    var showAdvanced by remember { mutableStateOf(!isInitialGenerationMode) }
    var showUnstartedModifyList by remember { mutableStateOf(false) }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var teamsPerDayText by remember { mutableStateOf(existingCfg.teamsPerDay.coerceAtLeast(2).toString()) }
    var qualifiersPerDayText by remember { mutableStateOf(existingCfg.qualifiersPerDay.coerceAtLeast(1).toString()) }
    var finalDay by remember { mutableIntStateOf(existingCfg.finalMatchDay.coerceIn(1, daysCount)) }
    var allowReentry by remember { mutableStateOf(existingCfg.allowTeamReentry) }
    var maxReentriesText by remember { mutableStateOf(existingCfg.maxReentriesPerTeam.coerceAtLeast(1).toString()) }
    var byeHandling by remember { mutableStateOf(existingCfg.byeHandling) }
    var oversText by remember { mutableStateOf(overview.entity.oversPerMatch.coerceIn(1, 50).toString()) }
    var firstTimeSlot by remember { mutableStateOf(existingCfg.firstTimeSlot.ifBlank { fixtureTimeSlotPresets.first() }) }
    var showPreviewList by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun syncDayList(targetDays: Int, teamCount: Int, qualifiers: Int) {
        val calendarSeed = TournamentSchedulePlanner.buildCalendarDayConfigs(
            startDateLabel = overview.entity.startDateLabel,
            endDateLabel = overview.config.endDateLabel.ifBlank { overview.entity.endDateLabel },
            expectedTeamCount = teamCount,
            explicitDaysCount = targetDays,
            qualifiersPerDay = qualifiers,
        )
        while (dayConfigs.size < targetDays) {
            val nextNo = dayConfigs.size + 1
            dayConfigs.add(calendarSeed.getOrNull(nextNo - 1) ?: TournamentDayConfig(dayNumber = nextNo, dateLabel = "Day $nextNo"))
        }
        while (dayConfigs.size > targetDays) {
            dayConfigs.removeAt(dayConfigs.lastIndex)
        }
        if (finalDay > targetDays) finalDay = targetDays
    }

    val safeTeams = (expectedTeamsText.toIntOrNull() ?: 8).coerceIn(2, 64)
    val safeQualifiers = (qualifiersPerDayText.toIntOrNull() ?: 1).coerceIn(1, 8)
    val draftConfig = remember(
        template,
        safeTeams,
        daysCount,
        dayConfigs.toList(),
        schedulingMethod,
        teamsPerDayText,
        safeQualifiers,
        finalDay,
        allowReentry,
        maxReentriesText,
        byeHandling,
        oversText,
        firstTimeSlot,
        autoPopulate,
    ) {
        TournamentFixtureConfig(
            template = template,
            expectedTeamCount = safeTeams,
            daysCount = daysCount,
            dayConfigs = dayConfigs.take(daysCount).mapIndexed { idx, d ->
                d.copy(dayNumber = idx + 1, dateLabel = d.dateLabel.ifBlank { "Day ${idx + 1}" })
            },
            schedulingMethod = schedulingMethod,
            teamsPerDay = (teamsPerDayText.toIntOrNull() ?: 4).coerceIn(2, 32),
            qualifiersPerDay = safeQualifiers,
            finalMatchDay = finalDay.coerceIn(1, daysCount),
            allowTeamReentry = allowReentry,
            maxReentriesPerTeam = (maxReentriesText.toIntOrNull() ?: 1).coerceIn(1, 5),
            byeHandling = byeHandling,
            defaultOversPerMatch = (oversText.toIntOrNull() ?: overview.entity.oversPerMatch).coerceIn(1, 50),
            firstTimeSlot = firstTimeSlot,
            autoPopulateFromConfirmed = autoPopulate,
        )
    }

    val previewFixtures = remember(draftConfig, overview.registrations, assignMode, overview.config.location) {
        FlexibleFixtureEngine.generateTemplateFixtures(
            config = draftConfig,
            registrations = overview.registrations,
            oversQuota = draftConfig.defaultOversPerMatch,
            defaultVenue = overview.entity.venue,
            extraGrounds = overview.config.location.extraGrounds,
            existingTeamNames = overview.teams,
            teamAssignmentMode = assignMode,
            autoAssignTeams = autoPopulate,
            startDateLabel = overview.entity.startDateLabel,
        )
    }

    val hasCircularIssue = remember(previewFixtures) {
        previewFixtures.any { fx ->
            TournamentEngine.wouldCreateCircularDependency(
                fixtures = previewFixtures,
                targetFixtureId = fx.id,
                sourceAId = fx.teamASourceFixtureId,
                sourceBId = fx.teamBSourceFixtureId,
            )
        }
    }

    val hasStartedMatches = remember(overview.fixtures) {
        overview.fixtures.any { it.isTerminalStatus || !it.linkedMatchId.isNullOrBlank() }
    }
    val hasManualTeamAssignments = remember(overview.fixtures) {
        overview.fixtures.any { !it.isTeamASlotPlaceholder || !it.isTeamBSlotPlaceholder }
    }
    val unstartedFixtures = remember(overview.fixtures) {
        overview.fixtures.filter { !it.isTerminalStatus && it.linkedMatchId.isNullOrBlank() }
            .sortedBy { it.matchNumber }
    }
    val configuredGrounds = remember(overview.entity.venue, overview.config.location) {
        overview.config.location.allGrounds.ifEmpty {
            listOfNotNull(overview.entity.venue.takeIf { it.isNotBlank() })
        }
    }

    fun executeGenerate() {
        if (isSaving || hasCircularIssue) return
        isSaving = true
        errorMsg = null
        scope.launch {
            onGenerateFromConfig(draftConfig, assignMode, publishImmediately).fold(
                onSuccess = {
                    isSaving = false
                    onDismiss()
                },
                onFailure = { err ->
                    isSaving = false
                    errorMsg = err.message ?: "Could not apply fixture configuration."
                },
            )
        }
    }

    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            title = { Text("Regenerate fixture structure?") },
            text = {
                Text(
                    text = buildString {
                        append("Applying structural changes will rebuild ${unstartedFixtures.size} unstarted fixture(s) (${previewFixtures.size} total in updated bracket).")
                        if (hasStartedMatches) {
                            append(" Live, setup, and completed matches will be preserved.")
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRegenerateConfirm = false
                        executeGenerate()
                    },
                    modifier = Modifier.testTag("confirm_regenerate_fixtures_btn"),
                ) { Text("Regenerate") }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirm = false }) { Text("Cancel") }
            },
        )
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
                    .padding(bottom = 24.dp)
                    .testTag("fixture_settings_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = if (isInitialGenerationMode) "Generate Fixtures" else "Fixture Settings",
                    onDismiss = onDismiss,
                )

                Text(
                    text = if (isInitialGenerationMode) {
                        "Pre-filled from your tournament setup. Review or adjust structure before generating."
                    } else {
                        "Manage bracket structure, days, grounds, re-entry rules, and custom fixtures."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (hasStartedMatches) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.amberTint,
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Started & completed matches will be preserved safely. Only unplayed fixtures will be restructured.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                // 1. Structure Template
                Text("Tournament structure", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                FixtureTemplate.entries.forEach { tpl ->
                    val selected = template == tpl
                    Surface(
                        onClick = {
                            template = tpl
                            if (tpl == FixtureTemplate.DAY_WISE_KNOCKOUT) {
                                schedulingMethod = FixtureSchedulingMethod.DAY_WISE_QUALIFICATION
                                if (daysCount < 2) {
                                    daysCount = 2
                                    finalDay = 2
                                    syncDayList(2, safeTeams, safeQualifiers)
                                }
                            } else if (tpl == FixtureTemplate.CLASSIC_KNOCKOUT) {
                                schedulingMethod = FixtureSchedulingMethod.STANDARD_ROUND_WISE
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("fixture_template_${tpl.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // 2. Expected Teams
                Text("Expected number of teams", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(4, 5, 6, 7, 8, 10, 12, 16).forEach { count ->
                        FilterChip(
                            selected = safeTeams == count,
                            onClick = { expectedTeamsText = count.toString() },
                            label = { Text("$count") },
                            modifier = Modifier.testTag("expected_teams_chip_$count"),
                        )
                    }
                }
                CricHubOutlinedTextField(
                    value = expectedTeamsText,
                    onValueChange = { raw -> expectedTeamsText = raw.filter { it.isDigit() }.take(2) },
                    label = { Text("Custom team count (2–64)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expected_teams_input"),
                )

                // 3. Days & Dates
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tournament days", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = if (daysCount == 1) "Single-day schedule" else "$daysCount days · Final on Day $finalDay",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (daysCount > 1) {
                                    daysCount -= 1
                                    syncDayList(daysCount, safeTeams, safeQualifiers)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("days_minus_btn"),
                        ) { Text("-") }
                        Text("$daysCount", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 8.dp))
                        OutlinedButton(
                            onClick = {
                                if (daysCount < 14) {
                                    daysCount += 1
                                    syncDayList(daysCount, safeTeams, safeQualifiers)
                                    if (template == FixtureTemplate.DAY_WISE_KNOCKOUT) finalDay = daysCount
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("days_plus_btn"),
                        ) { Text("+") }
                    }
                }

                dayConfigs.take(daysCount).forEachIndexed { idx, day ->
                    CricHubOutlinedTextField(
                        value = day.dateLabel,
                        onValueChange = { text -> dayConfigs[idx] = day.copy(dayNumber = idx + 1, dateLabel = text) },
                        label = { Text("Day ${idx + 1} date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 4. Scheduling method (if days > 1 or knockout)
                Text("Scheduling method", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FixtureSchedulingMethod.entries.forEach { method ->
                        FilterChip(
                            selected = schedulingMethod == method,
                            onClick = { schedulingMethod = method },
                            label = { Text(method.label) },
                            modifier = Modifier.testTag("scheduling_method_${method.name.lowercase()}"),
                        )
                    }
                }

                // 5. Populate & Publish toggles
                val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Populate confirmed teams ($confirmedCount)", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("Turn off to create empty 'Assign Team' bracket slots first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = autoPopulate,
                        onCheckedChange = { autoPopulate = it },
                        modifier = Modifier.testTag("toggle_auto_populate_teams"),
                    )
                }
                if (autoPopulate && confirmedCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            TeamAssignmentMode.AUTO_REGISTRATION_ORDER,
                            TeamAssignmentMode.AUTO_RANDOM,
                            TeamAssignmentMode.AUTO_SEEDED,
                        ).forEach { mode ->
                            FilterChip(
                                selected = assignMode == mode,
                                onClick = { assignMode = mode },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }

                // 6. Expandable Advanced Options
                Surface(
                    onClick = { showAdvanced = !showAdvanced },
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.subtleSurface,
                    modifier = Modifier.fillMaxWidth().testTag("toggle_advanced_fixture_options"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (showAdvanced) "Hide advanced options" else "Advanced options (qualifiers, re-entry, byes, overs)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (showAdvanced) CricHubIcons.ChevronLeft else CricHubIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CricHubOutlinedTextField(
                                value = qualifiersPerDayText,
                                onValueChange = { qualifiersPerDayText = it.filter { c -> c.isDigit() }.take(1) },
                                label = { Text("Qualifiers / day") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            CricHubOutlinedTextField(
                                value = oversText,
                                onValueChange = { oversText = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("Overs / match") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (daysCount > 1) {
                            Text("Final match day", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..daysCount).forEach { dayNo ->
                                    FilterChip(
                                        selected = finalDay == dayNo,
                                        onClick = { finalDay = dayNo },
                                        label = { Text("Day $dayNo") },
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow eliminated team re-entry", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text("Enables 'Second Chance' assignment for vacant slots.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = allowReentry,
                                onCheckedChange = { allowReentry = it },
                                modifier = Modifier.testTag("toggle_allow_reentry"),
                            )
                        }
                        if (allowReentry) {
                            CricHubOutlinedTextField(
                                value = maxReentriesText,
                                onValueChange = { maxReentriesText = it.filter { c -> c.isDigit() }.take(1) },
                                label = { Text("Max re-entries per team") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text("Bye handling", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ByeHandlingMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = byeHandling == mode,
                                    onClick = { byeHandling = mode },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                        Text("First match time slot", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TournamentSchedulePlanner.standardTimeSlots.forEach { slot ->
                                FilterChip(
                                    selected = firstTimeSlot.equals(slot, ignoreCase = true),
                                    onClick = { firstTimeSlot = slot },
                                    label = { Text(slot) },
                                )
                            }
                        }

                        if (configuredGrounds.isNotEmpty() || onOpenScheduleSettings != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.subtleSurface,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Grounds", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = if (configuredGrounds.isEmpty()) "Default tournament venue" else configuredGrounds.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (onOpenScheduleSettings != null) {
                                        TextButton(
                                            onClick = {
                                                onDismiss()
                                                onOpenScheduleSettings()
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_open_schedule_dates_btn"),
                                        ) {
                                            Text("Dates & modes")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6b. Custom & Unstarted Fixture Management (Settings Mode)
                if (!isInitialGenerationMode && (onAddCustomFixture != null || (onEditUnstartedFixture != null && unstartedFixtures.isNotEmpty()))) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Text("Custom & Unstarted Fixtures", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (onAddCustomFixture != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onAddCustomFixture()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_add_custom_fixture_btn"),
                            ) {
                                Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add custom match", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (onEditUnstartedFixture != null && unstartedFixtures.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showUnstartedModifyList = !showUnstartedModifyList },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_toggle_unstarted_list_btn"),
                            ) {
                                Text(
                                    text = "Edit unstarted (${unstartedFixtures.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = showUnstartedModifyList && onEditUnstartedFixture != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            unstartedFixtures.forEach { fx ->
                                Surface(
                                    onClick = {
                                        onDismiss()
                                        onEditUnstartedFixture?.invoke(fx)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = semantic.subtleSurface,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "M${fx.matchNumber} · ${fx.roundName}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = "${fx.teamAName} vs ${fx.teamBName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(CricHubIcons.Edit, contentDescription = "Modify M${fx.matchNumber}", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Live Fixture Preview
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.mintTint.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().testTag("fixture_preview_card"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val daySummary = previewFixtures
                            .groupBy { it.dayNumber }
                            .toSortedMap()
                            .entries
                            .joinToString(" · ") { (d, list) -> "Day $d: ${list.size}" }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Preview: ${previewFixtures.size} matches generated",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (daySummary.isNotBlank()) {
                                    Text(
                                        text = daySummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (previewFixtures.isNotEmpty()) {
                                TextButton(onClick = { showPreviewList = !showPreviewList }) {
                                    Text(if (showPreviewList) "Hide" else "Inspect")
                                }
                            }
                        }
                        if (showPreviewList) {
                            HorizontalDivider(color = semantic.cardBorder)
                            previewFixtures.take(12).forEach { fx ->
                                Text(
                                    text = "M${fx.matchNumber} (Day ${fx.dayNumber} · ${fx.roundName}): ${fx.teamAName} vs ${fx.teamBName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (previewFixtures.size > 12) {
                                Text("…+${previewFixtures.size - 12} more matches", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (hasCircularIssue) {
                    Text(
                        text = "Invalid dependency cycle detected in preview structure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.wicket,
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                Button(
                    onClick = {
                        if (!isInitialGenerationMode && overview.fixtures.isNotEmpty() && (hasManualTeamAssignments || hasStartedMatches)) {
                            showRegenerateConfirm = true
                        } else {
                            executeGenerate()
                        }
                    },
                    enabled = !isSaving && !hasCircularIssue,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("apply_fixture_config_button"),
                ) {
                    Text(
                        when {
                            isSaving -> "Applying…"
                            isInitialGenerationMode -> "Generate ${previewFixtures.size} Fixtures"
                            overview.fixtures.isNotEmpty() -> "Regenerate Bracket (${previewFixtures.size} matches)"
                            else -> "Apply Fixture Schedule (${previewFixtures.size} matches)"
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TeamAssignmentSheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onAutoAssign: suspend (TeamAssignmentMode, overwriteUnlockedOnly: Boolean) -> Result<List<TournamentFixture>>,
    onOpenSlotPicker: (TournamentFixture, String) -> Unit,
    onAutoAssignWithSummary: (suspend (TeamAssignmentMode, overwriteUnlockedOnly: Boolean) -> Result<AutoAssignSummary>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf(TeamAssignmentMode.AUTO_REGISTRATION_ORDER) }
    var reshuffleUnstarted by remember { mutableStateOf(false) }
    var showReshuffleConfirm by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }
    var resultSummary by remember { mutableStateOf<AutoAssignSummary?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
    val vacantCount = remember(overview.fixtures) {
        overview.fixtures.sumOf { fx ->
            if (fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) 0
            else {
                val aVacant = if (fx.teamASourceFixtureId.isNullOrBlank() && fx.isTeamASlotPlaceholder) 1 else 0
                val bVacant = if (fx.teamBSourceFixtureId.isNullOrBlank() && !fx.isBye && fx.isTeamBSlotPlaceholder) 1 else 0
                aVacant + bVacant
            }
        }
    }

    fun performAutoAssign() {
        isApplying = true
        errorMsg = null
        val overwriteUnlockedOnly = !reshuffleUnstarted
        scope.launch {
            if (onAutoAssignWithSummary != null) {
                onAutoAssignWithSummary(selectedMode, overwriteUnlockedOnly).fold(
                    onSuccess = { summary ->
                        isApplying = false
                        resultSummary = summary
                    },
                    onFailure = { err ->
                        isApplying = false
                        errorMsg = err.message ?: "Unable to auto-assign teams."
                    },
                )
            } else {
                onAutoAssign(selectedMode, overwriteUnlockedOnly).fold(
                    onSuccess = { updated ->
                        isApplying = false
                        val remaining = updated.sumOf { fx ->
                            if (fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) 0
                            else {
                                val a = if (fx.teamASourceFixtureId.isNullOrBlank() && fx.isTeamASlotPlaceholder) 1 else 0
                                val b = if (fx.teamBSourceFixtureId.isNullOrBlank() && !fx.isBye && fx.isTeamBSlotPlaceholder) 1 else 0
                                a + b
                            }
                        }
                        resultSummary = AutoAssignSummary(
                            updatedFixtures = updated,
                            slotsFilledCount = (vacantCount - remaining).coerceAtLeast(0),
                            slotsRemainingVacantCount = remaining,
                            preservedLockedOrStartedCount = 0,
                        )
                    },
                    onFailure = { err ->
                        isApplying = false
                        errorMsg = err.message ?: "Unable to auto-assign teams."
                    },
                )
            }
        }
    }

    if (showReshuffleConfirm) {
        AlertDialog(
            onDismissRequest = { showReshuffleConfirm = false },
            title = { Text("Reshuffle unstarted slots?") },
            text = {
                Text("This will reassign unstarted, unlocked team slots. Manually locked slots, active scoring sessions, and completed results will never be modified.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReshuffleConfirm = false
                        performAutoAssign()
                    },
                    modifier = Modifier.testTag("confirm_reshuffle_btn"),
                ) { Text("Reshuffle") }
            },
            dismissButton = {
                TextButton(onClick = { showReshuffleConfirm = false }) { Text("Cancel") }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp)
                .testTag("auto_assign_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(title = "Auto Assign Teams", onDismiss = onDismiss)

            Text(
                text = "Fills empty slots first using $confirmedCount confirmed team(s) ($vacantCount vacant slot(s) ready). Respects fixture dependencies and existing assignments.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Assignment order", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    TeamAssignmentMode.AUTO_REGISTRATION_ORDER,
                    TeamAssignmentMode.AUTO_RANDOM,
                    TeamAssignmentMode.AUTO_SEEDED,
                    TeamAssignmentMode.AUTO_DAY_WISE,
                ).forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("assign_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reshuffle unstarted slots",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Off by default (fills empty slots only). Active & completed matches are always protected.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = reshuffleUnstarted,
                        onCheckedChange = { reshuffleUnstarted = it },
                        modifier = Modifier.testTag("auto_assign_reshuffle_toggle"),
                    )
                }
            }

            resultSummary?.let { summary ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.mintTint,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_assign_summary_banner"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${summary.slotsFilledCount} slot(s) filled · ${summary.slotsRemainingVacantCount} remaining vacant",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (summary.preservedLockedOrStartedCount > 0) {
                            Text(
                                text = "${summary.preservedLockedOrStartedCount} started or locked fixture(s) preserved untouched.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (resultSummary != null) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("auto_assign_done_button"),
                    ) {
                        Text("Done")
                    }
                }
                Button(
                    onClick = {
                        if (reshuffleUnstarted) {
                            showReshuffleConfirm = true
                        } else {
                            performAutoAssign()
                        }
                    },
                    enabled = !isApplying && confirmedCount > 0,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_auto_assign_button"),
                ) {
                    Text(
                        when {
                            isApplying -> "Assigning…"
                            reshuffleUnstarted -> "Reshuffle & Fill"
                            else -> "Fill Empty Slots"
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixtureSlotPickerSheet(
    overview: TournamentOverview,
    fixture: TournamentFixture,
    slot: String, // "A" or "B"
    onDismiss: () -> Unit,
    onAssignTeam: suspend (
        fixtureId: String,
        slot: String,
        teamName: String,
        teamRegId: String?,
        applyToMatchingPlaceholder: Boolean,
    ) -> Result<Unit>,
    onResolveVacantSlot: suspend (
        fixtureId: String,
        vacantSlot: String,
        action: VacantSlotResolutionAction,
        replacementTeamName: String?,
        replacementTeamRegId: String?,
        waitlistedRegId: String?,
        reentryCandidate: ReentryCandidate?,
        reason: String,
    ) -> Result<String>,
    onRemoveFromFixture: (suspend (fixtureId: String, slot: String, reason: String) -> Result<Unit>)? = null,
    onRegisterAndAssignTeam: (suspend (fixtureId: String, slot: String, teamName: String, captainName: String, captainMobile: String) -> Result<Unit>)? = null,
    onOpenAuthorizedCorrection: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val opponentName = if (slot == "A") fixture.teamBName else fixture.teamAName
    val currentSlotValue = if (slot == "A") fixture.teamAName else fixture.teamBName
    val currentSlotRegId = if (slot == "A") fixture.teamARegId else fixture.teamBRegId
    val currentSourceFixtureId = if (slot == "A") fixture.teamASourceFixtureId else fixture.teamBSourceFixtureId
    val currentSourceLabel = if (slot == "A") fixture.teamASourceLabel else fixture.teamBSourceLabel
    val isDependencySlot = !currentSourceFixtureId.isNullOrBlank()
    val isCurrentAssigned = !TournamentFixture.isSlotPlaceholderName(currentSlotValue)
    val isLockedByMatch = fixture.isTerminalStatus || !fixture.linkedMatchId.isNullOrBlank()
    val isNumberedSlotPlaceholder = Regex("^(?:Team )?Slot \\d+$", RegexOption.IGNORE_CASE).matches(currentSlotValue.trim())

    val assignedRegistration = remember(overview.registrations, currentSlotRegId, currentSlotValue, isCurrentAssigned) {
        if (!isCurrentAssigned) null
        else overview.registrations.firstOrNull {
            (currentSlotRegId != null && it.id == currentSlotRegId) ||
                it.teamName.equals(currentSlotValue, ignoreCase = true)
        }
    }

    var applyAllPlaceholder by remember { mutableStateOf(isNumberedSlotPlaceholder) }
    var searchQuery by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var showReplaceTeams by remember(fixture.id, slot, isCurrentAssigned) { mutableStateOf(!isCurrentAssigned) }
    var showViewTeamDialog by remember { mutableStateOf(false) }
    var showMissingOptions by remember { mutableStateOf(false) }
    var showRestructureConfirm by remember { mutableStateOf(false) }
    var showRegisterNewTeam by remember { mutableStateOf(false) }
    var newTeamName by remember { mutableStateOf("") }
    var newCaptainName by remember { mutableStateOf("") }
    var newCaptainMobile by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val confirmedTeams = remember(overview.registrations, searchQuery) {
        val q = searchQuery.trim().lowercase()
        overview.registrations.filter { reg ->
            reg.status == RegistrationStatus.CONFIRMED &&
                !reg.teamName.equals(opponentName, ignoreCase = true) &&
                (q.isBlank() || reg.teamName.lowercase().contains(q))
        }
    }
    val waitlistedTeams = remember(overview.registrations) {
        overview.registrations.filter {
            it.status == RegistrationStatus.WAITLISTED && !it.teamName.equals(opponentName, ignoreCase = true)
        }
    }
    val reentryCandidates = remember(
        overview.fixtures,
        overview.registrations,
        overview.config.reentryEvents,
        overview.config.attendanceRecords,
        overview.config.fixtureConfig,
        fixture.id,
    ) {
        FlexibleFixtureEngine.findEligibleReentryCandidates(
            fixtures = overview.fixtures,
            registrations = overview.registrations,
            reentryEvents = overview.config.reentryEvents,
            attendanceRecords = overview.config.attendanceRecords,
            targetFixtureId = fixture.id,
            allowReentry = overview.config.fixtureConfig.allowTeamReentry,
            maxReentriesPerTeam = overview.config.fixtureConfig.maxReentriesPerTeam,
        )
    }

    if (showViewTeamDialog && isCurrentAssigned) {
        val reg = assignedRegistration
        val reversedIds = overview.transactions.mapNotNull { it.reversesTxId }.toSet()
        val paidInr = reg?.let { r ->
            overview.transactions
                .filter { tx ->
                    tx.id !in reversedIds &&
                        tx.reversesTxId == null &&
                        tx.teamRegId == r.id &&
                        (tx.kind == TransactionKind.ENTRY_PAYMENT || tx.kind == TransactionKind.ADVANCE_PAYMENT)
                }
                .sumOf { it.amountInr }
        } ?: 0
        AlertDialog(
            onDismissRequest = { showViewTeamDialog = false },
            title = { Text(currentSlotValue) },
            text = {
                Column(
                    modifier = Modifier.testTag("slot_team_details_dialog"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (reg != null) {
                        Text("Status: ${reg.status.label}", style = MaterialTheme.typography.bodyMedium)
                        if (reg.captainName.isNotBlank()) {
                            Text("Captain: ${reg.captainName}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (reg.captainMobile.isNotBlank()) {
                            Text("Phone: ${reg.captainMobile}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (reg.agreedFeeInr > 0) {
                            Text("Fee paid: ₹$paidInr / ₹${reg.agreedFeeInr}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (reg.squadPlayers.isNotEmpty()) {
                            Text(
                                text = "Squad (${reg.squadPlayers.size}): ${reg.squadPlayers.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = "Assigned to Match ${fixture.matchNumber} (${fixture.roundName}).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewTeamDialog = false }) { Text("Close") }
            },
        )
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Match ${fixture.matchNumber} · Slot $slot",
                    onDismiss = onDismiss,
                )

                Text(
                    text = "${fixture.roundName} · Opponent: ${opponentName.ifBlank { "Assign team" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isDependencySlot) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth().testTag("slot_dependency_locked_notice"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Automatic progression slot (${currentSourceLabel ?: currentSlotValue})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "This slot is populated automatically from its prerequisite match result and cannot be manually replaced with an unrelated team.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (isLockedByMatch) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.amberTint,
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slot_locked_warning"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Match started or completed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Direct team removal or swap is disabled after scoring or completion to protect match history and dependencies. Use the authorized correction workflow instead.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (onOpenAuthorizedCorrection != null) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenAuthorizedCorrection()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("slot_open_correction_btn"),
                                ) {
                                    Text("Open Authorized Correction")
                                }
                            }
                        }
                    }
                } else {
                    if (isCurrentAssigned) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Assigned: $currentSlotValue",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Removing clears this fixture slot only. Team registration, payments & past matches are preserved.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { showViewTeamDialog = true },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("slot_view_team_btn"),
                                    ) {
                                        Text("View team")
                                    }
                                    OutlinedButton(
                                        onClick = { showReplaceTeams = !showReplaceTeams },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("slot_replace_team_btn"),
                                    ) {
                                        Text(if (showReplaceTeams) "Hide teams" else "Replace team")
                                    }
                                    if (onRemoveFromFixture != null) {
                                        OutlinedButton(
                                            onClick = {
                                                if (!isWorking) {
                                                    isWorking = true
                                                    errorMsg = null
                                                    scope.launch {
                                                        onRemoveFromFixture(
                                                            fixture.id,
                                                            slot,
                                                            reason.ifBlank { "Cleared fixture slot assignment" },
                                                        ).fold(
                                                            onSuccess = {
                                                                isWorking = false
                                                                onDismiss()
                                                            },
                                                            onFailure = { err ->
                                                                isWorking = false
                                                                errorMsg = err.message ?: "Could not remove team from fixture."
                                                            },
                                                        )
                                                    }
                                                }
                                            },
                                            enabled = !isWorking,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("slot_remove_from_fixture_btn"),
                                        ) {
                                            Text("Remove from fixture", color = semantic.wicket)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showReplaceTeams) {
                        CricHubOutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search confirmed teams") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (isNumberedSlotPlaceholder) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = applyAllPlaceholder, onCheckedChange = { applyAllPlaceholder = it })
                                Text(
                                    text = "Assign across all '$currentSlotValue' matches",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                if (!isDependencySlot && !isLockedByMatch && showReplaceTeams && confirmedTeams.isEmpty()) {
                    Text(
                        text = "No matching confirmed teams available yet. You can add a new team below or keep this slot pending.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (!isDependencySlot && !isLockedByMatch && showReplaceTeams) {
                    confirmedTeams.forEach { reg ->
                        val att = FlexibleFixtureEngine.getAttendanceStatus(
                            overview.config.attendanceRecords,
                            reg.id,
                            fixture.dayNumber,
                        )
                        val busyElsewhere = FlexibleFixtureEngine.isTeamBusyInOtherActiveFixture(
                            fixtures = overview.fixtures.filter { it.dayNumber == fixture.dayNumber && it.roundIndex == fixture.roundIndex },
                            candidateName = reg.teamName,
                            candidateRegId = reg.id,
                            targetFixtureId = fixture.id,
                        )
                        Surface(
                            onClick = {
                                if (!isWorking) {
                                    isWorking = true
                                    errorMsg = null
                                    scope.launch {
                                        onAssignTeam(fixture.id, slot, reg.teamName, reg.id, applyAllPlaceholder).fold(
                                            onSuccess = {
                                                isWorking = false
                                                onDismiss()
                                            },
                                            onFailure = { err ->
                                                isWorking = false
                                                errorMsg = err.message ?: "Could not assign team."
                                            },
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (busyElsewhere) semantic.subtleSurface else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth().testTag("pick_team_for_slot_${reg.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reg.teamName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    val sub = buildString {
                                        if (att != AttendanceStatus.NOT_MARKED) append("Day ${fixture.dayNumber}: ${att.label}")
                                        if (busyElsewhere) {
                                            if (isNotEmpty()) append(" · ")
                                            append("Already in round")
                                        }
                                    }
                                    if (sub.isNotBlank()) {
                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = if (busyElsewhere) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    text = if (isCurrentAssigned) "Replace" else "Assign",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                if (!isDependencySlot && !isLockedByMatch && showReplaceTeams && onRegisterAndAssignTeam != null) {
                    TextButton(
                        onClick = { showRegisterNewTeam = !showRegisterNewTeam },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_register_assign_new_team"),
                    ) {
                        Text(if (showRegisterNewTeam) "Hide new team registration" else "+ Register & assign new team")
                    }
                    AnimatedVisibility(visible = showRegisterNewTeam) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.mintTint.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CricHubOutlinedTextField(
                                    value = newTeamName,
                                    onValueChange = { newTeamName = it },
                                    label = { Text("New team name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("slot_new_team_name_input"),
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CricHubOutlinedTextField(
                                        value = newCaptainName,
                                        onValueChange = { newCaptainName = it },
                                        label = { Text("Captain (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    CricHubOutlinedTextField(
                                        value = newCaptainMobile,
                                        onValueChange = { newCaptainMobile = it },
                                        label = { Text("Phone (optional)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (!isWorking && newTeamName.trim().isNotBlank()) {
                                            isWorking = true
                                            errorMsg = null
                                            scope.launch {
                                                onRegisterAndAssignTeam(
                                                    fixture.id,
                                                    slot,
                                                    newTeamName.trim(),
                                                    newCaptainName.trim(),
                                                    newCaptainMobile.trim(),
                                                ).fold(
                                                    onSuccess = {
                                                        isWorking = false
                                                        onDismiss()
                                                    },
                                                    onFailure = { err ->
                                                        isWorking = false
                                                        errorMsg = err.message ?: "Unable to register and assign team."
                                                    },
                                                )
                                            }
                                        }
                                    },
                                    enabled = !isWorking && newTeamName.trim().isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("confirm_register_assign_team_btn"),
                                ) {
                                    Text(if (isWorking) "Saving…" else "Register & Assign to Slot")
                                }
                            }
                        }
                    }
                }

                // Waitlisted promotions
                if (!isDependencySlot && !isLockedByMatch && showReplaceTeams && waitlistedTeams.isNotEmpty()) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Text("Promote waitlisted team", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    waitlistedTeams.forEach { reg ->
                        OutlinedButton(
                            onClick = {
                                isWorking = true
                                scope.launch {
                                    onResolveVacantSlot(
                                        fixture.id,
                                        slot,
                                        VacantSlotResolutionAction.PROMOTE_WAITLIST,
                                        null,
                                        null,
                                        reg.id,
                                        null,
                                        "Waitlisted team promoted",
                                    ).fold(
                                        onSuccess = {
                                            isWorking = false
                                            onDismiss()
                                        },
                                        onFailure = { err ->
                                            isWorking = false
                                            errorMsg = err.message
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Promote ${reg.teamName}")
                        }
                    }
                }

                // Second Chance Re-entry
                if (!isDependencySlot && !isLockedByMatch && showReplaceTeams && reentryCandidates.isNotEmpty()) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Text("Second Chance · Re-enter eliminated team", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = semantic.gold)
                    reentryCandidates.forEach { cand ->
                        Surface(
                            onClick = {
                                if (!isWorking) {
                                    isWorking = true
                                    scope.launch {
                                        onResolveVacantSlot(
                                            fixture.id,
                                            slot,
                                            VacantSlotResolutionAction.ALLOW_REENTRY,
                                            null,
                                            null,
                                            null,
                                            cand,
                                            reason.ifBlank { "Authorized re-entry into vacant slot" },
                                        ).fold(
                                            onSuccess = {
                                                isWorking = false
                                                onDismiss()
                                            },
                                            onFailure = { err ->
                                                isWorking = false
                                                errorMsg = err.message
                                            },
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.amberTint,
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().testTag("reentry_candidate_${cand.registration.id}"),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${cand.registration.teamName} (Entry #${cand.attemptNumber})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = cand.originalResultSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Missing team / Vacant slot fallback actions
                if (!isDependencySlot && !isLockedByMatch) {
                HorizontalDivider(color = semantic.cardBorder)
                TextButton(
                    onClick = { showMissingOptions = !showMissingOptions },
                    modifier = Modifier.fillMaxWidth().testTag("toggle_missing_slot_actions"),
                ) {
                    Text(if (showMissingOptions) "Hide missing team / slot options" else "Team didn't arrive? Bye, Walkover, Clear or Restructure")
                }

                AnimatedVisibility(visible = showMissingOptions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CricHubOutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Reason / committee note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    isWorking = true
                                    scope.launch {
                                        onResolveVacantSlot(
                                            fixture.id, slot, VacantSlotResolutionAction.AWARD_BYE,
                                            null, null, null, null, reason,
                                        ).fold(
                                            onSuccess = { isWorking = false; onDismiss() },
                                            onFailure = { err -> isWorking = false; errorMsg = err.message },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("slot_action_bye"),
                            ) { Text("Award Bye") }
                            OutlinedButton(
                                onClick = {
                                    isWorking = true
                                    scope.launch {
                                        onResolveVacantSlot(
                                            fixture.id, slot, VacantSlotResolutionAction.RECORD_WALKOVER,
                                            null, null, null, null, reason,
                                        ).fold(
                                            onSuccess = { isWorking = false; onDismiss() },
                                            onFailure = { err -> isWorking = false; errorMsg = err.message },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("slot_action_walkover"),
                            ) { Text("Walkover") }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    isWorking = true
                                    scope.launch {
                                        onResolveVacantSlot(
                                            fixture.id, slot, VacantSlotResolutionAction.KEEP_PENDING,
                                            null, null, null, null, reason,
                                        ).fold(
                                            onSuccess = { isWorking = false; onDismiss() },
                                            onFailure = { err -> isWorking = false; errorMsg = err.message },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("slot_action_clear"),
                            ) { Text("Keep Pending") }
                            OutlinedButton(
                                onClick = { showRestructureConfirm = true },
                                modifier = Modifier.weight(1f).testTag("slot_action_restructure"),
                            ) { Text("Restructure", color = semantic.wicket) }
                        }
                        if (showRestructureConfirm) {
                            val preview = remember(overview.fixtures, fixture.id) {
                                FlexibleFixtureEngine.previewRestructureOnRemoveFixture(overview.fixtures, fixture.id)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = semantic.wicketBg,
                                border = BorderStroke(1.dp, semantic.wicketBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(preview.summary, style = MaterialTheme.typography.bodySmall)
                                    Button(
                                        onClick = {
                                            isWorking = true
                                            scope.launch {
                                                onResolveVacantSlot(
                                                    fixture.id, slot, VacantSlotResolutionAction.RESTRUCTURE_REMAINING,
                                                    null, null, null, null, reason,
                                                ).fold(
                                                    onSuccess = { isWorking = false; onDismiss() },
                                                    onFailure = { err -> isWorking = false; errorMsg = err.message },
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Confirm Restructure") }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
