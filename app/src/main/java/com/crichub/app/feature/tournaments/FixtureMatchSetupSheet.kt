package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.DisplayFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Unified 4-step resumable initialization flow for every tournament match entry point.
 * Step 1: Confirm teams, overs & match rules overrides.
 * Step 2: Digital coin flip or physical toss recording (NEVER assumes Team A wins or bats first).
 * Step 3: Select opening striker, non-striker & bowler (with quick-fill & guest temp names preserved).
 * Step 4: Review & confirm before launching live scoring.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixtureMatchSetupSheet(
    matchOverview: MatchOverview,
    matchPlayers: List<MatchPlayerEntity>,
    fixture: TournamentFixture? = null,
    onSaveStep: suspend (
        oversOverride: Int?,
        rulesOverride: MatchRules?,
        tossWinner: String?,
        tossDecision: String?,
        physicalToss: Boolean?,
        initialStriker: String?,
        initialNonStriker: String?,
        initialBowler: String?,
        initialStrikerMpId: String?,
        initialNonStrikerMpId: String?,
        initialBowlerMpId: String?,
        finalizeSetup: Boolean,
    ) -> Result<Unit>,
    onDismiss: () -> Unit,
    onSetupCompleted: (matchId: String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val entity = matchOverview.entity
    val initialRules = matchOverview.scoreState.setup.rules

    val initialStep = remember(entity.id) {
        when {
            entity.tossWinner.isBlank() || (entity.tossDecision != "BAT" && entity.tossDecision != "BOWL") -> 1
            entity.initialStrikerInnings1.isBlank() ||
                entity.initialNonStrikerInnings1.isBlank() ||
                entity.initialBowlerInnings1.isBlank() -> 3
            else -> 4
        }
    }

    var currentStep by remember(entity.id) { mutableIntStateOf(initialStep) }
    var overs by remember(entity.id) { mutableIntStateOf(entity.overs.coerceIn(1, 50)) }
    var rules by remember(entity.id) { mutableStateOf(initialRules) }
    var showAdvancedRules by remember { mutableStateOf(false) }

    var physicalToss by remember(entity.id) { mutableStateOf(entity.physicalToss) }
    var tossWinner by remember(entity.id) {
        mutableStateOf(
            entity.tossWinner.takeIf {
                it.equals(entity.teamAName, ignoreCase = true) ||
                    it.equals(entity.teamBName, ignoreCase = true)
            }
        )
    }
    var tossDecision by remember(entity.id) {
        mutableStateOf(
            entity.tossDecision.uppercase().takeIf { it == "BAT" || it == "BOWL" }
        )
    }
    var isFlippingCoin by remember { mutableStateOf(false) }

    val battingFirstTeam = remember(tossWinner, tossDecision, entity.teamAName, entity.teamBName) {
        val w = tossWinner
        val d = tossDecision
        if (w.isNullOrBlank() || (d != "BAT" && d != "BOWL")) {
            ""
        } else if (d == "BAT") {
            w
        } else if (w.equals(entity.teamAName, ignoreCase = true)) {
            entity.teamBName
        } else {
            entity.teamAName
        }
    }
    val bowlingFirstTeam = remember(battingFirstTeam, entity.teamAName, entity.teamBName) {
        when {
            battingFirstTeam.isBlank() -> ""
            battingFirstTeam.equals(entity.teamAName, ignoreCase = true) -> entity.teamBName
            else -> entity.teamAName
        }
    }

    val battingPlayers = remember(matchPlayers, battingFirstTeam) {
        if (battingFirstTeam.isBlank()) emptyList()
        else matchPlayers.filter { it.teamName.equals(battingFirstTeam, ignoreCase = true) }
            .sortedBy { it.squadIndex }
    }
    val bowlingPlayers = remember(matchPlayers, bowlingFirstTeam) {
        if (bowlingFirstTeam.isBlank()) emptyList()
        else matchPlayers.filter { it.teamName.equals(bowlingFirstTeam, ignoreCase = true) }
            .sortedBy { it.squadIndex }
    }

    var strikerName by remember(entity.id) { mutableStateOf(entity.initialStrikerInnings1) }
    var strikerMpId by remember(entity.id) { mutableStateOf(entity.initialStrikerInnings1MatchPlayerId) }
    var nonStrikerName by remember(entity.id) { mutableStateOf(entity.initialNonStrikerInnings1) }
    var nonStrikerMpId by remember(entity.id) { mutableStateOf(entity.initialNonStrikerInnings1MatchPlayerId) }
    var bowlerName by remember(entity.id) { mutableStateOf(entity.initialBowlerInnings1) }
    var bowlerMpId by remember(entity.id) { mutableStateOf(entity.initialBowlerInnings1MatchPlayerId) }

    // Pre-populate quick suggestions when entering Step 3 with blank selections
    LaunchedEffect(currentStep, battingFirstTeam, bowlingFirstTeam, battingPlayers, bowlingPlayers) {
        if (currentStep == 3 && battingFirstTeam.isNotBlank() && bowlingFirstTeam.isNotBlank()) {
            if (strikerName.isBlank()) {
                val p1 = battingPlayers.firstOrNull()
                strikerName = p1?.displayName ?: "Player 1"
                strikerMpId = p1?.id
            }
            if (nonStrikerName.isBlank()) {
                val p2 = battingPlayers.firstOrNull {
                    it.id != strikerMpId && !it.displayName.equals(strikerName, ignoreCase = true)
                }
                nonStrikerName = p2?.displayName ?: "Player 2"
                nonStrikerMpId = p2?.id
            }
            if (bowlerName.isBlank()) {
                val b1 = bowlingPlayers.firstOrNull()
                bowlerName = b1?.displayName ?: "Bowler 1"
                bowlerMpId = b1?.id
            }
        }
    }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun persistProgress(finalize: Boolean): Boolean {
        isBusy = true
        errorMessage = null
        val res = onSaveStep(
            overs,
            rules,
            tossWinner,
            tossDecision,
            physicalToss,
            strikerName.trim().takeIf { it.isNotBlank() },
            nonStrikerName.trim().takeIf { it.isNotBlank() },
            bowlerName.trim().takeIf { it.isNotBlank() },
            strikerMpId,
            nonStrikerMpId,
            bowlerMpId,
            finalize,
        )
        isBusy = false
        return res.fold(
            onSuccess = { true },
            onFailure = { err ->
                errorMessage = err.message ?: "Could not save match setup."
                false
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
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
                CricHubBottomSheetHeader(
                    title = stringResource(R.string.setup_wizard_title),
                    onDismiss = { if (!isBusy) onDismiss() },
                )

                Text(
                    text = listOfNotNull(
                        fixture?.roundName,
                        "${entity.teamAName} vs ${entity.teamBName}",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )

                LinearProgressIndicator(
                    progress = { currentStep / 4f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )

                val stepTitle = when (currentStep) {
                    1 -> stringResource(R.string.setup_step_confirm_rules)
                    2 -> stringResource(R.string.setup_step_toss)
                    3 -> stringResource(R.string.setup_step_players)
                    else -> stringResource(R.string.setup_step_review)
                }
                Text(
                    text = stepTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                )

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.wicketBg,
                        border = BorderStroke(1.dp, semantic.wicket.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = semantic.wicket,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                when (currentStep) {
                    1 -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${entity.teamAName} vs ${entity.teamBName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = listOf(
                                        entity.venue.ifBlank { "Venue TBD" },
                                        entity.scheduledTimeLabel.ifBlank { "Time flexible" },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(color = semantic.cardBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Overs per innings",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { if (overs > 1) overs-- },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("setup_overs_minus"),
                                        ) { Text("−") }
                                        Text(
                                            text = "$overs",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.testTag("setup_overs_value"),
                                        )
                                        OutlinedButton(
                                            onClick = { if (overs < 50) overs++ },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("setup_overs_plus"),
                                        ) { Text("+") }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showAdvancedRules = !showAdvancedRules }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Match rules overrides",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = if (showAdvancedRules) CricHubIcons.ChevronDown else CricHubIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (showAdvancedRules) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = semantic.subtleSurface,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RuleToggleRow(
                                        label = "Rebowl wide deliveries",
                                        checked = rules.rebowlWide,
                                        onCheckedChange = { rules = rules.copy(rebowlWide = it) },
                                    )
                                    RuleToggleRow(
                                        label = "Rebowl no-ball deliveries",
                                        checked = rules.rebowlNoBall,
                                        onCheckedChange = { rules = rules.copy(rebowlNoBall = it) },
                                    )
                                    RuleToggleRow(
                                        label = "Free hit on no-ball",
                                        checked = rules.freeHitOnNoBall,
                                        onCheckedChange = { rules = rules.copy(freeHitOnNoBall = it) },
                                    )
                                    RuleToggleRow(
                                        label = "Last man batting",
                                        checked = rules.lastManBatting,
                                        onCheckedChange = { rules = rules.copy(lastManBatting = it) },
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !physicalToss,
                                onClick = { physicalToss = false },
                                label = { Text(stringResource(R.string.setup_toss_digital)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("setup_toss_mode_digital"),
                            )
                            FilterChip(
                                selected = physicalToss,
                                onClick = { physicalToss = true },
                                label = { Text(stringResource(R.string.setup_toss_physical)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("setup_toss_mode_physical"),
                            )
                        }

                        if (!physicalToss) {
                            OutlinedButton(
                                onClick = {
                                    if (!isFlippingCoin) {
                                        isFlippingCoin = true
                                        scope.launch {
                                            delay(450)
                                            tossWinner = if (Random.nextBoolean()) entity.teamAName else entity.teamBName
                                            isFlippingCoin = false
                                        }
                                    }
                                },
                                enabled = !isFlippingCoin && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("setup_toss_flip_btn"),
                            ) {
                                Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isFlippingCoin) "Flipping coin…" else stringResource(R.string.setup_toss_flip_cta))
                            }
                        } else {
                            Text(
                                text = "Select the winner from your physical ground toss below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Text(
                            text = stringResource(R.string.setup_toss_winner_prompt),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            listOf(entity.teamAName, entity.teamBName).forEachIndexed { idx, team ->
                                val selected = tossWinner.equals(team, ignoreCase = true)
                                Surface(
                                    onClick = { tossWinner = team },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag(if (idx == 0) "setup_toss_winner_a" else "setup_toss_winner_b"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Text(
                                            text = team,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        if (!tossWinner.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.setup_toss_decision_prompt, tossWinner!!),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                listOf(
                                    "BAT" to stringResource(R.string.setup_toss_bat),
                                    "BOWL" to stringResource(R.string.setup_toss_bowl),
                                ).forEach { (code, label) ->
                                    val selected = tossDecision == code
                                    Surface(
                                        onClick = { tossDecision = code },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .testTag("setup_toss_decision_${code.lowercase()}"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(12.dp),
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (battingFirstTeam.isNotBlank() && bowlingFirstTeam.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.mintTint,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "$battingFirstTeam will bat first · $bowlingFirstTeam will bowl first",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    3 -> {
                        Text(
                            text = "Batting first: $battingFirstTeam · Bowling first: $bowlingFirstTeam",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        PlayerSetupPickerField(
                            label = "Opening Striker ($battingFirstTeam)",
                            value = strikerName,
                            players = battingPlayers.filter {
                                it.id != nonStrikerMpId && !it.displayName.equals(nonStrikerName, ignoreCase = true)
                            },
                            onSelect = { name, mpId ->
                                strikerName = name
                                strikerMpId = mpId
                            },
                            testTag = "setup_striker_input",
                        )
                        PlayerSetupPickerField(
                            label = "Opening Non-Striker ($battingFirstTeam)",
                            value = nonStrikerName,
                            players = battingPlayers.filter {
                                it.id != strikerMpId && !it.displayName.equals(strikerName, ignoreCase = true)
                            },
                            onSelect = { name, mpId ->
                                nonStrikerName = name
                                nonStrikerMpId = mpId
                            },
                            testTag = "setup_non_striker_input",
                        )
                        PlayerSetupPickerField(
                            label = "Opening Bowler ($bowlingFirstTeam)",
                            value = bowlerName,
                            players = bowlingPlayers,
                            onSelect = { name, mpId ->
                                bowlerName = name
                                bowlerMpId = mpId
                            },
                            testTag = "setup_bowler_input",
                        )
                    }

                    4 -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SummaryLine("Matchup", "${entity.teamAName} vs ${entity.teamBName}")
                                SummaryLine("Overs & Format", "$overs overs · ${if (rules.lastManBatting) "Last man allowed" else "Standard wickets"}")
                                SummaryLine(
                                    "Toss",
                                    "${tossWinner.orEmpty()} (${if (physicalToss) "Physical toss" else "Digital coin"}) chose to ${tossDecision?.lowercase().orEmpty()}",
                                )
                                SummaryLine("Batting 1st", battingFirstTeam)
                                SummaryLine("Opening pair", "$strikerName * & $nonStrikerName")
                                SummaryLine("Opening bowler", "$bowlerName ($bowlingFirstTeam)")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentStep > 1) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                currentStep--
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("setup_back_btn"),
                        ) {
                            Icon(CricHubIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Back")
                        }
                    } else {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    if (persistProgress(finalize = false)) {
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("setup_save_later_btn"),
                        ) {
                            Text(stringResource(R.string.setup_save_resume_later))
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                when (currentStep) {
                                    1 -> {
                                        if (persistProgress(finalize = false)) currentStep = 2
                                    }
                                    2 -> {
                                        if (tossWinner.isNullOrBlank()) {
                                            errorMessage = "Select the team that won the toss."
                                            return@launch
                                        }
                                        if (tossDecision != "BAT" && tossDecision != "BOWL") {
                                            errorMessage = "Select Bat first or Bowl first."
                                            return@launch
                                        }
                                        if (persistProgress(finalize = false)) currentStep = 3
                                    }
                                    3 -> {
                                        if (strikerName.isBlank() || nonStrikerName.isBlank() || bowlerName.isBlank()) {
                                            errorMessage = "Select striker, non-striker, and opening bowler."
                                            return@launch
                                        }
                                        if (strikerMpId != null && strikerMpId == nonStrikerMpId ||
                                            (strikerMpId == null && strikerName.trim().equals(nonStrikerName.trim(), ignoreCase = true))
                                        ) {
                                            errorMessage = "Striker and non-striker cannot be the same player."
                                            return@launch
                                        }
                                        if (persistProgress(finalize = false)) currentStep = 4
                                    }
                                    else -> {
                                        if (persistProgress(finalize = true)) {
                                            onSetupCompleted(entity.id)
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("setup_next_or_start_btn"),
                    ) {
                        Text(
                            text = when {
                                isBusy -> "Saving…"
                                currentStep == 4 -> stringResource(R.string.setup_start_scoring)
                                else -> "Continue"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PlayerSetupPickerField(
    label: String,
    value: String,
    players: List<MatchPlayerEntity>,
    onSelect: (name: String, mpId: String?) -> Unit,
    testTag: String,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            )
            if (players.isNotEmpty()) {
                Box {
                    TextButton(
                        onClick = { expanded = true },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Pick from squad")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        players.forEach { mp ->
                            DropdownMenuItem(
                                text = { Text(mp.displayName) },
                                onClick = {
                                    expanded = false
                                    onSelect(mp.displayName, mp.id)
                                },
                            )
                        }
                    }
                }
            }
        }
        CricHubOutlinedTextField(
            value = value,
            onValueChange = { typed ->
                val matched = players.firstOrNull { it.displayName.equals(typed.trim(), ignoreCase = true) }
                onSelect(typed, matched?.id)
            },
            label = { Text(label) },
            placeholder = { Text("Enter or select player") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
        if (players.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                players.take(6).forEach { mp ->
                    val selected = value.equals(mp.displayName, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelect(mp.displayName, mp.id) },
                        label = { Text(mp.displayName, maxLines = 1) },
                    )
                }
            }
        }
    }
}
