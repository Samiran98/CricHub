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
    onDismiss: () -> Unit,
    onSave: suspend (TournamentFixture) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val confirmedTeams = remember(overview) {
        val fromRegs = overview.registrations
            .filter { it.status == RegistrationStatus.CONFIRMED }
            .map { it.teamName }
        (fromRegs + overview.teams).distinct()
    }

    var teamA by remember { mutableStateOf(confirmedTeams.firstOrNull().orEmpty()) }
    var teamB by remember { mutableStateOf(confirmedTeams.getOrNull(1).orEmpty()) }
    var teamAExpanded by remember { mutableStateOf(false) }
    var teamBExpanded by remember { mutableStateOf(false) }
    var roundName by remember { mutableStateOf("League Match") }
    var dateLabel by remember { mutableStateOf(overview.entity.startDateLabel) }
    var timeSlot by remember { mutableStateOf("09:00 AM") }
    var venue by remember { mutableStateOf(overview.entity.venue) }
    var oversInput by remember { mutableStateOf(overview.entity.oversPerMatch.toString()) }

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
                CricHubBottomSheetHeader(title = "Add manual match", onDismiss = onDismiss)

                Box(modifier = Modifier.fillMaxWidth()) {
                    CricHubOutlinedTextField(
                        value = teamA,
                        onValueChange = { teamA = it },
                        label = { Text("Team A *") },
                        singleLine = true,
                        trailingIcon = {
                            if (confirmedTeams.isNotEmpty()) {
                                IconButton(
                                    onClick = { teamAExpanded = true },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(CricHubIcons.ChevronDown, contentDescription = "Pick Team A")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(expanded = teamAExpanded, onDismissRequest = { teamAExpanded = false }) {
                        confirmedTeams.filter { !it.equals(teamB, ignoreCase = true) }.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate) },
                                onClick = {
                                    teamA = candidate
                                    teamAExpanded = false
                                },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    CricHubOutlinedTextField(
                        value = teamB,
                        onValueChange = { teamB = it },
                        label = { Text("Team B *") },
                        singleLine = true,
                        trailingIcon = {
                            if (confirmedTeams.isNotEmpty()) {
                                IconButton(
                                    onClick = { teamBExpanded = true },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(CricHubIcons.ChevronDown, contentDescription = "Pick Team B")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(expanded = teamBExpanded, onDismissRequest = { teamBExpanded = false }) {
                        confirmedTeams.filter { !it.equals(teamA, ignoreCase = true) }.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate) },
                                onClick = {
                                    teamB = candidate
                                    teamBExpanded = false
                                },
                            )
                        }
                    }
                }

                CricHubOutlinedTextField(
                    value = roundName,
                    onValueChange = { roundName = it },
                    label = { Text("Round label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        label = { Text("Time slot") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = venue,
                        onValueChange = { venue = it },
                        label = { Text("Ground") },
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

                Button(
                    onClick = {
                        val a = teamA.trim()
                        val b = teamB.trim()
                        if (a.isBlank() || b.isBlank()) {
                            Toast.makeText(context, "Enter both team names.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (a.equals(b, ignoreCase = true)) {
                            Toast.makeText(context, "Team A and Team B must be different.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val regA = overview.registrations.firstOrNull { it.teamName.equals(a, ignoreCase = true) }
                        val regB = overview.registrations.firstOrNull { it.teamName.equals(b, ignoreCase = true) }
                        val fx = TournamentFixture(
                            id = UUID.randomUUID().toString(),
                            roundName = roundName.trim().ifBlank { "Match" },
                            matchNumber = (overview.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1,
                            teamAName = a,
                            teamBName = b,
                            teamARegId = regA?.id,
                            teamBRegId = regB?.id,
                            dateLabel = dateLabel.trim().ifBlank { "TBD" },
                            timeSlotLabel = timeSlot.trim(),
                            venue = venue.trim(),
                            oversQuota = (oversInput.toIntOrNull() ?: overview.entity.oversPerMatch).coerceIn(1, 50),
                        )
                        scope.launch { onSave(fx) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_manual_fixture_button"),
                ) {
                    Text("Add match")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixtureTossSheet(
    fixture: TournamentFixture,
    onDismiss: () -> Unit,
    onConfirmStart: suspend (tossWinner: String, tossDecision: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tossWinnerIsA by remember { mutableStateOf(true) }
    var tossDecision by remember { mutableStateOf("BAT") }
    var isStarting by remember { mutableStateOf(false) }

    val safeTeamA = fixture.teamAName.ifBlank { "Team A" }
    val safeTeamB = fixture.teamBName.ifBlank { "Team B" }
    val winnerName = if (tossWinnerIsA) safeTeamA else safeTeamB
    val battingFirst = if (tossDecision == "BAT") winnerName else (if (tossWinnerIsA) safeTeamB else safeTeamA)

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
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Match Toss · M${fixture.matchNumber}",
                    onDismiss = onDismiss,
                )

                Text(
                    text = "$safeTeamA vs $safeTeamB",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Who won the toss?",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = tossWinnerIsA,
                            onClick = { tossWinnerIsA = true },
                            label = { Text(safeTeamA) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        )
                        FilterChip(
                            selected = !tossWinnerIsA,
                            onClick = { tossWinnerIsA = false },
                            label = { Text(safeTeamB) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "$winnerName elected to:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = tossDecision == "BAT",
                            onClick = { tossDecision = "BAT" },
                            label = { Text("BAT") },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        )
                        FilterChip(
                            selected = tossDecision == "BOWL",
                            onClick = { tossDecision = "BOWL" },
                            label = { Text("BOWL") },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "🏏 $battingFirst will bat first",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Button(
                    onClick = {
                        if (!isStarting) {
                            isStarting = true
                            scope.launch {
                                try {
                                    onConfirmStart(winnerName, tossDecision)
                                } catch (e: Exception) {
                                    isStarting = false
                                    Toast.makeText(context, e.message ?: "Failed to start match", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isStarting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_fixture_toss_start_button"),
                ) {
                    Text(
                        text = if (isStarting) "Starting..." else "Start live scoring",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
