package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureSlotType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch
import java.util.UUID

internal val fixtureTimeSlotPresets = listOf("08:00 AM", "10:30 AM", "01:30 PM", "04:00 PM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GenerateFixturesSheet(
    overview: TournamentOverview,
    onDismiss: () -> Unit,
    onGenerate: suspend (TournamentFormat, String, String, Boolean, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val confirmedCount = remember(overview) {
        overview.teams.size.coerceAtLeast(overview.registrations.count { it.status == RegistrationStatus.CONFIRMED })
    }
    var selectedFormat by remember {
        mutableStateOf(
            if (overview.format == TournamentFormat.CUSTOM) TournamentFormat.KNOCKOUT else overview.format,
        )
    }
    var startDate by remember { mutableStateOf(overview.entity.startDateLabel) }
    var firstTimeSlot by remember { mutableStateOf(fixtureTimeSlotPresets.first()) }
    var randomizeSeeding by remember { mutableStateOf(false) }
    var publishImmediately by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }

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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(title = "Generate fixtures", onDismiss = onDismiss)

                Text(
                    text = "Replaces existing schedule using $confirmedCount confirmed teams.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("Format", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                listOf(
                    TournamentFormat.KNOCKOUT,
                    TournamentFormat.LEAGUE,
                    TournamentFormat.GROUP_KNOCKOUT,
                ).forEach { fmt ->
                    val selected = selectedFormat == fmt
                    Surface(
                        onClick = { selectedFormat = fmt },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CricHubThemeTokens.colors.mintTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else CricHubThemeTokens.colors.cardBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("generate_format_${fmt.name.lowercase()}"),
                    ) {
                        Text(
                            text = fmt.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                CricHubOutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Start date label") },
                    placeholder = { Text("e.g. 14 Dec 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("First match time slot", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fixtureTimeSlotPresets.forEach { slot ->
                        FilterChip(
                            selected = firstTimeSlot == slot,
                            onClick = { firstTimeSlot = slot },
                            label = { Text(slot) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Randomize seeding", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = randomizeSeeding, onCheckedChange = { randomizeSeeding = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Publish fixtures immediately", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = publishImmediately, onCheckedChange = { publishImmediately = it })
                }

                Button(
                    onClick = {
                        if (submitting) return@Button
                        submitting = true
                        scope.launch {
                            onGenerate(selectedFormat, startDate.trim(), firstTimeSlot, randomizeSeeding, publishImmediately)
                            submitting = false
                        }
                    },
                    enabled = !submitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_generate_fixtures_button"),
                ) {
                    Text(if (submitting) "Generating..." else "Generate schedule")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManualFixtureSheet(
    overview: TournamentOverview,
    editingFixture: TournamentFixture? = null,
    onDismiss: () -> Unit,
    onSave: suspend (TournamentFixture, FixtureSlotSpec?, FixtureSlotSpec?) -> Result<TournamentFixture>,
) {
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    val confirmedTeams = remember(overview) {
        val fromRegs = overview.registrations
            .filter { it.status == RegistrationStatus.CONFIRMED }
            .map { it.teamName }
        (fromRegs + overview.teams).distinct()
    }
    val regByName = remember(overview.registrations) {
        overview.registrations.associateBy { it.teamName.trim().lowercase() }
    }
    val feederCandidates = remember(overview.fixtures, editingFixture) {
        overview.fixtures
            .filter { it.id != editingFixture?.id }
            .sortedBy { it.matchNumber }
    }
    val scheduleDays = overview.config.scheduleConfig.days
    val availableGrounds = remember(overview) {
        overview.config.location.allGrounds.ifEmpty {
            listOfNotNull(overview.entity.venue.takeIf { it.isNotBlank() })
        }
    }
    val groupNames = remember(overview.fixtures) {
        overview.fixtures.mapNotNull { it.groupName?.takeIf { g -> g.isNotBlank() } }
            .distinct()
            .ifEmpty { listOf("Group A", "Group B") }
    }

    var slotAType by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamASlotType ?: FixtureSlotType.EXISTING_TEAM)
    }
    var teamA by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamAName ?: confirmedTeams.firstOrNull().orEmpty())
    }
    var teamASourceFixtureId by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamASourceFixtureId)
    }
    var teamASourceGroup by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamASourceGroup ?: groupNames.first())
    }
    var teamASourcePos by remember(editingFixture?.id) {
        mutableStateOf((editingFixture?.teamASourcePosition ?: 1).toString())
    }

    var slotBType by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamBSlotType ?: FixtureSlotType.EXISTING_TEAM)
    }
    var teamB by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamBName ?: confirmedTeams.getOrNull(1).orEmpty())
    }
    var teamBSourceFixtureId by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamBSourceFixtureId)
    }
    var teamBSourceGroup by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.teamBSourceGroup ?: groupNames.last())
    }
    var teamBSourcePos by remember(editingFixture?.id) {
        mutableStateOf((editingFixture?.teamBSourcePosition ?: 1).toString())
    }

    var roundName by remember(editingFixture?.id) {
        mutableStateOf(
            editingFixture?.roundName ?: when (overview.format) {
                TournamentFormat.KNOCKOUT -> "Knockout Match"
                TournamentFormat.LEAGUE -> "League Match"
                TournamentFormat.GROUP_KNOCKOUT -> "Group Stage"
                TournamentFormat.CUSTOM -> "Match"
            }
        )
    }
    var groupName by remember(editingFixture?.id) { mutableStateOf(editingFixture?.groupName.orEmpty()) }
    var matchOrderInput by remember(editingFixture?.id) {
        mutableStateOf(
            (editingFixture?.matchNumber ?: ((overview.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1)).toString()
        )
    }
    var selectedDayNo by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.dayNumber ?: scheduleDays.firstOrNull()?.dayNumber ?: 1)
    }
    var dateLabel by remember(editingFixture?.id) {
        mutableStateOf(
            editingFixture?.dateLabel
                ?: scheduleDays.firstOrNull()?.dateLabel
                ?: overview.entity.startDateLabel
        )
    }
    var timeSlot by remember(editingFixture?.id) { mutableStateOf(editingFixture?.timeSlotLabel.orEmpty()) }
    var venue by remember(editingFixture?.id) {
        mutableStateOf(editingFixture?.venue?.ifBlank { overview.entity.venue } ?: overview.entity.venue)
    }
    var showRuleOverrides by remember { mutableStateOf(editingFixture?.ruleOverrides != null) }
    var oversInput by remember(editingFixture?.id) {
        mutableStateOf(
            (editingFixture?.ruleOverrides?.oversQuota
                ?: editingFixture?.oversQuota
                ?: overview.entity.oversPerMatch).toString()
        )
    }
    var lastManOverride by remember(editingFixture?.id) {
        mutableStateOf(
            editingFixture?.ruleOverrides?.lastManBatting ?: overview.config.matchRules.lastManBatting
        )
    }
    var freeHitOverride by remember(editingFixture?.id) {
        mutableStateOf(
            editingFixture?.ruleOverrides?.freeHitOnNoBall ?: overview.config.matchRules.freeHitOnNoBall
        )
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
                    title = if (editingFixture != null) {
                        "Edit Match ${editingFixture.matchNumber}"
                    } else {
                        "Add Fixture"
                    },
                    onDismiss = { if (!isSaving) onDismiss() },
                )

                FixtureSlotEditor(
                    title = "Team A Slot *",
                    slotType = slotAType,
                    onSlotTypeChange = { slotAType = it },
                    teamName = teamA,
                    onTeamNameChange = { teamA = it },
                    confirmedTeams = confirmedTeams,
                    feederCandidates = feederCandidates,
                    sourceFixtureId = teamASourceFixtureId,
                    onSourceFixtureChange = { teamASourceFixtureId = it },
                    groupNames = groupNames,
                    sourceGroup = teamASourceGroup,
                    onSourceGroupChange = { teamASourceGroup = it },
                    sourcePos = teamASourcePos,
                    onSourcePosChange = { teamASourcePos = it.filter { ch -> ch.isDigit() }.take(2) },
                    testTagPrefix = "manual_slot_a",
                )

                FixtureSlotEditor(
                    title = "Team B Slot *",
                    slotType = slotBType,
                    onSlotTypeChange = { slotBType = it },
                    teamName = teamB,
                    onTeamNameChange = { teamB = it },
                    confirmedTeams = confirmedTeams,
                    feederCandidates = feederCandidates,
                    sourceFixtureId = teamBSourceFixtureId,
                    onSourceFixtureChange = { teamBSourceFixtureId = it },
                    groupNames = groupNames,
                    sourceGroup = teamBSourceGroup,
                    onSourceGroupChange = { teamBSourceGroup = it },
                    sourcePos = teamBSourcePos,
                    onSourcePosChange = { teamBSourcePos = it.filter { ch -> ch.isDigit() }.take(2) },
                    testTagPrefix = "manual_slot_b",
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = roundName,
                        onValueChange = { roundName = it },
                        label = { Text("Round / Stage") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    CricHubOutlinedTextField(
                        value = matchOrderInput,
                        onValueChange = { matchOrderInput = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Match #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.6f),
                    )
                }

                if (overview.format == TournamentFormat.GROUP_KNOCKOUT) {
                    CricHubOutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group (optional)") },
                        placeholder = { Text("e.g. Group A") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (scheduleDays.isNotEmpty()) {
                    Text(
                        text = "Tournament day",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scheduleDays.forEach { day ->
                            FilterChip(
                                selected = selectedDayNo == day.dayNumber,
                                onClick = {
                                    selectedDayNo = day.dayNumber
                                    dateLabel = day.dateLabel
                                },
                                label = { Text("Day ${day.dayNumber} · ${day.dateLabel}") },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = dateLabel,
                        onValueChange = { dateLabel = it },
                        label = { Text("Match date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    CricHubOutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Time (optional)") },
                        placeholder = { Text("e.g. 10:30 AM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = venue,
                        onValueChange = { venue = it },
                        label = { Text("Ground (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    CricHubOutlinedTextField(
                        value = oversInput,
                        onValueChange = { oversInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Overs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.6f),
                    )
                }
                if (availableGrounds.isNotEmpty()) {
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
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Override tournament rules for this match",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = showRuleOverrides, onCheckedChange = { showRuleOverrides = it })
                }
                if (showRuleOverrides) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Last man batting", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = lastManOverride, onCheckedChange = { lastManOverride = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Free hit on no-ball", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = freeHitOverride, onCheckedChange = { freeHitOverride = it })
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.wicketBg,
                        border = BorderStroke(1.dp, semantic.wicket.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = semantic.wicket,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMsg = null
                        val oversVal = (oversInput.toIntOrNull() ?: overview.entity.oversPerMatch).coerceIn(1, 50)
                        val slotA = FixtureSlotSpec(
                            slotType = slotAType,
                            teamName = teamA.trim(),
                            teamRegId = regByName[teamA.trim().lowercase()]?.id,
                            sourceFixtureId = teamASourceFixtureId,
                            groupName = teamASourceGroup,
                            position = (teamASourcePos.toIntOrNull() ?: 1).coerceAtLeast(1),
                        )
                        val slotB = FixtureSlotSpec(
                            slotType = slotBType,
                            teamName = teamB.trim(),
                            teamRegId = regByName[teamB.trim().lowercase()]?.id,
                            sourceFixtureId = teamBSourceFixtureId,
                            groupName = teamBSourceGroup,
                            position = (teamBSourcePos.toIntOrNull() ?: 1).coerceAtLeast(1),
                        )
                        if (slotAType == FixtureSlotType.EXISTING_TEAM && slotA.teamName.isBlank()) {
                            errorMsg = "Select or enter Team A."
                            return@Button
                        }
                        if (slotBType == FixtureSlotType.EXISTING_TEAM && slotB.teamName.isBlank()) {
                            errorMsg = "Select or enter Team B."
                            return@Button
                        }
                        if ((slotAType == FixtureSlotType.WINNER_OF_FIXTURE || slotAType == FixtureSlotType.LOSER_OF_FIXTURE) &&
                            slotA.sourceFixtureId.isNullOrBlank()
                        ) {
                            errorMsg = "Select feeder match for Team A."
                            return@Button
                        }
                        if ((slotBType == FixtureSlotType.WINNER_OF_FIXTURE || slotBType == FixtureSlotType.LOSER_OF_FIXTURE) &&
                            slotB.sourceFixtureId.isNullOrBlank()
                        ) {
                            errorMsg = "Select feeder match for Team B."
                            return@Button
                        }

                        val base = editingFixture ?: TournamentFixture(
                            id = UUID.randomUUID().toString(),
                            roundName = roundName.trim().ifBlank { "Match" },
                            matchNumber = (matchOrderInput.toIntOrNull() ?: 1).coerceAtLeast(1),
                            teamAName = slotA.teamName,
                            teamBName = slotB.teamName,
                            manualCreated = true,
                        )
                        val updated = base.copy(
                            roundName = roundName.trim().ifBlank { "Match" },
                            matchNumber = (matchOrderInput.toIntOrNull() ?: base.matchNumber).coerceAtLeast(1),
                            groupName = groupName.trim().ifBlank { null },
                            dayNumber = selectedDayNo.coerceAtLeast(1),
                            dateLabel = dateLabel.trim().ifBlank { "TBD" },
                            timeSlotLabel = timeSlot.trim(),
                            venue = venue.trim(),
                            oversQuota = oversVal,
                            manualCreated = true,
                            ruleOverrides = if (showRuleOverrides) {
                                com.crichub.app.domain.scoring.FixtureRuleOverrides(
                                    oversQuota = oversVal,
                                    lastManBatting = lastManOverride,
                                    freeHitOnNoBall = freeHitOverride,
                                )
                            } else {
                                null
                            },
                        )

                        isSaving = true
                        scope.launch {
                            onSave(updated, slotA, slotB).fold(
                                onSuccess = {
                                    isSaving = false
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    isSaving = false
                                    errorMsg = err.message ?: "Invalid fixture configuration."
                                },
                            )
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_manual_fixture_button"),
                ) {
                    Text(
                        text = when {
                            isSaving -> "Saving…"
                            editingFixture != null -> "Update fixture"
                            else -> "Add fixture"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FixtureSlotEditor(
    title: String,
    slotType: FixtureSlotType,
    onSlotTypeChange: (FixtureSlotType) -> Unit,
    teamName: String,
    onTeamNameChange: (String) -> Unit,
    confirmedTeams: List<String>,
    feederCandidates: List<TournamentFixture>,
    sourceFixtureId: String?,
    onSourceFixtureChange: (String?) -> Unit,
    groupNames: List<String>,
    sourceGroup: String,
    onSourceGroupChange: (String) -> Unit,
    sourcePos: String,
    onSourcePosChange: (String) -> Unit,
    testTagPrefix: String,
) {
    val semantic = CricHubThemeTokens.colors
    var teamDropdown by remember { mutableStateOf(false) }
    var feederDropdown by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = semantic.subtleSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FixtureSlotType.entries.forEach { st ->
                    FilterChip(
                        selected = slotType == st,
                        onClick = { onSlotTypeChange(st) },
                        label = { Text(st.label) },
                        modifier = Modifier.testTag("${testTagPrefix}_type_${st.name.lowercase()}"),
                    )
                }
            }

            when (slotType) {
                FixtureSlotType.EXISTING_TEAM -> {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        CricHubOutlinedTextField(
                            value = teamName,
                            onValueChange = onTeamNameChange,
                            label = { Text("Team name") },
                            singleLine = true,
                            trailingIcon = {
                                if (confirmedTeams.isNotEmpty()) {
                                    IconButton(
                                        onClick = { teamDropdown = true },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(CricHubIcons.ChevronDown, contentDescription = "Pick team")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTagPrefix}_team_input"),
                        )
                        DropdownMenu(expanded = teamDropdown, onDismissRequest = { teamDropdown = false }) {
                            confirmedTeams.forEach { candidate ->
                                DropdownMenuItem(
                                    text = { Text(candidate) },
                                    onClick = {
                                        onTeamNameChange(candidate)
                                        teamDropdown = false
                                    },
                                )
                            }
                        }
                    }
                }

                FixtureSlotType.WINNER_OF_FIXTURE, FixtureSlotType.LOSER_OF_FIXTURE -> {
                    val chosen = feederCandidates.firstOrNull { it.id == sourceFixtureId }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { feederDropdown = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_feeder_picker"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val prefix = if (slotType == FixtureSlotType.WINNER_OF_FIXTURE) "Winner" else "Loser"
                                Text(
                                    text = if (chosen != null) {
                                        "$prefix of Match ${chosen.matchNumber} (${chosen.teamAName} vs ${chosen.teamBName})"
                                    } else {
                                        "Select feeder match…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(CricHubIcons.ChevronDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = feederDropdown, onDismissRequest = { feederDropdown = false }) {
                            feederCandidates.forEach { cand ->
                                DropdownMenuItem(
                                    text = { Text("Match ${cand.matchNumber}: ${cand.teamAName} vs ${cand.teamBName}") },
                                    onClick = {
                                        onSourceFixtureChange(cand.id)
                                        feederDropdown = false
                                    },
                                )
                            }
                        }
                    }
                }

                FixtureSlotType.GROUP_QUALIFIER -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CricHubOutlinedTextField(
                            value = sourceGroup,
                            onValueChange = onSourceGroupChange,
                            label = { Text("Group") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f),
                        )
                        CricHubOutlinedTextField(
                            value = sourcePos,
                            onValueChange = onSourcePosChange,
                            label = { Text("Rank #") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        groupNames.forEach { g ->
                            FilterChip(
                                selected = sourceGroup.equals(g, ignoreCase = true),
                                onClick = { onSourceGroupChange(g) },
                                label = { Text(g) },
                            )
                        }
                    }
                }

                FixtureSlotType.LEAGUE_TOPPER -> {
                    CricHubOutlinedTextField(
                        value = sourcePos,
                        onValueChange = onSourcePosChange,
                        label = { Text("Standings rank #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FixtureSlotType.TBD -> {
                    Text(
                        text = "Displayed as \"TBD\" until organizer assigns a team.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleFixtureSheet(
    fixture: TournamentFixture,
    availableGrounds: List<String>,
    onDismiss: () -> Unit,
    onSave: suspend (TournamentFixture) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var dateLabel by remember(fixture.id) { mutableStateOf(fixture.dateLabel) }
    var timeSlot by remember(fixture.id) { mutableStateOf(fixture.timeSlotLabel) }
    var venue by remember(fixture.id) { mutableStateOf(fixture.venue) }
    var oversInput by remember(fixture.id) { mutableStateOf(fixture.oversQuota.toString()) }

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
                    title = "Schedule M${fixture.matchNumber}: ${fixture.teamAName} vs ${fixture.teamBName}",
                    onDismiss = onDismiss,
                )

                CricHubOutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Match date") },
                    placeholder = { Text("e.g. 14 Dec 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                CricHubOutlinedTextField(
                    value = timeSlot,
                    onValueChange = { timeSlot = it },
                    label = { Text("Time slot") },
                    placeholder = { Text("e.g. 10:30 AM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fixtureTimeSlotPresets.forEach { preset ->
                        FilterChip(
                            selected = timeSlot.equals(preset, ignoreCase = true),
                            onClick = { timeSlot = preset },
                            label = { Text(preset) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                CricHubOutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it },
                    label = { Text("Ground / Pitch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (availableGrounds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableGrounds.forEach { ground ->
                            FilterChip(
                                selected = venue.equals(ground, ignoreCase = true),
                                onClick = { venue = ground },
                                label = { Text(ground) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                CricHubOutlinedTextField(
                    value = oversInput,
                    onValueChange = { oversInput = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Overs per side") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val updated = fixture.copy(
                            dateLabel = dateLabel.trim().ifBlank { "TBD" },
                            timeSlotLabel = timeSlot.trim(),
                            venue = venue.trim(),
                            oversQuota = (oversInput.toIntOrNull() ?: fixture.oversQuota).coerceIn(1, 50),
                        )
                        scope.launch { onSave(updated) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_schedule_button"),
                ) {
                    Text("Save match schedule")
                }
            }
        }
    }
}

