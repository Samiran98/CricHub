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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ScheduleConflict
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentScheduleConfig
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
    userRole: TournamentRole,
    onGenerateFixtures: suspend (
        format: TournamentFormat,
        startDateLabel: String,
        firstTimeSlot: String,
        randomizeSeeding: Boolean,
        publishImmediately: Boolean,
    ) -> Result<List<TournamentFixture>>,
    onUpdateSchedule: suspend (FixtureSetupMode, TournamentScheduleConfig) -> Result<Unit>,
    onSaveManualFixture: suspend (TournamentFixture, FixtureSlotSpec?, FixtureSlotSpec?) -> Result<TournamentFixture>,
    onReorderFixtures: suspend (List<TournamentFixture>) -> Result<Unit>,
    onRescheduleFixture: suspend (fixtureId: String, dayNumber: Int, dateLabel: String, timeSlotLabel: String, venue: String) -> Result<Unit>,
    onApplyFixtureStatus: suspend (fixtureId: String, status: FixtureStatus, awardedWinnerName: String?, note: String) -> Result<List<ProgressionConflict>>,
    onSetFixturesPublished: suspend (Boolean) -> Unit,
    onDeleteUnstartedFixture: suspend (String) -> Result<Unit>,
    onGetLinkableMatches: suspend (fixtureId: String) -> List<MatchOverview>,
    onLinkExistingMatch: suspend (fixtureId: String, matchId: String) -> Result<Unit>,
    onStartOrResumeFixtureSetup: suspend (TournamentFixture) -> Unit,
    onOpenLiveScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    currentAuthUid: String? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val canEditFixtures = userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
    val setupMode = overview.config.fixtureSetupMode
    val scheduleConfig = overview.config.scheduleConfig

    var showGenerateSheet by remember { mutableStateOf(false) }
    var showGenerateConfirmIfManual by remember { mutableStateOf(false) }
    var showScheduleConfigSheet by remember { mutableStateOf(false) }
    var editingManualFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var showAddManualSheet by remember { mutableStateOf(false) }
    var reschedulingFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var statusTargetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var linkTargetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var linkableMatches by remember { mutableStateOf<List<MatchOverview>>(emptyList()) }
    var confirmDeleteFixture by remember { mutableStateOf<TournamentFixture?>(null) }

    var selectedDayFilter by remember { mutableIntStateOf(0) } // 0 = All Matches
    var statusFilter by remember { mutableStateOf(MatchesStatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(linkTargetFixture?.id) {
        val target = linkTargetFixture ?: return@LaunchedEffect
        linkableMatches = onGetLinkableMatches(target.id)
    }

    val conflicts = remember(overview.fixtures) {
        TournamentEngine.detectScheduleConflicts(overview.fixtures)
    }
    val conflictingIds = remember(conflicts) {
        conflicts.flatMap { listOf(it.fixtureAId, it.fixtureBId) }.toSet()
    }
    val matchById = remember(linkedMatches) { linkedMatches.associateBy { it.entity.id } }

    val liveFixtures = remember(overview.fixtures) {
        overview.fixtures.filter { !it.isCompleted && !it.linkedMatchId.isNullOrBlank() && !it.isTerminalStatus }
    }
    val completedCount = remember(overview.fixtures) { overview.fixtures.count { it.isTerminalStatus } }
    val upcomingCount = remember(overview.fixtures) {
        overview.fixtures.count { !it.isTerminalStatus && it.linkedMatchId.isNullOrBlank() }
    }

    // Build day filter options from configured days + fixture day numbers
    val dayChips = remember(overview.fixtures, scheduleConfig.days) {
        val configuredByDay = scheduleConfig.days.associateBy { it.dayNumber }
        val dayNumbers = (scheduleConfig.days.map { it.dayNumber } + overview.fixtures.map { it.dayNumber.coerceAtLeast(1) })
            .distinct()
            .sorted()
        dayNumbers.map { dayNo ->
            val fxCount = overview.fixtures.count { it.dayNumber.coerceAtLeast(1) == dayNo }
            val dateLabel = configuredByDay[dayNo]?.dateLabel
                ?: overview.fixtures.firstOrNull { it.dayNumber.coerceAtLeast(1) == dayNo && it.dateLabel.isNotBlank() }?.dateLabel
                ?: "Day $dayNo"
            Triple(dayNo, dateLabel, fxCount)
        }
    }
    val isMultiDay = dayChips.size > 1 || overview.fixtures.map { it.dateLabel.ifBlank { "Day 1" } }.distinct().size > 1

    fun canScoreFixture(linkedMatch: MatchOverview?): Boolean = if (linkedMatch != null) {
        CricHubParticipationResolver.canUserScoreMatch(linkedMatch.entity, listOf(overview), currentAuthUid)
    } else {
        CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, currentAuthUid)
    }

    fun launchPrimaryAction(fx: TournamentFixture, canScore: Boolean) {
        val existingMatchId = fx.linkedMatchId
        val linkedMatch = existingMatchId?.let { matchById[it] }
        val setupPending = linkedMatch?.entity?.setupCompleted == false
        when {
            fx.isCompleted && !existingMatchId.isNullOrBlank() -> onOpenSpectator(existingMatchId)
            !existingMatchId.isNullOrBlank() && setupPending && canScore ->
                scope.launch { onStartOrResumeFixtureSetup(fx) }
            !existingMatchId.isNullOrBlank() && canScore -> onOpenLiveScoring(existingMatchId)
            !existingMatchId.isNullOrBlank() -> onOpenSpectator(existingMatchId)
            canScore && fx.isStartable ->
                scope.launch { onStartOrResumeFixtureSetup(fx) }
        }
    }

    fun shareFixtureSchedule(fx: TournamentFixture) {
        val slot = listOfNotNull(
            "Day ${fx.dayNumber.coerceAtLeast(1)}",
            fx.dateLabel.takeIf { it.isNotBlank() },
            fx.timeSlotLabel.takeIf { it.isNotBlank() },
            fx.venue.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val msg = buildString {
            appendLine("🏏 ${overview.entity.name} — Match ${fx.matchNumber} (${fx.roundName})")
            appendLine("${fx.teamAName} vs ${fx.teamBName}")
            if (slot.isNotBlank()) appendLine("Schedule: $slot · ${fx.effectiveOversQuota} overs")
            if (!fx.resultSummary.isNullOrBlank()) appendLine("Result: ${fx.resultSummary}")
        }.trim()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Matches Summary & Schedule Mode Card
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
                        Text(
                            text = stringResource(
                                R.string.matches_setup_mode_banner,
                                setupMode.label,
                                scheduleConfig.mode.label,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (canEditFixtures) {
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

        // 2. Organizer Action Row (hidden for Scorers)
        if (canEditFixtures) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showAddManualSheet = true },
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
                OutlinedButton(
                    onClick = { showScheduleConfigSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_schedule_config_button"),
                ) {
                    Icon(CricHubIcons.Calendar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.matches_schedule_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (setupMode != FixtureSetupMode.MANUAL) {
                    OutlinedButton(
                        onClick = {
                            if (overview.fixtures.any { it.manualCreated }) {
                                showGenerateConfirmIfManual = true
                            } else {
                                showGenerateSheet = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("open_generate_fixtures_button"),
                    ) {
                        Text("Auto", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 3. Schedule Conflicts Banner
        if (conflicts.isNotEmpty() && canEditFixtures) {
            ScheduleConflictsBanner(
                conflicts = conflicts,
                fixtures = overview.fixtures,
                onFixFixture = { fx -> reschedulingFixture = fx },
            )
        }

        // 4. Live Match Spotlight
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
                description = if (canEditFixtures) {
                    "Add matches manually with team slots or dependency placeholders, or configure auto-generation."
                } else {
                    "Matches added by tournament organizers will appear here."
                },
                icon = CricHubIcons.Calendar,
                actionLabel = if (canEditFixtures) "Add match" else null,
                onAction = if (canEditFixtures) {
                    { showAddManualSheet = true }
                } else null,
            )
        } else {
            // 5. Day-wise filter chips (with match count per day)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedDayFilter == 0,
                    onClick = { selectedDayFilter = 0 },
                    label = { Text(stringResource(R.string.matches_day_filter_all, overview.fixtures.size)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("matches_day_filter_all"),
                )
                dayChips.forEach { (dayNo, dateLabel, count) ->
                    FilterChip(
                        selected = selectedDayFilter == dayNo,
                        onClick = { selectedDayFilter = dayNo },
                        label = { Text(stringResource(R.string.matches_day_chip, dayNo, dateLabel, count)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("matches_day_filter_$dayNo"),
                    )
                }
            }

            // 6. Status Filter Chips + Search
            if (overview.fixtures.size > 3) {
                CricHubOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search team, match #, round, or ground...") },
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

            val shown = remember(overview.fixtures, selectedDayFilter, statusFilter, searchQuery) {
                val q = searchQuery.trim().lowercase()
                overview.fixtures
                    .sortedBy { it.matchNumber }
                    .filter { fx ->
                        val matchesDay = selectedDayFilter == 0 || fx.dayNumber.coerceAtLeast(1) == selectedDayFilter
                        val matchesStatus = when (statusFilter) {
                            MatchesStatusFilter.ALL -> true
                            MatchesStatusFilter.LIVE -> !fx.isCompleted && !fx.linkedMatchId.isNullOrBlank()
                            MatchesStatusFilter.UPCOMING -> !fx.isTerminalStatus && fx.linkedMatchId.isNullOrBlank()
                            MatchesStatusFilter.COMPLETED -> fx.isTerminalStatus
                        }
                        val matchesQuery = q.isBlank() ||
                            fx.teamAName.lowercase().contains(q) ||
                            fx.teamBName.lowercase().contains(q) ||
                            fx.venue.lowercase().contains(q) ||
                            fx.roundName.lowercase().contains(q) ||
                            "m${fx.matchNumber}".contains(q)
                        matchesDay && matchesStatus && matchesQuery
                    }
            }

            if (shown.isEmpty()) {
                EmptyStateCard(
                    title = "No matches match current filters.",
                    description = "Try clearing the search or switching back to All Matches.",
                    icon = CricHubIcons.Search,
                    actionLabel = "Reset filters",
                    onAction = {
                        selectedDayFilter = 0
                        statusFilter = MatchesStatusFilter.ALL
                        searchQuery = ""
                    },
                )
            } else if (isMultiDay && selectedDayFilter == 0) {
                val groupedByDay = shown.groupBy { it.dayNumber.coerceAtLeast(1) }.toSortedMap()
                groupedByDay.forEach { (dayNo, dayFixtures) ->
                    val dateLabel = dayChips.firstOrNull { it.first == dayNo }?.second
                        ?: dayFixtures.firstOrNull()?.dateLabel?.takeIf { it.isNotBlank() }
                        ?: "Day $dayNo"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("matches_day_group_$dayNo"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Day $dayNo · $dateLabel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${dayFixtures.size} ${if (dayFixtures.size == 1) "match" else "matches"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    dayFixtures.forEach { fx ->
                        val globalIdx = overview.fixtures.indexOfFirst { it.id == fx.id }
                        val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
                        val canScore = canScoreFixture(linkedMatch)
                        OrganizerFixtureCard(
                            fixture = fx,
                            linkedMatch = linkedMatch,
                            canScore = canScore,
                            canEditFixtures = canEditFixtures,
                            hasConflict = fx.id in conflictingIds,
                            canMoveUp = globalIdx > 0,
                            canMoveDown = globalIdx >= 0 && globalIdx < overview.fixtures.lastIndex,
                            onEditFixture = { editingManualFixture = fx },
                            onReschedule = { reschedulingFixture = fx },
                            onMoveUp = {
                                if (globalIdx > 0) {
                                    val mutable = overview.fixtures.toMutableList()
                                    val prev = mutable[globalIdx - 1]
                                    mutable[globalIdx - 1] = fx
                                    mutable[globalIdx] = prev
                                    scope.launch { onReorderFixtures(mutable) }
                                }
                            },
                            onMoveDown = {
                                if (globalIdx >= 0 && globalIdx < overview.fixtures.lastIndex) {
                                    val mutable = overview.fixtures.toMutableList()
                                    val next = mutable[globalIdx + 1]
                                    mutable[globalIdx + 1] = fx
                                    mutable[globalIdx] = next
                                    scope.launch { onReorderFixtures(mutable) }
                                }
                            },
                            onUpdateStatus = { statusTargetFixture = fx },
                            onLinkMatch = { linkTargetFixture = fx },
                            onShare = { shareFixtureSchedule(fx) },
                            onDelete = { confirmDeleteFixture = fx },
                            onPrimaryAction = { launchPrimaryAction(fx, canScore) },
                        )
                    }
                }
            } else {
                shown.forEach { fx ->
                    val globalIdx = overview.fixtures.indexOfFirst { it.id == fx.id }
                    val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
                    val canScore = canScoreFixture(linkedMatch)
                    OrganizerFixtureCard(
                        fixture = fx,
                        linkedMatch = linkedMatch,
                        canScore = canScore,
                        canEditFixtures = canEditFixtures,
                        hasConflict = fx.id in conflictingIds,
                        canMoveUp = globalIdx > 0,
                        canMoveDown = globalIdx >= 0 && globalIdx < overview.fixtures.lastIndex,
                        onEditFixture = { editingManualFixture = fx },
                        onReschedule = { reschedulingFixture = fx },
                        onMoveUp = {
                            if (globalIdx > 0) {
                                val mutable = overview.fixtures.toMutableList()
                                val prev = mutable[globalIdx - 1]
                                mutable[globalIdx - 1] = fx
                                mutable[globalIdx] = prev
                                scope.launch { onReorderFixtures(mutable) }
                            }
                        },
                        onMoveDown = {
                            if (globalIdx >= 0 && globalIdx < overview.fixtures.lastIndex) {
                                val mutable = overview.fixtures.toMutableList()
                                val next = mutable[globalIdx + 1]
                                mutable[globalIdx + 1] = fx
                                mutable[globalIdx] = next
                                scope.launch { onReorderFixtures(mutable) }
                            }
                        },
                        onUpdateStatus = { statusTargetFixture = fx },
                        onLinkMatch = { linkTargetFixture = fx },
                        onShare = { shareFixtureSchedule(fx) },
                        onDelete = { confirmDeleteFixture = fx },
                        onPrimaryAction = { launchPrimaryAction(fx, canScore) },
                    )
                }
            }
        }
    }

    if (showScheduleConfigSheet) {
        ScheduleConfigSheet(
            overview = overview,
            onDismiss = { showScheduleConfigSheet = false },
            onSave = onUpdateSchedule,
        )
    }

    if (showGenerateConfirmIfManual) {
        AlertDialog(
            onDismissRequest = { showGenerateConfirmIfManual = false },
            title = { Text("Preserve custom fixtures?") },
            text = { Text("You have manually configured fixtures. Auto-generation will be skipped for custom schedules unless you replace unstarted fixtures explicitly.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showGenerateConfirmIfManual = false
                        showGenerateSheet = true
                    },
                ) { Text("Review generator") }
            },
            dismissButton = {
                TextButton(onClick = { showGenerateConfirmIfManual = false }) { Text("Cancel") }
            },
        )
    }

    if (showGenerateSheet) {
        GenerateFixturesSheet(
            overview = overview,
            onDismiss = { showGenerateSheet = false },
            onGenerate = { fmt, dateLabel, timeSlot, randomize, publish ->
                val res = onGenerateFixtures(fmt, dateLabel, timeSlot, randomize, publish)
                res.onSuccess {
                    Toast.makeText(context, "${it.size} fixtures updated", Toast.LENGTH_SHORT).show()
                    showGenerateSheet = false
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Could not generate fixtures", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showAddManualSheet || editingManualFixture != null) {
        ManualFixtureSheet(
            overview = overview,
            editingFixture = editingManualFixture,
            onDismiss = {
                showAddManualSheet = false
                editingManualFixture = null
            },
            onSave = { fixture, slotA, slotB ->
                onSaveManualFixture(fixture, slotA, slotB)
            },
        )
    }

    reschedulingFixture?.let { target ->
        RescheduleFixtureSheet(
            fixture = target,
            overview = overview,
            onDismiss = { reschedulingFixture = null },
            onSave = { dayNo, dateLbl, timeLbl, venue ->
                onRescheduleFixture(target.id, dayNo, dateLbl, timeLbl, venue)
            },
        )
    }

    statusTargetFixture?.let { target ->
        FixtureStatusSheet(
            fixture = target,
            onDismiss = { statusTargetFixture = null },
            onApplyStatus = { st, winner, note ->
                onApplyFixtureStatus(target.id, st, winner, note).map { Unit }
            },
        )
    }

    linkTargetFixture?.let { target ->
        LinkExistingMatchSheet(
            fixture = target,
            linkableMatches = linkableMatches,
            onDismiss = { linkTargetFixture = null },
            onLinkMatch = { matchId ->
                onLinkExistingMatch(target.id, matchId)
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
                        scope.launch {
                            onDeleteUnstartedFixture(target.id).onFailure { err ->
                                Toast.makeText(context, err.message ?: "Could not delete fixture", Toast.LENGTH_SHORT).show()
                            }
                        }
                        confirmDeleteFixture = null
                    },
                ) { Text("Delete", color = semantic.wicket, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteFixture = null }) { Text("Cancel") }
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
    val setupPending = linkedMatch?.entity?.setupCompleted == false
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
                    text = "${if (setupPending) "SETUP IN PROGRESS" else "LIVE NOW"} · M${fixture.matchNumber} ${fixture.roundName.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                    color = semantic.limeAccent,
                )
                Surface(shape = RoundedCornerShape(999.dp), color = if (setupPending) semantic.gold else semantic.liveDot) {
                    Text(
                        text = if (setupPending) "SETUP" else "LIVE",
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
            if (linkedMatch != null && !setupPending) {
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
                    ) {
                        Text(
                            if (setupPending) stringResource(R.string.matches_continue_setup)
                            else stringResource(R.string.match_action_resume_scoring)
                        )
                    }
                    if (!setupPending) {
                        OutlinedButton(
                            onClick = onOpenSpectator,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.scoreboardMuted.copy(alpha = 0.5f)),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(stringResource(R.string.explore_matches_watch_live), color = semantic.scoreboardText)
                        }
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
