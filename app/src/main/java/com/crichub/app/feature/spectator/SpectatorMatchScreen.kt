package com.crichub.app.feature.spectator

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.ScorecardAspect
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.DeliveryBallPill
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.feature.scoring.InningsScorecardCard
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreBigTextStyle
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun SpectatorMatchScreen(
    overview: MatchOverview,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    val state = overview.scoreState
    val inn = state.activeInnings

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Scorecard", "Ball by ball")

    val lastUpdatedText = remember(overview.entity.updatedAtMillis) {
        DateUtils.getRelativeTimeSpanString(
            overview.entity.updatedAtMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    }

    val statusHeaderLabel = when (state.status) {
        MatchStatus.LIVE -> "LIVE MATCH"
        MatchStatus.INNINGS_BREAK -> "INNINGS BREAK"
        MatchStatus.COMPLETED -> "COMPLETED"
        MatchStatus.SCHEDULED -> "UPCOMING"
        MatchStatus.INTERRUPTED -> "PAUSED"
        MatchStatus.ABANDONED -> "ABANDONED"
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
                    eyebrow = "EVERY DELIVERY COUNTS",
                    title = "Live score",
                    subtitle = "${state.setup.title} · Updated $lastUpdatedText",
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (state.status == MatchStatus.LIVE) semantic.liveDot else semantic.live),
                            )
                            Text(
                                text = "Spectator view",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val uri = CardShareManager.renderAndShareMatchScorecard(context, state, ScorecardAspect.SQUARE)
                                CardShareManager.launchImageShare(
                                    context,
                                    uri,
                                    "${state.setup.title}: ${inn.battingTeamName} ${inn.totalRuns}/${inn.wickets} (${inn.oversFormatted} ov)",
                                )
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("spectator_share_button"),
                    ) {
                        Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Dark Forest Hero Scoreboard Card (25-spectator)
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
                                        .background(if (state.status == MatchStatus.LIVE) semantic.liveDot else semantic.limeAccent),
                                )
                                Text(
                                    text = statusHeaderLabel,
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
                            val secondaryLine = if (state.currentInningsNumber == 2) {
                                "${state.innings1.battingTeamName} ${state.innings1.totalRuns}/${state.innings1.wickets} (${state.innings1.oversFormatted})"
                            } else {
                                "vs ${inn.bowlingTeamName}"
                            }
                            Text(
                                text = secondaryLine,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        when {
                            state.resultSummary != null -> {
                                Text(
                                    text = state.resultSummary.resultText,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.limeAccent,
                                )
                            }
                            state.targetRuns > 0 -> {
                                Text(
                                    text = if (state.runsNeeded > 0) {
                                        "${state.runsNeeded} runs needed from ${state.ballsRemaining} balls"
                                    } else {
                                        "Target achieved"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.limeAccent,
                                )
                            }
                        }
                    }
                }
            }

            // 3 Chip Tabs: Overview | Scorecard | Ball by ball
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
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
                    // Overview: At the crease + Current bowler + Delivery log preview + Match Details
                    item {
                        val striker = (!inn.strikerMatchPlayerId.isNullOrBlank())
                            .let { hasId -> if (hasId) inn.batters.firstOrNull { it.matchPlayerId == inn.strikerMatchPlayerId } else null }
                            ?: inn.batters.firstOrNull { it.name == inn.strikerName }
                        val nonStriker = (!inn.nonStrikerMatchPlayerId.isNullOrBlank())
                            .let { hasId -> if (hasId) inn.batters.firstOrNull { it.matchPlayerId == inn.nonStrikerMatchPlayerId } else null }
                            ?: inn.batters.firstOrNull { it.name == inn.nonStrikerName }
                        val bowler = (!inn.currentBowlerMatchPlayerId.isNullOrBlank())
                            .let { hasId -> if (hasId) inn.bowlers.firstOrNull { it.matchPlayerId == inn.currentBowlerMatchPlayerId } else null }
                            ?: inn.bowlers.firstOrNull { it.name == inn.currentBowlerName }

                        CricHubCard {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "At the crease",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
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

                                if (inn.strikerName.isNotBlank()) {
                                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
                                    CreaseStatRow(
                                        name = "${inn.strikerName} *",
                                        runs = striker?.runs ?: 0,
                                        balls = striker?.ballsFaced ?: 0,
                                        fours = striker?.fours ?: 0,
                                        sixes = striker?.sixes ?: 0,
                                        sr = (striker?.strikeRate ?: 0.0).toInt(),
                                        isStriker = true,
                                    )
                                }
                                if (inn.nonStrikerName.isNotBlank()) {
                                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
                                    CreaseStatRow(
                                        name = inn.nonStrikerName,
                                        runs = nonStriker?.runs ?: 0,
                                        balls = nonStriker?.ballsFaced ?: 0,
                                        fours = nonStriker?.fours ?: 0,
                                        sixes = nonStriker?.sixes ?: 0,
                                        sr = (nonStriker?.strikeRate ?: 0.0).toInt(),
                                        isStriker = false,
                                    )
                                }

                                if (inn.currentBowlerName.isNotBlank()) {
                                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Bowler · ${inn.currentBowlerName}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "${bowler?.oversFormatted ?: "0.0"}-${bowler?.maidens ?: 0}-${bowler?.runsConceded ?: 0}-${bowler?.wickets ?: 0}",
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

                    item {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Recent deliveries",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                if (inn.recentBalls.isEmpty()) {
                                    Text(
                                        text = "Waiting for first delivery",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        inn.recentBalls.forEach { b ->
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
                    }

                    item {
                        CricHubCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val r = state.setup.rules
                                Text(
                                    text = "Match & rules info",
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
                                Text(
                                    text = "Venue: ${state.setup.venue.ifBlank { "Local ground" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (state.setup.tossWinner.isNotBlank()) {
                                    Text(
                                        text = "Toss: ${state.setup.tossWinner} (${state.setup.tossDecision})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Wide +${r.wideRuns} (${if (r.rebowlWide) "re-bowl" else "no re-bowl"}) · NB +${r.noBallRuns} (${if (r.freeHitOnNoBall) "Free hit" else "No free hit"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item { InningsScorecardCard(state.innings1) }
                    state.innings2?.let { inn2 ->
                        item { InningsScorecardCard(inn2) }
                    }
                }

                2 -> {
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
                                if (inn.allBallHistory.isEmpty()) {
                                    Text(
                                        text = "No deliveries bowled yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        inn.allBallHistory.takeLast(18).forEach { b ->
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
                    }

                    items(inn.allBallHistory.reversed(), key = { it.deliveryId }) { b ->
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

@Composable
private fun CreaseStatRow(
    name: String,
    runs: Int,
    balls: Int,
    fours: Int,
    sixes: Int,
    sr: Int,
    isStriker: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isStriker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("$runs", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
        Text("$balls", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
        Text("$fours", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
        Text("$sixes", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
        Text("$sr", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}

