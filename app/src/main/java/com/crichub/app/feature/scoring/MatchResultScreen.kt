package com.crichub.app.feature.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.ScorecardAspect
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DeliveryBallPill
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.designsystem.PlayerIdentityActionSheet
import com.crichub.app.core.designsystem.PlayerIdentitySheetTab
import com.crichub.app.domain.scoring.BatterStat
import com.crichub.app.domain.scoring.BowlerStat
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreBigTextStyle
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun MatchResultScreen(
    overview: MatchOverview,
    onBack: () -> Unit,
    onOverridePlayerOfMatch: suspend (String) -> Unit,
    onOverridePlayerOfMatchWithIds: (suspend (name: String, matchPlayerId: String?, permanentPlayerId: String?) -> Unit)? = null,
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    onUpdateMatchPlayerName: (suspend (matchPlayerId: String, newName: String) -> Result<String?>)? = null,
    onLinkMatchPlayerResult: (suspend (matchPlayerId: String, profileId: String) -> Result<Unit>)? = null,
    onPromoteMatchPlayerResult: (suspend (matchPlayerId: String) -> Result<Unit>)? = null,
    onSearchProfiles: (suspend (String) -> List<PlayerProfile>)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    val state = overview.scoreState
    val summary = state.resultSummary
    val headlineInnings = state.innings2 ?: state.innings1

    var selectedTab by remember { mutableIntStateOf(0) }
    var showPomDialog by remember { mutableStateOf(false) }
    var editingScorecardPlayer by remember { mutableStateOf<MatchPlayerEntity?>(null) }
    var isSharing by remember { mutableStateOf(false) }

    val allDeliveries = remember(state.innings1.allBallHistory, state.innings2?.allBallHistory) {
        val list2 = state.innings2?.allBallHistory.orEmpty().reversed()
        val list1 = state.innings1.allBallHistory.reversed()
        list2 + list1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        CricHubFlowTopBar(onBack = onBack, onClose = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                CricHubEyebrowHeader(
                    eyebrow = "YOUR GROUND. YOUR GAME.",
                    title = "Match summary",
                    subtitle = state.setup.title,
                )
            }

            // Dark Forest Hero Result Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = semantic.scoreboardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                        .background(semantic.limeAccent),
                                )
                                Text(
                                    text = "COMPLETED",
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
                                name = headlineInnings.battingTeamName,
                                size = 44.dp,
                                accentColor = semantic.scoreboardBg,
                                filledBackground = semantic.mintTint,
                            )
                            Text(
                                text = headlineInnings.battingTeamName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = semantic.scoreboardText,
                            )
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${headlineInnings.totalRuns}/${headlineInnings.wickets}",
                                style = ScoreBigTextStyle.copy(fontSize = 44.sp),
                                color = semantic.scoreboardText,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "(${headlineInnings.oversFormatted} ov)",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardMuted,
                                modifier = Modifier.padding(bottom = 7.dp),
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = semantic.scoreboardText.copy(alpha = 0.14f))

                        if (state.innings2 != null) {
                            Text(
                                text = "${state.innings1.battingTeamName} ${state.innings1.totalRuns}/${state.innings1.wickets} (${state.innings1.oversFormatted}) · ${state.innings2.battingTeamName} ${state.innings2.totalRuns}/${state.innings2.wickets} (${state.innings2.oversFormatted})",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardMuted,
                            )
                        } else {
                            Text(
                                text = "CRR ${CricketScoringEngine.formatRate(state.innings1.currentRunRate)} · vs ${state.innings1.bowlingTeamName}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardMuted,
                            )
                        }

                        Text(
                            text = summary?.resultText ?: "Match Finished",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = semantic.limeAccent,
                        )
                    }
                }
            }

            // 3 Chip Tabs: Overview | Scorecard | Ball by ball
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Overview", "Scorecard", "Ball by ball").forEachIndexed { idx, label ->
                        CricHubChipTab(
                            label = label,
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // Player of the Match Card
                    item {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.Trophy,
                                            contentDescription = null,
                                            tint = semantic.gold,
                                        )
                                        Text(
                                            text = stringResource(R.string.player_of_match),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                    TextButton(
                                        onClick = { showPomDialog = true },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(CricHubIcons.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Override")
                                    }
                                }

                                Text(
                                    text = state.activePlayerOfMatch ?: "Not awarded",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                summary?.recommendedPlayerOfMatch?.let { rec ->
                                    Text(
                                        text = "${rec.teamName}: ${rec.summary} · ${rec.points} MVP pts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // WhatsApp Scorecard Sharing (Square & Portrait)
                    item {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.share_whatsapp_card),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Generate an offline-ready match card image for WhatsApp groups.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Button(
                                        onClick = {
                                            if (isSharing) return@Button
                                            isSharing = true
                                            scope.launch {
                                                try {
                                                    val uri = CardShareManager.renderAndShareMatchScorecard(context, state, ScorecardAspect.SQUARE)
                                                    CardShareManager.launchImageShare(
                                                        context,
                                                        uri,
                                                        "${state.setup.title}: ${summary?.resultText ?: ""}",
                                                        preferWhatsApp = true,
                                                    )
                                                } finally {
                                                    isSharing = false
                                                }
                                            }
                                        },
                                        enabled = !isSharing,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("share_square_card_btn"),
                                    ) {
                                        Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Square (1:1)")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (isSharing) return@OutlinedButton
                                            isSharing = true
                                            scope.launch {
                                                try {
                                                    val uri = CardShareManager.renderAndShareMatchScorecard(context, state, ScorecardAspect.PORTRAIT)
                                                    CardShareManager.launchImageShare(
                                                        context,
                                                        uri,
                                                        "${state.setup.title}: ${summary?.resultText ?: ""}",
                                                        preferWhatsApp = false,
                                                    )
                                                } finally {
                                                    isSharing = false
                                                }
                                            }
                                        },
                                        enabled = !isSharing,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("share_portrait_card_btn"),
                                    ) {
                                        Text("Portrait story")
                                    }
                                }
                            }
                        }
                    }

                    // Match Details Card
                    item {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Match details",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "${state.setup.matchType.displayName} · ${playingFormatDisplayName(context, state.setup.playingConditions)} · ${state.setup.overs} overs · ${state.setup.ballType.displayName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val condSummary = playingFormatConditionsSummary(context, state.setup.playingConditions)
                                if (condSummary.isNotBlank()) {
                                    Text(
                                        text = condSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (state.setup.venue.isNotBlank()) {
                                    Text(
                                        text = "Ground: ${state.setup.venue}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (state.setup.tossWinner.isNotBlank()) {
                                    Text(
                                        text = "Toss: ${state.setup.tossWinner} chose to ${state.setup.tossDecision.lowercase()}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val resolveScorecardPlayer: (String?, String, String) -> MatchPlayerEntity? = { mpId, name, teamName ->
                        if (!mpId.isNullOrBlank()) matchPlayers.firstOrNull { it.id == mpId }
                        else matchPlayers.firstOrNull { it.teamName == teamName && it.displayName == name }
                            ?: matchPlayers.firstOrNull { it.displayName == name }
                    }
                    item {
                        InningsScorecardCard(
                            innings = state.innings1,
                            onBatterClick = if (onUpdateMatchPlayerName != null) { b ->
                                editingScorecardPlayer = resolveScorecardPlayer(b.matchPlayerId, b.name, state.innings1.battingTeamName)
                            } else null,
                            onBowlerClick = if (onUpdateMatchPlayerName != null) { bw ->
                                editingScorecardPlayer = resolveScorecardPlayer(bw.matchPlayerId, bw.name, state.innings1.bowlingTeamName)
                            } else null,
                        )
                    }
                    state.innings2?.let { inn2 ->
                        item {
                            InningsScorecardCard(
                                innings = inn2,
                                onBatterClick = if (onUpdateMatchPlayerName != null) { b ->
                                    editingScorecardPlayer = resolveScorecardPlayer(b.matchPlayerId, b.name, inn2.battingTeamName)
                                } else null,
                                onBowlerClick = if (onUpdateMatchPlayerName != null) { bw ->
                                    editingScorecardPlayer = resolveScorecardPlayer(bw.matchPlayerId, bw.name, inn2.bowlingTeamName)
                                } else null,
                            )
                        }
                    }
                }

                2 -> {
                    if (allDeliveries.isEmpty()) {
                        item {
                            CricHubCard {
                                Text(
                                    text = "No deliveries recorded for this match.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    } else {
                        item {
                            CricHubCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Delivery log",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        allDeliveries.take(18).forEach { b ->
                                            DeliveryBallPill(
                                                label = b.shortBadge,
                                                isWicket = b.isWicket,
                                                isFour = b.isFour,
                                                isSix = b.isSix,
                                                isExtra = b.isExtra,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(allDeliveries, key = { it.deliveryId }) { b ->
                            CricHubCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    DeliveryBallPill(
                                        label = b.shortBadge,
                                        isWicket = b.isWicket,
                                        isFour = b.isFour,
                                        isSix = b.isSix,
                                        isExtra = b.isExtra,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Over ${b.ballInOverLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = b.commentary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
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

    if (showPomDialog) {
        var customName by remember { mutableStateOf(state.activePlayerOfMatch ?: "") }
        var selectedMpId by remember { mutableStateOf(state.activePlayerOfMatchId) }
        var selectedPermId by remember { mutableStateOf(state.activePlayerOfMatchPermanentId) }
        AlertDialog(
            onDismissRequest = { showPomDialog = false },
            title = { Text("Select Player of the Match") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary?.topCandidates?.forEach { cand ->
                            OutlinedButton(
                                onClick = {
                                    customName = cand.playerName
                                    selectedMpId = cand.matchPlayerId
                                    selectedPermId = cand.permanentPlayerId
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("${cand.playerName} (${cand.summary})")
                            }
                        }
                        CricHubOutlinedTextField(
                            value = customName,
                            onValueChange = {
                                customName = it
                                selectedMpId = null
                                selectedPermId = null
                            },
                            label = { Text("Player name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPomDialog = false
                        val clean = customName.trim()
                        if (clean.isNotBlank()) {
                            scope.launch {
                                if (onOverridePlayerOfMatchWithIds != null) {
                                    onOverridePlayerOfMatchWithIds(clean, selectedMpId, selectedPermId)
                                } else {
                                    onOverridePlayerOfMatch(clean)
                                }
                            }
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPomDialog = false }) { Text("Cancel") }
            },
        )
    }

    editingScorecardPlayer?.let { targetMp ->
        val editCb = onUpdateMatchPlayerName
        if (editCb != null) {
            PlayerIdentityActionSheet(
                player = targetMp,
                initialTab = PlayerIdentitySheetTab.EDIT_NAME,
                onDismiss = { editingScorecardPlayer = null },
                onEditName = { newName -> editCb(targetMp.id, newName) },
                onLinkProfile = onLinkMatchPlayerResult?.let { cb ->
                    { profileId -> cb(targetMp.id, profileId) }
                },
                onPromoteToPermanent = onPromoteMatchPlayerResult?.let { cb ->
                    { cb(targetMp.id) }
                },
                onSearchProfiles = onSearchProfiles,
            )
        }
    }
}

@Composable
fun InningsScorecardCard(
    innings: InningsScoreState,
    onBatterClick: ((BatterStat) -> Unit)? = null,
    onBowlerClick: ((BowlerStat) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = innings.battingTeamName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${innings.totalRuns}/${innings.wickets} (${innings.oversFormatted} ov)",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

            // Batting table header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Batter", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                Text("B", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                Text("4s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                Text("6s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                Text("SR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
            }

            innings.batters.forEach { b ->
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (onBatterClick != null) {
                                Modifier.clickable { onBatterClick(b) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!b.isOut) "${b.name} *" else b.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = b.outStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text("${b.runs}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                    Text("${b.ballsFaced}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                    Text("${b.fours}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    Text("${b.sixes}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    Text("${b.strikeRate.toInt()}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                }
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Extras: ${innings.extras.total} (wd ${innings.extras.wides}, nb ${innings.extras.noBalls}, b ${innings.extras.byes}, lb ${innings.extras.legByes})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (innings.fallOfWickets.isNotEmpty()) {
                    Text(
                        text = "FoW: " + innings.fallOfWickets.joinToString(", ") { "${it.scoreAtFall}-${it.wicketNumber} (${it.batterName}, ${it.oversAtFall})" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (innings.bowlers.isNotEmpty()) {
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Bowler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("O", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Text("M", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                    Text("W", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                    Text("Eco", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                }
                innings.bowlers.forEach { bw ->
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (onBowlerClick != null) {
                                    Modifier.clickable { onBowlerClick(bw) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = bw.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(bw.oversFormatted, style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                        Text("${bw.maidens}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                        Text("${bw.runsConceded}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                        Text("${bw.wickets}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                        Text(CricketScoringEngine.formatRate(bw.economy), style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                    }
                }
            }
        }
    }
}

