package com.crichub.app.feature.scoring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.domain.scoring.BallDisplayItem
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
internal fun ScoringScoreTab(
    state: MatchScoreState,
    battingTeamEntity: TeamEntity?,
    keypadEnabled: Boolean,
    canUndo: Boolean,
    currentBowlerReachedMax: Boolean,
    maxOversLimit: Int,
    isLockedByOtherSession: Boolean,
    onSelectStriker: () -> Unit,
    onSelectNonStriker: () -> Unit,
    onEditStriker: () -> Unit,
    onEditNonStriker: () -> Unit,
    onSelectBowler: () -> Unit,
    onEditBowler: () -> Unit,
    onOpenOversTab: () -> Unit,
    onResumeMatch: () -> Unit,
    onRecordRun: (Int) -> Unit,
    onOpenWicket: () -> Unit,
    onOpenMoreActions: () -> Unit,
    onOpenWide: () -> Unit,
    onOpenNoBall: () -> Unit,
    onSwapStrike: () -> Unit,
    onUndo: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val inn = state.activeInnings

    val battingShort = remember(inn.battingTeamName, inn.bowlingTeamName) {
        getSmartShortTeamName(inn.battingTeamName, inn.bowlingTeamName)
    }

    val strikerStat = remember(inn) {
        (!inn.strikerMatchPlayerId.isNullOrBlank())
            .let { hasId -> if (hasId) inn.batters.firstOrNull { it.matchPlayerId == inn.strikerMatchPlayerId } else null }
            ?: inn.batters.firstOrNull { it.name == inn.strikerName }
    }
    val nonStrikerStat = remember(inn) {
        (!inn.nonStrikerMatchPlayerId.isNullOrBlank())
            .let { hasId -> if (hasId) inn.batters.firstOrNull { it.matchPlayerId == inn.nonStrikerMatchPlayerId } else null }
            ?: inn.batters.firstOrNull { it.name == inn.nonStrikerName }
    }
    val bowlerStat = remember(inn) {
        (!inn.currentBowlerMatchPlayerId.isNullOrBlank())
            .let { hasId -> if (hasId) inn.bowlers.firstOrNull { it.matchPlayerId == inn.currentBowlerMatchPlayerId } else null }
            ?: inn.bowlers.firstOrNull { it.name == inn.currentBowlerName }
    }

    val situationText = when {
        state.status == MatchStatus.INTERRUPTED ->
            "Match paused · Resume scoring below or from Match Menu"
        state.currentInningsNumber == 2 && state.targetRuns > 0 -> {
            if (state.runsNeeded > 0) {
                stringResource(R.string.scoring_need_runs_from_balls, battingShort, state.runsNeeded, state.ballsRemaining)
            } else {
                "Target ${state.targetRuns} achieved!"
            }
        }
        state.setup.tossWinner.isNotBlank() ->
            "${state.setup.tossWinner} won toss · opted to ${state.setup.tossDecision.lowercase()}"
        else -> "1st Innings · ${inn.battingTeamName} batting"
    }
    val isAlertSituation = state.status == MatchStatus.INTERRUPTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Scroll-safe upper scoreboard + batting/bowling tables + this over
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            // 1. Scoreboard Summary Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TeamCrest(
                        name = inn.battingTeamName,
                        shortName = battingTeamEntity?.shortName ?: battingShort,
                        logoUrl = battingTeamEntity?.logoUrl,
                        size = 40.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = inn.battingTeamName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (inn.isFreeHitNext) {
                                Surface(
                                    color = semantic.wicketBg,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, semantic.wicketBorder),
                                ) {
                                    Text(
                                        text = stringResource(R.string.scoring_free_hit),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                        ),
                                        color = semantic.wicket,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${inn.totalRuns}/${inn.wickets}",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("scoreboard_score_text"),
                            )
                            Text(
                                text = "(${inn.oversFormatted} ov)",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                        Text(
                            text = if (state.currentInningsNumber == 2) {
                                "vs ${inn.bowlingTeamName} · ${state.innings1.totalRuns}/${state.innings1.wickets}"
                            } else {
                                "vs ${inn.bowlingTeamName}"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (state.currentInningsNumber == 2 && state.targetRuns > 0) {
                        Text(
                            text = "Target ${state.targetRuns}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "RRR ${CricketScoringEngine.formatRate(state.requiredRunRate)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "CRR ${CricketScoringEngine.formatRate(inn.currentRunRate)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "CRR ${CricketScoringEngine.formatRate(inn.currentRunRate)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${state.setup.overs} ov · ${state.setup.ballType.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 2. Match Situation / Toss Bar (Compact & prioritized)
            when {
                state.status == MatchStatus.INTERRUPTED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(semantic.warningBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Match paused · Resume scoring below or from Match Menu",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = semantic.warningInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("scoring_situation_banner"),
                        )
                    }
                }
                state.currentInningsNumber == 2 && state.targetRuns > 0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(semantic.mintTint)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (state.runsNeeded > 0) {
                                stringResource(R.string.scoring_need_runs_from_balls, battingShort, state.runsNeeded, state.ballsRemaining)
                            } else {
                                "Target ${state.targetRuns} achieved!"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scoring_situation_banner"),
                        )
                        Text(
                            text = "RRR ${CricketScoringEngine.formatRate(state.requiredRunRate)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                state.setup.tossWinner.isNotBlank() -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.CricketBall,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${state.setup.tossWinner} won toss & chose to ${state.setup.tossDecision.lowercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("scoring_situation_banner"),
                        )
                    }
                }
                else -> {
                    Text(
                        text = "1st Innings · ${inn.battingTeamName} batting",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .testTag("scoring_situation_banner"),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

            // 3. Compact Batting Table (Batter | R | B | 4s | 6s | SR)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Batter",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                StatColHeader("R", 30.dp)
                StatColHeader("B", 30.dp)
                StatColHeader("4s", 24.dp)
                StatColHeader("6s", 24.dp)
                StatColHeader("SR", 44.dp)
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.7f))

            ScoringBatterTableRow(
                name = inn.strikerName.ifBlank { "Select striker" },
                runs = strikerStat?.runs ?: 0,
                balls = strikerStat?.ballsFaced ?: 0,
                fours = strikerStat?.fours ?: 0,
                sixes = strikerStat?.sixes ?: 0,
                sr = strikerStat?.strikeRate ?: 0.0,
                isStriker = true,
                canEdit = inn.strikerName.isNotBlank(),
                onClick = onSelectStriker,
                onEditClick = onEditStriker,
                modifier = Modifier.testTag("scoring_striker_row"),
            )

            if (inn.nonStrikerName.isNotBlank() || !state.setup.rules.lastManBatting) {
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.5f))
                ScoringBatterTableRow(
                    name = inn.nonStrikerName.ifBlank { "Select non-striker" },
                    runs = nonStrikerStat?.runs ?: 0,
                    balls = nonStrikerStat?.ballsFaced ?: 0,
                    fours = nonStrikerStat?.fours ?: 0,
                    sixes = nonStrikerStat?.sixes ?: 0,
                    sr = nonStrikerStat?.strikeRate ?: 0.0,
                    isStriker = false,
                    canEdit = inn.nonStrikerName.isNotBlank(),
                    onClick = onSelectNonStriker,
                    onEditClick = onEditNonStriker,
                    modifier = Modifier.testTag("scoring_non_striker_row"),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

            // 4. Compact Bowling Table (Bowler | O | M | R | W | ER)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bowler",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                StatColHeader("O", 30.dp)
                StatColHeader("M", 24.dp)
                StatColHeader("R", 30.dp)
                StatColHeader("W", 24.dp)
                StatColHeader("ER", 44.dp)
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.7f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSelectBowler)
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = inn.currentBowlerName.ifBlank { "Select bowler" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (inn.currentBowlerName.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (inn.currentBowlerName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onEditBowler)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Edit,
                                contentDescription = "Edit bowler name",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onSelectBowler)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("change_bowler_link"),
                    )
                }
                StatCell(bowlerStat?.oversFormatted ?: "0.0", 30.dp, bold = false)
                StatCell("${bowlerStat?.maidens ?: 0}", 24.dp, muted = true)
                StatCell("${bowlerStat?.runsConceded ?: 0}", 30.dp, bold = false)
                StatCell("${bowlerStat?.wickets ?: 0}", 24.dp, bold = true)
                StatCell(CricketScoringEngine.formatRate(bowlerStat?.economy ?: 0.0), 44.dp, muted = true)
            }

            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)

            // 5. "This over" Delivery Strip with clear Over distinction
            val currentOverScrollState = rememberScrollState()
            LaunchedEffect(inn.currentOverBalls.size, inn.allBallHistory.size, currentOverScrollState.maxValue) {
                if (inn.currentOverBalls.isNotEmpty()) {
                    currentOverScrollState.animateScrollTo(currentOverScrollState.maxValue)
                }
            }

            val ballsPerOver = state.setup.rules.ballsPerOver.coerceAtLeast(1)
            val completedOvers = inn.legalBalls / ballsPerOver
            val isOverComplete = inn.needsNextBowler
            val overBadgeLabel = when {
                isOverComplete -> "Over $completedOvers Complete"
                inn.currentOverBalls.isNotEmpty() -> "Over ${completedOvers + 1}"
                else -> stringResource(R.string.scoring_this_over)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isOverComplete) semantic.mintTint else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = overBadgeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isOverComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (inn.currentOverBalls.isEmpty()) {
                        Text(
                            text = if (completedOvers > 0) "Over ${completedOvers + 1} starting · Waiting for 1st ball" else stringResource(R.string.scoring_waiting_first_ball),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(currentOverScrollState)
                                .testTag("current_over_balls_rail"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            inn.currentOverBalls.forEach { ball ->
                                ScoringOverBallChip(ball = ball)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenOversTab)
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("view_all_overs_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.scoring_tab_overs),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            // Context strip in the space above keypad: Partnership | Remaining Balls | Projected Score
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.subtleSurface)
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val pship = inn.currentPartnership
                val pshipRuns = pship?.runs ?: 0
                val pshipBalls = pship?.balls ?: 0
                Text(
                    text = "P'ship: $pshipRuns ($pshipBalls)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.currentInningsNumber == 2 && state.targetRuns > 0) {
                    Text(
                        text = "${state.ballsRemaining} balls left · Need ${state.runsNeeded}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    val ballsPerOver = state.setup.rules.ballsPerOver.coerceAtLeast(1)
                    val totalBalls = state.setup.overs * ballsPerOver
                    val remainingBalls = (totalBalls - inn.legalBalls).coerceAtLeast(0)
                    val projected = if (inn.currentRunRate > 0) (inn.currentRunRate * state.setup.overs).toInt() else 0
                    Text(
                        text = "$remainingBalls balls left · Proj: $projected",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 6. Fixed Bottom Scoring Keypad
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Contextual blocker prompt if action required
                when {
                    state.status == MatchStatus.INTERRUPTED && !isLockedByOtherSession -> {
                        Button(
                            onClick = onResumeMatch,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("scoring_resume_prompt_btn"),
                        ) {
                            Text("Match paused · Tap to resume scoring", fontWeight = FontWeight.Bold)
                        }
                    }
                    inn.needsNextBatter && !isLockedByOtherSession -> {
                        Button(
                            onClick = onSelectStriker,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("scoring_next_batter_prompt_btn"),
                        ) {
                            Text("Select next batter to continue", fontWeight = FontWeight.Bold)
                        }
                    }
                    inn.needsNextBowler && !isLockedByOtherSession -> {
                        Button(
                            onClick = onSelectBowler,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("scoring_next_bowler_prompt_btn"),
                        ) {
                            Icon(CricHubIcons.CricketBall, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Over Complete · Select Next Bowler", fontWeight = FontWeight.Bold)
                        }
                    }
                    currentBowlerReachedMax && !isLockedByOtherSession -> {
                        Button(
                            onClick = onSelectBowler,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.wicket,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("scoring_bowler_limit_prompt_btn"),
                        ) {
                            Text(
                                text = "${inn.currentBowlerName} reached $maxOversLimit ov · Change bowler",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Keypad Row 1: 0 (Dot), 1 (Run), 2 (Runs), 3 (Runs)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScoringKeypadButton(
                        badgeText = "0",
                        caption = stringResource(R.string.scoring_key_dot),
                        enabled = keypadEnabled,
                        fillColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onRecordRun(0) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_0"),
                    )
                    ScoringKeypadButton(
                        badgeText = "1",
                        caption = stringResource(R.string.scoring_key_run),
                        enabled = keypadEnabled,
                        fillColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onRecordRun(1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_1"),
                    )
                    ScoringKeypadButton(
                        badgeText = "2",
                        caption = stringResource(R.string.scoring_key_runs),
                        enabled = keypadEnabled,
                        fillColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onRecordRun(2) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_2"),
                    )
                    ScoringKeypadButton(
                        badgeText = "3",
                        caption = stringResource(R.string.scoring_key_runs),
                        enabled = keypadEnabled,
                        fillColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onRecordRun(3) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_3"),
                    )
                }

                // Keypad Row 2: 4 (Four), 6 (Six), W (Wicket), ••• (More)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val fourFg = if (semantic.four.luminance() > 0.45f) Color(0xFF091E2C) else Color.White
                    val sixFg = if (semantic.six.luminance() > 0.45f) Color(0xFF1B0A2E) else Color.White
                    val wicketFg = if (semantic.wicket.luminance() > 0.45f) Color(0xFF2B0707) else Color.White
                    ScoringKeypadButton(
                        badgeText = "4",
                        caption = stringResource(R.string.scoring_key_four),
                        enabled = keypadEnabled,
                        fillColor = semantic.four,
                        contentColor = fourFg,
                        borderHighlight = semantic.four.copy(alpha = 0.35f),
                        onClick = { onRecordRun(4) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_4"),
                    )
                    ScoringKeypadButton(
                        badgeText = "6",
                        caption = stringResource(R.string.scoring_key_six),
                        enabled = keypadEnabled,
                        fillColor = semantic.six,
                        contentColor = sixFg,
                        borderHighlight = semantic.six.copy(alpha = 0.35f),
                        onClick = { onRecordRun(6) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_run_6"),
                    )
                    ScoringKeypadButton(
                        badgeText = "W",
                        caption = stringResource(R.string.scoring_key_wicket),
                        enabled = keypadEnabled,
                        fillColor = semantic.wicket,
                        contentColor = wicketFg,
                        borderHighlight = semantic.wicket.copy(alpha = 0.35f),
                        onClick = onOpenWicket,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_wicket"),
                    )
                    ScoringKeypadButton(
                        badgeText = null,
                        badgeIcon = CricHubIcons.MoreHoriz,
                        caption = stringResource(R.string.scoring_key_more),
                        enabled = keypadEnabled,
                        fillColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onOpenMoreActions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keypad_extras_more"),
                    )
                }

                // Quick Bottom Bar: Undo | Wide | No-Ball | Swap Strike
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickBarAction(
                        label = stringResource(R.string.scoring_undo),
                        icon = CricHubIcons.Undo,
                        enabled = canUndo,
                        onClick = onUndo,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("scoring_undo_button"),
                    )
                    QuickBarAction(
                        label = stringResource(R.string.scoring_wide),
                        enabled = keypadEnabled,
                        onClick = onOpenWide,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("keypad_wide"),
                    )
                    QuickBarAction(
                        label = stringResource(R.string.scoring_no_ball),
                        enabled = keypadEnabled,
                        onClick = onOpenNoBall,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("keypad_noball"),
                    )
                    QuickBarAction(
                        label = stringResource(R.string.scoring_swap),
                        icon = CricHubIcons.SwapHoriz,
                        enabled = keypadEnabled && inn.nonStrikerName.isNotBlank(),
                        onClick = onSwapStrike,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("scoring_swap_strike_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatColHeader(label: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = Modifier.width(width),
    )
}

@Composable
private fun StatCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
    muted: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = ScoreMonoFontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
        ),
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
        modifier = Modifier.width(width),
    )
}

@Composable
private fun ScoringBatterTableRow(
    name: String,
    runs: Int,
    balls: Int,
    fours: Int,
    sixes: Int,
    sr: Double,
    isStriker: Boolean,
    canEdit: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (isStriker && canEdit) "$name *" else name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isStriker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (canEdit) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onEditClick)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CricHubIcons.Edit,
                        contentDescription = "Edit batter name",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        StatCell("$runs", 30.dp, bold = true)
        StatCell("$balls", 30.dp, muted = true)
        StatCell("$fours", 24.dp, muted = true)
        StatCell("$sixes", 24.dp, muted = true)
        StatCell(String.format("%.1f", sr), 44.dp, muted = true)
    }
}

@Composable
internal fun ScoringOverBallChip(ball: BallDisplayItem) {
    val semantic = CricHubThemeTokens.colors
    val isDot = !ball.isWicket && !ball.isExtra && ball.totalBallRuns == 0
    val label = when {
        ball.isWicket -> "W"
        isDot -> "·"
        else -> ball.shortBadge
    }
    val wicketFg = if (semantic.wicket.luminance() > 0.45f) Color(0xFF2B0707) else Color.White
    val fourFg = if (semantic.four.luminance() > 0.45f) Color(0xFF091E2C) else Color.White
    val sixFg = if (semantic.six.luminance() > 0.45f) Color(0xFF1B0A2E) else Color.White
    val (bg, fg, border) = when {
        ball.isWicket -> Triple(semantic.wicket, wicketFg, semantic.wicket)
        ball.isFour -> Triple(semantic.four, fourFg, semantic.four)
        ball.isSix -> Triple(semantic.six, sixFg, semantic.six)
        ball.isExtra -> Triple(semantic.amberTint, semantic.amberInk, semantic.amberInk.copy(alpha = 0.4f))
        else -> Triple(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, semantic.cardBorder)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.size(26.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (label.length > 2) 8.5.sp else 11.sp,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ScoringKeypadButton(
    badgeText: String?,
    caption: String,
    enabled: Boolean,
    fillColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeIcon: ImageVector? = null,
    borderHighlight: Color? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val alpha = if (enabled) 1f else 0.42f
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = fillColor.copy(alpha = if (enabled) 1f else 0.5f),
        border = BorderStroke(1.dp, (borderHighlight ?: semantic.cardBorder).copy(alpha = alpha)),
        modifier = modifier
            .height(56.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (badgeIcon != null) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = caption,
                    tint = contentColor.copy(alpha = alpha),
                    modifier = Modifier.size(22.dp),
                )
            } else if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                    ),
                    color = contentColor.copy(alpha = alpha),
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp,
                ),
                color = contentColor.copy(alpha = if (enabled) 0.85f else 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickBarAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val fg = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) semantic.subtleSurface else semantic.subtleSurface.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
