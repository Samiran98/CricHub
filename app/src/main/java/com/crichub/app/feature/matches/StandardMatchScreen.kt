package com.crichub.app.feature.matches

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.crichub.app.R
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DefaultBannerPresetPicker
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.PlayingFormatSelectorCards
import com.crichub.app.core.designsystem.TeamComboBox
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.designsystem.TeamTypeBadge
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.toCandidate
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.StandardMatchDraft
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

private enum class StandardWizardStep(val tabLabel: String, val headline: String) {
    DETAILS("Details", "Match details"),
    TEAMS("Teams", "Choose your teams"),
    RULES("Rules", "Match rules"),
    REVIEW("Review", "Review your match"),
    SCHEDULED("Done", "Match scheduled"),
}

private enum class RulePreset(val label: String) {
    STANDARD("Standard Cricket"),
    TENNIS("Local Tennis Ball"),
    CUSTOM("Custom Rules"),
}

data class StandardMatchCreateRequest(
    val title: String,
    val matchType: MatchType,
    val ballType: BallType,
    val overs: Int,
    val playersPerTeam: Int,
    val venue: String,
    val scheduledTimeLabel: String,
    val bannerUrl: String?,
    val teamAName: String,
    val teamBName: String,
    val teamAId: String?,
    val teamBId: String?,
    val teamASquad: List<String>,
    val teamBSquad: List<String>,
    val teamAPlayers: List<com.crichub.app.domain.scoring.TeamPlayerOption>,
    val teamBPlayers: List<com.crichub.app.domain.scoring.TeamPlayerOption>,
    val tossWinner: String,
    val tossDecision: String,
    val battingFirstTeam: String,
    val startImmediately: Boolean,
    val rules: MatchRules,
    val playingFormat: PlayingFormat,
    val playingConditions: PlayingConditions,
    val striker: String,
    val nonStriker: String,
    val bowler: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandardMatchScreen(
    savedTeams: List<TeamEntity>,
    cloudinaryMedia: CloudinaryMediaRepository,
    recentTeamIds: List<String> = emptyList(),
    isOffline: Boolean = false,
    initialDraft: StandardMatchDraft? = null,
    preferredPlayingFormat: PlayingFormat? = null,
    onSaveDraft: (StandardMatchDraft?) -> Unit = {},
    onRecordRecentTeam: suspend (String) -> Unit = {},
    onSaveNewTeam: (suspend (SelectedTeamSlot, List<String>) -> TeamEntity)? = null,
    onBack: () -> Unit,
    onCreateStandardMatch: suspend (StandardMatchCreateRequest) -> String,
    onNavigateToScoring: (String) -> Unit,
    onMatchScheduled: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors

    var step by remember { mutableStateOf(StandardWizardStep.DETAILS) }
    val teamCandidates = remember(savedTeams) { savedTeams.map { it.toCandidate() } }

    // Details (restored from draft if available)
    var title by remember { mutableStateOf(initialDraft?.title ?: "Sunday Premier League") }
    var matchType by remember { mutableStateOf(initialDraft?.matchType ?: MatchType.STANDARD) }
    var ballType by remember { mutableStateOf(initialDraft?.ballType ?: BallType.TENNIS_HARD) }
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
    var venue by remember { mutableStateOf(initialDraft?.venue.orEmpty()) }
    var dateTimeLabel by remember { mutableStateOf(initialDraft?.dateTimeLabel ?: "Sun, 9:00 AM") }
    var bannerUrl by remember { mutableStateOf(initialDraft?.bannerUrl) }
    var bannerStatus by remember { mutableStateOf<String?>(null) }

    // Teams & Squads
    var editingTeamSlot by remember { mutableIntStateOf(0) } // 0 = Team A, 1 = Team B
    var playerSearch by remember { mutableStateOf("") }
    var teamASlot by remember { mutableStateOf(initialDraft?.teamASlot) }
    var teamBSlot by remember { mutableStateOf(initialDraft?.teamBSlot) }
    val teamASquad = remember {
        mutableStateListOf<String>().apply {
            addAll(initialDraft?.teamASquad.orEmpty())
        }
    }
    val teamBSquad = remember {
        mutableStateListOf<String>().apply {
            addAll(initialDraft?.teamBSquad.orEmpty())
        }
    }
    var newGuestPlayer by remember { mutableStateOf("") }
    var savingLibraryTeamId by remember { mutableStateOf<String?>(null) }

    // Rules
    var rulePreset by remember { mutableStateOf(RulePreset.TENNIS) }
    var overs by remember { mutableIntStateOf(initialDraft?.overs ?: 12) }
    var ballsPerOver by remember { mutableIntStateOf(initialDraft?.ballsPerOver ?: 6) }
    var playersPerTeam by remember { mutableIntStateOf(initialDraft?.playersPerTeam ?: 8) }
    var maxOversPerBowler by remember { mutableIntStateOf(initialDraft?.maxOversPerBowler ?: 3) }
    var wideRuns by remember { mutableIntStateOf(initialDraft?.wideRuns ?: 1) }
    var noBallRuns by remember { mutableIntStateOf(initialDraft?.noBallRuns ?: 1) }
    var rebowlWide by remember { mutableStateOf(initialDraft?.rebowlWide ?: true) }
    var rebowlNoBall by remember { mutableStateOf(initialDraft?.rebowlNoBall ?: true) }
    var freeHit by remember { mutableStateOf(initialDraft?.freeHit ?: true) }
    var lastManBatting by remember { mutableStateOf(initialDraft?.lastManBatting ?: false) }

    // Toss & Openers
    var tossWinnerIsA by remember { mutableStateOf(true) }
    var tossDecision by remember { mutableStateOf("BAT") }
    var openingStriker by remember { mutableStateOf("") }
    var openingNonStriker by remember { mutableStateOf("") }
    var openingBowler by remember { mutableStateOf("") }

    var isSaving by remember { mutableStateOf(false) }
    var scheduledMatchId by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                bannerStatus = "Uploading image..."
                when (val res = cloudinaryMedia.uploadImageOrFallback(uri, "crichub/matches")) {
                    is MediaUploadResult.CloudUploaded -> {
                        bannerUrl = res.secureUrl
                        bannerStatus = "Uploaded to Cloudinary"
                    }
                    is MediaUploadResult.LocalFallback -> {
                        bannerUrl = res.localUriString
                        bannerStatus = "Saved locally on device"
                    }
                }
            }
        }
    }

    val safeTeamA = teamASlot?.name?.takeIf { it.isNotBlank() } ?: "Team A"
    val safeTeamB = teamBSlot?.name?.takeIf { it.isNotBlank() } ?: "Team B"
    val bothTeamsSelected = teamASlot != null &&
        teamBSlot != null &&
        teamASlot?.teamId != teamBSlot?.teamId &&
        teamASlot?.name?.isNotBlank() == true &&
        teamBSlot?.name?.isNotBlank() == true

    val tossWinner = if (tossWinnerIsA) safeTeamA else safeTeamB
    val battingFirst = if (tossDecision == "BAT") tossWinner else (if (tossWinnerIsA) safeTeamB else safeTeamA)
    val builtRules = MatchRules(
        wideRuns = wideRuns,
        noBallRuns = noBallRuns,
        rebowlWide = rebowlWide,
        rebowlNoBall = rebowlNoBall,
        freeHitOnNoBall = freeHit,
        lastManBatting = lastManBatting,
        powerplayOvers = (overs / 4).coerceAtLeast(1),
        declareAllowed = true,
        ballsPerOver = ballsPerOver,
        maxOversPerBowler = maxOversPerBowler,
    )
    val builtPlayingConditions = PlayingConditions(
        format = playingFormat,
        customFormatName = customFormatName.trim(),
        customFormatDescription = customFormatDescription.trim(),
        pitchLengthYards = pitchLengthText.toIntOrNull(),
        bowlingDeliveryStyle = bowlingDeliveryStyle.trim(),
        runUpRestrictions = runUpRestrictions.trim(),
    )

    fun resetOpeners() {
        openingStriker = ""
        openingNonStriker = ""
        openingBowler = ""
    }

    fun resizeNewTeamsTo(count: Int) {
        teamASlot?.takeIf { !it.isExisting }?.let { slot ->
            val resized = TeamSelectionEngine.resizeNewTeamSquad(slot, safeTeamB, true, count)
            teamASlot = resized
            teamASquad.clear()
            teamASquad.addAll(resized.players.map { it.name })
            resetOpeners()
        }
        teamBSlot?.takeIf { !it.isExisting }?.let { slot ->
            val resized = TeamSelectionEngine.resizeNewTeamSquad(slot, safeTeamA, false, count)
            teamBSlot = resized
            teamBSquad.clear()
            teamBSquad.addAll(resized.players.map { it.name })
            resetOpeners()
        }
    }

    LaunchedEffect(
        step, title, matchType, ballType, playingFormat, builtPlayingConditions, venue, dateTimeLabel, bannerUrl,
        teamASlot, teamBSlot, teamASquad.toList(), teamBSquad.toList(),
        overs, ballsPerOver, playersPerTeam, maxOversPerBowler,
        wideRuns, noBallRuns, rebowlWide, rebowlNoBall, freeHit, lastManBatting,
    ) {
        if (step != StandardWizardStep.SCHEDULED) {
            onSaveDraft(
                StandardMatchDraft(
                    title = title,
                    matchType = matchType,
                    ballType = ballType,
                    playingFormat = playingFormat,
                    playingConditions = builtPlayingConditions,
                    venue = venue,
                    dateTimeLabel = dateTimeLabel,
                    bannerUrl = bannerUrl,
                    teamASlot = teamASlot,
                    teamBSlot = teamBSlot,
                    teamASquad = teamASquad.toList(),
                    teamBSquad = teamBSquad.toList(),
                    overs = overs,
                    ballsPerOver = ballsPerOver,
                    playersPerTeam = playersPerTeam,
                    maxOversPerBowler = maxOversPerBowler,
                    wideRuns = wideRuns,
                    noBallRuns = noBallRuns,
                    rebowlWide = rebowlWide,
                    rebowlNoBall = rebowlNoBall,
                    freeHit = freeHit,
                    lastManBatting = lastManBatting,
                )
            )
        }
    }

    BackHandler(enabled = step != StandardWizardStep.DETAILS && step != StandardWizardStep.SCHEDULED) {
        step = when (step) {
            StandardWizardStep.TEAMS -> StandardWizardStep.DETAILS
            StandardWizardStep.RULES -> StandardWizardStep.TEAMS
            StandardWizardStep.REVIEW -> StandardWizardStep.RULES
            else -> StandardWizardStep.DETAILS
        }
    }

    Scaffold(
        topBar = {
            CricHubFlowTopBar(
                onBack = {
                    when (step) {
                        StandardWizardStep.DETAILS, StandardWizardStep.SCHEDULED -> onBack()
                        StandardWizardStep.TEAMS -> step = StandardWizardStep.DETAILS
                        StandardWizardStep.RULES -> step = StandardWizardStep.TEAMS
                        StandardWizardStep.REVIEW -> step = StandardWizardStep.RULES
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
            CricHubEyebrowHeader(
                eyebrow = "YOUR GROUND. YOUR GAME.",
                title = step.headline,
                subtitle = "Built for cricket, the way you play it.",
            )

            // 4-step segmented wizard tabs (hidden on final confirmation screen)
            if (step != StandardWizardStep.SCHEDULED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        StandardWizardStep.DETAILS,
                        StandardWizardStep.TEAMS,
                        StandardWizardStep.RULES,
                        StandardWizardStep.REVIEW,
                    ).forEach { tab ->
                        val active = step == tab
                        val tabEnabled = when (tab) {
                            StandardWizardStep.RULES, StandardWizardStep.REVIEW -> bothTeamsSelected
                            else -> true
                        }
                        Surface(
                            onClick = { if (tabEnabled) step = tab },
                            enabled = tabEnabled,
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.tabLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = when {
                                        active -> MaterialTheme.colorScheme.primary
                                        tabEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            when (step) {
                StandardWizardStep.DETAILS -> {
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("The match essentials", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

                            CricHubOutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Match name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Text("Match type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                MatchType.entries.forEach { mt ->
                                    val label = when (mt) {
                                        MatchType.QUICK -> "Practice"
                                        MatchType.STANDARD -> "Friendly"
                                        MatchType.TOURNAMENT -> "Tournament"
                                    }
                                    CricHubChipTab(
                                        label = label,
                                        selected = matchType == mt,
                                        onClick = { matchType = mt },
                                    )
                                }
                            }

                            Text("Cricket ball", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                listOf(BallType.TENNIS_HARD, BallType.LEATHER, BallType.OTHER).forEach { bt ->
                                    CricHubChipTab(
                                        label = bt.displayName,
                                        selected = ballType == bt,
                                        onClick = { ballType = bt },
                                    )
                                }
                            }

                            CricHubOutlinedTextField(
                                value = venue,
                                onValueChange = { venue = it },
                                label = { Text("Ground / Venue") },
                                placeholder = { Text("Local ground or stadium") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            CricHubOutlinedTextField(
                                value = dateTimeLabel,
                                onValueChange = { dateTimeLabel = it },
                                label = { Text("Date & Time") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Playing Format card
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.playing_format_label),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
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
                                showOptionalFields = true,
                            )
                        }
                    }

                    // Match Banner card
                    CricHubCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                com.crichub.app.core.designsystem.MatchBannerMedia(
                                    title = title.ifBlank { "Match banner" },
                                    bannerUrl = bannerUrl,
                                    playingFormat = playingFormat,
                                    ballType = ballType,
                                    modifier = Modifier.fillMaxSize(),
                                    enableFullScreenPreview = true,
                                )
                            }
                            DefaultBannerPresetPicker(
                                selectedBannerUrl = bannerUrl,
                                effectiveDefaultUri = MediaUrlResolver.defaultMatchPresetUri(playingFormat, ballType),
                                onSelectPreset = { presetUri ->
                                    bannerUrl = presetUri
                                    bannerStatus = "Default banner selected."
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = bannerStatus ?: "Match ground banner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (!bannerUrl.isNullOrBlank() && !MediaUrlResolver.isPresetBanner(bannerUrl)) {
                                        TextButton(
                                            onClick = {
                                                bannerUrl = MediaUrlResolver.defaultMatchPresetUri(playingFormat, ballType)
                                                bannerStatus = "Using default match banner."
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(stringResource(R.string.banner_reset_default))
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (bannerUrl.isNullOrBlank() || MediaUrlResolver.isPresetBanner(bannerUrl)) "Choose banner" else "Change banner")
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { step = StandardWizardStep.TEAMS },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("Continue to teams", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                StandardWizardStep.TEAMS -> {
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
                                testTag = "standard_match_team_a",
                                onSelectExisting = { candidate ->
                                    TeamSelectionEngine.selectExistingTeam(candidate, teamBSlot).onSuccess { slot ->
                                        teamASlot = slot
                                        teamASquad.clear()
                                        teamASquad.addAll(
                                            TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamB, true, playersPerTeam)
                                        )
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
                                        teamASquad.clear()
                                        teamASquad.addAll(
                                            TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamB, true, playersPerTeam)
                                        )
                                        resetOpeners()
                                    }
                                },
                                onSaveNewTeamToLibrary = { slot ->
                                    val saver = onSaveNewTeam ?: return@TeamComboBox
                                    if (savingLibraryTeamId != null) return@TeamComboBox
                                    savingLibraryTeamId = slot.teamId
                                    scope.launch {
                                        try {
                                            val squadSnapshot = if (teamASquad.isNotEmpty()) {
                                                teamASquad.toList()
                                            } else {
                                                TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamB, true, playersPerTeam)
                                            }
                                            val saved = saver(slot, squadSnapshot)
                                            teamASlot = TeamSelectionEngine.promoteNewTeamToSaved(slot, saved.id)
                                            onRecordRecentTeam(saved.id)
                                        } finally {
                                            savingLibraryTeamId = null
                                        }
                                    }
                                },
                                onClearSelection = {
                                    teamASlot = null
                                    teamASquad.clear()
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
                                testTag = "standard_match_team_b",
                                onSelectExisting = { candidate ->
                                    TeamSelectionEngine.selectExistingTeam(candidate, teamASlot).onSuccess { slot ->
                                        teamBSlot = slot
                                        teamBSquad.clear()
                                        teamBSquad.addAll(
                                            TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamA, false, playersPerTeam)
                                        )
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
                                        teamBSquad.clear()
                                        teamBSquad.addAll(
                                            TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamA, false, playersPerTeam)
                                        )
                                        resetOpeners()
                                    }
                                },
                                onSaveNewTeamToLibrary = { slot ->
                                    val saver = onSaveNewTeam ?: return@TeamComboBox
                                    if (savingLibraryTeamId != null) return@TeamComboBox
                                    savingLibraryTeamId = slot.teamId
                                    scope.launch {
                                        try {
                                            val squadSnapshot = if (teamBSquad.isNotEmpty()) {
                                                teamBSquad.toList()
                                            } else {
                                                TeamSelectionEngine.buildInitialSquadNames(slot, safeTeamA, false, playersPerTeam)
                                            }
                                            val saved = saver(slot, squadSnapshot)
                                            teamBSlot = TeamSelectionEngine.promoteNewTeamToSaved(slot, saved.id)
                                            onRecordRecentTeam(saved.id)
                                        } finally {
                                            savingLibraryTeamId = null
                                        }
                                    }
                                },
                                onClearSelection = {
                                    teamBSlot = null
                                    teamBSquad.clear()
                                    resetOpeners()
                                },
                            )
                        }
                    }

                    // Side-by-side Team A / Team B squad focus cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TeamSlotCard(
                            slotLabel = "Team A",
                            teamSlot = teamASlot,
                            fallbackLabel = "Select Team A",
                            squadCount = teamASquad.size,
                            isActive = editingTeamSlot == 0,
                            onClick = { editingTeamSlot = 0 },
                            modifier = Modifier.weight(1f),
                        )
                        TeamSlotCard(
                            slotLabel = "Team B",
                            teamSlot = teamBSlot,
                            fallbackLabel = "Select Team B",
                            squadCount = teamBSquad.size,
                            isActive = editingTeamSlot == 1,
                            onClick = { editingTeamSlot = 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Playing squads card
                    val activeSlot = if (editingTeamSlot == 0) teamASlot else teamBSlot
                    val activeSquad = if (editingTeamSlot == 0) teamASquad else teamBSquad
                    val activeTeamName = if (editingTeamSlot == 0) safeTeamA else safeTeamB
                    val rosterCandidates = remember(activeSlot, activeSquad.toList()) {
                        val registeredNames = activeSlot?.players?.map { it.name.trim() }?.filter { it.isNotBlank() }.orEmpty()
                        (registeredNames + activeSquad).distinct()
                    }

                    if (activeSlot != null) {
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
                                        text = "Playing squad · $activeTeamName (${activeSquad.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    TeamTypeBadge(isExisting = activeSlot.isExisting)
                                }

                                CricHubOutlinedTextField(
                                    value = playerSearch,
                                    onValueChange = { playerSearch = it },
                                    placeholder = { Text("Search players...") },
                                    leadingIcon = { Icon(CricHubIcons.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CricHubOutlinedTextField(
                                        value = newGuestPlayer,
                                        onValueChange = { newGuestPlayer = it },
                                        placeholder = { Text("Add player / guest name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val clean = newGuestPlayer.trim()
                                            if (clean.isNotBlank() && clean !in activeSquad) {
                                                activeSquad.add(clean)
                                                newGuestPlayer = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(52.dp).minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(CricHubIcons.Plus, contentDescription = "Add player")
                                    }
                                }

                                rosterCandidates.filter {
                                    playerSearch.isBlank() || it.contains(playerSearch, ignoreCase = true)
                                }.forEach { player ->
                                    val isInSquad = player in activeSquad
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (isInSquad) activeSquad.remove(player) else activeSquad.add(player)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        TeamCrest(name = player, size = 34.dp)
                                        Text(
                                            text = player,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = if (isInSquad) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Checkbox(
                                            checked = isInSquad,
                                            onCheckedChange = { checked ->
                                                if (checked && player !in activeSquad) {
                                                    activeSquad.add(player)
                                                } else if (!checked) {
                                                    activeSquad.remove(player)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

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
                        onClick = { step = StandardWizardStep.RULES },
                        enabled = bothTeamsSelected,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("standard_match_continue_rules_btn"),
                    ) {
                        Text("Continue to rules", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                StandardWizardStep.RULES -> {
                    // Presets card (18-rules)
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("A familiar starting point", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "Pick a preset, then make it your own.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                RulePreset.entries.forEach { preset ->
                                    CricHubChipTab(
                                        label = preset.label.substringBefore(" "),
                                        selected = rulePreset == preset,
                                        onClick = {
                                            rulePreset = preset
                                            when (preset) {
                                                RulePreset.STANDARD -> {
                                                    overs = 20
                                                    ballsPerOver = 6
                                                    playersPerTeam = 11
                                                    resizeNewTeamsTo(11)
                                                    maxOversPerBowler = 4
                                                    wideRuns = 1
                                                    noBallRuns = 1
                                                    rebowlWide = true
                                                    rebowlNoBall = true
                                                    freeHit = true
                                                    lastManBatting = false
                                                }
                                                RulePreset.TENNIS -> {
                                                    overs = 12
                                                    ballsPerOver = 6
                                                    playersPerTeam = 8
                                                    resizeNewTeamsTo(8)
                                                    maxOversPerBowler = 3
                                                    wideRuns = 1
                                                    noBallRuns = 1
                                                    rebowlWide = true
                                                    rebowlNoBall = true
                                                    freeHit = true
                                                    lastManBatting = false
                                                }
                                                RulePreset.CUSTOM -> Unit
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Basic rules 2x2 grid
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Basic rules", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                CricHubOutlinedTextField(
                                    value = overs.toString(),
                                    onValueChange = { v ->
                                        v.toIntOrNull()?.let { overs = it.coerceIn(1, 50) }
                                        rulePreset = RulePreset.CUSTOM
                                    },
                                    label = { Text("Overs / innings") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                CricHubOutlinedTextField(
                                    value = ballsPerOver.toString(),
                                    onValueChange = { v ->
                                        v.toIntOrNull()?.let { ballsPerOver = it.coerceIn(4, 8) }
                                        rulePreset = RulePreset.CUSTOM
                                    },
                                    label = { Text("Balls / over") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                CricHubOutlinedTextField(
                                    value = playersPerTeam.toString(),
                                    onValueChange = { v ->
                                        v.toIntOrNull()?.let { count ->
                                            val coerced = count.coerceIn(2, 15)
                                            playersPerTeam = coerced
                                            resizeNewTeamsTo(coerced)
                                        }
                                        rulePreset = RulePreset.CUSTOM
                                    },
                                    label = { Text("Players / team") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                CricHubOutlinedTextField(
                                    value = maxOversPerBowler.toString(),
                                    onValueChange = { v ->
                                        v.toIntOrNull()?.let { maxOversPerBowler = it.coerceIn(0, 20) }
                                        rulePreset = RulePreset.CUSTOM
                                    },
                                    label = { Text("Max ov / bowler") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(color = semantic.cardBorder)
                            RuleToggleRow("Re-bowl Wide balls", rebowlWide) { rebowlWide = it; rulePreset = RulePreset.CUSTOM }
                            RuleToggleRow("Re-bowl No-balls", rebowlNoBall) { rebowlNoBall = it; rulePreset = RulePreset.CUSTOM }
                            RuleToggleRow("Free Hit on No-ball", freeHit) { freeHit = it; rulePreset = RulePreset.CUSTOM }
                            RuleToggleRow("Last-man solo batting", lastManBatting) { lastManBatting = it; rulePreset = RulePreset.CUSTOM }
                        }
                    }

                    Button(
                        onClick = { step = StandardWizardStep.REVIEW },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("Review match", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                StandardWizardStep.REVIEW -> {
                    // Review Summary Card (19-review)
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "$safeTeamA vs $safeTeamB",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { step = StandardWizardStep.DETAILS }) {
                                    Text("Edit details")
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                com.crichub.app.core.designsystem.MatchBannerMedia(
                                    title = title.ifBlank { "Match banner" },
                                    bannerUrl = bannerUrl,
                                    playingFormat = playingFormat,
                                    ballType = ballType,
                                    modifier = Modifier.fillMaxSize(),
                                    enableFullScreenPreview = true,
                                )
                            }
                            PlayingFormatBadge(
                                conditions = builtPlayingConditions,
                                showIfUnspecified = true,
                                compact = true,
                            )
                            Text(
                                text = venue.ifBlank { "Local Ground" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = "${matchType.displayName} · ${ballType.displayName} · $overs overs · $dateTimeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val condSummary = playingFormatConditionsSummary(context, builtPlayingConditions)
                            if (condSummary.isNotBlank()) {
                                Text(
                                    text = condSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    // Teams & Squads summary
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
                                Text("Teams & squads", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                TextButton(onClick = { step = StandardWizardStep.TEAMS }) {
                                    Text("Edit teams")
                                }
                            }
                            HorizontalDivider(color = semantic.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TeamCrest(name = safeTeamA, logoUrl = teamASlot?.logoUrl, size = 36.dp)
                                    Text(safeTeamA, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    TeamTypeBadge(isExisting = teamASlot?.isExisting == true)
                                }
                                Text("${teamASquad.size} players", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TeamCrest(name = safeTeamB, logoUrl = teamBSlot?.logoUrl, size = 36.dp)
                                    Text(safeTeamB, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    TeamTypeBadge(isExisting = teamBSlot?.isExisting == true)
                                }
                                Text("${teamBSquad.size} players", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Toss & Optional Openers
                    CricHubCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Toss & openers (optional)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                CricHubChipTab(
                                    label = "$safeTeamA won",
                                    selected = tossWinnerIsA,
                                    onClick = { tossWinnerIsA = true },
                                    modifier = Modifier.weight(1f),
                                )
                                CricHubChipTab(
                                    label = "$safeTeamB won",
                                    selected = !tossWinnerIsA,
                                    onClick = { tossWinnerIsA = false },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                CricHubChipTab(
                                    label = "Bat first",
                                    selected = tossDecision == "BAT",
                                    onClick = { tossDecision = "BAT" },
                                    modifier = Modifier.weight(1f),
                                )
                                CricHubChipTab(
                                    label = "Bowl first",
                                    selected = tossDecision == "BOWL",
                                    onClick = { tossDecision = "BOWL" },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            val effectiveTeamASquad = if (teamASquad.isNotEmpty()) teamASquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamA, safeTeamB, true, playersPerTeam)
                            val effectiveTeamBSquad = if (teamBSquad.isNotEmpty()) teamBSquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamB, safeTeamA, false, playersPerTeam)
                            val battingSquad = if (battingFirst == safeTeamA) effectiveTeamASquad else effectiveTeamBSquad
                            val bowlingSquad = if (battingFirst == safeTeamA) effectiveTeamBSquad else effectiveTeamASquad

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Opening Striker (optional)",
                                selectedPlayer = openingStriker,
                                options = battingSquad.filter { it != openingNonStriker },
                                onPlayerSelected = { openingStriker = it },
                                placeholder = "Select opening striker",
                            )

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Opening Non-Striker (optional)",
                                selectedPlayer = openingNonStriker,
                                options = battingSquad.filter { it != openingStriker },
                                onPlayerSelected = { openingNonStriker = it },
                                placeholder = "Select opening non-striker",
                            )

                            com.crichub.app.core.designsystem.CricHubPlayerDropdownSelector(
                                label = "Opening Bowler (optional)",
                                selectedPlayer = openingBowler,
                                options = bowlingSquad,
                                onPlayerSelected = { openingBowler = it },
                                placeholder = "Select opening bowler",
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (isSaving || !bothTeamsSelected) return@OutlinedButton
                                isSaving = true
                                scope.launch {
                                    val squadAList = if (teamASquad.isNotEmpty()) teamASquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamA, safeTeamB, true, playersPerTeam)
                                    val squadBList = if (teamBSquad.isNotEmpty()) teamBSquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamB, safeTeamA, false, playersPerTeam)
                                    val resolvedTeamAPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(teamASlot, squadAList, "team_a")
                                    val resolvedTeamBPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(teamBSlot, squadBList, "team_b")
                                    val id = try {
                                        onCreateStandardMatch(
                                            StandardMatchCreateRequest(
                                                title = title,
                                                matchType = matchType,
                                                ballType = ballType,
                                                overs = overs,
                                                playersPerTeam = playersPerTeam,
                                                venue = venue,
                                                scheduledTimeLabel = dateTimeLabel,
                                                bannerUrl = bannerUrl,
                                                teamAName = safeTeamA,
                                                teamBName = safeTeamB,
                                                teamAId = teamASlot?.teamId,
                                                teamBId = teamBSlot?.teamId,
                                                teamASquad = squadAList,
                                                teamBSquad = squadBList,
                                                teamAPlayers = resolvedTeamAPlayers,
                                                teamBPlayers = resolvedTeamBPlayers,
                                                tossWinner = tossWinner,
                                                tossDecision = tossDecision,
                                                battingFirstTeam = battingFirst,
                                                startImmediately = false,
                                                rules = builtRules,
                                                playingFormat = playingFormat,
                                                playingConditions = builtPlayingConditions,
                                                striker = openingStriker,
                                                nonStriker = openingNonStriker,
                                                bowler = openingBowler,
                                            )
                                        )
                                    } finally {
                                        isSaving = false
                                    }
                                    onSaveDraft(null)
                                    scheduledMatchId = id
                                    step = StandardWizardStep.SCHEDULED
                                }
                            },
                            enabled = !isSaving && bothTeamsSelected,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("standard_match_schedule_btn"),
                        ) {
                            Icon(CricHubIcons.Clock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Schedule", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }

                        Button(
                            onClick = {
                                if (isSaving || !bothTeamsSelected) return@Button
                                isSaving = true
                                scope.launch {
                                    val squadAList = if (teamASquad.isNotEmpty()) teamASquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamA, safeTeamB, true, playersPerTeam)
                                    val squadBList = if (teamBSquad.isNotEmpty()) teamBSquad.toList() else com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamB, safeTeamA, false, playersPerTeam)
                                    val resolvedTeamAPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(teamASlot, squadAList, "team_a")
                                    val resolvedTeamBPlayers = TeamSelectionEngine.resolveSquadPlayerOptions(teamBSlot, squadBList, "team_b")
                                    val id = try {
                                        onCreateStandardMatch(
                                            StandardMatchCreateRequest(
                                                title = title,
                                                matchType = matchType,
                                                ballType = ballType,
                                                overs = overs,
                                                playersPerTeam = playersPerTeam,
                                                venue = venue,
                                                scheduledTimeLabel = dateTimeLabel,
                                                bannerUrl = bannerUrl,
                                                teamAName = safeTeamA,
                                                teamBName = safeTeamB,
                                                teamAId = teamASlot?.teamId,
                                                teamBId = teamBSlot?.teamId,
                                                teamASquad = squadAList,
                                                teamBSquad = squadBList,
                                                teamAPlayers = resolvedTeamAPlayers,
                                                teamBPlayers = resolvedTeamBPlayers,
                                                tossWinner = tossWinner,
                                                tossDecision = tossDecision,
                                                battingFirstTeam = battingFirst,
                                                startImmediately = true,
                                                rules = builtRules,
                                                playingFormat = playingFormat,
                                                playingConditions = builtPlayingConditions,
                                                striker = openingStriker,
                                                nonStriker = openingNonStriker,
                                                bowler = openingBowler,
                                            )
                                        )
                                    } finally {
                                        isSaving = false
                                    }
                                    onSaveDraft(null)
                                    onNavigateToScoring(id)
                                }
                            },
                            enabled = !isSaving && bothTeamsSelected,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("standard_match_start_btn"),
                        ) {
                            Icon(CricHubIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start now", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }

                StandardWizardStep.SCHEDULED -> {
                    CricHubCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(semantic.mintTint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Calendar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Text(
                                text = "A date with cricket.",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "$safeTeamA vs $safeTeamB",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "${venue.ifBlank { "Local Ground" }} · $dateTimeLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    val mId = scheduledMatchId
                                    if (mId != null) {
                                        onNavigateToScoring(mId)
                                    } else {
                                        onMatchScheduled()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("scheduled_start_now_instead_btn"),
                            ) {
                                Text("Start now instead", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            TextButton(
                                onClick = onMatchScheduled,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Back to matches")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamSlotCard(
    slotLabel: String,
    teamSlot: SelectedTeamSlot?,
    fallbackLabel: String,
    squadCount: Int,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val displayName = teamSlot?.name ?: fallbackLabel
    CricHubCard(
        onClick = onClick,
        borderColor = if (isActive) MaterialTheme.colorScheme.primary else semantic.cardBorder,
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = slotLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (teamSlot != null) {
                    TeamTypeBadge(isExisting = teamSlot.isExisting)
                }
            }
            TeamCrest(
                name = displayName,
                shortName = teamSlot?.shortName.orEmpty(),
                logoUrl = teamSlot?.logoUrl,
                size = 40.dp,
            )
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (teamSlot != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    teamSlot == null -> "Select team above"
                    isActive -> "Editing squad ($squadCount)"
                    else -> "Tap for squad ($squadCount)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (teamSlot != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

