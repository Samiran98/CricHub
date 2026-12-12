package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.ScheduleConflict
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

private enum class MatchesStatusFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerFixturesTab(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview>,
    onGenerateFixtures: suspend (
        format: TournamentFormat,
        startDateLabel: String,
        firstTimeSlot: String,
        randomizeSeeding: Boolean,
        publishImmediately: Boolean,
    ) -> Result<List<TournamentFixture>>,
    onSaveFixture: suspend (fixture: TournamentFixture, publishIfRequested: Boolean?) -> Unit,
    onSetFixturesPublished: suspend (Boolean) -> Unit,
    onDeleteFixture: suspend (String) -> Unit,
    onStartFixtureMatch: suspend (fixtureId: String, tossWinner: String, tossDecision: String) -> String,
    onOpenLiveScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    currentAuthUid: String? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showGenerateSheet by remember { mutableStateOf(false) }
    var showManualSheet by remember { mutableStateOf(false) }
    var editingScheduleFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var tossTargetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var confirmDeleteFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var statusFilter by remember { mutableStateOf(MatchesStatusFilter.ALL) }
    var roundFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val conflicts = remember(overview.fixtures) {
        TournamentEngine.detectScheduleConflicts(overview.fixtures)
    }
    val conflictingIds = remember(conflicts) {
        conflicts.flatMap { listOf(it.fixtureAId, it.fixtureBId) }.toSet()
    }
    val matchById = remember(linkedMatches) { linkedMatches.associateBy { it.entity.id } }

    val liveFixtures = remember(overview.fixtures) {
        overview.fixtures.filter { !it.isCompleted && !it.linkedMatchId.isNullOrBlank() }
    }
    val completedCount = remember(overview.fixtures) { overview.fixtures.count { it.isCompleted } }
    val upcomingCount = remember(overview.fixtures) {
        overview.fixtures.count { !it.isCompleted && it.linkedMatchId.isNullOrBlank() }
    }

    fun canScoreFixture(linkedMatch: MatchOverview?): Boolean = if (linkedMatch != null) {
        CricHubParticipationResolver.canUserScoreMatch(linkedMatch.entity, listOf(overview), currentAuthUid)
    } else {
        CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, currentAuthUid)
    }

    fun launchPrimaryAction(fx: TournamentFixture, canScore: Boolean) {
        val existingMatchId = fx.linkedMatchId
        when {
            fx.isCompleted && !existingMatchId.isNullOrBlank() -> onOpenSpectator(existingMatchId)
            !existingMatchId.isNullOrBlank() && canScore -> onOpenLiveScoring(existingMatchId)
            !existingMatchId.isNullOrBlank() -> onOpenSpectator(existingMatchId)
            canScore -> {
                tossTargetFixture = fx
            }
        }
    }

    fun shareFixtureSchedule(fx: TournamentFixture) {
        val slot = listOfNotNull(
            fx.dateLabel.takeIf { it.isNotBlank() },
            fx.timeSlotLabel.takeIf { it.isNotBlank() },
            fx.venue.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val msg = buildString {
            appendLine("🏏 ${overview.entity.name} — Match ${fx.matchNumber} (${fx.roundName})")
            appendLine("${fx.teamAName} vs ${fx.teamBName}")
            if (slot.isNotBlank()) appendLine("Schedule: $slot · ${fx.oversQuota} overs")
            if (!fx.resultSummary.isNullOrBlank()) appendLine("Result: ${fx.resultSummary}")
        }.trim()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Compact Matches Summary & Public Toggle Card
        CricHubCard(modifier = Modifier.testTag("matches_summary_card")) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${overview.format.label.uppercase()} · ${overview.entity.oversPerMatch} OV",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (overview.fixtures.isEmpty()) {
                                "No matches scheduled"
                            } else {
                                "${overview.fixtures.size} matches · $completedCount completed"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (overview.config.fixturesPublished) "Public" else "Private",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (overview.config.fixturesPublished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Switch(
                            checked = overview.config.fixturesPublished,
                            onCheckedChange = { pub -> scope.launch { onSetFixturesPublished(pub) } },
                            modifier = Modifier.testTag("toggle_fixtures_published"),
                        )
                    }
                }

                if (overview.fixtures.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MatchCounterPill(
                            label = "Live",
                            count = liveFixtures.size,
                            highlight = liveFixtures.isNotEmpty(),
                            accent = semantic.liveDot,
                            modifier = Modifier.weight(1f),
                        )
                        MatchCounterPill(
                            label = "Upcoming",
                            count = upcomingCount,
                            highlight = false,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        MatchCounterPill(
                            label = "Done",
                            count = completedCount,
                            highlight = false,
                            accent = semantic.live,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 2. Primary Schedule Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { showGenerateSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("open_generate_fixtures_button"),
            ) {
                Text("Generate fixtures", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showManualSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("open_manual_fixture_button"),
            ) {
                Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add match", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // 3. Schedule Conflicts Banner (with quick fix action)
        if (conflicts.isNotEmpty()) {
            ScheduleConflictsBanner(
                conflicts = conflicts,
                fixtures = overview.fixtures,
                onFixFixture = { fx -> editingScheduleFixture = fx },
            )
        }

        // 4. Live Match Spotlight (if matches are active right now)
        if (liveFixtures.isNotEmpty()) {
            liveFixtures.forEach { liveFx ->
                val linkedMatch = liveFx.linkedMatchId?.let { matchById[it] }
                val canScore = canScoreFixture(linkedMatch)
                LiveMatchSpotlightCard(
                    fixture = liveFx,
                    linkedMatch = linkedMatch,
                    canScore = canScore,
                    onResume = { launchPrimaryAction(liveFx, canScore) },
                    onOpenSpectator = { liveFx.linkedMatchId?.let(onOpenSpectator) },
                )
            }
        }

        if (overview.fixtures.isEmpty()) {
            EmptyStateCard(
                title = "No fixtures scheduled yet.",
                description = "Auto-generate a League, Knockout, or Groups + Knockout schedule from your confirmed teams, or add a match manually.",
                icon = CricHubIcons.Calendar,
                actionLabel = "Generate fixtures",
                onAction = { showGenerateSheet = true },
            )
        } else {
            // 5. Search & Status / Round Filters
            if (overview.fixtures.size > 3) {
                CricHubOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search team, match #, or ground...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = CricHubIcons.Search,
                            contentDescription = "Search matches",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(CricHubIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("matches_search_input"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MatchesStatusFilter.entries.forEach { st ->
                    val count = when (st) {
                        MatchesStatusFilter.ALL -> overview.fixtures.size
                        MatchesStatusFilter.LIVE -> liveFixtures.size
                        MatchesStatusFilter.UPCOMING -> upcomingCount
                        MatchesStatusFilter.COMPLETED -> completedCount
                    }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text("${st.label} ($count)") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("matches_status_filter_${st.name.lowercase()}"),
                    )
                }
            }

            val rounds = remember(overview.fixtures) {
                listOf("All") + overview.fixtures.map { it.roundName }.distinct()
            }
            if (rounds.size > 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rounds.forEach { label ->
                        FilterChip(
                            selected = roundFilter == label,
                            onClick = { roundFilter = label },
                            label = { Text(label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }

            val shown = remember(overview.fixtures, statusFilter, roundFilter, searchQuery) {
                val q = searchQuery.trim().lowercase()
                overview.fixtures.filter { fx ->
                    val matchesStatus = when (statusFilter) {
                        MatchesStatusFilter.ALL -> true
                        MatchesStatusFilter.LIVE -> !fx.isCompleted && !fx.linkedMatchId.isNullOrBlank()
                        MatchesStatusFilter.UPCOMING -> !fx.isCompleted && fx.linkedMatchId.isNullOrBlank()
                        MatchesStatusFilter.COMPLETED -> fx.isCompleted
                    }
                    val matchesRound = roundFilter == "All" || fx.roundName == roundFilter
                    val matchesQuery = q.isBlank() ||
                        fx.teamAName.lowercase().contains(q) ||
                        fx.teamBName.lowercase().contains(q) ||
                        fx.venue.lowercase().contains(q) ||
                        fx.roundName.lowercase().contains(q) ||
                        "m${fx.matchNumber}".contains(q)
                    matchesStatus && matchesRound && matchesQuery
                }
            }

            if (shown.isEmpty()) {
                EmptyStateCard(
                    title = "No matches match current filters.",
                    description = "Try clearing the search or switching back to All matches.",
                    icon = CricHubIcons.Search,
                    actionLabel = "Reset filters",
                    onAction = {
                        statusFilter = MatchesStatusFilter.ALL
                        roundFilter = "All"
                        searchQuery = ""
                    },
                )
            } else {
                shown.forEach { fx ->
                    val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
                    val canScore = canScoreFixture(linkedMatch)
                    OrganizerFixtureCard(
                        fixture = fx,
                        linkedMatch = linkedMatch,
                        canScore = canScore,
                        hasConflict = fx.id in conflictingIds,
                        onEditSchedule = { editingScheduleFixture = fx },
                        onShare = { shareFixtureSchedule(fx) },
                        onDelete = { confirmDeleteFixture = fx },
                        onPrimaryAction = { launchPrimaryAction(fx, canScore) },
                    )
                }
            }
        }
    }

    if (showGenerateSheet) {
        GenerateFixturesSheet(
            overview = overview,
            onDismiss = { showGenerateSheet = false },
            onGenerate = { fmt, dateLabel, timeSlot, randomize, publish ->
                val res = onGenerateFixtures(fmt, dateLabel, timeSlot, randomize, publish)
                res.onSuccess {
                    Toast.makeText(context, "${it.size} fixtures generated", Toast.LENGTH_SHORT).show()
                    showGenerateSheet = false
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Could not generate fixtures", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showManualSheet) {
        ManualFixtureSheet(
            overview = overview,
            onDismiss = { showManualSheet = false },
            onSave = { fixture ->
                onSaveFixture(fixture, null)
                showManualSheet = false
            },
        )
    }

    val scheduleTarget = editingScheduleFixture
    if (scheduleTarget != null) {
        ScheduleFixtureSheet(
            fixture = scheduleTarget,
            availableGrounds = overview.config.location.allGrounds,
            onDismiss = { editingScheduleFixture = null },
            onSave = { updated ->
                onSaveFixture(updated, null)
                editingScheduleFixture = null
            },
        )
    }

    confirmDeleteFixture?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteFixture = null },
            title = { Text("Delete M${target.matchNumber}?") },
            text = { Text("Remove ${target.teamAName} vs ${target.teamBName} from the schedule?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { onDeleteFixture(target.id) }
                        confirmDeleteFixture = null
                    },
                ) { Text("Delete", color = semantic.wicket, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteFixture = null }) { Text("Cancel") }
            },
        )
    }

    tossTargetFixture?.let { fx ->
        FixtureTossSheet(
            fixture = fx,
            onDismiss = { tossTargetFixture = null },
            onConfirmStart = { winnerName, decision ->
                val newMatchId = onStartFixtureMatch(fx.id, winnerName, decision)
                tossTargetFixture = null
                onOpenLiveScoring(newMatchId)
            },
        )
    }
}

@Composable
private fun MatchCounterPill(
    label: String,
    count: Int,
    highlight: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) semantic.wicketBg else semantic.subtleSurface,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
        }
    }
}

@Composable
private fun ScheduleConflictsBanner(
    conflicts: List<ScheduleConflict>,
    fixtures: List<TournamentFixture>,
    onFixFixture: (TournamentFixture) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val fixtureById = remember(fixtures) { fixtures.associateBy { it.id } }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = semantic.wicketBg,
        border = BorderStroke(1.dp, semantic.wicketBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("matches_conflicts_banner"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Schedule overlap detected (${conflicts.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = semantic.wicket,
            )
            conflicts.take(3).forEach { c ->
                val targetFx = fixtureById[c.fixtureBId] ?: fixtureById[c.fixtureAId]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "• ${c.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (targetFx != null) {
                        TextButton(
                            onClick = { onFixFixture(targetFx) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Reschedule M${targetFx.matchNumber}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMatchSpotlightCard(
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canScore: Boolean,
    onResume: () -> Unit,
    onOpenSpectator: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(
        containerColor = semantic.scoreboardBg,
        borderColor = semantic.scoreboardDeep,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("matches_live_spotlight_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LIVE NOW · M${fixture.matchNumber} ${fixture.roundName.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                    color = semantic.limeAccent,
                )
                Surface(shape = RoundedCornerShape(999.dp), color = semantic.liveDot) {
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "${fixture.teamAName} vs ${fixture.teamBName}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = semantic.scoreboardText,
            )
            if (linkedMatch != null) {
                val active = linkedMatch.scoreState.activeInnings
                Text(
                    text = "${active.battingTeamName}: ${active.totalRuns}/${active.wickets} (${active.oversFormatted} ov)",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = semantic.limeAccent,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canScore) {
                    Button(
                        onClick = onResume,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    ) { Text(stringResource(R.string.match_action_resume_scoring)) }
                    OutlinedButton(
                        onClick = onOpenSpectator,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, semantic.scoreboardMuted.copy(alpha = 0.5f)),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(stringResource(R.string.explore_matches_watch_live), color = semantic.scoreboardText)
                    }
                } else {
                    Button(
                        onClick = onOpenSpectator,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    ) { Text(stringResource(R.string.explore_matches_watch_live)) }
                }
            }
        }
    }
}

@Composable
private fun OrganizerFixtureCard(
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canScore: Boolean,
    hasConflict: Boolean,
    onEditSchedule: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val (statusLabel, statusColor, statusBg) = when {
        fixture.isCompleted -> Triple("COMPLETED", semantic.live, semantic.mintTint)
        hasMatch -> Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        !fixture.isTeamsResolved -> Triple("TBD", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        else -> Triple("SCHEDULED", MaterialTheme.colorScheme.primary, semantic.mintTint)
    }

    CricHubCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("organizer_fixture_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    Surface(shape = RoundedCornerShape(999.dp), color = statusBg) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fixture.teamAName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!fixture.teamAScore.isNullOrBlank()) {
                        Text(
                            text = fixture.teamAScore,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "vs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = fixture.teamBName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!fixture.teamBScore.isNullOrBlank()) {
                        Text(
                            text = fixture.teamBScore,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!fixture.resultSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.mintTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = fixture.resultSummary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else if (linkedMatch != null) {
                val active = linkedMatch.scoreState.activeInnings
                Text(
                    text = "${active.battingTeamName}: ${active.totalRuns}/${active.wickets} (${active.oversFormatted} ov)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold),
                    color = semantic.liveDot,
                )
            }

            val meta = listOfNotNull(
                fixture.dateLabel.takeIf { it.isNotBlank() },
                fixture.timeSlotLabel.takeIf { it.isNotBlank() },
                fixture.venue.takeIf { it.isNotBlank() },
                "${fixture.oversQuota} ov",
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
                OutlinedButton(
                    onClick = onEditSchedule,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("schedule_fixture_${fixture.id}"),
                ) {
                    Text("Schedule", style = MaterialTheme.typography.labelMedium)
                }
                if (fixture.isTeamsResolved) {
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
                if (!fixture.isCompleted && fixture.linkedMatchId == null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_fixture_${fixture.id}"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Trash,
                            contentDescription = "Delete fixture",
                            tint = semantic.wicket,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onPrimaryAction,
                    enabled = fixture.isTeamsResolved && (hasMatch || canScore),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fixture_action_${fixture.id}"),
                ) {
                    val label = when {
                        !fixture.isTeamsResolved -> "Awaiting teams"
                        fixture.isCompleted && hasMatch -> stringResource(R.string.match_action_view_scorecard)
                        hasMatch && canScore -> stringResource(R.string.match_action_resume_scoring)
                        hasMatch -> stringResource(R.string.explore_matches_watch_live)
                        canScore -> stringResource(R.string.matches_action_start_match)
                        else -> stringResource(R.string.match_scheduled_fallback)
                    }
                    Text(label)
                }
            }
        }
    }
}
