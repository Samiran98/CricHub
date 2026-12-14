package com.crichub.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

internal val LIVE_MATCH_CARD_CAROUSEL_WIDTH = 304.dp

@Composable
fun LiveMatchCard(
    model: HomeLiveMatchCardModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "home_live_match_card_${model.matchId}",
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors

    val isLive = model.status == MatchStatus.LIVE && !model.isInactive
    val statusDotColor = when {
        model.isInactive -> semantic.extra
        model.status == MatchStatus.LIVE -> semantic.liveDot
        model.status == MatchStatus.INNINGS_BREAK || model.status == MatchStatus.INTERRUPTED -> semantic.gold
        model.status == MatchStatus.COMPLETED -> semantic.live
        else -> semantic.gold
    }
    val statusTextColor = if (isLive) semantic.liveDot else MaterialTheme.colorScheme.onSurfaceVariant
    val statusLabel = if (model.isInactive) {
        stringResource(R.string.match_status_inactive)
    } else {
        localizedMatchStatusName(context, model.status)
    }
    val oversCompact = stringResource(R.string.match_overs_compact, model.totalOvers)
    val ballTypeLabel = localizedBallTypeName(context, model.ballType)
    val contextLabel = model.tournamentName?.takeIf { it.isNotBlank() }
        ?: model.venue.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.match_venue_tbd)

    val actionLabel = when {
        model.status == MatchStatus.COMPLETED || model.status == MatchStatus.ABANDONED ->
            stringResource(R.string.match_action_view_scorecard)
        model.canScore -> stringResource(R.string.match_action_resume_scoring)
        else -> stringResource(R.string.explore_matches_watch_live)
    }

    val (situationText, situationColor) = when {
        model.status == MatchStatus.COMPLETED || !model.resultSummary.isNullOrBlank() ->
            (model.resultSummary?.ifBlank { null } ?: stringResource(R.string.match_completed_fallback)) to MaterialTheme.colorScheme.primary
        model.currentInningsNumber == 2 && model.targetRuns > 0 &&
            model.runsNeeded != null && model.ballsRemaining != null ->
            buildString {
                append(
                    context.getString(
                        R.string.match_target_need_runs_balls_compact,
                        model.targetRuns,
                        model.runsNeeded,
                        model.ballsRemaining,
                    )
                )
                if (!model.requiredRunRateFormatted.isNullOrBlank()) {
                    append(" · RRR ${model.requiredRunRateFormatted}")
                }
            } to semantic.liveDot
        model.currentInningsNumber == 2 && model.targetRuns > 0 ->
            stringResource(R.string.match_target_runs, model.targetRuns) to semantic.liveDot
        !model.currentRunRateFormatted.isNullOrBlank() ->
            stringResource(R.string.match_crr, model.currentRunRateFormatted) to MaterialTheme.colorScheme.onSurfaceVariant
        else ->
            stringResource(R.string.match_in_progress_short) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    CricHubCard(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 148.dp)
            .testTag(cardTestTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // Compact single meta line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = statusTextColor,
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
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = contextLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.6f, fill = false),
                )
            }

            // Two compact team score rows
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveMatchTeamScoreRow(team = model.topTeam)
                LiveMatchTeamScoreRow(team = model.bottomTeam)
            }

            // Crisp situation text
            Text(
                text = situationText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = situationColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))

            // Compact footer: venue/match info & action link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = model.venue.takeIf { it.isNotBlank() } ?: model.matchTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMatchTeamScoreRow(team: HomeLiveTeamScore) {
    val semantic = CricHubThemeTokens.colors
    val rowBg = if (team.isBatting) semantic.mintTint.copy(alpha = 0.34f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(rowBg)
            .padding(horizontal = 4.dp, vertical = 3.dp),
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
                size = 22.dp,
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.bodyMedium.copy(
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
            team.runs != null && team.overs != null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${team.runs}-${team.wickets ?: 0}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
    }
}
