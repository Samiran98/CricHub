package com.crichub.app.feature.spectator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
fun SpectatorInfoTab(
    overview: MatchOverview,
    tournamentName: String?,
    lastUpdatedText: String,
    onViewSquads: () -> Unit,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val state = overview.scoreState
    val setup = state.setup
    val rules = setup.rules

    val (situationText, isAlert) = remember(state) { resolveMatchSituationText(state) }
    val formatLabel = remember(setup.playingConditions, context) {
        playingFormatDisplayName(context, setup.playingConditions)
    }
    val conditionsSummary = remember(setup.playingConditions, context) {
        playingFormatConditionsSummary(context, setup.playingConditions)
    }

    val statusText = when {
        state.resultSummary != null -> state.resultSummary.resultText
        state.status == MatchStatus.LIVE -> "Live"
        state.status == MatchStatus.INNINGS_BREAK -> "Innings Break"
        state.status == MatchStatus.INTERRUPTED -> "Paused"
        state.status == MatchStatus.COMPLETED -> "Completed"
        state.status == MatchStatus.ABANDONED -> "Abandoned"
        else -> "Upcoming"
    }

    val tossText = if (setup.tossWinner.isNotBlank()) {
        "${setup.tossWinner} won the toss and chose to ${setup.tossDecision.lowercase()}"
    } else {
        "Toss pending"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (situationText.isNotBlank()) {
            item {
                Text(
                    text = situationText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isAlert) semantic.liveDot else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
        }

        item { SpectatorSectionHeader(stringResource(R.string.spectator_match_info_section)) }

        item {
            InfoKeyValueRow(label = "Match", value = setup.title)
            InfoKeyValueRow(label = "Teams", value = "${setup.teamAName} vs ${setup.teamBName}")
            if (!tournamentName.isNullOrBlank()) {
                InfoKeyValueRow(label = "Tournament", value = tournamentName)
            }
            InfoKeyValueRow(
                label = "Time",
                value = setup.scheduledTimeLabel.ifBlank { "Updated $lastUpdatedText" },
            )
            InfoKeyValueRow(
                label = "Format",
                value = "${setup.matchType.displayName} · ${setup.overs} overs (${rules.ballsPerOver} balls/over)",
            )
            InfoKeyValueRow(
                label = "Playing Style",
                value = if (conditionsSummary.isNotBlank()) "$formatLabel · $conditionsSummary" else formatLabel,
            )
            InfoKeyValueRow(label = "Ball Type", value = setup.ballType.displayName)
            InfoKeyValueRow(label = "Venue", value = setup.venue.ifBlank { "Local ground" })
            InfoKeyValueRow(label = "Toss", value = tossText)
            InfoKeyValueRow(label = "Status / Result", value = statusText)
            if (!state.activePlayerOfMatch.isNullOrBlank()) {
                InfoKeyValueRow(label = stringResource(R.string.player_of_match), value = state.activePlayerOfMatch)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onViewSquads)
                    .minimumInteractiveComponentSize()
                    .testTag("info_view_squads_row")
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.tab_squads),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${setup.playersPerTeam} players per side",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        item { SpectatorSectionHeader(stringResource(R.string.spectator_rules_section)) }

        item {
            InfoKeyValueRow(
                label = stringResource(R.string.scoring_max_overs_per_bowler),
                value = if (rules.maxOversPerBowler > 0) "${rules.maxOversPerBowler} overs" else stringResource(R.string.scoring_unlimited),
            )
            InfoKeyValueRow(
                label = "Powerplay",
                value = if (rules.powerplayOvers > 0) "${rules.powerplayOvers} overs" else "None",
            )
            InfoKeyValueRow(
                label = "Wide / No-ball",
                value = "WD +${rules.wideRuns} (${if (rules.rebowlWide) "re-bowl" else "no re-bowl"}) · NB +${rules.noBallRuns} (${if (rules.freeHitOnNoBall) "Free hit" else "No free hit"})",
            )
            InfoKeyValueRow(
                label = "Special Rules",
                value = listOfNotNull(
                    if (rules.lastManBatting) "Last-man batting" else null,
                    if (rules.declareAllowed) "Declaration allowed" else null,
                ).ifEmpty { listOf("Standard local rules") }.joinToString(" · "),
            )
        }
    }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f),
        )
    }
    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.7f))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpectatorLiveTab(
    state: MatchScoreState,
    squadData: SpectatorSquadData,
    onViewAllOvers: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val inn = state.activeInnings
    val (situationText, isAlert) = remember(state) { resolveMatchSituationText(state) }

    val activeTeamShort = remember(inn.battingTeamName, inn.bowlingTeamName) {
        getSmartShortTeamName(inn.battingTeamName, inn.bowlingTeamName)
    }
    val oppTeamShort = remember(inn.battingTeamName, inn.bowlingTeamName) {
        getSmartShortTeamName(inn.bowlingTeamName, inn.battingTeamName)
    }

    val striker = remember(inn) {
        (!inn.strikerMatchPlayerId.isNullOrBlank())
            .let { if (it) inn.batters.firstOrNull { b -> b.matchPlayerId == inn.strikerMatchPlayerId } else null }
            ?: inn.batters.firstOrNull { b -> b.name == inn.strikerName }
    }
    val nonStriker = remember(inn) {
        (!inn.nonStrikerMatchPlayerId.isNullOrBlank())
            .let { if (it) inn.batters.firstOrNull { b -> b.matchPlayerId == inn.nonStrikerMatchPlayerId } else null }
            ?: inn.batters.firstOrNull { b -> b.name == inn.nonStrikerName }
    }
    val bowler = remember(inn) {
        (!inn.currentBowlerMatchPlayerId.isNullOrBlank())
            .let { if (it) inn.bowlers.firstOrNull { bw -> bw.matchPlayerId == inn.currentBowlerMatchPlayerId } else null }
            ?: inn.bowlers.firstOrNull { bw -> bw.name == inn.currentBowlerName }
            ?: inn.bowlers.lastOrNull()
    }

    val latestOverGroup = remember(inn.allBallHistory) {
        if (inn.allBallHistory.isEmpty()) {
            null
        } else {
            val latestOverIdx = inn.allBallHistory.last().overNumber
            val balls = inn.allBallHistory.filter { it.overNumber == latestOverIdx }
            latestOverIdx to balls
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // 1. Match situation banner
        item {
            Text(
                text = situationText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isAlert) semantic.liveDot else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spectator_situation_text")
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.5f))
        }

        // 2. Compact Score & Run Rate Strip (Cricbuzz style)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (state.currentInningsNumber == 2) {
                        Text(
                            text = "$oppTeamShort  ${state.innings1.totalRuns}-${state.innings1.wickets} (${state.innings1.oversFormatted})",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = activeTeamShort,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${inn.totalRuns}-${inn.wickets}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "(${inn.oversFormatted})",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RateMetricColumn(
                        label = "CRR",
                        value = CricketScoringEngine.formatRate(inn.currentRunRate),
                    )
                    if (state.currentInningsNumber == 2 && state.targetRuns > 0) {
                        RateMetricColumn(
                            label = "RRR",
                            value = CricketScoringEngine.formatRate(state.requiredRunRate),
                        )
                        RateMetricColumn(
                            label = "TAR",
                            value = "${state.targetRuns}",
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        // 3. Partnership Strip
        item {
            val partnership = inn.currentPartnership
            val pshipText = if (partnership != null) {
                "${partnership.runs}(${partnership.balls})"
            } else {
                "0(0)"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.spectator_partnership),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = pshipText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                val lastFow = inn.fallOfWickets.lastOrNull()
                if (lastFow != null) {
                    Text(
                        text = "Last wkt: ${lastFow.batterName} ${lastFow.scoreAtFall}/${lastFow.wicketNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 4. Compact Batter & Bowler Table
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Batter", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                Text("B", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                Text("4s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                Text("6s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                Text("SR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            }

            if (inn.strikerName.isNotBlank()) {
                val display = squadData.formatPlayerName(inn.strikerName, inn.strikerMatchPlayerId)
                CompactBatterLiveRow(
                    name = "$display*",
                    runs = striker?.runs ?: 0,
                    balls = striker?.ballsFaced ?: 0,
                    fours = striker?.fours ?: 0,
                    sixes = striker?.sixes ?: 0,
                    sr = striker?.strikeRate ?: 0.0,
                    isStriker = true,
                )
            }
            if (inn.nonStrikerName.isNotBlank()) {
                val display = squadData.formatPlayerName(inn.nonStrikerName, inn.nonStrikerMatchPlayerId)
                CompactBatterLiveRow(
                    name = display,
                    runs = nonStriker?.runs ?: 0,
                    balls = nonStriker?.ballsFaced ?: 0,
                    fours = nonStriker?.fours ?: 0,
                    sixes = nonStriker?.sixes ?: 0,
                    sr = nonStriker?.strikeRate ?: 0.0,
                    isStriker = false,
                )
            }
            if (inn.strikerName.isBlank() && inn.nonStrikerName.isBlank()) {
                val fallbackBatters = inn.batters.takeLast(2)
                if (fallbackBatters.isEmpty()) {
                    Text(
                        text = "Waiting for opening batters",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                } else {
                    fallbackBatters.forEach { b ->
                        val display = squadData.formatPlayerName(b.name, b.matchPlayerId)
                        CompactBatterLiveRow(
                            name = if (!b.isOut) "$display*" else display,
                            runs = b.runs,
                            balls = b.ballsFaced,
                            fours = b.fours,
                            sixes = b.sixes,
                            sr = b.strikeRate,
                            isStriker = !b.isOut,
                        )
                    }
                }
            }

            // Bowler section header & row
            if (bowler != null || inn.currentBowlerName.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Bowler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("O", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Text("M", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                    Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Text("W", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                    Text("ER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                }
                val bName = inn.currentBowlerName.ifBlank { bowler?.name.orEmpty() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = bName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(bowler?.oversFormatted ?: "0.0", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Text("${bowler?.maidens ?: 0}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                    Text("${bowler?.runsConceded ?: 0}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Text("${bowler?.wickets ?: 0}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                    Text(CricketScoringEngine.formatRate(bowler?.economy ?: 0.0), style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
        }

        // 5. Latest Over Summary Box (with View all overs >)
        if (latestOverGroup != null) {
            val (overIdx, overBalls) = latestOverGroup
            val lastBall = overBalls.last()
            val overRuns = overBalls.sumOf { it.totalBallRuns }
            val overBowlerName = overBalls.lastOrNull()?.bowlerName.orEmpty()
            val overBowlerStat = inn.bowlers.lastOrNull { it.name == overBowlerName } ?: bowler

            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Over ${overIdx + 1}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "|",
                                    color = semantic.cardBorder,
                                )
                                Text(
                                    text = "${lastBall.scoreAfterBall}-${lastBall.wicketsAfterBall}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                overBalls.forEach { b ->
                                    Text(
                                        text = b.shortBadge,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = ScoreMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = when {
                                            b.isWicket -> semantic.wicket
                                            b.isFour -> semantic.four
                                            b.isSix -> semantic.six
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                                Text(
                                    text = "($overRuns runs)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (inn.strikerName.isNotBlank()) {
                                    SummaryPlayerMiniRow(
                                        name = inn.strikerName,
                                        stat = "${striker?.runs ?: 0}(${striker?.ballsFaced ?: 0})",
                                    )
                                }
                                if (inn.nonStrikerName.isNotBlank()) {
                                    SummaryPlayerMiniRow(
                                        name = inn.nonStrikerName,
                                        stat = "${nonStriker?.runs ?: 0}(${nonStriker?.ballsFaced ?: 0})",
                                    )
                                }
                            }
                            if (overBowlerName.isNotBlank()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    SummaryPlayerMiniRow(
                                        name = overBowlerName,
                                        stat = "${overBowlerStat?.wickets ?: 0}-${overBowlerStat?.runsConceded ?: 0} (${overBowlerStat?.oversFormatted ?: "0.0"})",
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.spectator_over_summary),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onViewAllOvers)
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_view_all_overs")
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.spectator_view_all_overs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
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
        }

        // 6. Ball-by-ball commentary (reverse chronological)
        if (inn.allBallHistory.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.spectator_no_commentary_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
        } else {
            items(inn.allBallHistory.reversed(), key = { it.deliveryId }) { ball ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.width(38.dp),
                    ) {
                        Text(
                            text = ball.ballInOverLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (ball.isWicket || ball.isFour || ball.isSix || ball.isExtra) {
                            SpectatorBallChip(ball = ball, size = 22.dp, circular = true)
                        }
                    }
                    Text(
                        text = ball.commentary,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
private fun RateMetricColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CompactBatterLiveRow(
    name: String,
    runs: Int,
    balls: Int,
    fours: Int,
    sixes: Int,
    sr: Double,
    isStriker: Boolean,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$runs",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp),
        )
        Text(
            text = "$balls",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp),
        )
        Text(
            text = "$fours",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Text(
            text = "$sixes",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Text(
            text = String.format("%.1f", sr),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.6f))
}

@Composable
private fun SummaryPlayerMiniRow(name: String, stat: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stat,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
