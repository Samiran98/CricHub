package com.crichub.app.feature.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import com.crichub.app.R
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector
import com.crichub.app.core.designsystem.CricHubPlayerDropdownSelectorWithStatus
import com.crichub.app.core.designsystem.CricHubPlayerOption
import com.crichub.app.core.designsystem.DeliveryBallPill
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayerIdentityActionSheet
import com.crichub.app.core.designsystem.PlayerIdentitySheetTab
import com.crichub.app.core.designsystem.PlayerSearchDialog
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchVisibility
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import com.crichub.app.ui.theme.DisabledSage
import com.crichub.app.ui.theme.DisabledSageText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtrasMenuBottomSheet(
    canSwapStrike: Boolean,
    onDismiss: () -> Unit,
    onSelectExtra: (ExtraType) -> Unit,
    onSwapStrike: () -> Unit,
    onRecordFiveRuns: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(title = "Extras", onDismiss = onDismiss)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExtraMenuOptionCard(
                    label = "Wide",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_extra_wide"),
                    onClick = { onSelectExtra(ExtraType.WIDE) },
                )
                ExtraMenuOptionCard(
                    label = "No-ball",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_extra_noball"),
                    onClick = { onSelectExtra(ExtraType.NO_BALL) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExtraMenuOptionCard(
                    label = "Bye",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_extra_bye"),
                    onClick = { onSelectExtra(ExtraType.BYE) },
                )
                ExtraMenuOptionCard(
                    label = "Leg bye",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_extra_legbye"),
                    onClick = { onSelectExtra(ExtraType.LEG_BYE) },
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSwapStrike,
                    enabled = canSwapStrike,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_swap_strike"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Swap strike", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onRecordFiveRuns,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_five_runs"),
                ) {
                    Text("5 runs", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ExtraMenuOptionCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier
            .height(54.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtrasBottomSheet(
    extraType: ExtraType,
    defaultWideRuns: Int,
    defaultNoBallRuns: Int,
    onDismiss: () -> Unit,
    onConfirmExtra: (type: ExtraType, batRuns: Int, extraRuns: Int) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val initialRuns = if (extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) 1 else 0
    var runsInput by remember(extraType) { mutableStateOf(initialRuns.toString()) }
    val parsedRuns = runsInput.toIntOrNull()?.coerceIn(0, 12) ?: initialRuns

    val title = when (extraType) {
        ExtraType.WIDE -> "Wide"
        ExtraType.NO_BALL -> "No-ball"
        ExtraType.BYE -> "Bye"
        ExtraType.LEG_BYE -> "Leg bye"
        else -> "Extras"
    }
    val fieldLabel = when (extraType) {
        ExtraType.WIDE -> "Additional runs beyond penalty"
        ExtraType.NO_BALL -> "Runs scored off the bat"
        ExtraType.BYE -> "Runs completed"
        ExtraType.LEG_BYE -> "Runs completed"
        else -> "Runs"
    }
    val helperText = when (extraType) {
        ExtraType.WIDE -> "Wide penalty: +$defaultWideRuns."
        ExtraType.NO_BALL -> "No-ball penalty: +$defaultNoBallRuns."
        ExtraType.BYE -> "Runs count as extras, not batter runs."
        ExtraType.LEG_BYE -> "Runs count as extras, not batter runs."
        else -> ""
    }
    val ctaText = when (extraType) {
        ExtraType.WIDE -> "Record wide"
        ExtraType.NO_BALL -> "Record no-ball"
        ExtraType.BYE -> "Record bye"
        ExtraType.LEG_BYE -> "Record leg bye"
        else -> "Record extra"
    }
    val quickOptions = when (extraType) {
        ExtraType.NO_BALL -> listOf(0, 1, 2, 3, 4, 6)
        ExtraType.WIDE -> listOf(0, 1, 2, 3, 4)
        else -> listOf(1, 2, 3, 4)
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
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = title, onDismiss = onDismiss)

                Text(
                    text = fieldLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                CricHubOutlinedTextField(
                    value = runsInput,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() } && raw.length <= 2) {
                            runsInput = raw
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extra_runs_input"),
                )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickOptions.forEach { r ->
                    CricHubChipTab(
                        label = if (extraType == ExtraType.WIDE) "+$r" else "$r",
                        selected = parsedRuns == r && runsInput.isNotBlank(),
                        onClick = { runsInput = r.toString() },
                        showCheckmark = false,
                    )
                }
            }

            if (helperText.isNotBlank()) {
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Button(
                onClick = {
                    val safeRuns = (runsInput.toIntOrNull() ?: initialRuns).coerceIn(0, 12)
                    when (extraType) {
                        ExtraType.WIDE -> onConfirmExtra(ExtraType.WIDE, 0, defaultWideRuns + safeRuns)
                        ExtraType.NO_BALL -> onConfirmExtra(ExtraType.NO_BALL, safeRuns, defaultNoBallRuns)
                        ExtraType.BYE -> onConfirmExtra(ExtraType.BYE, 0, safeRuns.coerceAtLeast(1))
                        ExtraType.LEG_BYE -> onConfirmExtra(ExtraType.LEG_BYE, 0, safeRuns.coerceAtLeast(1))
                        else -> onConfirmExtra(extraType, 0, safeRuns)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_extra_button"),
            ) {
                Text(
                    text = ctaText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WicketBottomSheet(
    striker: String,
    nonStriker: String,
    battingSquad: List<String>,
    bowlingSquad: List<String>,
    alreadyOutNames: Set<String>,
    isFreeHit: Boolean,
    onDismiss: () -> Unit,
    onConfirmWicket: (
        kind: WicketKind,
        dismissedName: String,
        fielder: String,
        runsCompleted: Int,
        nextBatter: String?,
    ) -> Unit,
    strikerMatchPlayerId: String? = null,
    nonStrikerMatchPlayerId: String? = null,
    battingParticipants: List<MatchPlayerEntity> = emptyList(),
    bowlingParticipants: List<MatchPlayerEntity> = emptyList(),
    alreadyOutMatchPlayerIds: Set<String> = emptySet(),
    onConfirmWicketWithIds: ((
        kind: WicketKind,
        dismissedName: String,
        dismissedMatchPlayerId: String?,
        fielder: String,
        fielderMatchPlayerId: String?,
        runsCompleted: Int,
        nextBatter: String?,
        nextBatterMatchPlayerId: String?,
    ) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val dismissalRows = if (isFreeHit) {
        listOf(listOf(WicketKind.RUN_OUT, WicketKind.RETIRED_OUT, WicketKind.RETIRED_HURT))
    } else {
        listOf(
            listOf(WicketKind.BOWLED, WicketKind.CAUGHT, WicketKind.STUMPED),
            listOf(WicketKind.RUN_OUT, WicketKind.LBW, WicketKind.HIT_WICKET),
            listOf(WicketKind.RETIRED_OUT, WicketKind.RETIRED_HURT),
        )
    }

    var selectedKind by remember(isFreeHit) {
        mutableStateOf(if (isFreeHit) WicketKind.RUN_OUT else WicketKind.BOWLED)
    }
    var dismissedIsStriker by remember(striker, strikerMatchPlayerId) { mutableStateOf(true) }
    var dismissedName by remember(striker) { mutableStateOf(striker) }
    var fielderName by remember { mutableStateOf("") }
    var fielderId by remember { mutableStateOf<String?>(null) }
    var runsCompleted by remember { mutableIntStateOf(0) }
    var nextBatter by remember { mutableStateOf("") }
    var nextBatterId by remember { mutableStateOf<String?>(null) }

    val availableNextParticipants = remember(
        battingParticipants,
        strikerMatchPlayerId,
        nonStrikerMatchPlayerId,
        striker,
        nonStriker,
        alreadyOutMatchPlayerIds,
        alreadyOutNames,
    ) {
        if (battingParticipants.isNotEmpty()) {
            battingParticipants.filter { mp ->
                val isCrease = if (!strikerMatchPlayerId.isNullOrBlank() || !nonStrikerMatchPlayerId.isNullOrBlank()) {
                    mp.id == strikerMatchPlayerId || mp.id == nonStrikerMatchPlayerId
                } else {
                    mp.displayName == striker || mp.displayName == nonStriker
                }
                val isOut = if (alreadyOutMatchPlayerIds.isNotEmpty()) {
                    mp.id in alreadyOutMatchPlayerIds
                } else {
                    mp.displayName in alreadyOutNames
                }
                mp.displayName.isNotBlank() && !isCrease && !isOut
            }
        } else {
            emptyList()
        }
    }

    val availableNextBatters = if (availableNextParticipants.isNotEmpty()) {
        availableNextParticipants.map { it.displayName }
    } else {
        battingSquad.filter {
            it.isNotBlank() && it != striker && it != nonStriker && it !in alreadyOutNames
        }
    }
    val nextBatterOptions = remember(availableNextParticipants, availableNextBatters) {
        if (availableNextParticipants.isNotEmpty()) {
            val dupNames = availableNextParticipants.groupBy { it.displayName.lowercase() }
            availableNextParticipants.map { mp ->
                val hasDup = (dupNames[mp.displayName.lowercase()]?.size ?: 0) > 1
                val badge = when {
                    !mp.permanentPlayerId.isNullOrBlank() -> if (hasDup) "#${mp.squadIndex + 1} · ID" else "Linked"
                    hasDup -> "Slot #${mp.squadIndex + 1}"
                    else -> null
                }
                CricHubPlayerOption(name = mp.displayName, badgeText = badge, id = mp.id)
            }
        } else {
            availableNextBatters.map { CricHubPlayerOption(name = it) }
        }
    }
    val fielderOptions = remember(bowlingParticipants, bowlingSquad) {
        if (bowlingParticipants.isNotEmpty()) {
            val dupNames = bowlingParticipants.groupBy { it.displayName.lowercase() }
            bowlingParticipants.map { mp ->
                val hasDup = (dupNames[mp.displayName.lowercase()]?.size ?: 0) > 1
                val badge = if (hasDup) "Slot #${mp.squadIndex + 1}" else null
                CricHubPlayerOption(name = mp.displayName, badgeText = badge, id = mp.id)
            }
        } else {
            bowlingSquad.filter { it.isNotBlank() }.map { CricHubPlayerOption(name = it) }
        }
    }
    val placeholderNext = availableNextBatters.firstOrNull() ?: "Batter ${maxOf(alreadyOutNames.size, alreadyOutMatchPlayerIds.size) + 3}"

    val canChooseDismissedBatter = selectedKind == WicketKind.RUN_OUT ||
        selectedKind == WicketKind.RETIRED_OUT ||
        selectedKind == WicketKind.RETIRED_HURT

    val dismissalSummary = remember(selectedKind, dismissedIsStriker, runsCompleted) {
        val targetLabel = if (dismissedIsStriker) "striker" else "non-striker"
        when (selectedKind) {
            WicketKind.RUN_OUT -> if (runsCompleted == 0) {
                "Zero-run run-out of the $targetLabel."
            } else {
                "$runsCompleted run(s) before run-out of the $targetLabel."
            }
            WicketKind.RETIRED_HURT -> "Retires hurt (does not count as a team wicket)."
            WicketKind.RETIRED_OUT -> "Retired out ($targetLabel)."
            else -> "Dismissal of the $targetLabel on a legal ball."
        }
    }

    val needsFielder = selectedKind == WicketKind.CAUGHT ||
        selectedKind == WicketKind.RUN_OUT ||
        selectedKind == WicketKind.STUMPED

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
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(
                title = if (isFreeHit) "Wicket (Free hit)" else "Wicket",
                onDismiss = onDismiss,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dismissal type",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                dismissalRows.forEach { rowKinds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowKinds.forEach { kind ->
                            val label = when (kind) {
                                WicketKind.RUN_OUT -> "Run out"
                                WicketKind.HIT_WICKET -> "Hit wicket"
                                WicketKind.RETIRED_OUT -> "Retired out"
                                WicketKind.RETIRED_HURT -> "Retired hurt"
                                else -> kind.displayName
                            }
                            WicketTextBadge(
                                label = label,
                                selected = selectedKind == kind,
                                onClick = {
                                    selectedKind = kind
                                    if (kind != WicketKind.RUN_OUT &&
                                        kind != WicketKind.RETIRED_OUT &&
                                        kind != WicketKind.RETIRED_HURT
                                    ) {
                                        dismissedIsStriker = true
                                        dismissedName = striker
                                    }
                                },
                                selectedContainerColor = semantic.wicketBg,
                                selectedBorderColor = semantic.wicket,
                                selectedTextColor = semantic.wicket,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wicket_kind_${kind.name}"),
                            )
                        }
                    }
                }
            }

            if (canChooseDismissedBatter) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Batter out",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WicketTextBadge(
                                    label = striker,
                                    selected = dismissedIsStriker,
                                    onClick = {
                                        dismissedIsStriker = true
                                        dismissedName = striker
                                    },
                                    selectedContainerColor = semantic.mintTint,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (nonStriker.isNotBlank()) {
                                    WicketTextBadge(
                                        label = nonStriker,
                                        selected = !dismissedIsStriker,
                                        onClick = {
                                            dismissedIsStriker = false
                                            dismissedName = nonStriker
                                        },
                                        selectedContainerColor = semantic.mintTint,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        if (selectedKind == WicketKind.RUN_OUT) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Runs completed",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(0, 1, 2, 3).forEach { r ->
                                        WicketTextBadge(
                                            label = "$r",
                                            selected = runsCompleted == r,
                                            onClick = { runsCompleted = r },
                                            selectedContainerColor = semantic.mintTint,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (needsFielder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CricHubPlayerDropdownSelectorWithStatus(
                        label = "Fielder / keeper",
                        selectedPlayer = fielderName,
                        selectedPlayerId = fielderId,
                        options = fielderOptions,
                        onPlayerSelected = { fielderName = it },
                        onOptionSelected = { fielderId = it.id },
                        placeholder = "Fielder",
                        testTag = "wicket_fielder_dropdown",
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    CricHubPlayerDropdownSelectorWithStatus(
                        label = "Next batter",
                        selectedPlayer = nextBatter,
                        selectedPlayerId = nextBatterId,
                        options = nextBatterOptions,
                        onPlayerSelected = { nextBatter = it },
                        onOptionSelected = { nextBatterId = it.id },
                        placeholder = placeholderNext,
                        testTag = "wicket_next_batter_dropdown",
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                CricHubPlayerDropdownSelectorWithStatus(
                    label = "Next batter",
                    selectedPlayer = nextBatter,
                    selectedPlayerId = nextBatterId,
                    options = nextBatterOptions,
                    onPlayerSelected = { nextBatter = it },
                    onOptionSelected = { nextBatterId = it.id },
                    placeholder = placeholderNext,
                    testTag = "wicket_next_batter_dropdown",
                    compact = true,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.subtleSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = dismissalSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            Button(
                onClick = {
                    val finalDismissedId = if (dismissedIsStriker) strikerMatchPlayerId else nonStrikerMatchPlayerId
                    val finalNext = nextBatter.trim().takeIf { it.isNotBlank() }
                    val finalNextId = if (finalNext != null) nextBatterId else null
                    val finalFielder = fielderName.trim()
                    val finalFielderId = if (finalFielder.isNotBlank()) fielderId else null
                    val finalRuns = if (selectedKind == WicketKind.RUN_OUT) runsCompleted else 0
                    if (onConfirmWicketWithIds != null) {
                        onConfirmWicketWithIds(
                            selectedKind,
                            dismissedName,
                            finalDismissedId,
                            finalFielder,
                            finalFielderId,
                            finalRuns,
                            finalNext,
                            finalNextId,
                        )
                    } else {
                        onConfirmWicket(
                            selectedKind,
                            dismissedName,
                            finalFielder,
                            finalRuns,
                            finalNext,
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_wicket_button"),
            ) {
                Text(
                    text = "Confirm wicket",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun WicketTextBadge(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    selectedContainerColor: Color,
    selectedBorderColor: Color,
    selectedTextColor: Color,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) selectedBorderColor else semantic.cardBorder,
        ),
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) selectedTextColor else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSelectBottomSheet(
    title: String,
    sectionSubtitle: String,
    squad: List<String>,
    currentSelected: String,
    previousPlayerLabel: String? = null,
    guestLabel: String = "Or enter a guest player",
    guestPlaceholder: String = "Player name",
    confirmCtaLabel: String = "Confirm player",
    showStrikerToggle: Boolean,
    initialAsStriker: Boolean = true,
    useDropdownSelector: Boolean = false,
    dropdownPlaceholder: String = "Select player",
    dropdownOptions: List<CricHubPlayerOption> = emptyList(),
    blockedNames: Set<String> = emptySet(),
    blockedReason: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (playerName: String, asStriker: Boolean) -> Unit,
    currentSelectedId: String? = null,
    onConfirmWithId: ((playerName: String, playerId: String?, asStriker: Boolean) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    var pickedSquadPlayer by remember { mutableStateOf("") }
    var pickedSquadPlayerId by remember { mutableStateOf<String?>(null) }
    var guestInput by remember { mutableStateOf("") }
    var asStriker by remember(initialAsStriker) { mutableStateOf(initialAsStriker) }

    val effectiveChoice = guestInput.trim().ifBlank { pickedSquadPlayer.trim() }
    val selectedOption = if (guestInput.isBlank()) {
        dropdownOptions.firstOrNull {
            if (!pickedSquadPlayerId.isNullOrBlank() && !it.id.isNullOrBlank()) {
                it.id == pickedSquadPlayerId
            } else {
                it.name == pickedSquadPlayer
            }
        }
    } else null
    val isChoiceBlocked = when {
        selectedOption != null -> !selectedOption.enabled
        effectiveChoice.isNotBlank() -> blockedNames.any { it.equals(effectiveChoice, ignoreCase = true) }
        else -> false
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
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = title, onDismiss = onDismiss)

            if (showStrikerToggle) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CricHubChipTab(
                        label = "Striker",
                        selected = asStriker,
                        onClick = { asStriker = true },
                        modifier = Modifier.weight(1f),
                    )
                    CricHubChipTab(
                        label = "Non-striker",
                        selected = !asStriker,
                        onClick = { asStriker = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (useDropdownSelector) {
                val options = if (dropdownOptions.isNotEmpty()) {
                    dropdownOptions
                } else {
                    squad.filter { it.isNotBlank() }.map { player ->
                        val isBlocked = blockedNames.any { it.equals(player, ignoreCase = true) }
                        val badge = if (!previousPlayerLabel.isNullOrBlank() && player == currentSelected) {
                            previousPlayerLabel
                        } else null
                        CricHubPlayerOption(
                            name = player,
                            badgeText = badge,
                            enabled = !isBlocked,
                        )
                    }
                }

                CricHubPlayerDropdownSelectorWithStatus(
                    label = sectionSubtitle,
                    selectedPlayer = if (guestInput.isBlank()) pickedSquadPlayer else "",
                    selectedPlayerId = if (guestInput.isBlank()) (pickedSquadPlayerId ?: currentSelectedId) else null,
                    options = options,
                    onPlayerSelected = {
                        pickedSquadPlayer = it
                        guestInput = ""
                    },
                    onOptionSelected = { opt ->
                        pickedSquadPlayer = opt.name
                        pickedSquadPlayerId = opt.id
                        guestInput = ""
                    },
                    placeholder = dropdownPlaceholder,
                    testTag = "player_select_dropdown",
                )
            } else if (squad.isNotEmpty()) {
                Text(
                    text = sectionSubtitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                squad.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { player ->
                            val isSelected = pickedSquadPlayer == player && guestInput.isBlank()
                            val isPrevious = !previousPlayerLabel.isNullOrBlank() && player == currentSelected
                            Surface(
                                onClick = {
                                    pickedSquadPlayer = player
                                    pickedSquadPlayerId = null
                                    guestInput = ""
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_pick_$player"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = player,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isPrevious) {
                                        Text(
                                            text = previousPlayerLabel ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = guestLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            CricHubOutlinedTextField(
                value = guestInput,
                onValueChange = {
                    guestInput = it
                    if (it.isNotBlank()) pickedSquadPlayerId = null
                },
                placeholder = { Text(guestPlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_guest_input"),
            )

            if (isChoiceBlocked && !blockedReason.isNullOrBlank()) {
                Text(
                    text = blockedReason,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = semantic.wicket,
                )
            }

            Button(
                onClick = {
                    if (effectiveChoice.isNotBlank() && !isChoiceBlocked) {
                        val chosenId = if (guestInput.isBlank()) pickedSquadPlayerId else null
                        if (onConfirmWithId != null) {
                            onConfirmWithId(effectiveChoice, chosenId, asStriker)
                        } else {
                            onConfirm(effectiveChoice, asStriker)
                        }
                    }
                },
                enabled = effectiveChoice.isNotBlank() && !isChoiceBlocked,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = DisabledSage,
                    disabledContentColor = DisabledSageText,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_player_button"),
            ) {
                Text(
                    text = confirmCtaLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecondInningsSetupSheet(
    battingTeam: String,
    bowlingTeam: String,
    battingSquad: List<String>,
    bowlingSquad: List<String>,
    onDismiss: () -> Unit,
    onStart: (striker: String, nonStriker: String, bowler: String) -> Unit,
    battingParticipants: List<MatchPlayerEntity> = emptyList(),
    bowlingParticipants: List<MatchPlayerEntity> = emptyList(),
    onStartWithIds: ((
        striker: String,
        strikerId: String?,
        nonStriker: String,
        nonStrikerId: String?,
        bowler: String,
        bowlerId: String?,
    ) -> Unit)? = null,
) {
    var striker by remember {
        mutableStateOf(battingParticipants.getOrNull(0)?.displayName ?: battingSquad.getOrNull(0) ?: "$battingTeam Opener 1")
    }
    var strikerId by remember { mutableStateOf(battingParticipants.getOrNull(0)?.id) }
    var nonStriker by remember {
        mutableStateOf(battingParticipants.getOrNull(1)?.displayName ?: battingSquad.getOrNull(1) ?: "$battingTeam Opener 2")
    }
    var nonStrikerId by remember { mutableStateOf(battingParticipants.getOrNull(1)?.id) }
    var bowler by remember {
        mutableStateOf(bowlingParticipants.getOrNull(0)?.displayName ?: bowlingSquad.getOrNull(0) ?: "$bowlingTeam Bowler 1")
    }
    var bowlerId by remember { mutableStateOf(bowlingParticipants.getOrNull(0)?.id) }

    val battingOptionsForStriker = remember(battingParticipants, battingSquad, nonStriker, nonStrikerId) {
        if (battingParticipants.isNotEmpty()) {
            battingParticipants.filter { mp ->
                if (!nonStrikerId.isNullOrBlank()) mp.id != nonStrikerId else mp.displayName != nonStriker
            }.map { mp ->
                CricHubPlayerOption(name = mp.displayName, id = mp.id, badgeText = "Slot #${mp.squadIndex + 1}".takeIf { _ ->
                    battingParticipants.count { it.displayName.equals(mp.displayName, ignoreCase = true) } > 1
                })
            }
        } else {
            battingSquad.filter { it != nonStriker }.map { CricHubPlayerOption(name = it) }
        }
    }
    val battingOptionsForNonStriker = remember(battingParticipants, battingSquad, striker, strikerId) {
        if (battingParticipants.isNotEmpty()) {
            battingParticipants.filter { mp ->
                if (!strikerId.isNullOrBlank()) mp.id != strikerId else mp.displayName != striker
            }.map { mp ->
                CricHubPlayerOption(name = mp.displayName, id = mp.id, badgeText = "Slot #${mp.squadIndex + 1}".takeIf { _ ->
                    battingParticipants.count { it.displayName.equals(mp.displayName, ignoreCase = true) } > 1
                })
            }
        } else {
            battingSquad.filter { it != striker }.map { CricHubPlayerOption(name = it) }
        }
    }
    val bowlingOptions = remember(bowlingParticipants, bowlingSquad) {
        if (bowlingParticipants.isNotEmpty()) {
            bowlingParticipants.map { mp ->
                CricHubPlayerOption(name = mp.displayName, id = mp.id, badgeText = "Slot #${mp.squadIndex + 1}".takeIf { _ ->
                    bowlingParticipants.count { it.displayName.equals(mp.displayName, ignoreCase = true) } > 1
                })
            }
        } else {
            bowlingSquad.map { CricHubPlayerOption(name = it) }
        }
    }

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
                title = "Second innings openers",
                onDismiss = onDismiss,
            )

            Text(
                text = "$battingTeam chasing • Opening pair & bowler from $bowlingTeam",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            CricHubPlayerDropdownSelectorWithStatus(
                label = "Opening Striker",
                selectedPlayer = striker,
                selectedPlayerId = strikerId,
                options = battingOptionsForStriker,
                onPlayerSelected = { striker = it },
                onOptionSelected = { strikerId = it.id },
                placeholder = "Select opening striker",
            )

            CricHubPlayerDropdownSelectorWithStatus(
                label = "Opening Non-Striker",
                selectedPlayer = nonStriker,
                selectedPlayerId = nonStrikerId,
                options = battingOptionsForNonStriker,
                onPlayerSelected = { nonStriker = it },
                onOptionSelected = { nonStrikerId = it.id },
                placeholder = "Select opening non-striker",
            )

            CricHubPlayerDropdownSelectorWithStatus(
                label = "Opening Bowler ($bowlingTeam)",
                selectedPlayer = bowler,
                selectedPlayerId = bowlerId,
                options = bowlingOptions,
                onPlayerSelected = { bowler = it },
                onOptionSelected = { bowlerId = it.id },
                placeholder = "Select opening bowler",
            )

            Button(
                onClick = {
                    val s = striker.trim().ifBlank { "$battingTeam Opener 1" }
                    val ns = nonStriker.trim().ifBlank { "$battingTeam Opener 2" }
                    val b = bowler.trim().ifBlank { "$bowlingTeam Bowler 1" }
                    if (onStartWithIds != null) {
                        onStartWithIds(s, strikerId, ns, nonStrikerId, b, bowlerId)
                    } else {
                        onStart(s, ns, b)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("start_chase_button"),
            ) {
                Text(
                    text = "Start 2nd innings",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScoringActionsSheet(
    overs: Int,
    playersPerTeam: Int,
    rules: MatchRules,
    matchStatus: MatchStatus,
    visibility: MatchVisibility,
    declareAllowed: Boolean,
    onDismiss: () -> Unit,
    onDeclareInnings: () -> Unit,
    onInterruptMatch: () -> Unit,
    onResumeLive: () -> Unit,
    onAbandonMatch: () -> Unit,
    onToggleVisibility: () -> Unit,
    onOpenSpectator: () -> Unit,
    onManageSquad: (() -> Unit)? = null,
    playingConditions: PlayingConditions = PlayingConditions(),
    onUpdateRules: ((MatchRules) -> Unit)? = null,
    onDeleteMatch: (() -> Unit)? = null,
    pendingSyncCount: Int = 0,
    onTransferScoringAccess: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    var rulesExpanded by remember { mutableStateOf(false) }
    var draftRules by remember(rules) { mutableStateOf(rules) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CricHubBottomSheetHeader(title = "Match menu", onDismiss = onDismiss)

            if (onManageSquad != null) {
                Surface(
                    onClick = onManageSquad,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("menu_manage_squad"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Manage Squads & Rename Players",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (onTransferScoringAccess != null && (matchStatus == MatchStatus.LIVE || matchStatus == MatchStatus.INTERRUPTED || matchStatus == MatchStatus.INNINGS_BREAK)) {
                Surface(
                    onClick = onTransferScoringAccess,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("menu_transfer_scoring"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.scoring_transfer_cta),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (pendingSyncCount > 0) {
                            Text(
                                text = stringResource(R.string.scoring_transfer_pending_warning, pendingSyncCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = onOpenSpectator,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("menu_open_spectator"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "View scorecard / spectator view",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (declareAllowed) {
                Surface(
                    onClick = onDeclareInnings,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("menu_end_innings"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "End innings early",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rulesExpanded = !rulesExpanded }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("menu_match_options_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (rulesExpanded) CricHubIcons.ChevronDown else CricHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.scoring_match_rules_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val maxOvSummary = if (rules.maxOversPerBowler > 0) {
                                "Max ${rules.maxOversPerBowler} ov/bowler"
                            } else {
                                stringResource(R.string.scoring_unlimited)
                            }
                            Text(
                                text = "$overs overs · ${rules.ballsPerOver} balls/over · $maxOvSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (rulesExpanded) {
                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val formatLabel = playingFormatDisplayName(context, playingConditions)
                            val condSummary = playingFormatConditionsSummary(context, playingConditions)
                            Text(
                                text = if (condSummary.isNotBlank()) "$formatLabel • $condSummary ($playersPerTeam players/team)" else "$formatLabel • $playersPerTeam players/team",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )

                            if (onUpdateRules != null) {
                                val maxAllowedBowlerOvers = overs.coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.scoring_max_overs_per_bowler),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                        Text(
                                            text = if (draftRules.maxOversPerBowler <= 0) {
                                                stringResource(R.string.scoring_unlimited)
                                            } else {
                                                "${draftRules.maxOversPerBowler} ov"
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = ScoreMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("rule_max_overs_value"),
                                        )
                                    }
                                    val presets = buildList {
                                        add(0)
                                        listOf(1, 2, 3, 4).filter { it <= maxAllowedBowlerOvers }.forEach { add(it) }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        presets.forEach { preset ->
                                            val label = if (preset == 0) {
                                                stringResource(R.string.scoring_unlimited)
                                            } else {
                                                "$preset"
                                            }
                                            CricHubChipTab(
                                                label = label,
                                                selected = draftRules.maxOversPerBowler == preset,
                                                onClick = { draftRules = draftRules.copy(maxOversPerBowler = preset) },
                                                showCheckmark = false,
                                                modifier = Modifier.testTag("rule_max_overs_preset_$preset"),
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val next = (draftRules.maxOversPerBowler - 1).coerceAtLeast(0)
                                                draftRules = draftRules.copy(maxOversPerBowler = next)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("rule_max_overs_dec"),
                                        ) { Text("−") }
                                        OutlinedButton(
                                            onClick = {
                                                val next = (draftRules.maxOversPerBowler + 1).coerceAtMost(maxAllowedBowlerOvers)
                                                draftRules = draftRules.copy(maxOversPerBowler = next)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("rule_max_overs_inc"),
                                        ) { Text("+") }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.scoring_balls_per_over),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf(5, 6, 8).forEach { bpo ->
                                            CricHubChipTab(
                                                label = "$bpo",
                                                selected = draftRules.ballsPerOver == bpo,
                                                onClick = { draftRules = draftRules.copy(ballsPerOver = bpo) },
                                                showCheckmark = false,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.scoring_wide_runs),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(0, 1, 2).forEach { r ->
                                                CricHubChipTab(
                                                    label = "+$r",
                                                    selected = draftRules.wideRuns == r,
                                                    onClick = { draftRules = draftRules.copy(wideRuns = r) },
                                                    showCheckmark = false,
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.scoring_noball_runs),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(0, 1, 2).forEach { r ->
                                                CricHubChipTab(
                                                    label = "+$r",
                                                    selected = draftRules.noBallRuns == r,
                                                    onClick = { draftRules = draftRules.copy(noBallRuns = r) },
                                                    showCheckmark = false,
                                                )
                                            }
                                        }
                                    }
                                }

                                RuleSwitchRow(
                                    label = stringResource(R.string.scoring_rebowl_wide),
                                    checked = draftRules.rebowlWide,
                                    onCheckedChange = { draftRules = draftRules.copy(rebowlWide = it) },
                                )
                                RuleSwitchRow(
                                    label = stringResource(R.string.scoring_rebowl_noball),
                                    checked = draftRules.rebowlNoBall,
                                    onCheckedChange = { draftRules = draftRules.copy(rebowlNoBall = it) },
                                )
                                RuleSwitchRow(
                                    label = stringResource(R.string.scoring_free_hit),
                                    checked = draftRules.freeHitOnNoBall,
                                    onCheckedChange = { draftRules = draftRules.copy(freeHitOnNoBall = it) },
                                )
                                RuleSwitchRow(
                                    label = stringResource(R.string.scoring_last_man_batting),
                                    checked = draftRules.lastManBatting,
                                    onCheckedChange = { draftRules = draftRules.copy(lastManBatting = it) },
                                )
                                RuleSwitchRow(
                                    label = stringResource(R.string.scoring_allow_declare),
                                    checked = draftRules.declareAllowed,
                                    onCheckedChange = { draftRules = draftRules.copy(declareAllowed = it) },
                                )

                                Button(
                                    onClick = { onUpdateRules(draftRules) },
                                    enabled = draftRules != rules,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("save_match_options_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.scoring_save_options),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            } else {
                                Text(
                                    text = "Wide +${rules.wideRuns} (${if (rules.rebowlWide) "re-bowl" else "no re-bowl"}) • No-ball +${rules.noBallRuns} (${if (rules.freeHitOnNoBall) "Free hit" else "No free hit"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

                            OutlinedButton(
                                onClick = onToggleVisibility,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = if (visibility == MatchVisibility.PUBLIC) {
                                        "Broadcast: Public (tap for Private)"
                                    } else {
                                        "Broadcast: Private (tap for Public)"
                                    },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = if (matchStatus == MatchStatus.INTERRUPTED) onResumeLive else onInterruptMatch,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize(),
                                ) {
                                    Text(if (matchStatus == MatchStatus.INTERRUPTED) "Resume live" else "Pause / Rain")
                                }
                                var showAbandonConfirm by remember { mutableStateOf(false) }
                                TextButton(
                                    onClick = { showAbandonConfirm = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("menu_mark_abandoned"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.match_action_mark_abandoned),
                                        color = semantic.wicket,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (showAbandonConfirm) {
                                    AlertDialog(
                                        onDismissRequest = { showAbandonConfirm = false },
                                        title = {
                                            Text(
                                                text = stringResource(R.string.match_abandon_confirm_title),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                        },
                                        text = {
                                            Text(
                                                text = stringResource(R.string.match_abandon_confirm_body),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        dismissButton = {
                                            TextButton(
                                                onClick = { showAbandonConfirm = false },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Text(stringResource(R.string.action_cancel))
                                            }
                                        },
                                        confirmButton = {
                                            Button(
                                                onClick = {
                                                    showAbandonConfirm = false
                                                    onAbandonMatch()
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.error,
                                                    contentColor = MaterialTheme.colorScheme.onError,
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("confirm_mark_abandoned_button"),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.match_abandon_confirm_action),
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onDeleteMatch != null) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, semantic.wicket.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("menu_delete_match"),
                ) {
                    Text(
                        text = stringResource(R.string.scoring_delete_match),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.wicket,
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteMatch != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            modifier = Modifier.testTag("delete_match_confirm_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.scoring_delete_match_confirm_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.scoring_delete_match_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteMatch()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_delete_match_button"),
                ) {
                    Text(
                        text = stringResource(R.string.scoring_delete_match_action),
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }
}

@Composable
private fun RuleSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndInningsConfirmSheet(
    battingTeamName: String,
    scoreText: String,
    onDismiss: () -> Unit,
    onConfirmEndInnings: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(title = "End innings", onDismiss = onDismiss)

            Text(
                text = "Close the innings for $battingTeamName at $scoreText?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Button(
                onClick = onConfirmEndInnings,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_end_innings_button"),
            ) {
                Text(
                    text = "Confirm end of innings",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize(),
            ) {
                Text(
                    text = "Keep scoring",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPlayerBottomSheet(
    oldName: String,
    onDismiss: () -> Unit,
    onConfirmRename: (oldName: String, newName: String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    var newNameInput by remember(oldName) { mutableStateOf(oldName) }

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
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(title = "Edit player name", onDismiss = onDismiss)

                Text(
                    text = "Update player name for local match scorecards and stats.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Player name",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    CricHubOutlinedTextField(
                        value = newNameInput,
                        onValueChange = { newNameInput = it },
                        placeholder = { Text("Enter player name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_player_name_input"),
                    )
                }

                Button(
                    onClick = {
                        val clean = newNameInput.trim()
                        if (clean.isNotBlank()) {
                            onConfirmRename(oldName, clean)
                            onDismiss()
                        }
                    },
                    enabled = newNameInput.trim().isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_edit_player_button"),
                ) {
                    Text(
                        text = "Save player name",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllOversCommentaryBottomSheet(
    scoreState: MatchScoreState,
    onDismiss: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    var selectedInningsNumber by remember { mutableIntStateOf(scoreState.activeInnings.inningsNumber) }
    val inningsToShow = if (selectedInningsNumber == 1) {
        scoreState.innings1
    } else {
        scoreState.innings2 ?: scoreState.innings1
    }

    val oversMap = remember(inningsToShow.allBallHistory) {
        inningsToShow.allBallHistory.groupBy { it.overNumber }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CricHubBottomSheetHeader(title = "All Overs & Commentary", onDismiss = onDismiss)

            if (scoreState.innings2 != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CricHubChipTab(
                        label = "1st Inn (${scoreState.innings1.battingTeamName})",
                        selected = selectedInningsNumber == 1,
                        onClick = { selectedInningsNumber = 1 },
                        modifier = Modifier.weight(1f),
                    )
                    CricHubChipTab(
                        label = "2nd Inn (${scoreState.innings2.battingTeamName})",
                        selected = selectedInningsNumber == 2,
                        onClick = { selectedInningsNumber = 2 },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (oversMap.isEmpty()) {
                Text(
                    text = "No deliveries recorded yet in this innings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                oversMap.keys.sortedDescending().forEach { overIdx ->
                    val ballsInOver = oversMap[overIdx] ?: emptyList()
                    val totalOverRuns = ballsInOver.sumOf { it.totalBallRuns }
                    val wicketsInOver = ballsInOver.count { it.isWicket }
                    val bowlerName = ballsInOver.firstOrNull()?.commentary?.let { comm ->
                        comm.substringBefore(" to ", "").takeIf { it.isNotBlank() }
                    } ?: "Bowler"

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Over ${overIdx + 1} · $bowlerName",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$totalOverRuns runs ${if (wicketsInOver > 0) "· $wicketsInOver W" else ""}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ballsInOver.forEach { b ->
                                    DeliveryBallPill(
                                        label = b.shortBadge,
                                        isWicket = b.isWicket,
                                        isFour = b.isFour,
                                        isSix = b.isSix,
                                        isExtra = b.isExtra,
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.5f))

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ballsInOver.forEach { b ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = b.ballInOverLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = ScoreMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.width(28.dp),
                                        )
                                        Text(
                                            text = b.commentary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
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
fun ManageSquadBottomSheet(
    teamAName: String,
    teamBName: String,
    squadA: List<String>,
    squadB: List<String>,
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    onDismiss: () -> Unit,
    onRenamePlayer: (oldName: String, newName: String) -> Unit,
    onRenameMatchPlayer: ((matchPlayerId: String, newName: String) -> Unit)? = null,
    onLinkMatchPlayer: ((matchPlayerId: String, profileId: String) -> Unit)? = null,
    onPromoteMatchPlayer: ((matchPlayerId: String) -> Unit)? = null,
    onSearchProfiles: (suspend (String) -> List<PlayerProfile>)? = null,
    onUpdateMatchPlayerName: (suspend (matchPlayerId: String, newName: String) -> Result<String?>)? = null,
    onReplaceMatchPlayer: (suspend (matchPlayerId: String, replacementName: String, teamPlayerId: String?, permanentPlayerId: String?) -> Result<Unit>)? = null,
    onLinkMatchPlayerResult: (suspend (matchPlayerId: String, profileId: String) -> Result<Unit>)? = null,
    onPromoteMatchPlayerResult: (suspend (matchPlayerId: String) -> Result<Unit>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    var selectedTeamIsA by remember { mutableStateOf(true) }
    var editingTargetName by remember { mutableStateOf<String?>(null) }
    var editingTargetId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var linkingTargetId by remember { mutableStateOf<String?>(null) }
    var activeIdentitySheet by remember { mutableStateOf<Pair<MatchPlayerEntity, PlayerIdentitySheetTab>?>(null) }

    val activeTeamName = if (selectedTeamIsA) teamAName else teamBName
    val teamMatchPlayers = remember(matchPlayers, activeTeamName) {
        matchPlayers.filter { it.teamName == activeTeamName }.sortedBy { it.squadIndex }
    }
    val activeSquad = if (selectedTeamIsA) squadA else squadB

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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(title = "Manage Squads & Identity", onDismiss = onDismiss)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CricHubChipTab(
                    label = teamAName,
                    selected = selectedTeamIsA,
                    onClick = { selectedTeamIsA = true },
                    modifier = Modifier.weight(1f),
                )
                CricHubChipTab(
                    label = teamBName,
                    selected = !selectedTeamIsA,
                    onClick = { selectedTeamIsA = false },
                    modifier = Modifier.weight(1f),
                )
            }

            if (editingTargetName != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Rename '$editingTargetName'",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        CricHubOutlinedTextField(
                            value = renameInput,
                            onValueChange = { renameInput = it },
                            label = { Text("New Player Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingTargetName = null
                                    editingTargetId = null
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val oldN = editingTargetName ?: return@Button
                                    val targetId = editingTargetId
                                    val newN = renameInput.trim()
                                    if (newN.isNotBlank() && newN != oldN) {
                                        if (targetId != null && onRenameMatchPlayer != null) {
                                            onRenameMatchPlayer(targetId, newN)
                                        } else {
                                            onRenamePlayer(oldN, newN)
                                        }
                                    }
                                    editingTargetName = null
                                    editingTargetId = null
                                },
                                enabled = renameInput.trim().isNotBlank() && renameInput.trim() != editingTargetName,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            val displayCount = if (teamMatchPlayers.isNotEmpty()) teamMatchPlayers.size else activeSquad.size
            Text(
                text = "$activeTeamName Squad ($displayCount Players)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )

            if (teamMatchPlayers.isNotEmpty()) {
                teamMatchPlayers.forEachIndexed { idx, mp ->
                    val isLinked = !mp.permanentPlayerId.isNullOrBlank()
                    val isTeamLinked = !mp.teamPlayerId.isNullOrBlank()
                    val roleBadge = when {
                        isLinked -> "Linked Profile"
                        isTeamLinked -> "Team Roster"
                        else -> "Temporary match player"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${mp.displayName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = roleBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLinked || isTeamLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            if (onUpdateMatchPlayerName != null) {
                                                activeIdentitySheet = mp to PlayerIdentitySheetTab.EDIT_NAME
                                            } else {
                                                editingTargetName = mp.displayName
                                                editingTargetId = mp.id
                                                renameInput = mp.displayName
                                            }
                                        },
                                        modifier = Modifier.testTag("manage_squad_edit_${mp.id}"),
                                    ) {
                                        Text("Edit")
                                    }
                                    if (onReplaceMatchPlayer != null) {
                                        TextButton(
                                            onClick = { activeIdentitySheet = mp to PlayerIdentitySheetTab.REPLACE_PLAYER },
                                            modifier = Modifier.testTag("manage_squad_replace_${mp.id}"),
                                        ) {
                                            Text("Replace")
                                        }
                                    }
                                    if (!isLinked && (onLinkMatchPlayerResult != null || onLinkMatchPlayer != null) && onSearchProfiles != null) {
                                        TextButton(
                                            onClick = {
                                                if (onUpdateMatchPlayerName != null) {
                                                    activeIdentitySheet = mp to PlayerIdentitySheetTab.LINK_PROFILE
                                                } else {
                                                    linkingTargetId = mp.id
                                                }
                                            },
                                            modifier = Modifier.testTag("manage_squad_link_${mp.id}"),
                                        ) {
                                            Text("Link")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                activeSquad.forEachIndexed { idx, player ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${idx + 1}. $player",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            TextButton(
                                onClick = {
                                    editingTargetName = player
                                    editingTargetId = null
                                    renameInput = player
                                },
                            ) {
                                Text("Rename")
                            }
                        }
                    }
                }
            }
            }
        }
    }

    activeIdentitySheet?.let { (targetPlayer, initialTab) ->
        val editCb = onUpdateMatchPlayerName
        if (editCb != null) {
            val replacementCandidates = remember(teamMatchPlayers, targetPlayer.id) {
                teamMatchPlayers.filter { it.id != targetPlayer.id }
            }
            PlayerIdentityActionSheet(
                player = targetPlayer,
                eligibleReplacementCandidates = replacementCandidates,
                initialTab = initialTab,
                onDismiss = { activeIdentitySheet = null },
                onEditName = { newName -> editCb(targetPlayer.id, newName) },
                onReplacePlayer = onReplaceMatchPlayer?.let { cb ->
                    { replacementName, teamPlayerId, permanentPlayerId ->
                        cb(targetPlayer.id, replacementName, teamPlayerId, permanentPlayerId)
                    }
                },
                onLinkProfile = onLinkMatchPlayerResult?.let { cb ->
                    { profileId -> cb(targetPlayer.id, profileId) }
                },
                onPromoteToPermanent = onPromoteMatchPlayerResult?.let { cb ->
                    { cb(targetPlayer.id) }
                },
                onSearchProfiles = onSearchProfiles,
            )
        }
    }

    if (linkingTargetId != null && onSearchProfiles != null && onLinkMatchPlayer != null) {
        PlayerSearchDialog(
            onDismiss = { linkingTargetId = null },
            onSearchQuery = onSearchProfiles,
            onSelectPlayer = { profile ->
                val mpId = linkingTargetId ?: return@PlayerSearchDialog
                onLinkMatchPlayer(mpId, profile.id)
                linkingTargetId = null
            },
        )
    }
}



