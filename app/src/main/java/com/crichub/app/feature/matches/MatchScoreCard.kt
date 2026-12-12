package com.crichub.app.feature.matches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.feature.home.HomeLiveMatchCardModel
import com.crichub.app.feature.home.HomeLiveTeamScore
import com.crichub.app.feature.home.localizedBallTypeName
import com.crichub.app.feature.home.localizedMatchStatusName
import com.crichub.app.feature.shared.ExplorePublicMatchItem
import com.crichub.app.feature.shared.PersonalMatchItem
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import java.util.Locale

@Composable
fun PersonalMatchScoreCard(
    item: PersonalMatchItem,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMarkAbandoned: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val st = item.overview.scoreState
    val entity = item.overview.entity
    val status = st.status
    val inn1 = st.innings1
    val inn2 = st.innings2

    val teamAIsInn1 = inn1.battingTeamName.equals(st.setup.teamAName, ignoreCase = true)
    val hasActivity = inn1.allBallHistory.isNotEmpty() ||
        (inn2?.allBallHistory?.isNotEmpty() == true) ||
        status != MatchStatus.SCHEDULED
    val teamAScore = if (hasActivity && teamAIsInn1) {
        Triple(inn1.totalRuns, inn1.wickets, inn1.oversFormatted)
    } else if (hasActivity && inn2 != null && inn2.battingTeamName.equals(st.setup.teamAName, ignoreCase = true)) {
        Triple(inn2.totalRuns, inn2.wickets, inn2.oversFormatted)
    } else Triple(null, null, null)

    val teamBScore = if (hasActivity && !teamAIsInn1 && inn1.battingTeamName.equals(st.setup.teamBName, ignoreCase = true)) {
        Triple(inn1.totalRuns, inn1.wickets, inn1.oversFormatted)
    } else if (hasActivity && inn2 != null && inn2.battingTeamName.equals(st.setup.teamBName, ignoreCase = true)) {
        Triple(inn2.totalRuns, inn2.wickets, inn2.oversFormatted)
    } else Triple(null, null, null)

    val activeBatting = st.activeInnings.battingTeamName
    val rowA = HomeLiveTeamScore(
        name = st.setup.teamAName,
        runs = teamAScore.first,
        wickets = teamAScore.second,
        overs = teamAScore.third,
        isBatting = !item.isInactive && (status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK) &&
            activeBatting.equals(st.setup.teamAName, ignoreCase = true),
    )
    val rowB = HomeLiveTeamScore(
        name = st.setup.teamBName,
        runs = teamBScore.first,
        wickets = teamBScore.second,
        overs = teamBScore.third,
        isBatting = !item.isInactive && (status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK) &&
            activeBatting.equals(st.setup.teamBName, ignoreCase = true),
    )

    val situationText = when {
        status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED ->
            st.resultSummary?.resultText?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.match_completed_fallback)
        st.currentInningsNumber == 2 && st.targetRuns > 0 && st.runsNeeded > 0 ->
            stringResource(R.string.match_target_need_runs_balls_compact, st.targetRuns, st.runsNeeded, st.ballsRemaining)
        hasActivity && (st.activeInnings.legalBalls > 0 || st.activeInnings.totalRuns > 0) ->
            stringResource(R.string.match_crr, CricketScoringEngine.formatRate(st.activeInnings.currentRunRate))
        else -> listOf(entity.scheduledTimeLabel, st.setup.venue).filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { stringResource(R.string.match_scheduled_fallback) }
    }
    val situationExtraText = if (status != MatchStatus.COMPLETED && status != MatchStatus.ABANDONED &&
        st.currentInningsNumber == 2 && st.targetRuns > 0 && st.runsNeeded > 0 && st.ballsRemaining > 0
    ) {
        stringResource(R.string.match_rrr, CricketScoringEngine.formatRate(st.requiredRunRate))
    } else null

    val actionLabel = when {
        item.isDraft && item.canScore -> stringResource(R.string.matches_action_continue_setup)
        status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED ->
            stringResource(R.string.match_action_view_scorecard)
        status == MatchStatus.SCHEDULED && item.canScore ->
            stringResource(R.string.matches_action_start_match)
        item.canScore -> stringResource(R.string.match_action_resume_scoring)
        else -> stringResource(R.string.explore_matches_watch_live)
    }

    val statusText = when {
        item.isDraft -> stringResource(R.string.matches_filter_draft).uppercase(Locale.US)
        item.isInactive -> stringResource(R.string.match_status_inactive)
        else -> localizedMatchStatusName(context, status)
    }

    val canAbandon = onMarkAbandoned != null &&
        item.canScore &&
        !item.isDraft &&
        (status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK || status == MatchStatus.INTERRUPTED)

    MatchScoreCardLayout(
        matchId = entity.id,
        status = status,
        statusText = statusText,
        isDraft = item.isDraft,
        isInactive = item.isInactive,
        overs = st.setup.overs,
        ballTypeLabel = localizedBallTypeName(context, st.setup.ballType),
        playingConditions = st.setup.playingConditions,
        tournamentName = item.tournamentName,
        venue = st.setup.venue,
        scheduledLabel = entity.scheduledTimeLabel,
        topTeam = rowA,
        bottomTeam = rowB,
        situationText = situationText,
        situationExtraText = situationExtraText,
        actionLabel = actionLabel,
        isBookmarked = null,
        onToggleBookmark = null,
        onMarkAbandoned = if (canAbandon) onMarkAbandoned else null,
        onClick = onActionClick,
        testTagPrefix = "personal_match_card",
        modifier = modifier,
    )
}

@Composable
fun ExploreMatchScoreCard(
    item: ExplorePublicMatchItem,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val model: HomeLiveMatchCardModel = item.card
    val status = model.status

    val situationText = when {
        status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED || !model.resultSummary.isNullOrBlank() ->
            model.resultSummary?.ifBlank { null } ?: stringResource(R.string.match_completed_fallback)
        model.currentInningsNumber == 2 && model.targetRuns > 0 && model.runsNeeded != null && model.ballsRemaining != null ->
            stringResource(
                R.string.match_target_need_runs_balls_compact,
                model.targetRuns,
                model.runsNeeded,
                model.ballsRemaining,
            )
        !model.currentRunRateFormatted.isNullOrBlank() ->
            stringResource(R.string.match_crr, model.currentRunRateFormatted)
        item.scheduledTimeLabel.isNotBlank() -> item.scheduledTimeLabel
        else -> stringResource(R.string.match_scheduled_fallback)
    }
    val situationExtraText = if (status != MatchStatus.COMPLETED && status != MatchStatus.ABANDONED &&
        model.currentInningsNumber == 2 && model.targetRuns > 0 && model.runsNeeded != null &&
        model.ballsRemaining != null && !model.requiredRunRateFormatted.isNullOrBlank()
    ) {
        stringResource(R.string.match_rrr, model.requiredRunRateFormatted)
    } else null

    val actionLabel = when {
        status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED ->
            stringResource(R.string.match_action_view_scorecard)
        model.canScore && (status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK || status == MatchStatus.INTERRUPTED) ->
            stringResource(R.string.match_action_resume_scoring)
        item.isLive || item.isInactive || status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK || status == MatchStatus.INTERRUPTED || status == MatchStatus.SCHEDULED ->
            stringResource(R.string.explore_matches_watch_live)
        else -> stringResource(R.string.match_action_view_scorecard)
    }

    val statusText = if (item.isInactive) {
        stringResource(R.string.match_status_inactive)
    } else {
        localizedMatchStatusName(context, status)
    }

    MatchScoreCardLayout(
        matchId = model.matchId,
        status = status,
        statusText = statusText,
        isDraft = false,
        isInactive = item.isInactive,
        overs = model.totalOvers,
        ballTypeLabel = localizedBallTypeName(context, model.ballType),
        playingConditions = model.playingConditions,
        tournamentName = item.tournamentName,
        venue = item.venue,
        scheduledLabel = item.scheduledTimeLabel,
        topTeam = model.topTeam,
        bottomTeam = model.bottomTeam,
        situationText = situationText,
        situationExtraText = situationExtraText,
        actionLabel = actionLabel,
        isBookmarked = isBookmarked,
        onToggleBookmark = onToggleBookmark,
        onMarkAbandoned = null,
        onClick = onActionClick,
        testTagPrefix = "explore_match_card",
        modifier = modifier,
    )
}

@Composable
private fun MatchScoreCardLayout(
    matchId: String,
    status: MatchStatus,
    statusText: String,
    isDraft: Boolean,
    isInactive: Boolean,
    overs: Int,
    ballTypeLabel: String,
    playingConditions: PlayingConditions,
    tournamentName: String?,
    venue: String,
    scheduledLabel: String,
    topTeam: HomeLiveTeamScore,
    bottomTeam: HomeLiveTeamScore,
    situationText: String,
    situationExtraText: String?,
    actionLabel: String,
    isBookmarked: Boolean?,
    onToggleBookmark: (() -> Unit)?,
    onMarkAbandoned: (() -> Unit)?,
    onClick: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAbandonDialog by remember { mutableStateOf(false) }
    val dotColor = when {
        isDraft || isInactive -> semantic.extra
        status == MatchStatus.LIVE -> semantic.liveDot
        status == MatchStatus.COMPLETED -> semantic.live
        status == MatchStatus.ABANDONED -> semantic.wicket
        else -> semantic.gold
    }
    val statusColor = when {
        status == MatchStatus.LIVE && !isDraft && !isInactive -> semantic.liveDot
        else -> MaterialTheme.colorScheme.onSurface
    }
    val oversCompact = stringResource(R.string.match_overs_compact, overs)
    val contextInfo = listOfNotNull(
        venue.takeIf { it.isNotBlank() },
        scheduledLabel.takeIf { it.isNotBlank() && it != venue },
    ).joinToString(" · ").ifBlank { stringResource(R.string.match_venue_tbd) }

    CricHubCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_$matchId"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header row: Status + format/overs + optional tournament + optional bookmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = statusColor,
                        maxLines = 1,
                    )
                    Text(
                        text = "· $oversCompact · $ballTypeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                    PlayingFormatBadge(
                        conditions = playingConditions,
                        uppercase = false,
                        compact = true,
                    )
                }
                if (isBookmarked != null && onToggleBookmark != null) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bookmark_match_$matchId"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.explore_bookmarked_cd else R.string.explore_bookmark_cd
                            ),
                            tint = if (isBookmarked) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                if (onMarkAbandoned != null) {
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("personal_match_more_$matchId"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.MoreVert,
                                contentDescription = stringResource(R.string.match_more_actions_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.match_action_mark_abandoned),
                                        color = semantic.wicket,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showAbandonDialog = true
                                },
                                modifier = Modifier.testTag("personal_match_abandon_$matchId"),
                            )
                        }
                    }
                }
            }

            if (!tournamentName.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.gold.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Trophy,
                            contentDescription = null,
                            tint = semantic.gold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "TOURNAMENT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                            ),
                            color = semantic.gold,
                        )
                        Text(
                            text = "• $tournamentName",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Score rows (consistent bannerless scoreboard rows)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactTeamScoreRow(team = topTeam)
                CompactTeamScoreRow(team = bottomTeam)
            }

            // Situation / Result summary strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = semantic.subtleSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = situationText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!situationExtraText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = situationExtraText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.65f))

            // Footer: venue/date & contextual CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Pin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = contextInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_action_$matchId"),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showAbandonDialog && onMarkAbandoned != null) {
        AlertDialog(
            onDismissRequest = { showAbandonDialog = false },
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
                    onClick = { showAbandonDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAbandonDialog = false
                        onMarkAbandoned()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_abandon_match_$matchId"),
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

@Composable
private fun CompactTeamScoreRow(team: HomeLiveTeamScore) {
    val semantic = CricHubThemeTokens.colors
    val rowBg = if (team.isBatting) semantic.mintTint.copy(alpha = 0.40f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TeamCrest(
                name = team.name,
                shortName = team.shortName,
                logoUrl = team.logoUrl,
                size = 26.dp,
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (team.isBatting) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (team.isBatting) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (team.isBatting) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        when {
            team.runs != null && team.wickets != null && team.overs != null -> {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${team.runs}/${team.wickets}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (team.isBatting) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                    Text(
                        text = "(${team.overs})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            team.runs != null && team.overs != null -> {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${team.runs}/${team.wickets ?: 0}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (team.isBatting) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                    Text(
                        text = "(${team.overs})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            else -> {
                Text(
                    text = stringResource(R.string.match_yet_to_bat),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                )
            }
        }
    }
}
