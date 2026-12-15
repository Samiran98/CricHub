package com.crichub.app.feature.spectator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.domain.scoring.BallDisplayItem
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpectatorOversTab(
    state: MatchScoreState,
) {
    val semantic = CricHubThemeTokens.colors
    var selectedInningsNumber by remember(state.setup.matchId, state.currentInningsNumber) {
        mutableIntStateOf(if (state.innings2 != null && state.currentInningsNumber == 2) 2 else 1)
    }

    val activeInnings = if (selectedInningsNumber == 2 && state.innings2 != null) {
        state.innings2
    } else {
        state.innings1
    }

    val groupedOvers = remember(activeInnings.allBallHistory) {
        activeInnings.allBallHistory
            .groupBy { it.overNumber }
            .entries
            .sortedByDescending { it.key }
            .map { (overIdx, balls) -> overIdx to balls }
    }

    val inn1Short = getSmartShortTeamName(state.innings1.battingTeamName, state.innings1.bowlingTeamName)
    val inn2Short = state.innings2?.let { getSmartShortTeamName(it.battingTeamName, it.bowlingTeamName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Innings selector pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InningsSelectorPill(
                label = "$inn1Short (${stringResource(R.string.spectator_innings_first_short)})",
                selected = selectedInningsNumber == 1,
                onClick = { selectedInningsNumber = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("overs_innings_pill_1"),
            )
            if (state.innings2 != null && inn2Short != null) {
                InningsSelectorPill(
                    label = "$inn2Short (${stringResource(R.string.spectator_innings_second_short)})",
                    selected = selectedInningsNumber == 2,
                    onClick = { selectedInningsNumber = 2 },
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
                .background(MaterialTheme.colorScheme.surfaceVariant)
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
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 32.dp),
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
                items(groupedOvers, key = { it.first }) { (overIdx, overBalls) ->
                    val chronologicalBalls = remember(overBalls) { overBalls.reversed() }
                    val lastBall = chronologicalBalls.last()
                    val overRuns = overBalls.sumOf { it.totalBallRuns }
                    val bowlers = overBalls.map { it.bowlerName }.filter { it.isNotBlank() }.distinct()
                    val bowlerText = bowlers.joinToString(" & ").ifBlank { "Bowler" }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 9.dp),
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
                                    .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                chronologicalBalls.forEach { ball ->
                                    SpectatorBallChip(ball = ball, size = 26.dp, circular = false)
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.width(56.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text(
                                text = "$overRuns",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                            )
                            Text(
                                text = if (overRuns == 1) "1 run" else "$overRuns runs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun InningsSelectorPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
        ),
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class HighlightEventFilter {
    ALL,
    FOURS,
    SIXES,
    WICKETS,
    MILESTONES,
}

private enum class HighlightKind {
    FOUR,
    SIX,
    WICKET,
    MILESTONE,
}

private data class MatchHighlightItem(
    val id: String,
    val ballLabel: String,
    val badgeLabel: String,
    val kind: HighlightKind,
    val primaryText: String,
    val detailText: String? = null,
)

@Composable
fun SpectatorHighlightsTab(
    state: MatchScoreState,
) {
    val semantic = CricHubThemeTokens.colors
    var selectedInningsNumber by remember(state.setup.matchId, state.currentInningsNumber) {
        mutableIntStateOf(if (state.innings2 != null && state.currentInningsNumber == 2) 2 else 1)
    }
    var selectedFilter by remember { mutableStateOf(HighlightEventFilter.ALL) }

    var inningsMenuExpanded by remember { mutableStateOf(false) }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    val activeInnings = if (selectedInningsNumber == 2 && state.innings2 != null) {
        state.innings2
    } else {
        state.innings1
    }

    val inn1Short = getSmartShortTeamName(state.innings1.battingTeamName, state.innings1.bowlingTeamName)
    val inn2Short = state.innings2?.let { getSmartShortTeamName(it.battingTeamName, it.bowlingTeamName) }

    val allHighlights = remember(activeInnings, state.setup.overs) {
        extractMatchHighlights(activeInnings, matchOvers = state.setup.overs)
    }
    val visibleHighlights = remember(allHighlights, selectedFilter) {
        when (selectedFilter) {
            HighlightEventFilter.ALL -> allHighlights
            HighlightEventFilter.FOURS -> allHighlights.filter { it.kind == HighlightKind.FOUR }
            HighlightEventFilter.SIXES -> allHighlights.filter { it.kind == HighlightKind.SIX }
            HighlightEventFilter.WICKETS -> allHighlights.filter { it.kind == HighlightKind.WICKET }
            HighlightEventFilter.MILESTONES -> allHighlights.filter { it.kind == HighlightKind.MILESTONE }
        }
    }

    val filterLabel = when (selectedFilter) {
        HighlightEventFilter.ALL -> stringResource(R.string.spectator_filter_all)
        HighlightEventFilter.FOURS -> stringResource(R.string.spectator_filter_fours)
        HighlightEventFilter.SIXES -> stringResource(R.string.spectator_filter_sixes)
        HighlightEventFilter.WICKETS -> stringResource(R.string.spectator_filter_wickets)
        HighlightEventFilter.MILESTONES -> stringResource(R.string.spectator_filter_milestones)
    }

    val selectedInningsLabel = if (selectedInningsNumber == 2 && inn2Short != null) {
        "$inn2Short (${stringResource(R.string.spectator_innings_second_short)})"
    } else {
        "$inn1Short (${stringResource(R.string.spectator_innings_first_short)})"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Dual Filter Strip matching Cricbuzz Highlights
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = state.innings2 != null) { inningsMenuExpanded = true }
                        .minimumInteractiveComponentSize()
                        .testTag("highlights_innings_filter")
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = selectedInningsLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.innings2 != null) {
                        Icon(
                            imageVector = CricHubIcons.ChevronDown,
                            contentDescription = "Select innings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = inningsMenuExpanded,
                    onDismissRequest = { inningsMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("$inn1Short (${stringResource(R.string.spectator_innings_first_short)})") },
                        onClick = {
                            selectedInningsNumber = 1
                            inningsMenuExpanded = false
                        },
                    )
                    if (state.innings2 != null && inn2Short != null) {
                        DropdownMenuItem(
                            text = { Text("$inn2Short (${stringResource(R.string.spectator_innings_second_short)})") },
                            onClick = {
                                selectedInningsNumber = 2
                                inningsMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { filterMenuExpanded = true }
                        .minimumInteractiveComponentSize()
                        .testTag("highlights_type_filter")
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = filterLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronDown,
                        contentDescription = "Filter highlight type",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false },
                ) {
                    HighlightEventFilter.entries.forEach { option ->
                        val optionText = when (option) {
                            HighlightEventFilter.ALL -> stringResource(R.string.spectator_filter_all)
                            HighlightEventFilter.FOURS -> stringResource(R.string.spectator_filter_fours)
                            HighlightEventFilter.SIXES -> stringResource(R.string.spectator_filter_sixes)
                            HighlightEventFilter.WICKETS -> stringResource(R.string.spectator_filter_wickets)
                            HighlightEventFilter.MILESTONES -> stringResource(R.string.spectator_filter_milestones)
                        }
                        DropdownMenuItem(
                            text = { Text(optionText) },
                            onClick = {
                                selectedFilter = option
                                filterMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

        if (visibleHighlights.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.spectator_no_highlights_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(visibleHighlights, key = { it.id }) { item ->
                    val badgeBg = when (item.kind) {
                        HighlightKind.FOUR -> semantic.four
                        HighlightKind.SIX -> semantic.six
                        HighlightKind.WICKET -> semantic.wicket
                        HighlightKind.MILESTONE -> semantic.gold
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.width(38.dp),
                        ) {
                            Text(
                                text = item.ballLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (item.badgeLabel.length > 2) 8.5.sp else 11.sp,
                                    ),
                                    color = Color.White,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = item.primaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!item.detailText.isNullOrBlank()) {
                                Text(
                                    text = item.detailText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                }
            }
        }
    }
}

private fun extractMatchHighlights(
    innings: InningsScoreState,
    matchOvers: Int,
): List<MatchHighlightItem> {
    val batterMilestonesHit = mutableMapOf<String, MutableSet<Int>>()
    val bowlerMilestonesHit = mutableMapOf<String, MutableSet<Int>>()
    val batterThresholds = buildList {
        if (matchOvers <= 12) add(30)
        add(50)
        add(100)
    }
    val bowlerThresholds = listOf(3, 5)
    val items = mutableListOf<MatchHighlightItem>()

    innings.allBallHistory.forEach { ball: BallDisplayItem ->
        if (ball.isWicket) {
            val victimName = ball.dismissedBatterName?.takeIf { it.isNotBlank() } ?: ball.batterName
            val victimStat = innings.batters.firstOrNull { it.name == victimName }
            val runsLabel = if (victimStat != null) {
                "${victimStat.runs}(${victimStat.ballsFaced})"
            } else {
                "${ball.batterRunsAfterBall}(${ball.batterBallsAfterBall})"
            }
            val detail = buildString {
                append(victimName)
                if (!ball.dismissalText.isNullOrBlank()) {
                    append(" ")
                    append(ball.dismissalText)
                }
                append(" ")
                append(runsLabel)
            }
            items.add(
                MatchHighlightItem(
                    id = "${ball.deliveryId}_w",
                    ballLabel = ball.ballInOverLabel,
                    badgeLabel = "W",
                    kind = HighlightKind.WICKET,
                    primaryText = ball.commentary,
                    detailText = detail,
                )
            )
        } else if (ball.isSix) {
            items.add(
                MatchHighlightItem(
                    id = "${ball.deliveryId}_6",
                    ballLabel = ball.ballInOverLabel,
                    badgeLabel = "6",
                    kind = HighlightKind.SIX,
                    primaryText = ball.commentary,
                )
            )
        } else if (ball.isFour) {
            items.add(
                MatchHighlightItem(
                    id = "${ball.deliveryId}_4",
                    ballLabel = ball.ballInOverLabel,
                    badgeLabel = "4",
                    kind = HighlightKind.FOUR,
                    primaryText = ball.commentary,
                )
            )
        }

        if (ball.batterName.isNotBlank()) {
            val hit = batterMilestonesHit.getOrPut(ball.batterName) { mutableSetOf() }
            batterThresholds.forEach { milestone ->
                if (ball.batterRunsAfterBall >= milestone && milestone !in hit) {
                    hit.add(milestone)
                    val title = when (milestone) {
                        100 -> "${ball.batterName} reaches a century (${ball.batterRunsAfterBall} off ${ball.batterBallsAfterBall} balls)"
                        50 -> "${ball.batterName} reaches a half-century (${ball.batterRunsAfterBall} off ${ball.batterBallsAfterBall} balls)"
                        else -> "${ball.batterName} reaches $milestone runs (${ball.batterRunsAfterBall} off ${ball.batterBallsAfterBall} balls)"
                    }
                    items.add(
                        MatchHighlightItem(
                            id = "${ball.deliveryId}_bat_$milestone",
                            ballLabel = ball.ballInOverLabel,
                            badgeLabel = "$milestone",
                            kind = HighlightKind.MILESTONE,
                            primaryText = title,
                            detailText = "${innings.battingTeamName} ${ball.scoreAfterBall}-${ball.wicketsAfterBall}",
                        )
                    )
                }
            }
        }

        if (ball.bowlerName.isNotBlank() && ball.isWicket) {
            val hit = bowlerMilestonesHit.getOrPut(ball.bowlerName) { mutableSetOf() }
            bowlerThresholds.forEach { milestone ->
                if (ball.bowlerWicketsAfterBall >= milestone && milestone !in hit) {
                    hit.add(milestone)
                    items.add(
                        MatchHighlightItem(
                            id = "${ball.deliveryId}_bowl_$milestone",
                            ballLabel = ball.ballInOverLabel,
                            badgeLabel = "${milestone}W",
                            kind = HighlightKind.MILESTONE,
                            primaryText = "${ball.bowlerName} reaches $milestone wickets (${ball.bowlerWicketsAfterBall} wkts)",
                            detailText = "${innings.battingTeamName} ${ball.scoreAfterBall}-${ball.wicketsAfterBall}",
                        )
                    )
                }
            }
        }
    }

    return items.reversed()
}
