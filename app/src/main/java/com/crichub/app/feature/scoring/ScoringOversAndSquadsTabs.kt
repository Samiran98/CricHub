package com.crichub.app.feature.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.ProfileAvatar
import com.crichub.app.core.sync.PlayerReplaceRole
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.feature.spectator.SpectatorBallChip
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
internal fun ScoringOversTab(
    state: MatchScoreState,
    isLockedByOtherSession: Boolean,
    onUndoLastDelivery: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    var selectedInnings by remember(state.setup.matchId, state.currentInningsNumber) {
        mutableIntStateOf(if (state.innings2 != null && state.currentInningsNumber == 2) 2 else 1)
    }
    val expandedOvers = remember(state.setup.matchId, selectedInnings) { mutableStateMapOf<Int, Boolean>() }

    val inningsToShow = if (selectedInnings == 2 && state.innings2 != null) {
        state.innings2
    } else {
        state.innings1
    }

    val groupedOvers = remember(inningsToShow.allBallHistory) {
        inningsToShow.allBallHistory
            .groupBy { it.overNumber }
            .entries
            .sortedByDescending { it.key }
            .map { it.key to it.value }
    }
    val latestOverIdx = groupedOvers.firstOrNull()?.first

    val inn1Short = getSmartShortTeamName(state.innings1.battingTeamName, state.innings1.bowlingTeamName)
    val inn2Short = state.innings2?.let { getSmartShortTeamName(it.battingTeamName, it.bowlingTeamName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        if (state.innings2 != null && inn2Short != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CricHubChipTab(
                    label = "$inn1Short (${stringResource(R.string.spectator_innings_first_short)})",
                    selected = selectedInnings == 1,
                    onClick = { selectedInnings = 1 },
                    showCheckmark = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overs_innings_pill_1"),
                )
                CricHubChipTab(
                    label = "$inn2Short (${stringResource(R.string.spectator_innings_second_short)})",
                    selected = selectedInnings == 2,
                    onClick = { selectedInnings = 2 },
                    showCheckmark = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overs_innings_pill_2"),
                )
            }
        }

        // Table Header: Over & Score | Bowler & Deliveries | Runs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(semantic.mintTint)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Over & Score",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(72.dp),
            )
            Text(
                text = "Bowler & Deliveries",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            )
            Text(
                text = "Runs",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(56.dp),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

        if (groupedOvers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.spectator_no_overs_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(groupedOvers, key = { it.first }) { (overIdx, balls) ->
                    val expanded = expandedOvers[overIdx] == true
                    val chronologicalBalls = remember(balls) { balls.reversed() }
                    val overRuns = balls.sumOf { it.totalBallRuns }
                    val lastBall = chronologicalBalls.last()
                    val bowlers = balls.map { it.bowlerName }.filter { it.isNotBlank() }.distinct()
                    val bowlerText = bowlers.joinToString(" & ").ifBlank { "Bowler" }
                    val isLatestActiveOver = inningsToShow.inningsNumber == state.activeInnings.inningsNumber &&
                        overIdx == latestOverIdx &&
                        !isLockedByOtherSession &&
                        (state.status == MatchStatus.LIVE || state.status == MatchStatus.INNINGS_BREAK)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedOvers[overIdx] = !expanded }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                                .testTag("scoring_over_row_${overIdx + 1}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.width(72.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Ov ${overIdx + 1}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${lastBall.scoreAfterBall}/${lastBall.wicketsAfterBall}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = bowlerText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    chronologicalBalls.forEach { ball ->
                                        ScoringOverBallChip(ball = ball)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.width(56.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$overRuns",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = ScoreMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (overRuns == 1) "1 run" else "$overRuns runs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = if (expanded) CricHubIcons.ChevronDown else CricHubIcons.ChevronRight,
                                    contentDescription = if (expanded) "Collapse over" else "Expand over",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        if (expanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(semantic.subtleSurface)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("scoring_over_details_${overIdx + 1}"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                balls.forEach { ball ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = ball.ballInOverLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = ScoreMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.width(34.dp),
                                        )
                                        SpectatorBallChip(ball = ball, size = 24.dp, circular = false)
                                        Text(
                                            text = ball.commentary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                if (isLatestActiveOver) {
                                    OutlinedButton(
                                        onClick = onUndoLastDelivery,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, semantic.wicketBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("overs_tab_undo_btn"),
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.Undo,
                                            contentDescription = null,
                                            tint = semantic.wicket,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.scoring_overs_undo_last, lastBall.ballInOverLabel),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = semantic.wicket,
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

private data class SquadRosterDisplayItem(
    val key: String,
    val name: String,
    val roleLabel: String,
    val photoUrl: String?,
    val matchPlayer: MatchPlayerEntity?,
    val isStriker: Boolean,
    val isNonStriker: Boolean,
    val isBowler: Boolean,
    val isOut: Boolean,
    val isBowlerBlocked: Boolean,
)

@Composable
internal fun ScoringSquadsTab(
    state: MatchScoreState,
    matchPlayers: List<MatchPlayerEntity>,
    playerProfiles: List<PlayerProfile>,
    bowlerEligibility: List<com.crichub.app.domain.scoring.BowlerEligibility>,
    onAssignStriker: (name: String, matchPlayerId: String?) -> Unit,
    onAssignNonStriker: (name: String, matchPlayerId: String?) -> Unit,
    onAssignBowler: (name: String, matchPlayerId: String?) -> Unit,
    onEditPlayerIdentity: (matchPlayer: MatchPlayerEntity?, fallbackName: String, role: PlayerReplaceRole) -> Unit,
    onAddNewPlayer: (teamName: String, playerName: String, assignRole: PlayerReplaceRole?) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val inn = state.activeInnings
    var selectedTeamIsBatting by remember(inn.inningsNumber) { mutableStateOf(true) }
    val selectedTeamName = if (selectedTeamIsBatting) inn.battingTeamName else inn.bowlingTeamName
    var searchQuery by remember { mutableStateOf("") }
    var pickedPlayerForAction by remember { mutableStateOf<SquadRosterDisplayItem?>(null) }
    var showAddPlayerSheet by remember { mutableStateOf(false) }

    val profileById = remember(playerProfiles) { playerProfiles.associateBy { it.id } }

    val squadNamesFallback = remember(state.setup, selectedTeamName) {
        if (selectedTeamName == state.setup.teamAName) state.setup.teamASquad else state.setup.teamBSquad
    }
    val teamMatchPlayers = remember(matchPlayers, selectedTeamName) {
        matchPlayers.filter { it.teamName == selectedTeamName }.sortedBy { it.squadIndex }
    }
    val outMatchPlayerIds = remember(inn.batters) {
        inn.batters.filter { it.isOut }.mapNotNull { it.matchPlayerId }.toSet()
    }
    val outNames = remember(inn.batters) {
        inn.batters.filter { it.isOut }.map { it.name.trim().lowercase() }.toSet()
    }
    val hasFreshAlternateBowler = remember(bowlerEligibility) {
        bowlerEligibility.any { !it.reachedMaxOvers && !it.bowledPreviousOver }
    }

    val rosterItems = remember(
        teamMatchPlayers,
        squadNamesFallback,
        selectedTeamIsBatting,
        inn,
        profileById,
        bowlerEligibility,
        hasFreshAlternateBowler,
    ) {
        fun formatRole(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank()) return ""
            return PlayerRole.entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.label
                ?: clean.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        }

        if (teamMatchPlayers.isNotEmpty()) {
            teamMatchPlayers.map { mp ->
                val profile = mp.permanentPlayerId?.let { profileById[it] }
                val roleBase = formatRole(profile?.playingRole?.name ?: mp.playingRole)
                val suffix = when {
                    mp.isCaptain && mp.isWicketKeeper -> " (c & wk)"
                    mp.isCaptain -> " (c)"
                    mp.isWicketKeeper -> " (wk)"
                    else -> ""
                }
                val isStriker = selectedTeamIsBatting && (
                    (!inn.strikerMatchPlayerId.isNullOrBlank() && mp.id == inn.strikerMatchPlayerId) ||
                        (inn.strikerMatchPlayerId.isNullOrBlank() && mp.displayName == inn.strikerName)
                    )
                val isNonStriker = selectedTeamIsBatting && !isStriker && (
                    (!inn.nonStrikerMatchPlayerId.isNullOrBlank() && mp.id == inn.nonStrikerMatchPlayerId) ||
                        (inn.nonStrikerMatchPlayerId.isNullOrBlank() && mp.displayName == inn.nonStrikerName)
                    )
                val isBowler = !selectedTeamIsBatting && (
                    (!inn.currentBowlerMatchPlayerId.isNullOrBlank() && mp.id == inn.currentBowlerMatchPlayerId) ||
                        (inn.currentBowlerMatchPlayerId.isNullOrBlank() && mp.displayName == inn.currentBowlerName)
                    )
                val isOut = selectedTeamIsBatting && (
                    mp.id in outMatchPlayerIds ||
                        (outMatchPlayerIds.isEmpty() && mp.displayName.trim().lowercase() in outNames)
                    )
                val elig = bowlerEligibility.firstOrNull {
                    (!it.matchPlayerId.isNullOrBlank() && it.matchPlayerId == mp.id) ||
                        it.bowlerName.equals(mp.displayName, ignoreCase = true)
                }
                val blocked = !selectedTeamIsBatting && elig != null &&
                    (elig.reachedMaxOvers || (elig.bowledPreviousOver && hasFreshAlternateBowler))

                SquadRosterDisplayItem(
                    key = mp.id,
                    name = "${mp.displayName}$suffix",
                    roleLabel = roleBase,
                    photoUrl = profile?.photoUrl,
                    matchPlayer = mp,
                    isStriker = isStriker,
                    isNonStriker = isNonStriker,
                    isBowler = isBowler,
                    isOut = isOut,
                    isBowlerBlocked = blocked,
                )
            }
        } else {
            squadNamesFallback.filter { it.isNotBlank() }.mapIndexed { idx, name ->
                val isStriker = selectedTeamIsBatting && name == inn.strikerName
                val isNonStriker = selectedTeamIsBatting && !isStriker && name == inn.nonStrikerName
                val isBowler = !selectedTeamIsBatting && name == inn.currentBowlerName
                val isOut = selectedTeamIsBatting && name.trim().lowercase() in outNames
                val elig = bowlerEligibility.firstOrNull { it.bowlerName.equals(name, ignoreCase = true) }
                val blocked = !selectedTeamIsBatting && elig != null &&
                    (elig.reachedMaxOvers || (elig.bowledPreviousOver && hasFreshAlternateBowler))
                SquadRosterDisplayItem(
                    key = "sq_${idx}_$name",
                    name = name,
                    roleLabel = "",
                    photoUrl = null,
                    matchPlayer = null,
                    isStriker = isStriker,
                    isNonStriker = isNonStriker,
                    isBowler = isBowler,
                    isOut = isOut,
                    isBowlerBlocked = blocked,
                )
            }
        }
    }

    val filteredItems = remember(rosterItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) rosterItems else rosterItems.filter { it.name.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        // Compact Team Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CricHubChipTab(
                label = "${inn.battingTeamName} (Bat)",
                selected = selectedTeamIsBatting,
                onClick = { selectedTeamIsBatting = true },
                showCheckmark = false,
                modifier = Modifier
                    .weight(1f)
                    .testTag("squads_batting_team_tab"),
            )
            CricHubChipTab(
                label = "${inn.bowlingTeamName} (Bowl)",
                selected = !selectedTeamIsBatting,
                onClick = { selectedTeamIsBatting = false },
                showCheckmark = false,
                modifier = Modifier
                    .weight(1f)
                    .testTag("squads_bowling_team_tab"),
            )
        }

        // Compact Search Bar
        CricHubOutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.scoring_squads_search_hint)) },
            leadingIcon = {
                Icon(
                    imageVector = CricHubIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("squads_search_input"),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Team Players (${filteredItems.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (selectedTeamIsBatting) "Tap player to set batter or edit" else "Tap player to set bowler or edit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            items(filteredItems, key = { it.key }) { item ->
                val isActive = item.isStriker || item.isNonStriker || item.isBowler
                val statusLabel = when {
                    item.isStriker -> "Striker *"
                    item.isNonStriker -> "Non-striker"
                    item.isBowler -> "Bowler"
                    item.isOut -> "Out"
                    item.isBowlerBlocked -> "Rest / Max ov"
                    else -> null
                }

                val avatarFallback = remember(item.matchPlayer, item.name) {
                    val num = item.matchPlayer?.squadIndex?.let { "#${it + 1}" }
                    num ?: (item.matchPlayer?.displayName ?: item.name)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { pickedPlayerForAction = item }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .testTag("squad_player_row_${item.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileAvatar(
                        name = avatarFallback,
                        photoUrl = item.photoUrl,
                        size = 32.dp,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = semantic.mintTint,
                        contentDescription = item.name,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.roleLabel.isNotBlank()) {
                            Text(
                                text = item.roleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (statusLabel != null) {
                        val (badgeBg, badgeTextColor, badgeBorder) = when {
                            item.isStriker || item.isNonStriker || item.isBowler -> Triple(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            )
                            item.isOut -> Triple(
                                semantic.wicket.copy(alpha = 0.12f),
                                semantic.wicket,
                                semantic.wicket.copy(alpha = 0.35f),
                            )
                            item.isBowlerBlocked -> Triple(
                                semantic.amberTint,
                                semantic.amberInk,
                                semantic.amberInk.copy(alpha = 0.4f),
                            )
                            else -> Triple(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                semantic.cardBorder,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeBg,
                            border = BorderStroke(1.dp, badgeBorder),
                            modifier = Modifier.testTag("squad_status_${item.key}"),
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeTextColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val role = when {
                                item.isStriker -> PlayerReplaceRole.STRIKER
                                item.isNonStriker -> PlayerReplaceRole.NON_STRIKER
                                item.isBowler -> PlayerReplaceRole.BOWLER
                                else -> PlayerReplaceRole.SQUAD_SLOT
                            }
                            onEditPlayerIdentity(item.matchPlayer, item.matchPlayer?.displayName ?: item.name, role)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .testTag("squad_edit_${item.key}"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Edit,
                            contentDescription = "Edit ${item.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
            }
        }

        // Compact Bottom "+ Add New Player" CTA
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OutlinedButton(
                onClick = { showAddPlayerSheet = true },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("squads_add_player_btn"),
            ) {
                Icon(
                    imageVector = CricHubIcons.Plus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.scoring_add_new_player),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    pickedPlayerForAction?.let { target ->
        SquadPlayerActionSheet(
            playerName = target.matchPlayer?.displayName ?: target.name,
            isBattingTeam = selectedTeamIsBatting,
            isOut = target.isOut,
            isStriker = target.isStriker,
            isNonStriker = target.isNonStriker,
            isBowler = target.isBowler,
            isBowlerBlocked = target.isBowlerBlocked,
            onDismiss = { pickedPlayerForAction = null },
            onSetStriker = {
                pickedPlayerForAction = null
                onAssignStriker(target.matchPlayer?.displayName ?: target.name, target.matchPlayer?.id)
            },
            onSetNonStriker = {
                pickedPlayerForAction = null
                onAssignNonStriker(target.matchPlayer?.displayName ?: target.name, target.matchPlayer?.id)
            },
            onSetBowler = {
                pickedPlayerForAction = null
                onAssignBowler(target.matchPlayer?.displayName ?: target.name, target.matchPlayer?.id)
            },
            onEditIdentity = {
                pickedPlayerForAction = null
                val role = when {
                    target.isStriker -> PlayerReplaceRole.STRIKER
                    target.isNonStriker -> PlayerReplaceRole.NON_STRIKER
                    target.isBowler -> PlayerReplaceRole.BOWLER
                    else -> PlayerReplaceRole.SQUAD_SLOT
                }
                onEditPlayerIdentity(target.matchPlayer, target.matchPlayer?.displayName ?: target.name, role)
            },
        )
    }

    if (showAddPlayerSheet) {
        val nextNumber = rosterItems.size + 1
        val defaultPlayerName = "$selectedTeamName Player $nextNumber"
        AddMatchPlayerSheet(
            teamName = selectedTeamName,
            defaultSuggestedName = defaultPlayerName,
            isBattingTeam = selectedTeamIsBatting,
            onDismiss = { showAddPlayerSheet = false },
            onConfirmAdd = { finalName, assignRole ->
                showAddPlayerSheet = false
                onAddNewPlayer(selectedTeamName, finalName, assignRole)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SquadPlayerActionSheet(
    playerName: String,
    isBattingTeam: Boolean,
    isOut: Boolean,
    isStriker: Boolean,
    isNonStriker: Boolean,
    isBowler: Boolean,
    isBowlerBlocked: Boolean,
    onDismiss: () -> Unit,
    onSetStriker: () -> Unit,
    onSetNonStriker: () -> Unit,
    onSetBowler: () -> Unit,
    onEditIdentity: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CricHubBottomSheetHeader(title = playerName, onDismiss = onDismiss)
            if (isBattingTeam && !isOut) {
                OutlinedButton(
                    onClick = onSetStriker,
                    enabled = !isStriker,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("squad_action_set_striker"),
                ) {
                    Text(if (isStriker) "Currently Striker" else "Set as Striker", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onSetNonStriker,
                    enabled = !isNonStriker,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("squad_action_set_non_striker"),
                ) {
                    Text(if (isNonStriker) "Currently Non-Striker" else "Set as Non-Striker", fontWeight = FontWeight.SemiBold)
                }
            } else if (!isBattingTeam) {
                OutlinedButton(
                    onClick = onSetBowler,
                    enabled = !isBowler && !isBowlerBlocked,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("squad_action_set_bowler"),
                ) {
                    Text(
                        when {
                            isBowler -> "Currently Bowling"
                            isBowlerBlocked -> "Bowler Unavailable (Max ov / Last over)"
                            else -> "Set as Current Bowler"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Button(
                onClick = onEditIdentity,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("squad_action_edit_identity"),
            ) {
                Text("Edit Name / Link Profile", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMatchPlayerSheet(
    teamName: String,
    defaultSuggestedName: String,
    isBattingTeam: Boolean,
    onDismiss: () -> Unit,
    onConfirmAdd: (name: String, assignRole: PlayerReplaceRole?) -> Unit,
) {
    var nameInput by remember { mutableStateOf("") }
    var assignRole by remember { mutableStateOf<PlayerReplaceRole?>(null) }
    val resolvedName = nameInput.trim().ifBlank { defaultSuggestedName }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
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
                CricHubBottomSheetHeader(
                    title = "Add player · $teamName",
                    onDismiss = onDismiss,
                )

                CricHubOutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Player Name") },
                    placeholder = { Text(defaultSuggestedName) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_player_name_input"),
                )

                Text(
                    text = "Leave blank to use default name \"$defaultSuggestedName\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CricHubChipTab(
                        label = "Squad only",
                        selected = assignRole == null,
                        onClick = { assignRole = null },
                        showCheckmark = false,
                        modifier = Modifier.weight(1f),
                    )
                    if (isBattingTeam) {
                        CricHubChipTab(
                            label = "Set Striker",
                            selected = assignRole == PlayerReplaceRole.STRIKER,
                            onClick = { assignRole = PlayerReplaceRole.STRIKER },
                            showCheckmark = false,
                            modifier = Modifier.weight(1f),
                        )
                        CricHubChipTab(
                            label = "Non-Striker",
                            selected = assignRole == PlayerReplaceRole.NON_STRIKER,
                            onClick = { assignRole = PlayerReplaceRole.NON_STRIKER },
                            showCheckmark = false,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        CricHubChipTab(
                            label = "Set Bowler",
                            selected = assignRole == PlayerReplaceRole.BOWLER,
                            onClick = { assignRole = PlayerReplaceRole.BOWLER },
                            showCheckmark = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Button(
                    onClick = { onConfirmAdd(resolvedName, assignRole) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_add_player_button"),
                ) {
                    Text("Add to $teamName", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
