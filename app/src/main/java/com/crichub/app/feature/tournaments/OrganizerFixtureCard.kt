package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
internal fun OrganizerFixtureCard(
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canScore: Boolean,
    canEditFixtures: Boolean,
    hasConflict: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEditFixture: () -> Unit,
    onReschedule: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onUpdateStatus: () -> Unit,
    onLinkMatch: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onPrimaryAction: () -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    onTapSlot: ((String) -> Unit)? = null,
    onSubmitResult: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    var showOverflow by remember { mutableStateOf(false) }

    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val hasRealScorecard = hasMatch && !fixture.isManualResult
    val setupPending = hasMatch && linkedMatch?.entity?.setupCompleted == false
    val displayStatus = fixture.resolvedDisplayStatus(linkedMatch?.entity?.setupCompleted)
    val isUnstarted = !fixture.isCompleted && fixture.linkedMatchId.isNullOrBlank() && !fixture.isTerminalStatus

    val (statusLabel, statusColor, statusBg) = when (displayStatus) {
        FixtureStatus.COMPLETED -> Triple("COMPLETED", semantic.live, semantic.mintTint)
        FixtureStatus.SETUP_IN_PROGRESS -> Triple("SETUP IN PROGRESS", semantic.gold, semantic.amberTint)
        FixtureStatus.LIVE -> Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        FixtureStatus.POSTPONED -> Triple("POSTPONED", semantic.gold, semantic.amberTint)
        FixtureStatus.WALKOVER, FixtureStatus.WITHDRAWN, FixtureStatus.BYE, FixtureStatus.ABANDONED, FixtureStatus.CANCELLED ->
            Triple(displayStatus.label.uppercase(), MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        FixtureStatus.UNASSIGNED -> Triple("ASSIGN TEAMS", semantic.gold, semantic.amberTint)
        FixtureStatus.AWAITING_QUALIFICATION -> Triple("AWAITING WINNER", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        else -> Triple("READY", MaterialTheme.colorScheme.primary, semantic.mintTint)
    }

    val teamADisplay = fixture.teamAName.ifBlank { fixture.teamASourceLabel ?: "Assign team" }
    val teamBDisplay = fixture.teamBName.ifBlank { fixture.teamBSourceLabel ?: "Assign team" }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 0.9.dp,
            color = if (displayStatus == FixtureStatus.LIVE) semantic.liveDot.copy(alpha = 0.45f) else semantic.cardBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .let { mod ->
                if (onOpenDetail != null) mod.clickable(onClick = onOpenDetail) else mod
            }
            .testTag("organizer_fixture_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append("M${fixture.matchNumber} · ${fixture.roundName.uppercase()}")
                        if (!fixture.groupName.isNullOrBlank()) append(" · ${fixture.groupName.uppercase()}")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasConflict) {
                        Surface(shape = RoundedCornerShape(4.dp), color = semantic.wicketBg) {
                            Text(
                                text = "CONFLICT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                color = semantic.wicket,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (fixture.isManualResult) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = semantic.amberTint,
                            modifier = Modifier.testTag("fixture_manual_badge_${fixture.id}"),
                        ) {
                            Text(
                                text = "MANUAL",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                color = semantic.gold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(4.dp), color = statusBg) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = statusColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            val activeBattingTeam = linkedMatch?.scoreState?.activeInnings?.battingTeamName
            val isTeamABatting = linkedMatch != null && !fixture.isCompleted &&
                activeBattingTeam.equals(fixture.teamAName, ignoreCase = true)
            val isTeamBBatting = linkedMatch != null && !fixture.isCompleted &&
                activeBattingTeam.equals(fixture.teamBName, ignoreCase = true)

            val slots = listOf(
                FixtureSlotDisplay(
                    slot = "A",
                    displayName = teamADisplay,
                    score = fixture.teamAScore,
                    isBatting = isTeamABatting,
                    isPlaceholder = fixture.isTeamASlotPlaceholder,
                    isDirectEditable = canEditFixtures && isUnstarted && fixture.teamASourceFixtureId.isNullOrBlank() && onTapSlot != null,
                    isReentry = !fixture.teamAReentryEventId.isNullOrBlank(),
                    isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamAName, ignoreCase = true),
                ),
                FixtureSlotDisplay(
                    slot = "B",
                    displayName = teamBDisplay,
                    score = fixture.teamBScore,
                    isBatting = isTeamBBatting,
                    isPlaceholder = fixture.isTeamBSlotPlaceholder,
                    isDirectEditable = canEditFixtures && isUnstarted && fixture.teamBSourceFixtureId.isNullOrBlank() && onTapSlot != null,
                    isReentry = !fixture.teamBReentryEventId.isNullOrBlank(),
                    isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamBName, ignoreCase = true),
                ),
            )

            slots.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { mod ->
                            if (item.isDirectEditable) {
                                mod
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onTapSlot?.invoke(item.slot) }
                                    .padding(vertical = 2.dp)
                            } else {
                                mod
                            }
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        TeamCrest(name = item.displayName, size = 20.dp)
                        Text(
                            text = if (item.isPlaceholder && item.isDirectEditable) "Assign team" else item.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (item.isWinner || item.isBatting || !item.isPlaceholder) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = when {
                                item.isWinner -> MaterialTheme.colorScheme.primary
                                item.isPlaceholder && item.isDirectEditable -> MaterialTheme.colorScheme.primary
                                item.isPlaceholder -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.isReentry) {
                            Surface(shape = RoundedCornerShape(4.dp), color = semantic.amberTint) {
                                Text(
                                    text = "2nd",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = semantic.gold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (item.isBatting) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                    if (!item.score.isNullOrBlank()) {
                        Text(
                            text = item.score,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    } else if (item.isDirectEditable && item.isPlaceholder) {
                        Text(
                            text = "Tap to assign",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!fixture.resultSummary.isNullOrBlank()) {
                Text(
                    text = fixture.resultSummary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (linkedMatch != null && !setupPending) {
                val active = linkedMatch.scoreState.activeInnings
                Text(
                    text = "${active.battingTeamName}: ${active.totalRuns}-${active.wickets} (${active.oversFormatted} ov)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold),
                    color = semantic.liveDot,
                    maxLines = 1,
                )
            } else if (fixture.statusNote.isNotBlank()) {
                Text(
                    text = fixture.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val dayPart = if (fixture.dayNumber > 0) "Day ${fixture.dayNumber}" else null
            val datePart = fixture.dateLabel.takeIf {
                it.isNotBlank() && !it.equals(dayPart.orEmpty(), ignoreCase = true)
            }
            val meta = listOfNotNull(
                dayPart,
                datePart,
                fixture.timeSlotLabel.takeIf { it.isNotBlank() },
                fixture.venue.takeIf { it.isNotBlank() },
                "${fixture.effectiveOversQuota} ov",
            ).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canEditFixtures && isUnstarted) {
                    OutlinedButton(
                        onClick = onOpenDetail ?: onEditFixture,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_fixture_${fixture.id}"),
                    ) {
                        Text("Manage", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onReschedule,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("schedule_fixture_${fixture.id}"),
                    ) {
                        Text(stringResource(R.string.matches_reschedule_action), style = MaterialTheme.typography.labelMedium)
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fixture_more_${fixture.id}"),
                        ) {
                            Icon(CricHubIcons.MoreVert, contentDescription = "More fixture options")
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            if (canMoveUp) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.matches_reorder_up)) },
                                    onClick = { showOverflow = false; onMoveUp() },
                                )
                            }
                            if (canMoveDown) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.matches_reorder_down)) },
                                    onClick = { showOverflow = false; onMoveDown() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.matches_status_action)) },
                                onClick = { showOverflow = false; onUpdateStatus() },
                            )
                            if (fixture.isTeamsResolved) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.matches_link_existing_action)) },
                                    onClick = { showOverflow = false; onLinkMatch() },
                                )
                                if (onSubmitResult != null && !fixture.isCompleted && !fixture.isTerminalStatus) {
                                    DropdownMenuItem(
                                        text = { Text("Submit result manually") },
                                        onClick = { showOverflow = false; onSubmitResult() },
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = { Text("Delete fixture", color = semantic.wicket) },
                                onClick = { showOverflow = false; onDelete() },
                            )
                        }
                    }
                } else if (fixture.isTeamsResolved) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_fixture_${fixture.id}"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Share,
                            contentDescription = "Share fixture",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                val ctaEnabled = when {
                    fixture.isCompleted && hasRealScorecard -> true
                    hasRealScorecard -> true
                    fixture.isManualResult && onOpenDetail != null -> true
                    else -> fixture.isStartable && canScore
                }
                val ctaLabel = when {
                    fixture.isCompleted && hasRealScorecard -> stringResource(R.string.match_action_view_scorecard)
                    fixture.isManualResult -> "Manual result"
                    setupPending && canScore -> stringResource(R.string.matches_continue_setup)
                    hasMatch && canScore -> stringResource(R.string.match_action_resume_scoring)
                    hasMatch -> stringResource(R.string.explore_matches_watch_live)
                    displayStatus in setOf(
                        FixtureStatus.WALKOVER,
                        FixtureStatus.WITHDRAWN,
                        FixtureStatus.BYE,
                        FixtureStatus.ABANDONED,
                        FixtureStatus.CANCELLED,
                    ) -> displayStatus.label
                    displayStatus == FixtureStatus.UNASSIGNED -> "Assign teams"
                    displayStatus == FixtureStatus.AWAITING_QUALIFICATION -> stringResource(R.string.matches_awaiting_teams)
                    displayStatus == FixtureStatus.POSTPONED && canScore -> "Start anyway"
                    canScore -> stringResource(R.string.matches_action_start_match)
                    else -> stringResource(R.string.match_scheduled_fallback)
                }

                Button(
                    onClick = {
                        if (fixture.isManualResult && onOpenDetail != null) onOpenDetail() else onPrimaryAction()
                    },
                    enabled = ctaEnabled,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fixture_action_${fixture.id}"),
                ) {
                    Text(ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class FixtureSlotDisplay(
    val slot: String,
    val displayName: String,
    val score: String?,
    val isBatting: Boolean,
    val isPlaceholder: Boolean,
    val isDirectEditable: Boolean,
    val isReentry: Boolean,
    val isWinner: Boolean,
)
