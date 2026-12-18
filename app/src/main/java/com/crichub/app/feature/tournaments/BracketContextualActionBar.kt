package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
internal fun BracketContextualActionBar(
    fixture: TournamentFixture,
    allFixtures: List<TournamentFixture>,
    linkedMatch: MatchOverview?,
    linkedMatchStatusById: Map<String, MatchStatus>,
    canEditFixtures: Boolean,
    canScore: Boolean,
    hasManualResultHandler: Boolean,
    onClearSelection: () -> Unit,
    onPrimaryAction: () -> Unit,
    onSubmitResult: () -> Unit,
    onEditSchedule: () -> Unit,
    onResolveFixture: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val hasRealScorecard = hasMatch && !fixture.isManualResult
    val setupPending = hasMatch && linkedMatch?.entity?.setupCompleted == false
    val displayStatus = fixture.resolvedDisplayStatus(linkedMatch?.entity?.setupCompleted)
    val isUnstarted = !fixture.isCompleted && !hasMatch && !fixture.isTerminalStatus

    val eligibility = remember(fixture, allFixtures, linkedMatchStatusById) {
        TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = fixture,
            allFixtures = allFixtures,
            linkedMatchStatusById = linkedMatchStatusById,
        )
    }

    val scheduleSummary = listOfNotNull(
        if (fixture.dayNumber > 0) "Day ${fixture.dayNumber}" else null,
        fixture.dateLabel.takeIf { it.isNotBlank() && !it.equals("Day ${fixture.dayNumber}", ignoreCase = true) },
        fixture.timeSlotLabel.takeIf { it.isNotBlank() },
        fixture.venue.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bracket_contextual_action_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "M${fixture.matchNumber} · ${fixture.roundName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = when (displayStatus) {
                                FixtureStatus.LIVE -> semantic.wicketBg
                                FixtureStatus.COMPLETED -> semantic.mintTint
                                FixtureStatus.SETUP_IN_PROGRESS -> semantic.amberTint
                                else -> semantic.subtleSurface
                            },
                        ) {
                            Text(
                                text = displayStatus.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = when (displayStatus) {
                                    FixtureStatus.LIVE -> semantic.liveDot
                                    FixtureStatus.COMPLETED -> semantic.live
                                    FixtureStatus.SETUP_IN_PROGRESS -> semantic.gold
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = "${fixture.teamAName.ifBlank { "Assign team" }} vs ${fixture.teamBName.ifBlank { "Assign team" }}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val detailLine = when {
                        !fixture.resultSummary.isNullOrBlank() -> fixture.resultSummary
                        eligibility.incompletePrerequisites.isNotEmpty() ->
                            "Waiting for ${eligibility.incompletePrerequisites.joinToString(" & ")} result"
                        eligibility.busyTeams.isNotEmpty() -> eligibility.blockingReason
                        scheduleSummary.isNotBlank() -> scheduleSummary
                        else -> null
                    }
                    if (!detailLine.isNullOrBlank()) {
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (eligibility.incompletePrerequisites.isNotEmpty() || eligibility.busyTeams.isNotEmpty()) {
                                semantic.gold
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bracket_clear_selection_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Close,
                        contentDescription = stringResource(R.string.fixtures_clear_selection_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            val primaryLabel = when {
                fixture.isCompleted && hasRealScorecard -> "View scorecard"
                setupPending && canScore -> "Continue setup"
                hasMatch && canScore -> "Resume scoring"
                hasMatch -> "Watch live"
                canScore && isUnstarted -> "Start match"
                else -> null
            }
            val primaryEnabled = when {
                fixture.isCompleted && hasRealScorecard -> true
                hasMatch -> true
                canScore && isUnstarted -> fixture.isTeamsResolved
                else -> false
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (primaryLabel != null) {
                    Button(
                        onClick = onPrimaryAction,
                        enabled = primaryEnabled,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bracket_action_primary"),
                    ) {
                        Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (canEditFixtures && !fixture.isCompleted && !fixture.isTerminalStatus && fixture.isTeamsResolved && hasManualResultHandler) {
                    OutlinedButton(
                        onClick = onSubmitResult,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bracket_action_submit_result"),
                    ) {
                        Text("Submit result", maxLines = 1)
                    }
                }
                if (canEditFixtures && isUnstarted) {
                    OutlinedButton(
                        onClick = onEditSchedule,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bracket_action_edit_schedule"),
                    ) {
                        Text("Edit schedule", maxLines = 1)
                    }
                }
                if (canEditFixtures) {
                    OutlinedButton(
                        onClick = onResolveFixture,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bracket_action_resolve"),
                    ) {
                        Text(if (fixture.isCompleted || fixture.isTerminalStatus) "Details" else "Resolve fixture", maxLines = 1)
                    }
                }
            }
        }
    }
}
