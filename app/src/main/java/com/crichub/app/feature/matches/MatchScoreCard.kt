package com.crichub.app.feature.matches

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.feature.home.HomeLiveMatchCardModel
import com.crichub.app.feature.home.HomeLiveTeamScore
import com.crichub.app.feature.home.localizedBallTypeName
import com.crichub.app.feature.home.localizedMatchStatusName
import com.crichub.app.feature.shared.ExplorePublicMatchItem
import com.crichub.app.feature.shared.PersonalMatchItem
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import java.util.Locale

internal data class GroupedMatchSection<T>(
    val groupKey: String,
    val tournamentId: String?,
    val headerTitle: String,
    val isTournamentGroup: Boolean,
    val items: List<T>,
)

internal fun <T> groupMatchesByTournament(
    items: List<T>,
    tournamentIdSelector: (T) -> String?,
    tournamentNameSelector: (T) -> String?,
    fallbackGroupLabel: String,
): List<GroupedMatchSection<T>> {
    if (items.isEmpty()) return emptyList()
    val grouped = linkedMapOf<String, MutableList<T>>()
    val metaByKey = mutableMapOf<String, Pair<String?, String>>()
    val standalone = mutableListOf<T>()

    for (item in items) {
        val tId = tournamentIdSelector(item)?.takeIf { it.isNotBlank() }
        val tName = tournamentNameSelector(item)?.takeIf { it.isNotBlank() }
        if (tId != null || tName != null) {
            val key = tId ?: "name:${tName!!.lowercase(Locale.US)}"
            grouped.getOrPut(key) { mutableListOf() }.add(item)
            metaByKey.putIfAbsent(key, tId to (tName ?: fallbackGroupLabel))
        } else {
            standalone.add(item)
        }
    }

    val sections = grouped.map { (key, list) ->
        val (tId, title) = metaByKey.getValue(key)
        GroupedMatchSection(
            groupKey = key,
            tournamentId = tId,
            headerTitle = title,
            isTournamentGroup = true,
            items = list,
        )
    }.toMutableList()

    if (standalone.isNotEmpty()) {
        sections.add(
            GroupedMatchSection(
                groupKey = "other",
                tournamentId = null,
                headerTitle = fallbackGroupLabel,
                isTournamentGroup = false,
                items = standalone,
            )
        )
    }
    return sections
}

@Composable
internal fun TournamentMatchGroupHeader(
    title: String,
    matchCount: Int,
    onClick: (() -> Unit)? = null,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(semantic.mintTint.copy(alpha = 0.65f))
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(onClick = onClick)
                        .minimumInteractiveComponentSize()
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (matchCount > 1) {
                Text(
                    text = "$matchCount",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = CricHubIcons.ChevronRight,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun PersonalMatchScoreCard(
    item: PersonalMatchItem,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMarkAbandoned: (() -> Unit)? = null,
    flatInGroup: Boolean = false,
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
        tournamentName = if (flatInGroup) null else item.tournamentName,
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
        flatInGroup = flatInGroup,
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
    flatInGroup: Boolean = false,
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
        tournamentName = if (flatInGroup) null else item.tournamentName,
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
        flatInGroup = flatInGroup,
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
    flatInGroup: Boolean,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAbandonDialog by remember { mutableStateOf(false) }

    val (pillBg, pillFg, dotColor) = when {
        status == MatchStatus.LIVE && !isDraft && !isInactive -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFFDC2626))
        status == MatchStatus.INNINGS_BREAK || status == MatchStatus.INTERRUPTED -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFD97706))
        status == MatchStatus.COMPLETED -> Triple(Color(0xFFDCFCE7), Color(0xFF16A34A), Color(0xFF16A34A))
        isInactive || isDraft -> Triple(semantic.subtleSurface, semantic.extra, semantic.extra)
        else -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFD97706))
    }

    val situationColor = when {
        status == MatchStatus.COMPLETED -> MaterialTheme.colorScheme.primary
        status == MatchStatus.LIVE && !isDraft && !isInactive -> semantic.liveDot
        status == MatchStatus.ABANDONED -> semantic.wicket
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val oversCompact = stringResource(R.string.match_overs_compact, overs)
    val contextMeta = listOfNotNull(
        oversCompact,
        ballTypeLabel.takeIf { it.isNotBlank() },
        tournamentName?.takeIf { it.isNotBlank() },
        venue.takeIf { it.isNotBlank() && !it.contains("Ground TBD", ignoreCase = true) },
    ).joinToString(" · ")

    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Line 1: Status Pill (Left) & Scheduled/Innings Info + bookmark/more icon (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = pillBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.4.sp,
                            ),
                            color = pillFg,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (scheduledLabel.isNotBlank() && scheduledLabel != venue) {
                        Text(
                            text = scheduledLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (isBookmarked != null && onToggleBookmark != null) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("bookmark_match_$matchId"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                contentDescription = stringResource(
                                    if (isBookmarked) R.string.explore_bookmarked_cd else R.string.explore_bookmark_cd
                                ),
                                tint = if (isBookmarked) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    if (onMarkAbandoned != null) {
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("personal_match_more_$matchId"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.MoreVert,
                                    contentDescription = stringResource(R.string.match_more_actions_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp),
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
            }

            // Line 2: Sub-row metadata (6 overs · Hard Tennis · ...)
            if (contextMeta.isNotBlank()) {
                Text(
                    text = contextMeta,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.55f))

            // Lines 3 & 4: Team score rows
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                CompactTeamScoreRow(team = topTeam)
                CompactTeamScoreRow(team = bottomTeam)
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.55f))

            // Line 5: Situation text (Left) & Action link with chevron (Right)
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
                    Text(
                        text = situationText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        ),
                        color = situationColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!situationExtraText.isNullOrBlank()) {
                        Text(
                            text = situationExtraText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clickable(onClick = onClick)
                        .testTag("${testTagPrefix}_action_$matchId"),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }

    if (flatInGroup) {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.surface,
            modifier = modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_$matchId"),
        ) {
            body()
        }
    } else {
        CricHubCard(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_$matchId"),
        ) {
            body()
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TeamCrest(
                name = team.name,
                shortName = team.shortName,
                logoUrl = team.logoUrl,
                size = 28.dp,
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (team.isBatting) FontWeight.Bold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (team.runs != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${team.runs}/${team.wickets ?: 0}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!team.overs.isNullOrBlank()) {
                    Text(
                        text = "(${team.overs})",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = "Yet to bat",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
