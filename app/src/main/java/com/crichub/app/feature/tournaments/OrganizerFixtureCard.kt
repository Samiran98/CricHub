package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubCard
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
) {
    val semantic = CricHubThemeTokens.colors
    var showOverflow by remember { mutableStateOf(false) }

    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val setupPending = hasMatch && linkedMatch?.entity?.setupCompleted == false
    val effStatus = fixture.effectiveStatus
    val isUnstarted = !fixture.isCompleted && fixture.linkedMatchId.isNullOrBlank() && !fixture.isTerminalStatus

    val (statusLabel, statusColor, statusBg) = when {
        effStatus == FixtureStatus.COMPLETED || fixture.isCompleted ->
            Triple("COMPLETED", semantic.live, semantic.mintTint)
        setupPending ->
            Triple("SETUP PENDING", semantic.gold, semantic.amberTint)
        effStatus == FixtureStatus.LIVE || hasMatch ->
            Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        effStatus == FixtureStatus.POSTPONED ->
            Triple("POSTPONED", semantic.gold, semantic.amberTint)
        effStatus in setOf(FixtureStatus.WALKOVER, FixtureStatus.WITHDRAWN, FixtureStatus.BYE, FixtureStatus.ABANDONED) ->
            Triple(effStatus.label.uppercase(), MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        !fixture.isTeamsResolved ->
            Triple("AWAITING TEAMS", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        else ->
            Triple("SCHEDULED", MaterialTheme.colorScheme.primary, semantic.mintTint)
    }

    val teamADisplay = fixture.teamAName.ifBlank { fixture.teamASourceLabel ?: "TBD" }
    val teamBDisplay = fixture.teamBName.ifBlank { fixture.teamBSourceLabel ?: "TBD" }

    CricHubCard(
        modifier = Modifier
            .fillMaxWidth()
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
                        Surface(shape = RoundedCornerShape(999.dp), color = semantic.wicketBg) {
                            Text(
                                text = "CONFLICT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                color = semantic.wicket,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        maxLines = 1,
                    )
                }
            }

            val activeBattingTeam = linkedMatch?.scoreState?.activeInnings?.battingTeamName
            val isTeamABatting = linkedMatch != null && !fixture.isCompleted &&
                activeBattingTeam.equals(fixture.teamAName, ignoreCase = true)
            val isTeamBBatting = linkedMatch != null && !fixture.isCompleted &&
                activeBattingTeam.equals(fixture.teamBName, ignoreCase = true)
            val isPlaceholderA = fixture.teamAName.equals(fixture.teamASourceLabel, ignoreCase = true) ||
                teamADisplay.startsWith("Winner ") || teamADisplay == "TBD"
            val isPlaceholderB = fixture.teamBName.equals(fixture.teamBSourceLabel, ignoreCase = true) ||
                teamBDisplay.startsWith("Winner ") || teamBDisplay == "TBD"

            listOf(
                Triple(teamADisplay, fixture.teamAScore, isTeamABatting to isPlaceholderA),
                Triple(teamBDisplay, fixture.teamBScore, isTeamBBatting to isPlaceholderB),
            ).forEach { (name, score, flags) ->
                val (isBatting, isPlaceholder) = flags
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        TeamCrest(name = name, size = 20.dp)
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isBatting || !isPlaceholder) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isPlaceholder) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isBatting) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                    if (!score.isNullOrBlank()) {
                        Text(
                            text = score,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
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

            val meta = listOfNotNull(
                if (fixture.dayNumber > 0) "Day ${fixture.dayNumber}" else null,
                fixture.dateLabel.takeIf { it.isNotBlank() },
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
                        onClick = onEditFixture,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_fixture_${fixture.id}"),
                    ) {
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onReschedule,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                                    onClick = {
                                        showOverflow = false
                                        onMoveUp()
                                    },
                                )
                            }
                            if (canMoveDown) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.matches_reorder_down)) },
                                    onClick = {
                                        showOverflow = false
                                        onMoveDown()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.matches_status_action)) },
                                onClick = {
                                    showOverflow = false
                                    onUpdateStatus()
                                },
                            )
                            if (fixture.isTeamsResolved) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.matches_link_existing_action)) },
                                    onClick = {
                                        showOverflow = false
                                        onLinkMatch()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete fixture", color = semantic.wicket) },
                                onClick = {
                                    showOverflow = false
                                    onDelete()
                                },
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
                    fixture.isCompleted && hasMatch -> true
                    hasMatch -> true
                    else -> fixture.isStartable && canScore
                }
                val ctaLabel = when {
                    fixture.isCompleted && hasMatch -> stringResource(R.string.match_action_view_scorecard)
                    setupPending && canScore -> stringResource(R.string.matches_continue_setup)
                    hasMatch && canScore -> stringResource(R.string.match_action_resume_scoring)
                    hasMatch -> stringResource(R.string.explore_matches_watch_live)
                    effStatus in setOf(FixtureStatus.WALKOVER, FixtureStatus.WITHDRAWN, FixtureStatus.BYE, FixtureStatus.ABANDONED) -> effStatus.label
                    !fixture.isTeamsResolved -> stringResource(R.string.matches_awaiting_teams)
                    effStatus == FixtureStatus.POSTPONED && canScore -> "Start anyway"
                    canScore -> stringResource(R.string.matches_action_start_match)
                    else -> stringResource(R.string.match_scheduled_fallback)
                }

                Button(
                    onClick = onPrimaryAction,
                    enabled = ctaEnabled,
                    shape = RoundedCornerShape(10.dp),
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
