package com.crichub.app.feature.spectator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
fun SpectatorScorecardTab(
    state: MatchScoreState,
    squadData: SpectatorSquadData,
) {
    val semantic = CricHubThemeTokens.colors
    val (situationText, isAlert) = remember(state) { resolveMatchSituationText(state) }

    var inn1Expanded by remember(state.setup.matchId, state.innings2 != null) {
        mutableStateOf(state.innings2 == null)
    }
    var inn2Expanded by remember(state.setup.matchId, state.innings2 != null) {
        mutableStateOf(state.innings2 != null)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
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

        item {
            ScorecardInningsBlock(
                innings = state.innings1,
                setup = state.setup,
                squadData = squadData,
                expanded = inn1Expanded,
                onToggle = { inn1Expanded = !inn1Expanded },
                headerTestTag = "scorecard_innings_header_1",
            )
        }

        state.innings2?.let { inn2 ->
            item {
                ScorecardInningsBlock(
                    innings = inn2,
                    setup = state.setup,
                    squadData = squadData,
                    expanded = inn2Expanded,
                    onToggle = { inn2Expanded = !inn2Expanded },
                    headerTestTag = "scorecard_innings_header_2",
                )
            }
        }
    }
}

@Composable
private fun ScorecardInningsBlock(
    innings: InningsScoreState,
    setup: com.crichub.app.domain.scoring.MatchSetup,
    squadData: SpectatorSquadData,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
) {
    val semantic = CricHubThemeTokens.colors
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val activeHeaderBg = if (isDarkTheme) semantic.scoreboardBg else PitchEmerald
    val activeHeaderFg = if (isDarkTheme) semantic.scoreboardText else Color.White

    val headerBg = if (expanded) activeHeaderBg else MaterialTheme.colorScheme.surfaceVariant
    val headerFg = if (expanded) activeHeaderFg else MaterialTheme.colorScheme.onSurface

    val battingSquad = remember(innings.battingTeamName, setup, squadData) {
        if (innings.battingTeamName.equals(setup.teamAName, ignoreCase = true)) {
            squadData.teamASquad
        } else {
            squadData.teamBSquad
        }
    }
    val battedIds = remember(innings.batters) {
        innings.batters.mapNotNull { it.matchPlayerId?.takeIf { id -> id.isNotBlank() } }.toSet()
    }
    val battedNames = remember(innings.batters) {
        innings.batters.map { it.name.trim().lowercase() }.toSet()
    }
    val yetToBat = remember(battingSquad, battedIds, battedNames) {
        battingSquad.filter { sp ->
            val idMatch = !sp.matchPlayerId.isNullOrBlank() && sp.matchPlayerId in battedIds
            val nameMatch = sp.name.trim().lowercase() in battedNames
            !idMatch && !nameMatch
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .clickable(onClick = onToggle)
                .minimumInteractiveComponentSize()
                .testTag(headerTestTag)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = innings.battingTeamName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = headerFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${innings.totalRuns}-${innings.wickets} (${innings.oversFormatted} Ov)",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = headerFg,
                )
                Icon(
                    imageVector = CricHubIcons.ChevronDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = headerFg,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (expanded) 180f else 0f),
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Batting header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Batter", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                    Text("B", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                    Text("4s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    Text("6s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                    Text("SR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

                if (innings.batters.isEmpty()) {
                    Text(
                        text = "No batting entries yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                } else {
                    innings.batters.forEach { batter ->
                        val isCurrentlyBatting = !batter.isOut && !batter.isRetiredHurt &&
                            (batter.name == innings.strikerName || batter.name == innings.nonStrikerName)
                        val displayName = squadData.formatPlayerName(batter.name, batter.matchPlayerId)
                        val dismissalLabel = when {
                            isCurrentlyBatting -> "batting"
                            !batter.isOut -> batter.outStatus
                            else -> batter.outStatus
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = dismissalLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrentlyBatting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${batter.runs}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(32.dp),
                            )
                            Text(
                                text = "${batter.ballsFaced}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(32.dp),
                            )
                            Text(
                                text = "${batter.fours}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(26.dp),
                            )
                            Text(
                                text = "${batter.sixes}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(26.dp),
                            )
                            Text(
                                text = String.format("%.2f", batter.strikeRate),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(48.dp),
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                    }
                }

                // Extras row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.spectator_extras),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${innings.extras.total}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "b ${innings.extras.byes}, lb ${innings.extras.legByes}, w ${innings.extras.wides}, nb ${innings.extras.noBalls}, p ${innings.extras.penalties}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))

                // Total row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.spectator_total),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${innings.totalRuns}-${innings.wickets} (${innings.oversFormatted} Ov)",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "CRR ${CricketScoringEngine.formatRate(innings.currentRunRate)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

                // Yet to bat
                if (yetToBat.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.spectator_yet_to_bat),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = yetToBat.joinToString(", ") { "${it.name}${it.tagSuffix}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                }

                // Bowling table
                if (innings.bowlers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Bowler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("O", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                        Text("M", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                        Text("R", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                        Text("W", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                        Text("ER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

                    innings.bowlers.forEach { bw ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = squadData.formatPlayerName(bw.name, bw.matchPlayerId),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(bw.oversFormatted, style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                            Text("${bw.maidens}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                            Text("${bw.runsConceded}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                            Text("${bw.wickets}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                            Text(CricketScoringEngine.formatRate(bw.economy), style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                        }
                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                    }
                }

                // Fall of Wickets table
                if (innings.fallOfWickets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.spectator_fall_of_wickets),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text("Score", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                        Text("Over", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    innings.fallOfWickets.forEach { fow ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = squadData.formatPlayerName(fow.batterName, fow.matchPlayerId),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${fow.scoreAtFall}-${fow.wicketNumber}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(64.dp),
                            )
                            Text(
                                text = fow.oversAtFall,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(48.dp),
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}
