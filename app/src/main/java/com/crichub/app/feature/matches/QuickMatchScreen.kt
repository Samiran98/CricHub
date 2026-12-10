package com.crichub.app.feature.matches

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DefaultBannerPresetPicker
import com.crichub.app.core.designsystem.PlayingFormatSelectorCards
import com.crichub.app.core.designsystem.TeamComboBox
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.designsystem.toCandidate
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.QuickMatchDraft
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CoinGoldBorder
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.DisabledSage
import com.crichub.app.ui.theme.DisabledSageText
import com.crichub.app.ui.theme.ForestHero
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class QuickMatchStep {
    ESSENTIALS,
    TOSS,
    OPENERS,
}

private enum class TossEntryMode(val label: String) {
    COIN_TOSS("Coin toss"),
    ENTER_RESULT("Enter result"),
}

data class QuickMatchCreateRequest(
    val title: String,
    val teamA: String,
    val teamB: String,
    val teamAId: String?,
    val teamBId: String?,
    val teamASquad: List<String>,
    val teamBSquad: List<String>,
    val teamAPlayers: List<com.crichub.app.domain.scoring.TeamPlayerOption>,
    val teamBPlayers: List<com.crichub.app.domain.scoring.TeamPlayerOption>,
    val overs: Int,
    val playersPerTeam: Int,
    val ballType: BallType,
    val venue: String,
    val bannerUrl: String? = null,
    val tossWinner: String,
    val tossDecision: String,
    val battingFirst: String,
    val rules: MatchRules,
    val playingFormat: PlayingFormat,
    val playingConditions: PlayingConditions,
    val initialStriker: String,
    val initialNonStriker: String,
    val initialBowler: String,
)

@Composable
fun QuickMatchScreen(
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String> = emptyList(),
    isOffline: Boolean = false,
    initialDraft: QuickMatchDraft? = null,
    preferredPlayingFormat: PlayingFormat? = null,
    onSaveDraft: (QuickMatchDraft?) -> Unit = {},
    onRecordRecentTeam: suspend (String) -> Unit = {},
    onSaveNewTeam: (suspend (SelectedTeamSlot, List<String>) -> TeamEntity)? = null,
    onBack: () -> Unit,
    onCreateAndScore: suspend (QuickMatchCreateRequest) -> String,
    onNavigateToScoring: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors

    var step by remember { mutableStateOf(QuickMatchStep.ESSENTIALS) }

    val teamCandidates = remember(savedTeams) { savedTeams.map { it.toCandidate() } }

    // Step 1 state (restored from draft if app restarted)
    var teamASlot by remember { mutableStateOf(initialDraft?.teamASlot) }
    var teamBSlot by remember { mutableStateOf(initialDraft?.teamBSlot) }
    var teamASquad by remember { mutableStateOf(initialDraft?.teamASquad.orEmpty()) }
    var teamBSquad by remember { mutableStateOf(initialDraft?.teamBSquad.orEmpty()) }
    var overs by remember { mutableIntStateOf(initialDraft?.overs ?: 6) }
    var playersPerTeam by remember { mutableIntStateOf(initialDraft?.playersPerTeam ?: 11) }
    var ballType by remember { mutableStateOf(initialDraft?.ballType ?: BallType.TENNIS_HARD) }
    var bannerUrl by remember { mutableStateOf(initialDraft?.bannerUrl) }
    val initialFormat = remember(initialDraft, preferredPlayingFormat) {
        val draftFmt = initialDraft?.playingFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
        draftFmt ?: preferredPlayingFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED } ?: PlayingFormat.SHORT_TO_LONG
    }
    var playingFormat by remember { mutableStateOf(initialFormat) }
    var pitchLengthText by remember {
        mutableStateOf(initialDraft?.playingConditions?.pitchLengthYards?.toString().orEmpty())
    }
    var bowlingDeliveryStyle by remember {
        mutableStateOf(initialDraft?.playingConditions?.bowlingDeliveryStyle.orEmpty())
    }
    var runUpRestrictions by remember {
        mutableStateOf(initialDraft?.playingConditions?.runUpRestrictions.orEmpty())
    }
    var customFormatName by remember {
        mutableStateOf(initialDraft?.playingConditions?.customFormatName.orEmpty())
    }
    var customFormatDescription by remember {
        mutableStateOf(initialDraft?.playingConditions?.customFormatDescription.orEmpty())
    }
    var showPlayingConditionsFields by remember { mutableStateOf(false) }
    var venue by remember { mutableStateOf(initialDraft?.venue.orEmpty()) }
    var matchTitle by remember { mutableStateOf(initialDraft?.matchTitle.orEmpty()) }
    var showMoreOptions by remember { mutableStateOf(false) }

    var wideRuns by remember { mutableIntStateOf(initialDraft?.wideRuns ?: 1) }
    var noBallRuns by remember { mutableIntStateOf(initialDraft?.noBallRuns ?: 1) }
    var rebowlWide by remember { mutableStateOf(initialDraft?.rebowlWide ?: true) }
    var rebowlNoBall by remember { mutableStateOf(initialDraft?.rebowlNoBall ?: true) }
    var freeHit by remember { mutableStateOf(initialDraft?.freeHit ?: true) }
    var lastManBatting by remember { mutableStateOf(initialDraft?.lastManBatting ?: false) }
    var maxOversPerBowler by remember { mutableIntStateOf(initialDraft?.maxOversPerBowler ?: 0) }
    var savingLibraryTeamId by remember { mutableStateOf<String?>(null) }

    // Step 2 Toss state
    var tossEntryMode by remember { mutableStateOf(TossEntryMode.COIN_TOSS) }
    var callingTeamIsA by remember { mutableStateOf(true) }
    var callChoice by remember { mutableStateOf("HEADS") }
    var coinOutcome by remember { mutableStateOf<String?>(null) }
    var coinFlipCount by remember { mutableIntStateOf(0) }
    var tossWinnerIsA by remember { mutableStateOf(true) }
    var tossDecision by remember { mutableStateOf("BAT") }
    var tossResolved by remember { mutableStateOf(false) }

    // Step 3 Openers state
    var strikerInput by remember { mutableStateOf("") }
    var nonStrikerInput by remember { mutableStateOf("") }
    var bowlerInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val coinRotation by animateFloatAsState(
        targetValue = coinFlipCount * 720f,
        animationSpec = tween(durationMillis = 600),
        label = "coinFlip",
    )

    val safeTeamA = teamASlot?.name?.takeIf { it.isNotBlank() } ?: "Team A"
    val safeTeamB = teamBSlot?.name?.takeIf { it.isNotBlank() } ?: "Team B"

    val effectiveTeamASquad = remember(safeTeamA, safeTeamB, teamASquad, playersPerTeam) {
        if (teamASquad.isNotEmpty()) teamASquad else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamA, safeTeamB, true, playersPerTeam)
    }
    val effectiveTeamBSquad = remember(safeTeamA, safeTeamB, teamBSquad, playersPerTeam) {
        if (teamBSquad.isNotEmpty()) teamBSquad else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamB, safeTeamA, false, playersPerTeam)
    }

    val bothTeamsSelected = teamASlot != null &&
        teamBSlot != null &&
        teamASlot?.teamId != teamBSlot?.teamId &&
        teamASlot?.name?.isNotBlank() == true &&
        teamBSlot?.name?.isNotBlank() == true

    val builtPlayingConditions = PlayingConditions(
        format = playingFormat,
        customFormatName = customFormatName.trim(),
        customFormatDescription = customFormatDescription.trim(),
        pitchLengthYards = pitchLengthText.toIntOrNull(),
        bowlingDeliveryStyle = bowlingDeliveryStyle.trim(),
        runUpRestrictions = runUpRestrictions.trim(),
    )

    LaunchedEffect(
        teamASlot, teamBSlot, teamASquad, teamBSquad, overs, playersPerTeam, ballType, bannerUrl,
        playingFormat, builtPlayingConditions,
        venue, matchTitle, wideRuns, noBallRuns, rebowlWide, rebowlNoBall, freeHit, lastManBatting, maxOversPerBowler,
    ) {
        onSaveDraft(
            QuickMatchDraft(
                teamASlot = teamASlot,
                teamBSlot = teamBSlot,
                teamASquad = teamASquad,
                teamBSquad = teamBSquad,
                overs = overs,
                playersPerTeam = playersPerTeam,
                ballType = ballType,
                venue = venue,
                matchTitle = matchTitle,
                wideRuns = wideRuns,
                noBallRuns = noBallRuns,
                rebowlWide = rebowlWide,
                rebowlNoBall = rebowlNoBall,
                freeHit = freeHit,
                lastManBatting = lastManBatting,
                maxOversPerBowler = maxOversPerBowler,
                playingFormat = playingFormat,
                playingConditions = builtPlayingConditions,
                bannerUrl = bannerUrl,
            )
        )
    }

    val tossWinnerName = if (tossWinnerIsA) safeTeamA else safeTeamB
    val battingFirstName = if (tossDecision == "BAT") {
        tossWinnerName
    } else {
        if (tossWinnerIsA) safeTeamB else safeTeamA
    }
    val bowlingFirstName = if (battingFirstName == safeTeamA) safeTeamB else safeTeamA
    val battingSquad = if (battingFirstName == safeTeamA) effectiveTeamASquad else effectiveTeamBSquad
    val bowlingSquad = if (bowlingFirstName == safeTeamA) effectiveTeamASquad else effectiveTeamBSquad

    BackHandler(enabled = step != QuickMatchStep.ESSENTIALS) {
        step = when (step) {
            QuickMatchStep.OPENERS -> QuickMatchStep.TOSS
            QuickMatchStep.TOSS -> QuickMatchStep.ESSENTIALS
            QuickMatchStep.ESSENTIALS -> QuickMatchStep.ESSENTIALS
        }
    }

    fun prefillOpenersIfEmpty() {
        if (strikerInput.isBlank() && battingSquad.isNotEmpty()) {
            strikerInput = battingSquad.getOrNull(0) ?: "$battingFirstName Player 1"
        }
        if (nonStrikerInput.isBlank() && battingSquad.isNotEmpty()) {
            nonStrikerInput = battingSquad.getOrNull(1) ?: "$battingFirstName Player 2"
        }
        if (bowlerInput.isBlank() && bowlingSquad.isNotEmpty()) {
            bowlerInput = bowlingSquad.getOrNull(0) ?: "$bowlingFirstName Player 1"
        }
    }

    fun resetOpeners() {
        strikerInput = ""
        nonStrikerInput = ""
        bowlerInput = ""
    }

    Scaffold(
        topBar = {
            CricHubFlowTopBar(
                onBack = {
                    when (step) {
                        QuickMatchStep.ESSENTIALS -> onBack()
                        QuickMatchStep.TOSS -> step = QuickMatchStep.ESSENTIALS
                        QuickMatchStep.OPENERS -> step = QuickMatchStep.TOSS
                    }
                },
                onClose = {
                    onSaveDraft(null)
                    onBack()
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.systemBarsPadding(),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                QuickMatchStep.ESSENTIALS -> {
                    CricHubEyebrowHeader(
                        eyebrow = "LET'S GET PLAYING",
                        title = "Quick Match",
                        subtitle = "Just the essentials. You can add more later.",
                        stepLabel = "1 OF 3",
                    )

                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            TeamComboBox(
                                label = "Team A",
                                selectedTeam = teamASlot,
                                opposingTeam = teamBSlot,
                                availableTeams = teamCandidates,
                                recentTeamIds = recentTeamIds,
                                isTeamA = true,
                                defaultSquadSize = playersPerTeam,
                                isOffline = isOffline,
                                isSavingNewTeam = savingLibraryTeamId != null && savingLibraryTeamId == teamASlot?.teamId,
                                placeholder = "Search or create Team A",
                                testTag = "quick_match_team_a",
                                onSelectExisting = { candidate ->
                                    TeamSelectionEngine.selectExistingTeam(candidate, teamBSlot).onSuccess { slot ->
                                        teamASlot = slot
                                        teamASquad = TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamB, true, playersPerTeam)
                                        resetOpeners()
                                        scope.launch { onRecordRecentTeam(candidate.id) }
                                    }
                                },
                                onCreateInlineNewTeam = { normalizedName ->
                                    TeamSelectionEngine.createInlineNewTeam(
                                        rawName = normalizedName,
                                        opposingSlot = teamBSlot,
                                        isTeamA = true,
                                        squadSize = playersPerTeam,
                                    ).onSuccess { slot ->
                                        teamASlot = slot
                                        teamASquad = TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamB, true, playersPerTeam)
                                        resetOpeners()
                                    }
                                },
                                onSaveNewTeamToLibrary = { slot ->
                                    val saver = onSaveNewTeam ?: return@TeamComboBox
                                    if (savingLibraryTeamId != null) return@TeamComboBox
                                    savingLibraryTeamId = slot.teamId
                                    scope.launch {
                                        try {
                                            val saved = saver(slot, effectiveTeamASquad)
                                            teamASlot = TeamSelectionEngine.promoteNewTeamToSaved(slot, saved.id)
                                            onRecordRecentTeam(saved.id)
                                        } finally {
                                            savingLibraryTeamId = null
                                        }
                                    }
                                },
                                onClearSelection = {
                                    teamASlot = null
                                    teamASquad = emptyList()
                                    resetOpeners()
                                },
                            )

                            TeamComboBox(
                                label = "Team B",
                                selectedTeam = teamBSlot,
                                opposingTeam = teamASlot,
                                availableTeams = teamCandidates,
                                recentTeamIds = recentTeamIds,
                                isTeamA = false,
                                defaultSquadSize = playersPerTeam,
                                isOffline = isOffline,
                                isSavingNewTeam = savingLibraryTeamId != null && savingLibraryTeamId == teamBSlot?.teamId,
                                placeholder = "Search or create Team B",
                                testTag = "quick_match_team_b",
                                onSelectExisting = { candidate ->
                                    TeamSelectionEngine.selectExistingTeam(candidate, teamASlot).onSuccess { slot ->
                                        teamBSlot = slot
                                        teamBSquad = TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamA, false, playersPerTeam)
                                        resetOpeners()
                                        scope.launch { onRecordRecentTeam(candidate.id) }
                                    }
                                },
                                onCreateInlineNewTeam = { normalizedName ->
                                    TeamSelectionEngine.createInlineNewTeam(
                                        rawName = normalizedName,
                                        opposingSlot = teamASlot,
                                        isTeamA = false,
                                        squadSize = playersPerTeam,
                                    ).onSuccess { slot ->
                                        teamBSlot = slot
                                        teamBSquad = TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamA, false, playersPerTeam)
                                        resetOpeners()
                                    }
                                },
                                onSaveNewTeamToLibrary = { slot ->
                                    val saver = onSaveNewTeam ?: return@TeamComboBox
                                    if (savingLibraryTeamId != null) return@TeamComboBox
                                    savingLibraryTeamId = slot.teamId
                                    scope.launch {
                                        try {
                                            val saved = saver(slot, effectiveTeamBSquad)
                                            teamBSlot = TeamSelectionEngine.promoteNewTeamToSaved(slot, saved.id)
                                            onRecordRecentTeam(saved.id)
                                        } finally {
                                            savingLibraryTeamId = null
                                        }
                                    }
                                },
                                onClearSelection = {
                                    teamBSlot = null
                                    teamBSquad = emptyList()
                                    resetOpeners()
                                },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Overs dropdown selector
                                var oversExpanded by remember { mutableStateOf(false) }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Overs", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                    Box {
                                        Surface(
                                            onClick = { oversExpanded = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("quick_match_overs_dropdown"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("$overs overs", style = MaterialTheme.typography.bodyLarge)
                                                Icon(CricHubIcons.ChevronDown, contentDescription = "Select overs", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = oversExpanded,
                                            onDismissRequest = { oversExpanded = false },
                                        ) {
                                            (1..20).forEach { ov ->
                                                DropdownMenuItem(
                                                    text = { Text("$ov overs") },
                                                    onClick = {
                                                        overs = ov
                                                        oversExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                // Players / team selector
                                var playersExpanded by remember { mutableStateOf(false) }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Players / team", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                    Box {
                                        Surface(
                                            onClick = { playersExpanded = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("$playersPerTeam", style = MaterialTheme.typography.bodyLarge)
                                                Icon(CricHubIcons.ChevronDown, contentDescription = "Select players", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = playersExpanded,
                                            onDismissRequest = { playersExpanded = false },
                                        ) {
                                            (2..11).forEach { count ->
                                                DropdownMenuItem(
                                                    text = { Text("$count players") },
                                                    onClick = {
                                                        playersPerTeam = count
                                                        teamASlot?.takeIf { !it.isExisting }?.let { slot ->
                                                            val resized = TeamSelectionEngine.resizeNewTeamSquad(slot, safeTeamB, true, count)
                                                            teamASlot = resized
                                                            teamASquad = resized.players.map { it.name }
                                                            resetOpeners()
                                                        }
                                                        teamBSlot?.takeIf { !it.isExisting }?.let { slot ->
                                                            val resized = TeamSelectionEngine.resizeNewTeamSquad(slot, safeTeamA, false, count)
                                                            teamBSlot = resized
                                                            teamBSquad = resized.players.map { it.name }
                                                            resetOpeners()
                                                        }
                                                        playersExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Ball type selector
                            var ballExpanded by remember { mutableStateOf(false) }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Ball type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                Box {
                                    Surface(
                                        onClick = { ballExpanded = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(ballType.displayName, style = MaterialTheme.typography.bodyLarge)
                                            Icon(CricHubIcons.ChevronDown, contentDescription = "Select ball type", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = ballExpanded,
                                        onDismissRequest = { ballExpanded = false },
                                    ) {
                                        BallType.entries.forEach { bt ->
                                            DropdownMenuItem(
                                                text = { Text(bt.displayName) },
                                                onClick = {
                                                    ballType = bt
                                                    ballExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Playing Format selector card
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.playing_format_label),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                TextButton(
                                    onClick = { showPlayingConditionsFields = !showPlayingConditionsFields },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(
                                        text = if (showPlayingConditionsFields) "Hide conditions" else "Conditions",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }

                            PlayingFormatSelectorCards(
                                selectedFormat = playingFormat,
                                onSelectFormat = { playingFormat = it },
                                pitchLengthText = pitchLengthText,
                                onPitchLengthChange = { pitchLengthText = it },
                                bowlingDeliveryStyle = bowlingDeliveryStyle,
                                onBowlingDeliveryStyleChange = { bowlingDeliveryStyle = it },
                                runUpRestrictions = runUpRestrictions,
                                onRunUpRestrictionsChange = { runUpRestrictions = it },
                                customFormatName = customFormatName,
                                onCustomFormatNameChange = { customFormatName = it },
                                customFormatDescription = customFormatDescription,
                                onCustomFormatDescriptionChange = { customFormatDescription = it },
                                showOptionalFields = showPlayingConditionsFields || playingFormat == PlayingFormat.CUSTOM || showMoreOptions,
                            )
                        }
                    }

                    // Expandable More options (Ground & rules)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showMoreOptions = !showMoreOptions }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "More options",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Ground & local rules",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (showMoreOptions) CricHubIcons.ChevronDown else CricHubIcons.ChevronRight,
                            contentDescription = "Toggle more options",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    AnimatedVisibility(visible = showMoreOptions) {
                        CricHubCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CricHubOutlinedTextField(
                                    value = matchTitle,
                                    onValueChange = { matchTitle = it },
                                    label = { Text("Match title (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CricHubOutlinedTextField(
                                    value = venue,
                                    onValueChange = { venue = it },
                                    label = { Text("Ground / Village (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                DefaultBannerPresetPicker(
                                    selectedBannerUrl = bannerUrl,
                                    effectiveDefaultUri = MediaUrlResolver.defaultMatchPresetUri(playingFormat, ballType),
                                    onSelectPreset = { bannerUrl = it },
                                )
                                var maxBowlerOversExpanded by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Max overs per bowler",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box {
                                        Surface(
                                            onClick = { maxBowlerOversExpanded = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier
                                                .height(40.dp)
                                                .testTag("quick_match_max_overs_bowler"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = if (maxOversPerBowler <= 0) "Unlimited" else "$maxOversPerBowler ov",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                                Icon(
                                                    imageVector = CricHubIcons.ChevronDown,
                                                    contentDescription = "Select max overs per bowler",
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = maxBowlerOversExpanded,
                                            onDismissRequest = { maxBowlerOversExpanded = false },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Unlimited") },
                                                onClick = {
                                                    maxOversPerBowler = 0
                                                    maxBowlerOversExpanded = false
                                                },
                                            )
                                            (1..overs.coerceAtLeast(1)).forEach { limit ->
                                                DropdownMenuItem(
                                                    text = { Text("$limit over${if (limit == 1) "" else "s"}") },
                                                    onClick = {
                                                        maxOversPerBowler = limit
                                                        maxBowlerOversExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                RuleToggleRow("Re-bowl Wide balls", rebowlWide) { rebowlWide = it }
                                RuleToggleRow("Re-bowl No-balls", rebowlNoBall) { rebowlNoBall = it }
                                RuleToggleRow("Free Hit after No-ball", freeHit) { freeHit = it }
                                RuleToggleRow("Last-man solo batting", lastManBatting) { lastManBatting = it }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (!bothTeamsSelected) {
                        Text(
                            text = "Select or create both Team A and Team B to continue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Button(
                        onClick = { step = QuickMatchStep.TOSS },
                        enabled = bothTeamsSelected,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = DisabledSage,
                            disabledContentColor = DisabledSageText,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("quick_match_continue_toss_btn"),
                    ) {
                        Text(
                            text = "Continue to toss",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }

                    TextButton(
                        onClick = {
                            tossWinnerIsA = true
                            tossDecision = "BAT"
                            tossResolved = true
                            prefillOpenersIfEmpty()
                            step = QuickMatchStep.OPENERS
                        },
                        enabled = bothTeamsSelected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("quick_match_skip_toss_btn"),
                    ) {
                        Text(
                            text = "Skip toss · $safeTeamA bats first",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (bothTeamsSelected) MaterialTheme.colorScheme.onSurfaceVariant else DisabledSageText,
                        )
                    }
                }

                QuickMatchStep.TOSS -> {
                    CricHubEyebrowHeader(
                        eyebrow = "LET'S GET PLAYING",
                        title = "The toss",
                        subtitle = "Who gets the first innings?",
                        stepLabel = "2 OF 3",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TossEntryMode.entries.forEach { mode ->
                            CricHubChipTab(
                                label = mode.label,
                                selected = tossEntryMode == mode,
                                onClick = { tossEntryMode = mode },
                                showCheckmark = false,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (tossEntryMode == TossEntryMode.COIN_TOSS) {
                        CricHubCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text("Who's calling?", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    CricHubChipTab(
                                        label = safeTeamA,
                                        selected = callingTeamIsA,
                                        onClick = { callingTeamIsA = true },
                                        showCheckmark = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                    CricHubChipTab(
                                        label = safeTeamB,
                                        selected = !callingTeamIsA,
                                        onClick = { callingTeamIsA = false },
                                        showCheckmark = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("The call", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                    CricHubChipTab(
                                        label = "Heads",
                                        selected = callChoice == "HEADS",
                                        onClick = { callChoice = "HEADS" },
                                        showCheckmark = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                    CricHubChipTab(
                                        label = "Tails",
                                        selected = callChoice == "TAILS",
                                        onClick = { callChoice = "TAILS" },
                                        showCheckmark = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                Surface(
                                    color = semantic.subtleSurface.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .graphicsLayer { rotationY = coinRotation }
                                                    .clip(CircleShape)
                                                    .background(CoinGold.copy(alpha = 0.45f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = CoinGold,
                                                    border = BorderStroke(3.dp, CoinGoldBorder),
                                                    modifier = Modifier.size(66.dp),
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center,
                                                    ) {
                                                        val shownFace = coinOutcome ?: callChoice
                                                        Text(
                                                            text = if (shownFace == "HEADS") "H" else "T",
                                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = semantic.limeInk,
                                                        )
                                                        Text(
                                                            text = shownFace,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = semantic.limeInk,
                                                        )
                                                    }
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = if (coinOutcome == null) {
                                                        "Let the coin decide."
                                                    } else {
                                                        "$tossWinnerName won the toss!"
                                                    },
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                )
                                                Text(
                                                    text = if (coinOutcome == null) {
                                                        "${if (callingTeamIsA) safeTeamA else safeTeamB} calls ${callChoice.lowercase()}."
                                                    } else {
                                                        "Coin landed on ${coinOutcome!!.lowercase()}. Choose bat or bowl below."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                val result = if (Random.nextBoolean()) "HEADS" else "TAILS"
                                                coinOutcome = result
                                                coinFlipCount++
                                                val callerWon = result == callChoice
                                                tossWinnerIsA = if (callerWon) callingTeamIsA else !callingTeamIsA
                                                tossResolved = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = CricHubThemeTokens.colors.scoreboardBg,
                                                contentColor = CricHubThemeTokens.colors.scoreboardText,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("toss_flip_coin_btn"),
                                        ) {
                                            Icon(
                                                imageVector = if (coinOutcome == null) CricHubIcons.Plus else CricHubIcons.Replay,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (coinOutcome == null) "Flip coin" else "Flip again",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    }
                                }

                                if (tossResolved) {
                                    Text("$tossWinnerName elected to:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                    DecisionSelector(decision = tossDecision, onDecisionChange = { tossDecision = it })
                                }
                            }
                        }
                    } else {
                        CricHubCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text("Who won the toss?", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    CricHubChipTab(
                                        label = safeTeamA,
                                        selected = tossWinnerIsA,
                                        onClick = {
                                            tossWinnerIsA = true
                                            tossResolved = true
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    CricHubChipTab(
                                        label = safeTeamB,
                                        selected = !tossWinnerIsA,
                                        onClick = {
                                            tossWinnerIsA = false
                                            tossResolved = true
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text("Decision", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                DecisionSelector(
                                    decision = tossDecision,
                                    onDecisionChange = {
                                        tossDecision = it
                                        tossResolved = true
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (tossResolved) {
                            "$battingFirstName will bat first."
                        } else {
                            "Flip the coin or switch to Enter result above."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tossResolved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = {
                            prefillOpenersIfEmpty()
                            step = QuickMatchStep.OPENERS
                        },
                        enabled = tossResolved || tossEntryMode == TossEntryMode.ENTER_RESULT,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = DisabledSage,
                            disabledContentColor = DisabledSageText,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("toss_choose_openers_btn"),
                    ) {
                        Text(
                            text = "Choose opening players",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }

                QuickMatchStep.OPENERS -> {
                    CricHubEyebrowHeader(
                        eyebrow = "LET'S GET PLAYING",
                        title = "Who's opening?",
                        subtitle = "Names only. No registration needed.",
                        stepLabel = "3 OF 3",
                    )

                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TeamCrest(name = battingFirstName, size = 40.dp)
                                Text(
                                    text = "$battingFirstName batting",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Striker",
                                selectedPlayer = strikerInput,
                                options = battingSquad.filter { it != nonStrikerInput },
                                onPlayerSelected = { strikerInput = it },
                                placeholder = "Select opening batter 1",
                                testTag = "openers_striker_input",
                            )

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Non-striker",
                                selectedPlayer = nonStrikerInput,
                                options = battingSquad.filter { it != strikerInput },
                                onPlayerSelected = { nonStrikerInput = it },
                                placeholder = "Select opening batter 2",
                                testTag = "openers_nonstriker_input",
                            )

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Opening bowler ($bowlingFirstName)",
                                selectedPlayer = bowlerInput,
                                options = bowlingSquad,
                                onPlayerSelected = { bowlerInput = it },
                                placeholder = "Select opening bowler",
                                testTag = "openers_bowler_input",
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            scope.launch {
                                val s = strikerInput.trim().ifBlank { battingSquad.getOrNull(0) ?: "$battingFirstName Player 1" }
                                val ns = nonStrikerInput.trim().ifBlank { battingSquad.getOrNull(1) ?: "$battingFirstName Player 2" }
                                val b = bowlerInput.trim().ifBlank { bowlingSquad.getOrNull(0) ?: "$bowlingFirstName Player 1" }
                                val resolvedTeamAPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(
                                    slot = teamASlot,
                                    squadNames = effectiveTeamASquad,
                                    teamPrefix = "team_a",
                                )
                                val resolvedTeamBPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(
                                    slot = teamBSlot,
                                    squadNames = effectiveTeamBSquad,
                                    teamPrefix = "team_b",
                                )
                                val id = try {
                                    onCreateAndScore(
                                        QuickMatchCreateRequest(
                                            title = matchTitle.trim().ifBlank { "$safeTeamA vs $safeTeamB" },
                                            teamA = safeTeamA,
                                            teamB = safeTeamB,
                                            teamAId = teamASlot?.teamId,
                                            teamBId = teamBSlot?.teamId,
                                            teamASquad = effectiveTeamASquad,
                                            teamBSquad = effectiveTeamBSquad,
                                            teamAPlayers = resolvedTeamAPlayers,
                                            teamBPlayers = resolvedTeamBPlayers,
                                            overs = overs,
                                            playersPerTeam = playersPerTeam,
                                            ballType = ballType,
                                            venue = venue,
                                            bannerUrl = bannerUrl ?: MediaUrlResolver.defaultMatchPresetUri(playingFormat, ballType),
                                            tossWinner = tossWinnerName,
                                            tossDecision = tossDecision,
                                            battingFirst = battingFirstName,
                                            rules = MatchRules(
                                                wideRuns = wideRuns,
                                                noBallRuns = noBallRuns,
                                                rebowlWide = rebowlWide,
                                                rebowlNoBall = rebowlNoBall,
                                                freeHitOnNoBall = freeHit,
                                                lastManBatting = lastManBatting,
                                                powerplayOvers = (overs / 4).coerceAtLeast(1),
                                                maxOversPerBowler = maxOversPerBowler,
                                            ),
                                            playingFormat = playingFormat,
                                            playingConditions = builtPlayingConditions,
                                            initialStriker = s,
                                            initialNonStriker = ns,
                                            initialBowler = b,
                                        )
                                    )
                                } finally {
                                    isSaving = false
                                }
                                onSaveDraft(null)
                                onNavigateToScoring(id)
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("quick_match_start_button"),
                    ) {
                        Text(
                            text = "Start scoring",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionSelector(
    decision: String,
    onDecisionChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CricHubChipTab(
            label = "Bat first",
            selected = decision == "BAT",
            onClick = { onDecisionChange("BAT") },
            modifier = Modifier.weight(1f),
        )
        CricHubChipTab(
            label = "Bowl first",
            selected = decision == "BOWL",
            onClick = { onDecisionChange("BOWL") },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun RuleToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

