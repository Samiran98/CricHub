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
import com.crichub.app.domain.scoring.ByeHandlingMode
import com.crichub.app.domain.scoring.FixtureSchedulingMethod
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TournamentDayConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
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
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val existingCfg = overview.config.fixtureConfig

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
                overview.config.scheduleConfig.days.ifEmpty {
                    FlexibleFixtureEngine.buildDefaultDayConfigs(
                        daysCount = daysCount,
                        startDateLabel = overview.entity.startDateLabel,
                        expectedTeamCount = expectedTeamsText.toIntOrNull() ?: 8,
                        qualifiersPerDay = existingCfg.qualifiersPerDay,
                    )
                }
            }
            addAll(seedDays)
        }
    }
    var schedulingMethod by remember { mutableStateOf(existingCfg.schedulingMethod) }
    var autoPopulate by remember {
        mutableStateOf(existingCfg.autoPopulateFromConfirmed || overview.teams.size >= 2)
    }
    var assignMode by remember { mutableStateOf(TeamAssignmentMode.AUTO_REGISTRATION_ORDER) }
    var publishImmediately by remember { mutableStateOf(true) }

    // Collapsible advanced options
    var showAdvanced by remember { mutableStateOf(false) }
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
        while (dayConfigs.size < targetDays) {
            val nextNo = dayConfigs.size + 1
            dayConfigs.add(
                TournamentDayConfig(
                    dayNumber = nextNo,
                    dateLabel = "Day $nextNo",
                    targetTeamCount = (teamCount / targetDays).coerceAtLeast(2),
                    qualifierCount = qualifiers,
                    label = "Day $nextNo",
                )
            )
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

    val previewFixtures = remember(draftConfig, overview.registrations, assignMode) {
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

    val hasStartedMatches = remember(overview.fixtures) {
        overview.fixtures.any { it.isTerminalStatus || !it.linkedMatchId.isNullOrBlank() }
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
                    title = "Configure Fixtures",
                    onDismiss = onDismiss,
                )

                Text(
                    text = "Generate bracket or league slots anytime — even before all teams finish registering.",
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Publish schedule publicly", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = publishImmediately, onCheckedChange = { publishImmediately = it })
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

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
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
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("apply_fixture_config_button"),
                ) {
                    Text(if (isSaving) "Applying…" else "Apply Fixture Schedule (${previewFixtures.size} matches)")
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
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf(TeamAssignmentMode.AUTO_REGISTRATION_ORDER) }
    var preserveLocks by remember { mutableStateOf(true) }
    var isApplying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
    val leafFixtures = remember(overview.fixtures) {
        overview.fixtures.filter { !it.isTerminalStatus && (it.teamASourceFixtureId.isNullOrBlank() || it.teamBSourceFixtureId.isNullOrBlank()) }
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(title = "Assign Teams to Fixtures", onDismiss = onDismiss)

            Text(
                text = "Auto-populate open fixture slots from $confirmedCount confirmed team(s), or tap any slot below to assign manually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Auto-assignment method", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
                        modifier = Modifier.testTag("assign_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Preserve manually locked team slots", style = MaterialTheme.typography.bodyMedium)
                Checkbox(checked = preserveLocks, onCheckedChange = { preserveLocks = it })
            }

            if (errorMsg != null) {
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
            }

            Button(
                onClick = {
                    isApplying = true
                    errorMsg = null
                    scope.launch {
                        onAutoAssign(selectedMode, preserveLocks).fold(
                            onSuccess = {
                                isApplying = false
                                onDismiss()
                            },
                            onFailure = { err ->
                                isApplying = false
                                errorMsg = err.message ?: "Unable to auto-assign teams."
                            },
                        )
                    }
                },
                enabled = !isApplying && confirmedCount > 0,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("confirm_auto_assign_button"),
            ) {
                Text(if (isApplying) "Populating…" else "Auto-populate Open Slots")
            }

            if (leafFixtures.isNotEmpty()) {
                HorizontalDivider(color = semantic.cardBorder)
                Text("Manual slot assignment", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                leafFixtures.forEach { fx ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.subtleSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "M${fx.matchNumber} · Day ${fx.dayNumber} · ${fx.roundName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (fx.teamASourceFixtureId.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenSlotPicker(fx, "A") },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = fx.teamAName.ifBlank { "Assign Team" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (fx.teamBSourceFixtureId.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenSlotPicker(fx, "B") },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = fx.teamBName.ifBlank { "Assign Team" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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
    val isCurrentAssigned = !TournamentFixture.isSlotPlaceholderName(currentSlotValue)
    val isLockedByMatch = fixture.isTerminalStatus || !fixture.linkedMatchId.isNullOrBlank()
    val isNumberedSlotPlaceholder = Regex("^(?:Team )?Slot \\d+$", RegexOption.IGNORE_CASE).matches(currentSlotValue.trim())

    var applyAllPlaceholder by remember { mutableStateOf(isNumberedSlotPlaceholder) }
    var searchQuery by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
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
                    text = "${fixture.roundName} · Opponent: ${opponentName.ifBlank { "Assign Team" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isLockedByMatch) {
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
                    if (isCurrentAssigned && onRemoveFromFixture != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Assigned: $currentSlotValue",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Removing clears this fixture slot only. Team registration, payments & past match records are kept.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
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
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("slot_remove_from_fixture_btn"),
                                    ) {
                                        Text("Remove from fixture", color = semantic.wicket, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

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

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                if (!isLockedByMatch && confirmedTeams.isEmpty()) {
                    Text(
                        text = "No matching confirmed teams available yet. You can add a new team below or keep this slot pending.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (!isLockedByMatch) {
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

                if (!isLockedByMatch && onRegisterAndAssignTeam != null) {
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
                if (!isLockedByMatch && waitlistedTeams.isNotEmpty()) {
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
                if (!isLockedByMatch && reentryCandidates.isNotEmpty()) {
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
                if (!isLockedByMatch) {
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
