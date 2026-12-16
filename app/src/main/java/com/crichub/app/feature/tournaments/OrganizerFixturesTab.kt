package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.ScheduleConflict
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentScheduleConfig
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

private enum class MatchesStatusFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    SETUP("Setup"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
}

private enum class FixturesViewMode(val label: String) {
    BRACKET("Bracket"),
    SCHEDULE("Schedule"),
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
    onGenerateFromConfig: (suspend (
        config: TournamentFixtureConfig,
        autoAssignMode: TeamAssignmentMode,
        publishImmediately: Boolean,
    ) -> Result<List<TournamentFixture>>)? = null,
    onAssignTeamToSlot: (suspend (
        fixtureId: String,
        slot: String,
        teamName: String,
        teamRegId: String?,
        applyToMatchingPlaceholder: Boolean,
    ) -> Result<Unit>)? = null,
    onAutoPopulateSlots: (suspend (
        mode: TeamAssignmentMode,
        overwriteUnlockedOnly: Boolean,
    ) -> Result<List<TournamentFixture>>)? = null,
    onResolveVacantSlot: (suspend (
        fixtureId: String,
        vacantSlot: String,
        action: VacantSlotResolutionAction,
        replacementTeamName: String?,
        replacementTeamRegId: String?,
        waitlistedRegId: String?,
        reentryCandidate: ReentryCandidate?,
        reason: String,
    ) -> Result<String>)? = null,
    onCorrectFixtureResult: (suspend (
        fixtureId: String,
        correctedWinnerName: String?,
        reason: String,
    ) -> Result<List<ProgressionConflict>>)? = null,
    onRemoveTeamFromSlot: (suspend (
        fixtureId: String,
        slot: String,
        reason: String,
    ) -> Result<Unit>)? = null,
    onRegisterAndAssignTeamToSlot: (suspend (
        fixtureId: String,
        slot: String,
        teamName: String,
        captainName: String,
        captainMobile: String,
    ) -> Result<TournamentRegistration>)? = null,
    onSubmitManualResult: (suspend (
        submission: ManualResultSubmission,
        isCorrection: Boolean,
    ) -> Result<List<ProgressionConflict>>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val canEditFixtures = userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
    val fixtureConfig = overview.config.fixtureConfig
    val scheduleConfig = overview.config.scheduleConfig

    var viewMode by remember(overview.entity.id) {
        mutableStateOf(FixturesViewMode.BRACKET)
    }
    var showConfigureSheet by remember { mutableStateOf(false) }
    var showAssignTeamsSheet by remember { mutableStateOf(false) }
    var showScheduleConfigSheet by remember { mutableStateOf(false) }
    var showAddManualSheet by remember { mutableStateOf(false) }
    var editingManualFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var reschedulingFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var statusTargetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var linkTargetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var linkableMatches by remember { mutableStateOf<List<MatchOverview>>(emptyList()) }
    var confirmDeleteFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var slotPickerTarget by remember { mutableStateOf<Pair<TournamentFixture, String>?>(null) }
    var detailSheetFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var manualResultTarget by remember { mutableStateOf<Pair<TournamentFixture, Boolean>?>(null) }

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

    fun isFixtureLive(fx: TournamentFixture): Boolean {
        val linked = fx.linkedMatchId?.let { matchById[it] }
        val setupPending = linked?.entity?.setupCompleted == false || fx.status == FixtureStatus.SETUP_IN_PROGRESS
        return !fx.isCompleted && !fx.isTerminalStatus && !fx.linkedMatchId.isNullOrBlank() && !setupPending
    }

    fun isFixtureSetupInProgress(fx: TournamentFixture): Boolean {
        if (fx.isCompleted || fx.isTerminalStatus) return false
        val linked = fx.linkedMatchId?.let { matchById[it] }
        return (linked != null && !linked.entity.setupCompleted) || fx.status == FixtureStatus.SETUP_IN_PROGRESS
    }

    val liveFixtures = remember(overview.fixtures, matchById) {
        overview.fixtures.filter(::isFixtureLive)
    }
    val setupFixtures = remember(overview.fixtures, matchById) {
        overview.fixtures.filter(::isFixtureSetupInProgress)
    }
    val completedCount = remember(overview.fixtures) { overview.fixtures.count { it.isTerminalStatus } }
    val upcomingCount = remember(overview.fixtures, matchById) {
        overview.fixtures.count { !it.isTerminalStatus && !isFixtureLive(it) && !isFixtureSetupInProgress(it) }
    }
    val unassignedCount = remember(overview.fixtures) {
        overview.fixtures.count { fx ->
            !fx.isTerminalStatus && (
                (fx.teamASourceFixtureId.isNullOrBlank() && TournamentFixture.isSlotPlaceholderName(fx.teamAName)) ||
                    (fx.teamBSourceFixtureId.isNullOrBlank() && !fx.isBye && TournamentFixture.isSlotPlaceholderName(fx.teamBName))
                )
        }
    }

    // Build day filter options without duplicating "Day N · Day N"
    val dayChips = remember(overview.fixtures, scheduleConfig.days) {
        val configuredByDay = scheduleConfig.days.associateBy { it.dayNumber }
        val dayNumbers = (scheduleConfig.days.map { it.dayNumber } + overview.fixtures.map { it.dayNumber.coerceAtLeast(1) })
            .distinct()
            .sorted()
        dayNumbers.map { dayNo ->
            val fxCount = overview.fixtures.count { it.dayNumber.coerceAtLeast(1) == dayNo }
            val rawDate = configuredByDay[dayNo]?.dateLabel
                ?: overview.fixtures.firstOrNull { it.dayNumber.coerceAtLeast(1) == dayNo && it.dateLabel.isNotBlank() }?.dateLabel
                ?: ""
            val cleanDate = rawDate.trim().takeUnless {
                it.isBlank() || it.equals("Day $dayNo", ignoreCase = true)
            }
            val label = if (cleanDate != null) "Day $dayNo · $cleanDate" else "Day $dayNo"
            Triple(dayNo, label, fxCount)
        }
    }
    val isMultiDay = dayChips.size > 1

    fun canScoreFixture(linkedMatch: MatchOverview?): Boolean = if (linkedMatch != null) {
        CricHubParticipationResolver.canUserScoreMatch(linkedMatch.entity, listOf(overview), currentAuthUid)
    } else {
        CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(overview, currentAuthUid)
    }

    fun launchPrimaryAction(fx: TournamentFixture, canScore: Boolean) {
        val existingMatchId = fx.linkedMatchId
        val linkedMatch = existingMatchId?.let { matchById[it] }
        val setupPending = linkedMatch?.entity?.setupCompleted == false
        val hasRealScorecard = !existingMatchId.isNullOrBlank() && !fx.isManualResult
        when {
            fx.isCompleted && hasRealScorecard -> onOpenSpectator(existingMatchId!!)
            fx.isManualResult -> detailSheetFixture = fx
            !existingMatchId.isNullOrBlank() && setupPending && canScore ->
                scope.launch { onStartOrResumeFixtureSetup(fx) }
            !existingMatchId.isNullOrBlank() && canScore -> onOpenLiveScoring(existingMatchId)
            !existingMatchId.isNullOrBlank() -> onOpenSpectator(existingMatchId)
            canScore && fx.isStartable ->
                scope.launch { onStartOrResumeFixtureSetup(fx) }
            canEditFixtures -> detailSheetFixture = fx
        }
    }

    fun shareFixtureSchedule(fx: TournamentFixture) {
        val cleanDate = fx.dateLabel.takeIf { it.isNotBlank() && !it.equals("Day ${fx.dayNumber}", ignoreCase = true) }
        val slot = listOfNotNull(
            "Day ${fx.dayNumber.coerceAtLeast(1)}",
            cleanDate,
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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Flat Cricbuzz-style Fixtures Summary Header Section
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("matches_summary_card"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(semantic.mintTint)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${fixtureConfig.template.label.uppercase()} · ${overview.entity.oversPerMatch} OV",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (canEditFixtures) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (overview.config.fixturesPublished) "Public" else "Private",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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

                HorizontalDivider(color = semantic.cardBorder)

                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (overview.fixtures.isEmpty()) {
                                    "No fixtures configured"
                                } else {
                                    "${overview.fixtures.size} matches · $completedCount completed"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val subtitle = buildString {
                                append("${fixtureConfig.expectedTeamCount.coerceAtLeast(overview.config.maxTeams)} expected teams")
                                append(" · ${dayChips.size.coerceAtLeast(1)} day${if (dayChips.size > 1) "s" else ""}")
                                if (unassignedCount > 0) append(" · $unassignedCount awaiting team slots")
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (overview.fixtures.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MatchCounterPill(
                                label = "Live",
                                count = liveFixtures.size,
                                highlight = liveFixtures.isNotEmpty(),
                                accent = semantic.liveDot,
                                modifier = Modifier.weight(1f),
                            )
                            if (setupFixtures.isNotEmpty()) {
                                MatchCounterPill(
                                    label = "Setup",
                                    count = setupFixtures.size,
                                    highlight = false,
                                    accent = semantic.gold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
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
        }

        // 2. Organizer Action Strip (clear action labels, zero cryptic "Auto" button)
        if (canEditFixtures) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showConfigureSheet = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_configure_fixtures_button"),
                ) {
                    Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (overview.fixtures.isEmpty()) "Configure fixtures" else "Configure",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (overview.fixtures.isEmpty()) {
                            Toast.makeText(context, "Configure or add fixtures first.", Toast.LENGTH_SHORT).show()
                        } else {
                            showAssignTeamsSheet = true
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_assign_teams_button"),
                ) {
                    Icon(CricHubIcons.Teams, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Assign teams", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showAddManualSheet = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_manual_fixture_button"),
                ) {
                    Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 3. Schedule Conflicts Banner
        if (conflicts.isNotEmpty() && canEditFixtures) {
            ScheduleConflictsBanner(
                conflicts = conflicts,
                fixtures = overview.fixtures,
                onFixFixture = { fx -> detailSheetFixture = fx },
            )
        }

        // 4. Active Spotlights (strictly separate Live vs Setup In Progress)
        if (liveFixtures.isNotEmpty()) {
            liveFixtures.forEach { liveFx ->
                val linkedMatch = liveFx.linkedMatchId?.let { matchById[it] }
                val canScore = canScoreFixture(linkedMatch)
                LiveMatchSpotlightCard(
                    fixture = liveFx,
                    linkedMatch = linkedMatch,
                    isSetupPending = false,
                    canScore = canScore,
                    onResume = { launchPrimaryAction(liveFx, canScore) },
                    onOpenSpectator = { liveFx.linkedMatchId?.let(onOpenSpectator) },
                )
            }
        }
        if (setupFixtures.isNotEmpty()) {
            setupFixtures.forEach { setupFx ->
                val linkedMatch = setupFx.linkedMatchId?.let { matchById[it] }
                val canScore = canScoreFixture(linkedMatch)
                LiveMatchSpotlightCard(
                    fixture = setupFx,
                    linkedMatch = linkedMatch,
                    isSetupPending = true,
                    canScore = canScore,
                    onResume = { launchPrimaryAction(setupFx, canScore) },
                    onOpenSpectator = { setupFx.linkedMatchId?.let(onOpenSpectator) },
                )
            }
        }

        if (overview.fixtures.isEmpty()) {
            EmptyStateCard(
                title = "No fixtures generated yet.",
                description = if (canEditFixtures) {
                    "Generate a knockout or league bracket right away — even before teams register — or add individual matches manually."
                } else {
                    "Fixtures created by tournament organizers will appear here."
                },
                icon = CricHubIcons.Calendar,
                actionLabel = if (canEditFixtures) "Configure fixtures" else null,
                onAction = if (canEditFixtures) {
                    { showConfigureSheet = true }
                } else null,
            )
        } else {
            // 5. Schedule | Bracket View Mode Switcher + Day Settings Shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FixturesViewMode.entries.forEach { mode ->
                        val selected = viewMode == mode
                        Surface(
                            onClick = { viewMode = mode },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("view_mode_${mode.name.lowercase()}"),
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
                if (canEditFixtures) {
                    TextButton(
                        onClick = { showScheduleConfigSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_schedule_config_button"),
                    ) {
                        Icon(CricHubIcons.Calendar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.matches_schedule_btn))
                    }
                }
            }

            if (viewMode == FixturesViewMode.BRACKET) {
                if (canEditFixtures) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { showAssignTeamsSheet = true },
                            label = { Text("Assign teams") },
                            modifier = Modifier.testTag("bracket_ctrl_assign_teams"),
                        )
                        if (onAutoPopulateSlots != null) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    scope.launch {
                                        onAutoPopulateSlots(TeamAssignmentMode.AUTO_REGISTRATION_ORDER, true).fold(
                                            onSuccess = {
                                                Toast.makeText(context, "Teams assigned automatically", Toast.LENGTH_SHORT).show()
                                            },
                                            onFailure = { err ->
                                                Toast.makeText(context, err.message ?: "No confirmed teams to auto-assign", Toast.LENGTH_SHORT).show()
                                            },
                                        )
                                    }
                                },
                                label = { Text("Auto assign") },
                                modifier = Modifier.testTag("bracket_ctrl_auto_assign"),
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showAddManualSheet = true },
                            label = { Text("Edit fixtures") },
                            modifier = Modifier.testTag("bracket_ctrl_edit_fixtures"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showConfigureSheet = true },
                            label = { Text("Fixture settings") },
                            modifier = Modifier.testTag("bracket_ctrl_settings"),
                        )
                    }
                }
                TournamentBracketView(
                    fixtures = overview.fixtures,
                    matchById = matchById,
                    canEditSlots = canEditFixtures,
                    onTapMatch = { fx -> detailSheetFixture = fx },
                    onTapSlot = { fx, slot ->
                        if (canEditFixtures) {
                            slotPickerTarget = fx to slot
                        } else {
                            detailSheetFixture = fx
                        }
                    },
                )
            } else {
                // 6. Clean Day filter chips (zero "Day 1 · Day 1" duplication)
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
                    dayChips.forEach { (dayNo, label, count) ->
                        FilterChip(
                            selected = selectedDayFilter == dayNo,
                            onClick = { selectedDayFilter = dayNo },
                            label = { Text("$label ($count)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("matches_day_filter_$dayNo"),
                        )
                    }
                }

                // 7. Search + Status Filter Chips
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
                    MatchesStatusFilter.entries
                        .filter { it != MatchesStatusFilter.SETUP || setupFixtures.isNotEmpty() }
                        .forEach { st ->
                            val count = when (st) {
                                MatchesStatusFilter.ALL -> overview.fixtures.size
                                MatchesStatusFilter.LIVE -> liveFixtures.size
                                MatchesStatusFilter.SETUP -> setupFixtures.size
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

                val shown = remember(overview.fixtures, selectedDayFilter, statusFilter, searchQuery, matchById) {
                    val q = searchQuery.trim().lowercase()
                    overview.fixtures
                        .sortedBy { it.matchNumber }
                        .filter { fx ->
                            val matchesDay = selectedDayFilter == 0 || fx.dayNumber.coerceAtLeast(1) == selectedDayFilter
                            val matchesStatus = when (statusFilter) {
                                MatchesStatusFilter.ALL -> true
                                MatchesStatusFilter.LIVE -> isFixtureLive(fx)
                                MatchesStatusFilter.SETUP -> isFixtureSetupInProgress(fx)
                                MatchesStatusFilter.UPCOMING -> !fx.isTerminalStatus && !isFixtureLive(fx) && !isFixtureSetupInProgress(fx)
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
                        val headerLabel = dayChips.firstOrNull { it.first == dayNo }?.second ?: "Day $dayNo"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.mintTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("matches_day_group_$dayNo"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = headerLabel,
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
                                onOpenDetail = { detailSheetFixture = fx },
                                onTapSlot = { slot ->
                                    if (canEditFixtures) slotPickerTarget = fx to slot else detailSheetFixture = fx
                                },
                                onSubmitResult = if (onSubmitManualResult != null) {
                                    { manualResultTarget = fx to false }
                                } else null,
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
                            onOpenDetail = { detailSheetFixture = fx },
                            onTapSlot = { slot ->
                                if (canEditFixtures) slotPickerTarget = fx to slot else detailSheetFixture = fx
                            },
                            onSubmitResult = if (onSubmitManualResult != null) {
                                { manualResultTarget = fx to false }
                            } else null,
                        )
                    }
                }
            }
        }
    }

    if (showConfigureSheet) {
        FixtureConfigSheet(
            overview = overview,
            onDismiss = { showConfigureSheet = false },
            onGenerateFromConfig = { cfg, assignMode, publishImmediately ->
                if (onGenerateFromConfig != null) {
                    onGenerateFromConfig(cfg, assignMode, publishImmediately).onSuccess {
                        Toast.makeText(context, "${it.size} fixtures configured", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val mappedFmt = when (cfg.template) {
                        FixtureTemplate.LEAGUE -> TournamentFormat.LEAGUE
                        FixtureTemplate.LEAGUE_KNOCKOUT -> TournamentFormat.GROUP_KNOCKOUT
                        FixtureTemplate.CUSTOM -> TournamentFormat.CUSTOM
                        else -> TournamentFormat.KNOCKOUT
                    }
                    onGenerateFixtures(
                        mappedFmt,
                        cfg.dayConfigs.firstOrNull()?.dateLabel ?: overview.entity.startDateLabel,
                        cfg.firstTimeSlot,
                        assignMode == TeamAssignmentMode.AUTO_RANDOM,
                        publishImmediately,
                    )
                }
            },
        )
    }

    if (showAssignTeamsSheet) {
        TeamAssignmentSheet(
            overview = overview,
            onDismiss = { showAssignTeamsSheet = false },
            onAutoAssign = { mode, overwriteUnlockedOnly ->
                if (onAutoPopulateSlots != null) {
                    onAutoPopulateSlots(mode, overwriteUnlockedOnly).onSuccess {
                        Toast.makeText(context, "Fixture team slots updated", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Result.failure(IllegalStateException("Auto team assignment unavailable."))
                }
            },
            onOpenSlotPicker = { fx, slot ->
                showAssignTeamsSheet = false
                slotPickerTarget = fx to slot
            },
        )
    }

    slotPickerTarget?.let { (fx, slot) ->
        val freshFx = overview.fixtures.firstOrNull { it.id == fx.id } ?: fx
        FixtureSlotPickerSheet(
            overview = overview,
            fixture = freshFx,
            slot = slot,
            onDismiss = { slotPickerTarget = null },
            onAssignTeam = { fixtureId, s, teamName, regId, applyAll ->
                if (onAssignTeamToSlot != null) {
                    onAssignTeamToSlot(fixtureId, s, teamName, regId, applyAll)
                } else {
                    val next = if (s == "A") {
                        freshFx.copy(teamAName = teamName, teamARegId = regId)
                    } else {
                        freshFx.copy(teamBName = teamName, teamBRegId = regId)
                    }
                    onSaveManualFixture(next, null, null).map { Unit }
                }
            },
            onResolveVacantSlot = { fixtureId, vacantSlot, action, replName, replRegId, waitlistedRegId, cand, reason ->
                if (onResolveVacantSlot != null) {
                    onResolveVacantSlot(
                        fixtureId,
                        vacantSlot,
                        action,
                        replName,
                        replRegId,
                        waitlistedRegId,
                        cand,
                        reason,
                    ).onSuccess { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Result.failure(IllegalStateException("Slot resolution unavailable."))
                }
            },
            onRemoveFromFixture = if (onRemoveTeamFromSlot != null) {
                { fixtureId, s, reason ->
                    onRemoveTeamFromSlot(fixtureId, s, reason).onSuccess {
                        Toast.makeText(context, "Removed from fixture slot (registration kept)", Toast.LENGTH_SHORT).show()
                    }
                }
            } else null,
            onRegisterAndAssignTeam = if (onRegisterAndAssignTeamToSlot != null) {
                { fixtureId, s, teamName, captainName, captainMobile ->
                    onRegisterAndAssignTeamToSlot(fixtureId, s, teamName, captainName, captainMobile).map { Unit }
                }
            } else null,
            onOpenAuthorizedCorrection = { detailSheetFixture = freshFx },
        )
    }

    detailSheetFixture?.let { target ->
        val freshFx = overview.fixtures.firstOrNull { it.id == target.id } ?: target
        val linkedMatch = freshFx.linkedMatchId?.let { matchById[it] }
        val canScore = canScoreFixture(linkedMatch)
        UnifiedMatchDetailSheet(
            overview = overview,
            fixture = freshFx,
            linkedMatch = linkedMatch,
            canEditFixtures = canEditFixtures,
            canScore = canScore,
            onDismiss = { detailSheetFixture = null },
            onOpenSlotPicker = { slot ->
                detailSheetFixture = null
                slotPickerTarget = freshFx to slot
            },
            onReschedule = { dayNo, dateLbl, timeLbl, venue ->
                onRescheduleFixture(freshFx.id, dayNo, dateLbl, timeLbl, venue)
            },
            onApplyStatus = { st, winner, note ->
                onApplyFixtureStatus(freshFx.id, st, winner, note)
            },
            onCorrectResult = { winner, reason ->
                if (onCorrectFixtureResult != null) {
                    onCorrectFixtureResult(freshFx.id, winner, reason)
                } else {
                    onApplyFixtureStatus(
                        freshFx.id,
                        if (winner.isNullOrBlank()) FixtureStatus.READY else FixtureStatus.COMPLETED,
                        winner,
                        reason,
                    )
                }
            },
            onOpenAdvancedEditor = {
                detailSheetFixture = null
                editingManualFixture = freshFx
            },
            onLinkMatch = {
                detailSheetFixture = null
                linkTargetFixture = freshFx
            },
            onShare = { shareFixtureSchedule(freshFx) },
            onDelete = {
                detailSheetFixture = null
                confirmDeleteFixture = freshFx
            },
            onPrimaryAction = {
                detailSheetFixture = null
                launchPrimaryAction(freshFx, canScore)
            },
            onOpenManualResult = if (onSubmitManualResult != null) {
                {
                    manualResultTarget = freshFx to (freshFx.isTerminalStatus || freshFx.isManualResult)
                }
            } else null,
        )
    }

    manualResultTarget?.let { (target, isCorrection) ->
        val freshFx = overview.fixtures.firstOrNull { it.id == target.id } ?: target
        SubmitMatchResultSheet(
            fixture = freshFx,
            isCorrection = isCorrection,
            onDismiss = { manualResultTarget = null },
            onSubmit = { submission ->
                val handler = onSubmitManualResult
                    ?: return@SubmitMatchResultSheet Result.failure(IllegalStateException("Manual result submission unavailable."))
                handler(submission, isCorrection).map { Unit }.onSuccess {
                    Toast.makeText(context, "Match result updated", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showScheduleConfigSheet) {
        ScheduleConfigSheet(
            overview = overview,
            onDismiss = { showScheduleConfigSheet = false },
            onSave = onUpdateSchedule,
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
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) semantic.wicketBg else semantic.subtleSurface,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
        shape = RoundedCornerShape(10.dp),
        color = semantic.wicketBg,
        border = BorderStroke(1.dp, semantic.wicketBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("matches_conflicts_banner"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            Text("Fix M${targetFx.matchNumber}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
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
    isSetupPending: Boolean,
    canScore: Boolean,
    onResume: () -> Unit,
    onOpenSpectator: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSetupPending) semantic.amberTint else semantic.scoreboardBg,
        border = BorderStroke(
            1.dp,
            if (isSetupPending) semantic.gold.copy(alpha = 0.45f) else semantic.scoreboardDeep,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("matches_live_spotlight_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${if (isSetupPending) "SETUP IN PROGRESS" else "LIVE NOW"} · M${fixture.matchNumber} ${fixture.roundName.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                    color = if (isSetupPending) semantic.amberInk else semantic.limeAccent,
                )
                Surface(shape = RoundedCornerShape(6.dp), color = if (isSetupPending) semantic.gold else semantic.liveDot) {
                    Text(
                        text = if (isSetupPending) "SETUP" else "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "${fixture.teamAName} vs ${fixture.teamBName}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isSetupPending) MaterialTheme.colorScheme.onSurface else semantic.scoreboardText,
            )
            if (linkedMatch != null && !isSetupPending) {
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
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            if (isSetupPending) stringResource(R.string.matches_continue_setup)
                            else stringResource(R.string.match_action_resume_scoring)
                        )
                    }
                    if (!isSetupPending) {
                        OutlinedButton(
                            onClick = onOpenSpectator,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, semantic.scoreboardMuted.copy(alpha = 0.5f)),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(stringResource(R.string.explore_matches_watch_live), color = semantic.scoreboardText)
                        }
                    }
                } else if (!isSetupPending) {
                    Button(
                        onClick = onOpenSpectator,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    ) { Text(stringResource(R.string.explore_matches_watch_live)) }
                }
            }
        }
    }
}
