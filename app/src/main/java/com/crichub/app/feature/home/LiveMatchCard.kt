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
import androidx.compose.material3.Surface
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
import java.util.Locale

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
    val isCompleted = model.status == MatchStatus.COMPLETED || model.status == MatchStatus.ABANDONED

    val statusPillText = when {
        model.isInactive -> stringResource(R.string.match_status_inactive).uppercase(Locale.US)
        model.status == MatchStatus.LIVE -> "LIVE"
        model.status == MatchStatus.INNINGS_BREAK || model.status == MatchStatus.INTERRUPTED -> "PAUSED"
        model.status == MatchStatus.COMPLETED -> "COMPLETED"
        model.status == MatchStatus.ABANDONED -> "ABANDONED"
        else -> "UPCOMING"
    }

    val (pillBg, pillFg, dotColor) = when {
        model.status == MatchStatus.LIVE -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), Color(0xFFDC2626))
        model.status == MatchStatus.INNINGS_BREAK || model.status == MatchStatus.INTERRUPTED -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFD97706))
        model.status == MatchStatus.COMPLETED -> Triple(Color(0xFFDCFCE7), Color(0xFF16A34A), Color(0xFF16A34A))
        model.isInactive -> Triple(semantic.subtleSurface, semantic.extra, semantic.extra)
        else -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Color(0xFFD97706))
    }

    val inningsLabel = when {
        model.currentInningsNumber == 2 -> "2nd innings"
        model.currentInningsNumber == 1 && (isLive || isCompleted) -> "1st innings"
        else -> ""
    }

    val oversCompact = stringResource(R.string.match_overs_compact, model.totalOvers)
    val ballTypeLabel = localizedBallTypeName(context, model.ballType)
    val contextLabel = model.tournamentName?.takeIf { it.isNotBlank() }
        ?: model.venue.takeIf { it.isNotBlank() && !it.contains("Ground TBD", ignoreCase = true) }
        ?: ""

    val metaString = listOfNotNull(
        oversCompact,
        ballTypeLabel.takeIf { it.isNotBlank() },
        contextLabel.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    val actionLabel = when {
        isCompleted -> stringResource(R.string.match_action_view_scorecard)
        model.canScore -> stringResource(R.string.match_action_resume_scoring)
        else -> stringResource(R.string.explore_matches_watch_live)
    }

    val (situationText, situationColor) = when {
        isCompleted || !model.resultSummary.isNullOrBlank() ->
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
            buildString {
                append("CRR ${model.currentRunRateFormatted}")
                if (model.ballsRemaining != null && model.ballsRemaining > 0) {
                    append(" · ${model.ballsRemaining} balls left")
                }
            } to MaterialTheme.colorScheme.onSurfaceVariant
        else ->
            stringResource(R.string.match_in_progress_short) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    CricHubCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .heightIn(min = 132.dp)
            .testTag(cardTestTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Header Row 1: Status Pill (Left) & Innings Label (Right)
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
                            text = statusPillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.5.sp,
                            ),
                            color = pillFg,
                        )
                    }
                }

                if (inningsLabel.isNotBlank()) {
                    Text(
                        text = inningsLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Header Sub-row (Line 2): Metadata (6 overs · Hard Tennis · Tournament/Format)
            if (metaString.isNotBlank()) {
                Text(
                    text = metaString,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.55f))

            // Middle Section: Two Team Score Rows (Crest + Team Name | Score + Overs or "Yet to bat")
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                LiveMatchTeamScoreRow(team = model.topTeam)
                LiveMatchTeamScoreRow(team = model.bottomTeam)
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.55f))

            // Footer Row: Situation Text (Left) & Action Link (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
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

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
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
}

@Composable
private fun LiveMatchTeamScoreRow(team: HomeLiveTeamScore) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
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
                size = 24.dp,
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (team.isBatting) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.5.sp,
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
                        fontSize = 15.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!team.overs.isNullOrBlank()) {
                    Text(
                        text = "(${team.overs})",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontSize = 12.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = "Yet to bat",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
