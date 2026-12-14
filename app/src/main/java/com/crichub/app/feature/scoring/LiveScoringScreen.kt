package com.crichub.app.feature.scoring

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPlayerOption
import com.crichub.app.core.designsystem.MatchStatusBadge
import com.crichub.app.core.designsystem.PlayerIdentityActionSheet
import com.crichub.app.core.designsystem.PlayerIdentitySheetTab
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.SyncStatusBadge
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchLockState
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.PlayerReplaceRole
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchParticipantInfo
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchVisibility
import com.crichub.app.domain.scoring.PlayerOriginType
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreBigTextStyle
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

private enum class ScoringTab(val labelRes: Int, val tag: String) {
    SCORE(R.string.scoring_tab_score, "scoring_tab_score"),
    OVERS(R.string.scoring_tab_overs, "scoring_tab_overs"),
    SQUADS(R.string.scoring_tab_squads, "scoring_tab_squads"),
}

@Composable
fun LiveScoringScreen(
    overview: MatchOverview,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    onBack: () -> Unit,
    onRecordDelivery: suspend (
        inningsNumber: Int,
        batter: String,
        nonStriker: String,
        bowler: String,
        runsOffBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        wicketKind: WicketKind?,
        dismissedBatter: String?,
        fielder: String?,
        manualStrikerAfter: String?,
        manualNonStrikerAfter: String?,
        manualBowlerAfter: String?,
    ) -> Unit,
    onUndo: suspend () -> Boolean,
    onSwapStrike: suspend () -> Unit,
    onUpdateParticipants: suspend (
        inningsNumber: Int,
        striker: String?,
        nonStriker: String?,
        bowler: String?,
        addPlayerToTeam: String?,
        newPlayerName: String?,
    ) -> Unit,
    onRenamePlayer: suspend (oldName: String, newName: String) -> Unit,
    onDeclareInnings: suspend (Int) -> Unit,
    onUpdateStatus: suspend (MatchStatus) -> Unit,
    onToggleVisibility: suspend () -> Unit,
    onOpenSpectator: () -> Unit,
    onOpenResult: () -> Unit,
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    onRenameMatchPlayer: (suspend (matchPlayerId: String, newName: String) -> Unit)? = null,
    onLinkMatchPlayer: (suspend (matchPlayerId: String, profileId: String) -> Unit)? = null,
    onPromoteMatchPlayer: (suspend (matchPlayerId: String) -> Unit)? = null,
    onSearchProfiles: (suspend (String) -> List<PlayerProfile>)? = null,
    onRecordDeliveryWithIds: (suspend (
        inningsNumber: Int,
        batter: String,
        batterMatchPlayerId: String?,
        nonStriker: String,
        nonStrikerMatchPlayerId: String?,
        bowler: String,
        bowlerMatchPlayerId: String?,
        runsOffBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        wicketKind: WicketKind?,
        dismissedBatter: String?,
        dismissedMatchPlayerId: String?,
        fielder: String?,
        fielderMatchPlayerId: String?,
        manualStrikerAfter: String?,
        manualStrikerAfterMatchPlayerId: String?,
        manualNonStrikerAfter: String?,
        manualNonStrikerAfterMatchPlayerId: String?,
        manualBowlerAfter: String?,
        manualBowlerAfterMatchPlayerId: String?,
    ) -> Unit)? = null,
    onUpdateParticipantsWithIds: (suspend (
        inningsNumber: Int,
        striker: String?,
        strikerMatchPlayerId: String?,
        nonStriker: String?,
        nonStrikerMatchPlayerId: String?,
        bowler: String?,
        bowlerMatchPlayerId: String?,
        addPlayerToTeam: String?,
        newPlayerName: String?,
    ) -> Unit)? = null,
    onUpdateMatchPlayerName: (suspend (matchPlayerId: String, newName: String) -> Result<String?>)? = null,
    onReplaceMatchPlayer: (suspend (
        matchPlayerId: String,
        replacementName: String,
        role: PlayerReplaceRole,
        teamPlayerId: String?,
        permanentPlayerId: String?,
        inningsNumber: Int,
    ) -> Result<Unit>)? = null,
    onLinkMatchPlayerResult: (suspend (matchPlayerId: String, profileId: String) -> Result<Unit>)? = null,
    onPromoteMatchPlayerResult: (suspend (matchPlayerId: String) -> Result<Unit>)? = null,
    onUpdateRules: (suspend (MatchRules) -> Result<Unit>)? = null,
    onDeleteMatch: (suspend () -> Unit)? = null,
    lockState: MatchLockState? = null,
    onTransferScoringAccess: (suspend () -> Result<MatchLockState>)? = null,
    onTakeoverScoringSession: (suspend () -> Result<Unit>)? = null,
    onRefreshMatchLock: (suspend () -> Unit)? = null,
    teams: List<TeamEntity> = emptyList(),
    playerProfiles: List<PlayerProfile> = emptyList(),
    tournamentName: String? = null,
    tournamentRoundLabel: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = overview.scoreState
    val inn = state.activeInnings
    val semantic = CricHubThemeTokens.colors

    var selectedTab by remember(state.setup.matchId) { mutableStateOf(ScoringTab.SCORE) }
    var showWicketSheet by remember { mutableStateOf(false) }
    var showExtrasMenuSheet by remember { mutableStateOf(false) }
    var extraSheetType by remember { mutableStateOf<ExtraType?>(null) }
    var showBatterSheet by remember { mutableStateOf(false) }
    var targetBatterIsStriker by remember { mutableStateOf(true) }
    var showBowlerSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showManageSquadSheet by remember { mutableStateOf(false) }
    var showEndInningsConfirm by remember { mutableStateOf(false) }
    var showSecondInningsSheet by remember { mutableStateOf(false) }
    var editingPlayerName by remember { mutableStateOf<String?>(null) }
    var editingMatchPlayerRole by remember { mutableStateOf<Pair<MatchPlayerEntity, PlayerReplaceRole>?>(null) }
    var lockActionBusy by remember { mutableStateOf(false) }

    LaunchedEffect(overview.entity.id) {
        onRefreshMatchLock?.invoke()
    }

    val battingSquad = remember(state.setup, inn.battingTeamName) {
        if (inn.battingTeamName == state.setup.teamAName) state.setup.teamASquad else state.setup.teamBSquad
    }
    val bowlingSquad = remember(state.setup, inn.bowlingTeamName) {
        if (inn.bowlingTeamName == state.setup.teamAName) state.setup.teamASquad else state.setup.teamBSquad
    }

    val battingMatchPlayers = remember(matchPlayers, inn.battingTeamName) {
        matchPlayers.filter { it.teamName == inn.battingTeamName }.sortedBy { it.squadIndex }
    }
    val bowlingMatchPlayers = remember(matchPlayers, inn.bowlingTeamName) {
        matchPlayers.filter { it.teamName == inn.bowlingTeamName }.sortedBy { it.squadIndex }
    }
    val battingTeamEntity = remember(teams, inn.battingTeamName) {
        teams.firstOrNull { it.name.equals(inn.battingTeamName, ignoreCase = true) }
    }

    fun resolveMatchPlayer(teamPlayers: List<MatchPlayerEntity>, mpId: String?, name: String): MatchPlayerEntity? {
        if (!mpId.isNullOrBlank()) {
            teamPlayers.firstOrNull { it.id == mpId }?.let { return it }
        }
        return teamPlayers.firstOrNull { it.displayName == name }
            ?: teamPlayers.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
    }

    suspend fun submitDelivery(
        inningsNumber: Int = inn.inningsNumber,
        runsOffBat: Int,
        extraType: ExtraType,
        extraRuns: Int,
        wicketKind: WicketKind? = null,
        dismissedBatter: String? = null,
        dismissedMatchPlayerId: String? = null,
        fielder: String? = null,
        fielderMatchPlayerId: String? = null,
        manualStrikerAfter: String? = null,
        manualStrikerAfterMatchPlayerId: String? = null,
        manualNonStrikerAfter: String? = null,
        manualNonStrikerAfterMatchPlayerId: String? = null,
        manualBowlerAfter: String? = null,
        manualBowlerAfterMatchPlayerId: String? = null,
    ) {
        try {
            if (onRecordDeliveryWithIds != null) {
                onRecordDeliveryWithIds(
                    inningsNumber,
                    inn.strikerName,
                    inn.strikerMatchPlayerId,
                    inn.nonStrikerName,
                    inn.nonStrikerMatchPlayerId,
                    inn.currentBowlerName,
                    inn.currentBowlerMatchPlayerId,
                    runsOffBat,
                    extraType,
                    extraRuns,
                    wicketKind,
                    dismissedBatter,
                    dismissedMatchPlayerId,
                    fielder,
                    fielderMatchPlayerId,
                    manualStrikerAfter,
                    manualStrikerAfterMatchPlayerId,
                    manualNonStrikerAfter,
                    manualNonStrikerAfterMatchPlayerId,
                    manualBowlerAfter,
                    manualBowlerAfterMatchPlayerId,
                )
            } else {
                onRecordDelivery(
                    inningsNumber,
                    inn.strikerName,
                    inn.nonStrikerName,
                    inn.currentBowlerName,
                    runsOffBat,
                    extraType,
                    extraRuns,
                    wicketKind,
                    dismissedBatter,
                    fielder,
                    manualStrikerAfter,
                    manualNonStrikerAfter,
                    manualBowlerAfter,
                )
            }
        } catch (e: IllegalStateException) {
            Toast.makeText(
                context,
                e.message ?: context.getString(
                    R.string.scoring_bowler_limit_error,
                    inn.currentBowlerName,
                    state.setup.rules.maxOversPerBowler,
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    suspend fun submitParticipants(
        inningsNumber: Int,
        striker: String?,
        strikerId: String?,
        nonStriker: String?,
        nonStrikerId: String?,
        bowler: String?,
        bowlerId: String?,
        addPlayerToTeam: String?,
        newPlayerName: String?,
    ) {
        try {
            if (onUpdateParticipantsWithIds != null) {
                onUpdateParticipantsWithIds(
                    inningsNumber,
                    striker,
                    strikerId,
                    nonStriker,
                    nonStrikerId,
                    bowler,
                    bowlerId,
                    addPlayerToTeam,
                    newPlayerName,
                )
            } else {
                onUpdateParticipants(
                    inningsNumber,
                    striker,
                    nonStriker,
                    bowler,
                    addPlayerToTeam,
                    newPlayerName,
                )
            }
        } catch (e: IllegalStateException) {
            Toast.makeText(
                context,
                e.message ?: context.getString(
                    R.string.scoring_bowler_limit_error,
                    bowler.orEmpty(),
                    state.setup.rules.maxOversPerBowler,
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val syncLabel = when (syncVisualState) {
        SyncVisualState.OFFLINE_DEVICE -> stringResource(R.string.scoring_offline_active)
        SyncVisualState.WAITING_SYNC -> "${stringResource(R.string.scoring_waiting_sync)} ($pendingSyncCount)"
        SyncVisualState.SYNCING -> stringResource(R.string.scoring_syncing)
        SyncVisualState.SYNCED -> stringResource(R.string.scoring_all_synced)
        SyncVisualState.FAILED -> stringResource(R.string.scoring_sync_failed)
    }

    val bowlerEligibility = remember(inn, state.setup.rules, bowlingSquad, bowlingMatchPlayers) {
        if (bowlingMatchPlayers.isNotEmpty()) {
            val participants = bowlingMatchPlayers.map { mp ->
                MatchParticipantInfo(
                    matchPlayerId = mp.id,
                    teamName = mp.teamName,
                    displayName = mp.displayName,
                    teamPlayerId = mp.teamPlayerId,
                    permanentPlayerId = mp.permanentPlayerId,
                    originType = runCatching { PlayerOriginType.valueOf(mp.originType) }
                        .getOrDefault(PlayerOriginType.TEMPORARY),
                )
            }
            CricketScoringEngine.getBowlerEligibilityByParticipants(inn, state.setup.rules, participants)
        } else {
            CricketScoringEngine.getBowlerEligibility(inn, state.setup.rules, bowlingSquad)
        }
    }
    val maxOversLimit = state.setup.rules.maxOversPerBowler
    val currentBowlerReachedMax = maxOversLimit > 0 &&
        bowlerEligibility.firstOrNull { elig ->
            if (!inn.currentBowlerMatchPlayerId.isNullOrBlank() && !elig.matchPlayerId.isNullOrBlank()) {
                elig.matchPlayerId == inn.currentBowlerMatchPlayerId
            } else {
                elig.bowlerName.equals(inn.currentBowlerName, ignoreCase = true)
            }
        }?.reachedMaxOvers == true

    val visibility = MatchVisibility.entries.firstOrNull { it.name == overview.entity.visibility } ?: MatchVisibility.PUBLIC
    val isLockedByOtherSession = lockState?.isLockedByAnotherSession == true
    val isInningsBreak = state.status == MatchStatus.INNINGS_BREAK || (state.currentInningsNumber == 1 && inn.isCompleted)
    val isMatchFinished = state.status == MatchStatus.COMPLETED || state.status == MatchStatus.ABANDONED
    val keypadEnabled = state.status == MatchStatus.LIVE &&
        !isLockedByOtherSession &&
        !inn.isCompleted &&
        !inn.needsNextBatter &&
        !inn.needsNextBowler &&
        !currentBowlerReachedMax

    val teamAShort = getSmartShortTeamName(overview.entity.teamAName, overview.entity.teamBName)
    val teamBShort = getSmartShortTeamName(overview.entity.teamBName, overview.entity.teamAName)
    val headerMatchTitle = "$teamAShort vs $teamBShort"

    val headerTitle = when {
        isInningsBreak -> "$headerMatchTitle · Innings Break"
        isMatchFinished -> if (state.status == MatchStatus.ABANDONED) "$headerMatchTitle · Abandoned" else "$headerMatchTitle · Complete"
        else -> headerMatchTitle
    }
    val headerSubtitle = remember(
        tournamentName,
        tournamentRoundLabel,
        state.setup.playingFormat,
        state.setup.overs,
        state.setup.ballType,
        isInningsBreak,
        isMatchFinished,
        state.setup.title,
    ) {
        when {
            isInningsBreak || isMatchFinished -> state.setup.title
            !tournamentName.isNullOrBlank() && !tournamentRoundLabel.isNullOrBlank() ->
                "$tournamentName · $tournamentRoundLabel"
            !tournamentName.isNullOrBlank() ->
                "$tournamentName · ${state.setup.overs} ov"
            state.setup.playingFormat != PlayingFormat.NOT_SPECIFIED ->
                "${state.setup.playingFormat.displayName} · ${state.setup.overs} ov"
            else -> "${state.setup.overs} ov · ${state.setup.ballType.displayName}"
        }
    }

    if (!isInningsBreak && !isMatchFinished && selectedTab != ScoringTab.SCORE) {
        BackHandler { selectedTab = ScoringTab.SCORE }
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDarkTheme) semantic.scoreboardBg else PitchEmerald
    val headerFg = if (isDarkTheme) semantic.scoreboardText else Color.White

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Compact Forest-Green Header
        Surface(
            color = headerBg,
            contentColor = headerFg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("scoring_back_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = headerFg,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = headerFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (syncVisualState != SyncVisualState.SYNCED) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (syncVisualState) {
                                            SyncVisualState.WAITING_SYNC -> semantic.gold
                                            SyncVisualState.SYNCING -> semantic.limeAccent
                                            SyncVisualState.FAILED -> semantic.wicket
                                            else -> headerFg.copy(alpha = 0.7f)
                                        },
                                    ),
                            )
                        }
                    }
                    if (headerSubtitle.isNotBlank()) {
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = headerFg.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!isMatchFinished) {
                    IconButton(
                        onClick = {
                            val nextPublic = visibility != MatchVisibility.PUBLIC
                            scope.launch { onToggleVisibility() }
                            Toast.makeText(
                                context,
                                if (nextPublic) "Broadcast: Public" else "Broadcast: Private",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("scoring_header_broadcast_btn"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Broadcast,
                            contentDescription = stringResource(R.string.scoring_header_broadcast_cd),
                            tint = if (visibility == MatchVisibility.PUBLIC) {
                                headerFg
                            } else {
                                headerFg.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = { showMoreSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("scoring_more_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.MoreVert,
                            contentDescription = stringResource(R.string.scoring_more),
                            tint = headerFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (isLockedByOtherSession && !isMatchFinished) {
            val holderName = lockState?.activeScorerName?.takeIf { it.isNotBlank() } ?: "Another scorer"
            val holderDevice = lockState?.activeDeviceLabel?.takeIf { it.isNotBlank() } ?: "another device"
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("scoring_locked_banner"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.scoring_locked_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = stringResource(R.string.scoring_locked_desc, holderName, holderDevice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!lockActionBusy) {
                                    lockActionBusy = true
                                    scope.launch {
                                        onRefreshMatchLock?.invoke()
                                        lockActionBusy = false
                                    }
                                }
                            },
                            enabled = !lockActionBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_lock_status_button"),
                        ) {
                            Text(stringResource(R.string.scoring_refresh_lock_cta))
                        }
                        if (onTakeoverScoringSession != null) {
                            Button(
                                onClick = {
                                    if (!lockActionBusy) {
                                        lockActionBusy = true
                                        scope.launch {
                                            val res = onTakeoverScoringSession()
                                            lockActionBusy = false
                                            res.fold(
                                                onSuccess = {
                                                    Toast.makeText(
                                                        context,
                                                        "Scoring control transferred to this device.",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                onFailure = { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Unable to take over scoring.",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                            )
                                        }
                                    }
                                },
                                enabled = !lockActionBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("takeover_scoring_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.scoring_takeover_cta),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        when {
            isInningsBreak -> {
                val ballsPerOver = state.setup.rules.ballsPerOver.coerceAtLeast(1)
                val chaseTargetRuns = inn.totalRuns + 1
                val chaseBalls = state.setup.overs * ballsPerOver
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CricHubEyebrowHeader(
                        eyebrow = "YOUR GROUND. YOUR GAME.",
                        title = "Innings break",
                        subtitle = "Built for cricket, the way you play it.",
                    )

                    SyncStatusBadge(syncState = syncVisualState, label = syncLabel)

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = semantic.scoreboardBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(semantic.liveDot),
                                    )
                                    Text(
                                        text = "INNINGS BREAK",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp,
                                        ),
                                        color = semantic.scoreboardText,
                                    )
                                }
                                Text(
                                    text = "${state.setup.overs} overs · ${state.setup.ballType.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.scoreboardMuted,
                                )
                            }
                            if (state.setup.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                                PlayingFormatBadge(
                                    conditions = state.setup.playingConditions,
                                    onDarkSurface = true,
                                    compact = true,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TeamCrest(
                                    name = inn.battingTeamName,
                                    size = 44.dp,
                                    accentColor = semantic.scoreboardBg,
                                    filledBackground = semantic.mintTint,
                                )
                                Text(
                                    text = inn.battingTeamName,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.scoreboardText,
                                )
                            }

                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${inn.totalRuns}/${inn.wickets}",
                                    style = ScoreBigTextStyle.copy(fontSize = 48.sp),
                                    color = semantic.scoreboardText,
                                    modifier = Modifier.testTag("scoreboard_score_text"),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "(${inn.oversFormatted} ov)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = ScoreMonoFontFamily),
                                    color = semantic.scoreboardMuted,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }

                            HorizontalDivider(thickness = 1.dp, color = semantic.scoreboardText.copy(alpha = 0.14f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "CRR  ${CricketScoringEngine.formatRate(inn.currentRunRate)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = semantic.scoreboardText,
                                )
                                Text(
                                    text = "vs ${inn.bowlingTeamName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.scoreboardMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    CricHubCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "That's the innings.",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${inn.bowlingTeamName} need $chaseTargetRuns runs from $chaseBalls balls.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { showSecondInningsSheet = true },
                                enabled = !isLockedByOtherSession,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("start_second_innings_btn"),
                            ) {
                                Icon(CricHubIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Prepare second innings",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            if (inn.allBallHistory.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { scope.launch { onUndo() } },
                                    enabled = !isLockedByOtherSession,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("scoring_undo_button"),
                                ) {
                                    Icon(CricHubIcons.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Undo last delivery")
                                }
                            }
                        }
                    }

                    if (inn.batters.isNotEmpty()) {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "First innings batting",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                inn.batters.forEach { b ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(b.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                            Text(b.outStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            text = "${b.runs} (${b.ballsFaced})",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = ScoreMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            isMatchFinished -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CricHubEyebrowHeader(
                        eyebrow = "YOUR GROUND. YOUR GAME.",
                        title = if (state.status == MatchStatus.ABANDONED) "Match abandoned" else "Match complete",
                        subtitle = state.setup.title,
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = semantic.scoreboardBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MatchStatusBadge(status = state.status)
                            Text(
                                text = state.resultSummary?.resultText ?: "Match Finished",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.scoreboardText,
                            )
                            Text(
                                text = "${state.innings1.battingTeamName}: ${state.innings1.totalRuns}/${state.innings1.wickets} (${state.innings1.oversFormatted} ov)",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardMuted,
                            )
                            state.innings2?.let { inn2 ->
                                Text(
                                    text = "${inn2.battingTeamName}: ${inn2.totalRuns}/${inn2.wickets} (${inn2.oversFormatted} ov)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily),
                                    color = semantic.scoreboardMuted,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onOpenResult,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("scoring_view_result_btn"),
                    ) {
                        Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "View match summary & share",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            else -> {
                // 3-Tab Strip: SCORE | OVERS | SQUADS
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        ScoringTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedTab = tab }
                                    .minimumInteractiveComponentSize()
                                    .testTag(tab.tag),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(tab.labelRes).uppercase(),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp,
                                        ),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        ),
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                        ScoringTab.SCORE -> {
                            ScoringScoreTab(
                                state = state,
                                battingTeamEntity = battingTeamEntity,
                                keypadEnabled = keypadEnabled,
                                canUndo = inn.allBallHistory.isNotEmpty() && !isLockedByOtherSession,
                                currentBowlerReachedMax = currentBowlerReachedMax,
                                maxOversLimit = maxOversLimit,
                                isLockedByOtherSession = isLockedByOtherSession,
                                onSelectStriker = {
                                    targetBatterIsStriker = true
                                    showBatterSheet = true
                                },
                                onSelectNonStriker = {
                                    targetBatterIsStriker = false
                                    showBatterSheet = true
                                },
                                onEditStriker = {
                                    if (inn.strikerName.isNotBlank()) {
                                        val mp = resolveMatchPlayer(battingMatchPlayers, inn.strikerMatchPlayerId, inn.strikerName)
                                        if (mp != null) {
                                            editingMatchPlayerRole = mp to PlayerReplaceRole.STRIKER
                                        } else {
                                            editingPlayerName = inn.strikerName
                                        }
                                    }
                                },
                                onEditNonStriker = {
                                    if (inn.nonStrikerName.isNotBlank()) {
                                        val mp = resolveMatchPlayer(battingMatchPlayers, inn.nonStrikerMatchPlayerId, inn.nonStrikerName)
                                        if (mp != null) {
                                            editingMatchPlayerRole = mp to PlayerReplaceRole.NON_STRIKER
                                        } else {
                                            editingPlayerName = inn.nonStrikerName
                                        }
                                    }
                                },
                                onSelectBowler = { showBowlerSheet = true },
                                onEditBowler = {
                                    if (inn.currentBowlerName.isNotBlank()) {
                                        val mp = resolveMatchPlayer(bowlingMatchPlayers, inn.currentBowlerMatchPlayerId, inn.currentBowlerName)
                                        if (mp != null) {
                                            editingMatchPlayerRole = mp to PlayerReplaceRole.BOWLER
                                        } else {
                                            editingPlayerName = inn.currentBowlerName
                                        }
                                    } else {
                                        showBowlerSheet = true
                                    }
                                },
                                onOpenOversTab = { selectedTab = ScoringTab.OVERS },
                                onResumeMatch = { scope.launch { onUpdateStatus(MatchStatus.LIVE) } },
                                onRecordRun = { run ->
                                    scope.launch {
                                        submitDelivery(
                                            runsOffBat = run,
                                            extraType = ExtraType.NONE,
                                            extraRuns = 0,
                                        )
                                    }
                                },
                                onOpenWicket = { showWicketSheet = true },
                                onOpenMoreActions = { showExtrasMenuSheet = true },
                                onOpenWide = { extraSheetType = ExtraType.WIDE },
                                onOpenNoBall = { extraSheetType = ExtraType.NO_BALL },
                                onSwapStrike = { scope.launch { onSwapStrike() } },
                                onUndo = { scope.launch { onUndo() } },
                            )
                        }

                        ScoringTab.OVERS -> {
                            ScoringOversTab(
                                state = state,
                                isLockedByOtherSession = isLockedByOtherSession,
                                onUndoLastDelivery = { scope.launch { onUndo() } },
                            )
                        }

                        ScoringTab.SQUADS -> {
                            ScoringSquadsTab(
                                state = state,
                                matchPlayers = matchPlayers,
                                playerProfiles = playerProfiles,
                                bowlerEligibility = bowlerEligibility,
                                onAssignStriker = { name, mpId ->
                                    scope.launch {
                                        submitParticipants(
                                            inningsNumber = inn.inningsNumber,
                                            striker = name,
                                            strikerId = mpId,
                                            nonStriker = null,
                                            nonStrikerId = null,
                                            bowler = null,
                                            bowlerId = null,
                                            addPlayerToTeam = null,
                                            newPlayerName = null,
                                        )
                                    }
                                },
                                onAssignNonStriker = { name, mpId ->
                                    scope.launch {
                                        submitParticipants(
                                            inningsNumber = inn.inningsNumber,
                                            striker = null,
                                            strikerId = null,
                                            nonStriker = name,
                                            nonStrikerId = mpId,
                                            bowler = null,
                                            bowlerId = null,
                                            addPlayerToTeam = null,
                                            newPlayerName = null,
                                        )
                                    }
                                },
                                onAssignBowler = { name, mpId ->
                                    scope.launch {
                                        submitParticipants(
                                            inningsNumber = inn.inningsNumber,
                                            striker = null,
                                            strikerId = null,
                                            nonStriker = null,
                                            nonStrikerId = null,
                                            bowler = name,
                                            bowlerId = mpId,
                                            addPlayerToTeam = null,
                                            newPlayerName = null,
                                        )
                                    }
                                },
                                onEditPlayerIdentity = { mp, fallbackName, role ->
                                    if (mp != null) {
                                        editingMatchPlayerRole = mp to role
                                    } else {
                                        editingPlayerName = fallbackName
                                    }
                                },
                                onAddNewPlayer = { teamName, playerName, assignRole ->
                                    scope.launch {
                                        submitParticipants(
                                            inningsNumber = inn.inningsNumber,
                                            striker = if (assignRole == PlayerReplaceRole.STRIKER) playerName else null,
                                            strikerId = null,
                                            nonStriker = if (assignRole == PlayerReplaceRole.NON_STRIKER) playerName else null,
                                            nonStrikerId = null,
                                            bowler = if (assignRole == PlayerReplaceRole.BOWLER) playerName else null,
                                            bowlerId = null,
                                            addPlayerToTeam = teamName,
                                            newPlayerName = playerName,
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

    if (showWicketSheet) {
        WicketBottomSheet(
            striker = inn.strikerName,
            nonStriker = inn.nonStrikerName,
            battingSquad = battingSquad,
            bowlingSquad = bowlingSquad,
            alreadyOutNames = inn.batters.filter { it.isOut }.map { it.name }.toSet(),
            isFreeHit = inn.isFreeHitNext,
            strikerMatchPlayerId = inn.strikerMatchPlayerId,
            nonStrikerMatchPlayerId = inn.nonStrikerMatchPlayerId,
            battingParticipants = battingMatchPlayers,
            bowlingParticipants = bowlingMatchPlayers,
            alreadyOutMatchPlayerIds = inn.batters.filter { it.isOut }.mapNotNull { it.matchPlayerId }.toSet(),
            onDismiss = { showWicketSheet = false },
            onConfirmWicket = { kind, dismissedName, fielder, runsCompleted, nextBatter ->
                showWicketSheet = false
                scope.launch {
                    val newStriker = if (dismissedName == inn.strikerName) nextBatter else null
                    val newNonStriker = if (dismissedName == inn.nonStrikerName) nextBatter else null
                    submitDelivery(
                        runsOffBat = runsCompleted,
                        extraType = ExtraType.NONE,
                        extraRuns = 0,
                        wicketKind = kind,
                        dismissedBatter = dismissedName,
                        fielder = fielder.ifBlank { null },
                        manualStrikerAfter = newStriker?.takeIf { it.isNotBlank() },
                        manualNonStrikerAfter = newNonStriker?.takeIf { it.isNotBlank() },
                    )
                }
            },
            onConfirmWicketWithIds = { kind, dismissedName, dismissedId, fielder, fielderId, runsCompleted, nextBatter, nextBatterId ->
                showWicketSheet = false
                scope.launch {
                    val dismissedWasStriker = if (!dismissedId.isNullOrBlank() && !inn.strikerMatchPlayerId.isNullOrBlank()) {
                        dismissedId == inn.strikerMatchPlayerId
                    } else {
                        dismissedName == inn.strikerName
                    }
                    val newStriker = if (dismissedWasStriker) nextBatter else null
                    val newStrikerId = if (dismissedWasStriker) nextBatterId else null
                    val newNonStriker = if (!dismissedWasStriker) nextBatter else null
                    val newNonStrikerId = if (!dismissedWasStriker) nextBatterId else null
                    submitDelivery(
                        runsOffBat = runsCompleted,
                        extraType = ExtraType.NONE,
                        extraRuns = 0,
                        wicketKind = kind,
                        dismissedBatter = dismissedName,
                        dismissedMatchPlayerId = dismissedId,
                        fielder = fielder.ifBlank { null },
                        fielderMatchPlayerId = fielderId,
                        manualStrikerAfter = newStriker?.takeIf { it.isNotBlank() },
                        manualStrikerAfterMatchPlayerId = newStrikerId,
                        manualNonStrikerAfter = newNonStriker?.takeIf { it.isNotBlank() },
                        manualNonStrikerAfterMatchPlayerId = newNonStrikerId,
                    )
                }
            },
        )
    }

    if (showExtrasMenuSheet) {
        ExtrasMenuBottomSheet(
            onDismiss = { showExtrasMenuSheet = false },
            onSelectExtra = { type ->
                showExtrasMenuSheet = false
                extraSheetType = type
            },
            onRecordFiveRuns = {
                showExtrasMenuSheet = false
                scope.launch {
                    submitDelivery(
                        runsOffBat = 5,
                        extraType = ExtraType.NONE,
                        extraRuns = 0,
                    )
                }
            },
            onRecordPenaltyRuns = {
                showExtrasMenuSheet = false
                scope.launch {
                    submitDelivery(
                        runsOffBat = 0,
                        extraType = ExtraType.PENALTY,
                        extraRuns = 5,
                    )
                }
            },
            onOpenRetired = {
                showExtrasMenuSheet = false
                showWicketSheet = true
            },
            oversLabel = inn.oversFormatted,
            enabled = keypadEnabled,
        )
    }

    if (extraSheetType != null) {
        ExtrasBottomSheet(
            extraType = extraSheetType!!,
            defaultWideRuns = state.setup.rules.wideRuns,
            defaultNoBallRuns = state.setup.rules.noBallRuns,
            onDismiss = { extraSheetType = null },
            onConfirmExtra = { type, batRuns, extraRuns ->
                extraSheetType = null
                scope.launch {
                    submitDelivery(
                        runsOffBat = batRuns,
                        extraType = type,
                        extraRuns = extraRuns,
                    )
                }
            },
        )
    }

    if (showBatterSheet) {
        val outMpIds = inn.batters.filter { it.isOut }.mapNotNull { it.matchPlayerId }.toSet()
        val availableParticipants = if (battingMatchPlayers.isNotEmpty()) {
            battingMatchPlayers.filter { mp ->
                val isCrease = if (!inn.strikerMatchPlayerId.isNullOrBlank() || !inn.nonStrikerMatchPlayerId.isNullOrBlank()) {
                    mp.id == inn.strikerMatchPlayerId || mp.id == inn.nonStrikerMatchPlayerId
                } else {
                    mp.displayName == inn.strikerName || mp.displayName == inn.nonStrikerName
                }
                val isOut = if (outMpIds.isNotEmpty()) {
                    mp.id in outMpIds
                } else {
                    inn.batters.any { it.name == mp.displayName && it.isOut }
                }
                mp.displayName.isNotBlank() && !isCrease && !isOut
            }
        } else {
            emptyList()
        }
        val availableBatters = if (availableParticipants.isNotEmpty()) {
            availableParticipants.map { it.displayName }
        } else {
            battingSquad.filter { p ->
                p.isNotBlank() && inn.batters.none { it.name == p && it.isOut } && p != inn.strikerName && p != inn.nonStrikerName
            }
        }
        val batterOptions = if (availableParticipants.isNotEmpty()) {
            val dupNames = availableParticipants.groupBy { it.displayName.lowercase() }
            availableParticipants.map { mp ->
                val hasDup = (dupNames[mp.displayName.lowercase()]?.size ?: 0) > 1
                val badge = when {
                    !mp.permanentPlayerId.isNullOrBlank() -> if (hasDup) "#${mp.squadIndex + 1} · ID" else "Linked"
                    hasDup -> "Slot #${mp.squadIndex + 1}"
                    else -> null
                }
                CricHubPlayerOption(name = mp.displayName, badgeText = badge, id = mp.id)
            }
        } else {
            emptyList()
        }
        PlayerSelectBottomSheet(
            title = if (targetBatterIsStriker) "Select Striker" else "Select Non-Striker",
            sectionSubtitle = "Select from ${inn.battingTeamName}",
            squad = availableBatters,
            currentSelected = if (targetBatterIsStriker) inn.strikerName else inn.nonStrikerName,
            currentSelectedId = if (targetBatterIsStriker) inn.strikerMatchPlayerId else inn.nonStrikerMatchPlayerId,
            previousPlayerLabel = "On crease",
            guestLabel = "Or enter a guest batter",
            guestPlaceholder = "Batter name",
            confirmCtaLabel = "Confirm batter",
            showStrikerToggle = true,
            initialAsStriker = targetBatterIsStriker,
            useDropdownSelector = true,
            dropdownPlaceholder = if (targetBatterIsStriker) "Select striker" else "Select non-striker",
            dropdownOptions = batterOptions,
            onDismiss = { showBatterSheet = false },
            onConfirm = { chosen, asStriker ->
                showBatterSheet = false
                scope.launch {
                    submitParticipants(
                        inningsNumber = inn.inningsNumber,
                        striker = if (asStriker) chosen else inn.strikerName.takeIf { it.isNotBlank() },
                        strikerId = if (asStriker) null else inn.strikerMatchPlayerId,
                        nonStriker = if (!asStriker) chosen else inn.nonStrikerName.takeIf { it.isNotBlank() },
                        nonStrikerId = if (!asStriker) null else inn.nonStrikerMatchPlayerId,
                        bowler = null,
                        bowlerId = null,
                        addPlayerToTeam = inn.battingTeamName,
                        newPlayerName = chosen,
                    )
                }
            },
            onConfirmWithId = { chosen, chosenId, asStriker ->
                showBatterSheet = false
                scope.launch {
                    submitParticipants(
                        inningsNumber = inn.inningsNumber,
                        striker = if (asStriker) chosen else inn.strikerName.takeIf { it.isNotBlank() },
                        strikerId = if (asStriker) chosenId else inn.strikerMatchPlayerId,
                        nonStriker = if (!asStriker) chosen else inn.nonStrikerName.takeIf { it.isNotBlank() },
                        nonStrikerId = if (!asStriker) chosenId else inn.nonStrikerMatchPlayerId,
                        bowler = null,
                        bowlerId = null,
                        addPlayerToTeam = if (chosenId == null) inn.battingTeamName else null,
                        newPlayerName = if (chosenId == null) chosen else null,
                    )
                }
            },
        )
    }

    if (showBowlerSheet) {
        val hasFreshAlternate = bowlerEligibility.any { !it.reachedMaxOvers && !it.bowledPreviousOver }
        val dupNames = bowlerEligibility.groupBy { it.bowlerName.lowercase() }
        val bowlerOptions = bowlerEligibility.map { info ->
            val consecutiveBlocked = info.bowledPreviousOver && hasFreshAlternate
            val enabled = !info.reachedMaxOvers && !consecutiveBlocked
            val hasDup = (dupNames[info.bowlerName.lowercase()]?.size ?: 0) > 1
            val baseBadge = when {
                info.reachedMaxOvers -> "Max $maxOversLimit ov"
                info.bowledPreviousOver && consecutiveBlocked -> "Last over (${info.oversFormatted})"
                info.bowledPreviousOver -> "Last over"
                info.legalBallsBowled > 0 -> "${info.oversFormatted} ov"
                else -> null
            }
            val badge = if (hasDup && info.matchPlayerId != null) {
                val idx = bowlingMatchPlayers.firstOrNull { it.id == info.matchPlayerId }?.squadIndex
                listOfNotNull(idx?.let { "#${it + 1}" }, baseBadge).joinToString(" · ").ifBlank { null }
            } else {
                baseBadge
            }
            CricHubPlayerOption(
                name = info.bowlerName,
                badgeText = badge,
                enabled = enabled,
                id = info.matchPlayerId,
            )
        }
        val blockedNames = bowlerOptions.filter { !it.enabled }.map { it.name }.toSet()
        val blockedReason = if (maxOversLimit > 0) {
            "Max $maxOversLimit over(s) per bowler limit reached or bowled last over."
        } else {
            "Cannot bowl consecutive overs when other bowlers are available."
        }
        PlayerSelectBottomSheet(
            title = if (inn.needsNextBowler) "Next bowler" else "Change bowler",
            sectionSubtitle = "Select from ${inn.bowlingTeamName}",
            squad = bowlingSquad,
            currentSelected = inn.currentBowlerName,
            currentSelectedId = inn.currentBowlerMatchPlayerId,
            previousPlayerLabel = "Previous bowler",
            guestLabel = "Or enter a guest bowler",
            guestPlaceholder = "Bowler name",
            confirmCtaLabel = "Confirm bowler",
            showStrikerToggle = false,
            useDropdownSelector = true,
            dropdownPlaceholder = "Select bowler",
            dropdownOptions = bowlerOptions,
            blockedNames = blockedNames,
            blockedReason = blockedReason,
            onDismiss = { showBowlerSheet = false },
            onConfirm = { chosen, _ ->
                showBowlerSheet = false
                scope.launch {
                    submitParticipants(
                        inningsNumber = inn.inningsNumber,
                        striker = null,
                        strikerId = null,
                        nonStriker = null,
                        nonStrikerId = null,
                        bowler = chosen,
                        bowlerId = null,
                        addPlayerToTeam = inn.bowlingTeamName,
                        newPlayerName = chosen,
                    )
                }
            },
            onConfirmWithId = { chosen, chosenId, _ ->
                showBowlerSheet = false
                scope.launch {
                    submitParticipants(
                        inningsNumber = inn.inningsNumber,
                        striker = null,
                        strikerId = null,
                        nonStriker = null,
                        nonStrikerId = null,
                        bowler = chosen,
                        bowlerId = chosenId,
                        addPlayerToTeam = if (chosenId == null) inn.bowlingTeamName else null,
                        newPlayerName = if (chosenId == null) chosen else null,
                    )
                }
            },
        )
    }

    if (showSecondInningsSheet) {
        SecondInningsSetupSheet(
            battingTeam = inn.bowlingTeamName,
            bowlingTeam = inn.battingTeamName,
            battingSquad = bowlingSquad,
            bowlingSquad = battingSquad,
            battingParticipants = bowlingMatchPlayers,
            bowlingParticipants = battingMatchPlayers,
            onDismiss = { showSecondInningsSheet = false },
            onStart = { s, ns, b ->
                showSecondInningsSheet = false
                scope.launch {
                    submitParticipants(2, s, null, ns, null, b, null, null, null)
                }
            },
            onStartWithIds = { s, sId, ns, nsId, b, bId ->
                showSecondInningsSheet = false
                scope.launch {
                    submitParticipants(2, s, sId, ns, nsId, b, bId, null, null)
                }
            },
        )
    }

    if (showMoreSheet) {
        val bpo = state.setup.rules.ballsPerOver.coerceAtLeast(1)
        val allBowlers = state.innings1.bowlers + (state.innings2?.bowlers ?: emptyList())
        val topBowler = allBowlers.maxByOrNull { it.legalBalls }
        val minRequiredBowlerOvers = topBowler?.let {
            if (it.legalBalls <= 0) 0 else (it.legalBalls + bpo - 1) / bpo
        } ?: 0
        val topBowlerSummary = topBowler?.takeIf { it.legalBalls > 0 }?.let {
            "${it.name} (${it.oversFormatted} ov)"
        }
        MoreScoringActionsSheet(
            overs = state.setup.overs,
            playersPerTeam = state.setup.playersPerTeam,
            rules = state.setup.rules,
            matchStatus = state.status,
            visibility = visibility,
            declareAllowed = state.setup.rules.declareAllowed,
            minRequiredMaxOversPerBowler = minRequiredBowlerOvers,
            topBowlerOversSummary = topBowlerSummary,
            onDismiss = { showMoreSheet = false },
            onDeclareInnings = {
                showMoreSheet = false
                showEndInningsConfirm = true
            },
            onInterruptMatch = {
                showMoreSheet = false
                scope.launch { onUpdateStatus(MatchStatus.INTERRUPTED) }
            },
            onResumeLive = {
                showMoreSheet = false
                scope.launch { onUpdateStatus(MatchStatus.LIVE) }
            },
            onAbandonMatch = {
                showMoreSheet = false
                scope.launch { onUpdateStatus(MatchStatus.ABANDONED) }
            },
            onToggleVisibility = {
                showMoreSheet = false
                scope.launch { onToggleVisibility() }
            },
            onOpenSpectator = {
                showMoreSheet = false
                onOpenSpectator()
            },
            pendingSyncCount = pendingSyncCount,
            onTransferScoringAccess = onTransferScoringAccess?.let { cb ->
                {
                    scope.launch {
                        val res = cb()
                        res.fold(
                            onSuccess = { newLock ->
                                showMoreSheet = false
                                if (newLock.unsyncedLocalOpsCount > 0) {
                                    Toast.makeText(
                                        context,
                                        "Could not release yet — ${newLock.unsyncedLocalOpsCount} delivery updates still waiting to sync.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Scoring access released. Another authorized scorer can resume on their device.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                    onBack()
                                }
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Unable to transfer scoring access.",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )
                    }
                }
            },
            onManageSquad = {
                showMoreSheet = false
                showManageSquadSheet = true
            },
            playingConditions = state.setup.playingConditions,
            onUpdateRules = onUpdateRules?.let { cb ->
                { newRules ->
                    scope.launch {
                        cb(newRules).fold(
                            onSuccess = {
                                showMoreSheet = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.scoring_options_updated),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Unable to update match options.",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )
                    }
                }
            },
            onDeleteMatch = onDeleteMatch?.let { cb ->
                {
                    showMoreSheet = false
                    scope.launch {
                        cb()
                        Toast.makeText(
                            context,
                            context.getString(R.string.scoring_match_deleted),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
        )
    }

    if (showManageSquadSheet) {
        val squadA = CricHubJson.decodeStringList(overview.entity.teamASquadJson)
        val squadB = CricHubJson.decodeStringList(overview.entity.teamBSquadJson)
        ManageSquadBottomSheet(
            teamAName = overview.entity.teamAName,
            teamBName = overview.entity.teamBName,
            squadA = squadA.ifEmpty { battingSquad },
            squadB = squadB.ifEmpty { bowlingSquad },
            matchPlayers = matchPlayers,
            onDismiss = { showManageSquadSheet = false },
            onRenamePlayer = { oldN, newN ->
                scope.launch { onRenamePlayer(oldN, newN) }
            },
            onRenameMatchPlayer = onRenameMatchPlayer?.let { cb ->
                { mpId, newN -> scope.launch { cb(mpId, newN) } }
            },
            onLinkMatchPlayer = onLinkMatchPlayer?.let { cb ->
                { mpId, profileId -> scope.launch { cb(mpId, profileId) } }
            },
            onPromoteMatchPlayer = onPromoteMatchPlayer?.let { cb ->
                { mpId -> scope.launch { cb(mpId) } }
            },
            onSearchProfiles = onSearchProfiles,
            onUpdateMatchPlayerName = onUpdateMatchPlayerName,
            onReplaceMatchPlayer = onReplaceMatchPlayer?.let { cb ->
                { mpId, repName, teamPid, permPid ->
                    cb(mpId, repName, PlayerReplaceRole.SQUAD_SLOT, teamPid, permPid, inn.inningsNumber)
                }
            },
            onLinkMatchPlayerResult = onLinkMatchPlayerResult,
            onPromoteMatchPlayerResult = onPromoteMatchPlayerResult,
        )
    }

    if (showEndInningsConfirm) {
        EndInningsConfirmSheet(
            battingTeamName = inn.battingTeamName,
            scoreText = "${inn.totalRuns}/${inn.wickets}",
            onDismiss = { showEndInningsConfirm = false },
            onConfirmEndInnings = {
                showEndInningsConfirm = false
                scope.launch { onDeclareInnings(inn.inningsNumber) }
            },
        )
    }

    editingMatchPlayerRole?.let { (mp, role) ->
        val teamCandidates = remember(matchPlayers, mp, role, inn) {
            val sameTeam = matchPlayers.filter { it.teamName == mp.teamName && it.id != mp.id }
            when (role) {
                PlayerReplaceRole.STRIKER, PlayerReplaceRole.NON_STRIKER -> {
                    val outIds = inn.batters.filter { it.isOut }.mapNotNull { it.matchPlayerId }.toSet()
                    sameTeam.filter { cand ->
                        cand.id != inn.strikerMatchPlayerId &&
                            cand.id != inn.nonStrikerMatchPlayerId &&
                            cand.id !in outIds
                    }
                }
                else -> sameTeam
            }
        }
        PlayerIdentityActionSheet(
            player = mp,
            eligibleReplacementCandidates = teamCandidates,
            initialTab = PlayerIdentitySheetTab.EDIT_NAME,
            onDismiss = { editingMatchPlayerRole = null },
            onEditName = { newName ->
                if (onUpdateMatchPlayerName != null) {
                    onUpdateMatchPlayerName(mp.id, newName)
                } else if (onRenameMatchPlayer != null) {
                    runCatching {
                        onRenameMatchPlayer(mp.id, newName)
                        null
                    }
                } else {
                    runCatching {
                        onRenamePlayer(mp.displayName, newName)
                        null
                    }
                }
            },
            onReplacePlayer = onReplaceMatchPlayer?.let { cb ->
                { replacementName, teamPlayerId, permanentPlayerId ->
                    cb(mp.id, replacementName, role, teamPlayerId, permanentPlayerId, inn.inningsNumber)
                }
            },
            onLinkProfile = onLinkMatchPlayerResult?.let { cb ->
                { profileId -> cb(mp.id, profileId) }
            } ?: onLinkMatchPlayer?.let { cb ->
                { profileId -> runCatching { cb(mp.id, profileId) } }
            },
            onPromoteToPermanent = onPromoteMatchPlayerResult?.let { cb ->
                { cb(mp.id) }
            } ?: onPromoteMatchPlayer?.let { cb ->
                { runCatching { cb(mp.id) } }
            },
            onSearchProfiles = onSearchProfiles,
        )
    }

    if (editingPlayerName != null) {
        EditPlayerBottomSheet(
            oldName = editingPlayerName!!,
            onDismiss = { editingPlayerName = null },
            onConfirmRename = { oldName, newName ->
                scope.launch { onRenamePlayer(oldName, newName) }
            },
        )
    }
}
