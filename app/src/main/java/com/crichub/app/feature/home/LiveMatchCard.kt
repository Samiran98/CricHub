package com.crichub.app.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

internal val LIVE_MATCH_CARD_CAROUSEL_WIDTH = 316.dp
private const val LIVE_MATCH_CARD_BASE_HEIGHT_DP = 236f

@Composable
fun LiveMatchCard(
    model: HomeLiveMatchCardModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "home_live_match_card_${model.matchId}",
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.40f)
    val fixedCardHeight = (LIVE_MATCH_CARD_BASE_HEIGHT_DP * fontScale).dp

    val isLive = model.status == MatchStatus.LIVE && !model.isInactive
    val statusDotColor = when {
        model.isInactive -> semantic.extra
        model.status == MatchStatus.LIVE -> semantic.liveDot
        model.status == MatchStatus.INNINGS_BREAK || model.status == MatchStatus.INTERRUPTED -> semantic.gold
        model.status == MatchStatus.COMPLETED -> semantic.live
        else -> semantic.gold
    }
    val statusTextColor = if (isLive) semantic.liveDot else MaterialTheme.colorScheme.onSurface
    val statusLabel = if (model.isInactive) {
        stringResource(R.string.match_status_inactive)
    } else {
        localizedMatchStatusName(context, model.status)
    }
    val inningsLabel = if (model.currentInningsNumber == 2) {
        stringResource(R.string.match_innings_second)
    } else {
        stringResource(R.string.match_innings_first)
    }
    val oversCompact = stringResource(R.string.match_overs_compact, model.totalOvers)
    val contextLabel = model.venue.takeIf { it.isNotBlank() }
        ?: model.tournamentName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.match_venue_tbd)
    val ballTypeLabel = localizedBallTypeName(context, model.ballType)

    val actionLabel = when {
        model.status == MatchStatus.COMPLETED || model.status == MatchStatus.ABANDONED ->
            stringResource(R.string.match_action_view_scorecard)
        model.canScore -> stringResource(R.string.match_action_resume_scoring)
        else -> stringResource(R.string.explore_matches_watch_live)
    }

    CricHubCard(
        onClick = onClick,
        modifier = modifier
            .height(fixedCardHeight)
            .testTag(cardTestTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Header: Top Row (LIVE indicator + overs/innings) & Format Row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Top row: LIVE indicator & total overs/innings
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
                                .background(statusDotColor),
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = statusTextColor,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = "$oversCompact · $inningsLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                // Compact match format information & ball type
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (model.playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                        PlayingFormatBadge(
                            conditions = model.playingConditions,
                            uppercase = false,
                            compact = true,
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                        ) {
                            Text(
                                text = ballTypeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (model.playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                        Text(
                            text = ballTypeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

            // Two team score rows
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveMatchTeamScoreRow(team = model.topTeam)
                LiveMatchTeamScoreRow(team = model.bottomTeam)
            }

            // Match situation container
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = semantic.subtleSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                when {
                    model.status == MatchStatus.COMPLETED || !model.resultSummary.isNullOrBlank() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                text = model.resultSummary?.ifBlank { null }
                                    ?: stringResource(R.string.match_completed_fallback),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    model.currentInningsNumber == 2 && model.targetRuns > 0 &&
                        model.runsNeeded != null && model.ballsRemaining != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.match_target_need_runs_balls_compact,
                                    model.targetRuns,
                                    model.runsNeeded,
                                    model.ballsRemaining,
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (!model.requiredRunRateFormatted.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.match_rrr, model.requiredRunRateFormatted),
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
                    model.currentInningsNumber == 2 && model.targetRuns > 0 -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.match_target_runs, model.targetRuns),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!model.currentRunRateFormatted.isNullOrBlank()) {
                                Text(
                                    text = stringResource(R.string.match_crr, model.currentRunRateFormatted),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    model.currentRunRateFormatted != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.match_current_run_rate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Text(
                                text = model.currentRunRateFormatted,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.match_in_progress_short),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

            // Footer: Ground name & Action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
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
                        text = contextLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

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
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.40f)
    val rowBg = if (team.isBatting) semantic.mintTint.copy(alpha = 0.40f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height((34f * fontScale).dp)
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp),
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
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 1.dp),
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
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 1.dp),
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
