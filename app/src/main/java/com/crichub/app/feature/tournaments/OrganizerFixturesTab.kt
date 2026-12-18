package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AutoAssignSummary
import com.crichub.app.domain.scoring.CascadeScheduleShift
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentScheduleConfig
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

private enum class MatchesStatusFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    UPCOMING("Upcoming"),
    COMPLETED("Done"),
}

private enum class FixturesViewMode {
    BRACKET,
    SCHEDULE,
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
    onRescheduleFixtureWithCascade: (suspend (
        fixtureId: String,
        dayNumber: Int,
        dateLabel: String,
        timeSlotLabel: String,
        venue: String,
        cascadeShifts: List<CascadeScheduleShift>,
    ) -> Result<Unit>)? = null,
    onAutoPopulateSlotsWithSummary: (suspend (
        mode: TeamAssignmentMode,
        overwriteUnlockedOnly: Boolean,
    ) -> Result<AutoAssignSummary>)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val canEditFixtures = userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
    val fixtureConfig = overview.config.fixtureConfig
    val scheduleConfig = overview.config.scheduleConfig

    var viewMode by remember(overview.entity.id) { mutableStateOf(FixturesViewMode.BRACKET) }
    val bracketViewportState = remember(overview.entity.id) { BracketViewportState() }
    var selectedBracketFixtureId by remember(overview.entity.id) { mutableStateOf<String?>(null) }

    var showConfigureSheet by remember { mutableStateOf(false) }
    var configSheetInitialMode by remember { mutableStateOf(false) }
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
    var blockedStartDialog by remember { mutableStateOf<Pair<TournamentFixture, String>?>(null) }
    var outsideScheduleDialog by remember { mutableStateOf<Pair<TournamentFixture, String>?>(null) }

    var selectedDayFilter by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf(MatchesStatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(linkTargetFixture?.id) {
        val target = linkTargetFixture ?: return@LaunchedEffect
        linkableMatches = onGetLinkableMatches(target.id)
    }

    LaunchedEffect(overview.fixtures) {
        if (selectedBracketFixtureId != null && overview.fixtures.none { it.id == selectedBracketFixtureId }) {
            selectedBracketFixtureId = null
        }
    }

    val matchById = remember(linkedMatches) { linkedMatches.associateBy { it.entity.id } }
    val linkedMatchStatusById = remember(linkedMatches) {
        linkedMatches.associate { item ->
            item.entity.id to runCatching { MatchStatus.valueOf(item.entity.status) }.getOrDefault(MatchStatus.LIVE)
        }
    }

    fun isFixtureSetupInProgress(fx: TournamentFixture): Boolean {
        if (fx.isCompleted || fx.isTerminalStatus) return false
        val linked = fx.linkedMatchId?.let { matchById[it] }
        return (linked != null && !linked.entity.setupCompleted) || fx.status == FixtureStatus.SETUP_IN_PROGRESS
    }

    fun isFixtureLive(fx: TournamentFixture): Boolean {
        if (fx.isCompleted || fx.isTerminalStatus || fx.linkedMatchId.isNullOrBlank()) return false
        return !isFixtureSetupInProgress(fx)
    }

    val liveCount = remember(overview.fixtures, matchById) { overview.fixtures.count(::isFixtureLive) }
    val completedCount = remember(overview.fixtures) { overview.fixtures.count { it.isTerminalStatus } }
    val upcomingCount = remember(overview.fixtures, matchById) {
        overview.fixtures.count { !it.isTerminalStatus && !isFixtureLive(it) }
    }

    val availableDays = remember(overview.entity, overview.config, overview.fixtures) {
        TournamentSchedulePlanner.availableScheduleDays(overview.entity, overview.config)
    }
    val dayChips = remember(overview.fixtures, availableDays, scheduleConfig.days) {
        val configuredByDay = (availableDays + scheduleConfig.days).associateBy { it.dayNumber }
        val dayNumbers = (availableDays.map { it.dayNumber } + overview.fixtures.map { it.dayNumber.coerceAtLeast(1) })
            .distinct()
            .sorted()
        dayNumbers.map { dayNo ->
            val fxCount = overview.fixtures.count { it.dayNumber.coerceAtLeast(1) == dayNo }
            val rawDate = configuredByDay[dayNo]?.dateLabel
                ?: overview.fixtures.firstOrNull { it.dayNumber.coerceAtLeast(1) == dayNo && it.dateLabel.isNotBlank() }?.dateLabel
                ?: ""
            val cleanDate = rawDate.trim().takeUnless { it.isBlank() || it.equals("Day $dayNo", ignoreCase = true) }
            val label = if (cleanDate != null) "Day $dayNo · $cleanDate" else "Day $dayNo"
            Triple(dayNo, label, fxCount)
        }
    }
    val isMultiDay = dayChips.size > 1

    val expectedTeamsCount = remember(fixtureConfig.expectedTeamCount, overview.config.maxTeams, overview.teams.size) {
        fixtureConfig.expectedTeamCount.takeIf { it >= 2 }
            ?: overview.config.maxTeams.takeIf { it >= 2 }
            ?: overview.teams.size.coerceAtLeast(4)
    }
    val durationDays = remember(overview.entity.startDateLabel, overview.entity.endDateLabel, overview.config.endDateLabel, fixtureConfig.daysCount, dayChips.size) {
        TournamentSchedulePlanner.calculateInclusiveTournamentDays(
            startDateLabel = overview.entity.startDateLabel,
            endDateLabel = overview.config.endDateLabel.ifBlank { overview.entity.endDateLabel },
            fallbackDaysCount = fixtureConfig.daysCount.coerceAtLeast(dayChips.size).coerceAtLeast(1),
        )
    }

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
            canScore && fx.isTeamsResolved -> scope.launch { onStartOrResumeFixtureSetup(fx) }
            canEditFixtures -> detailSheetFixture = fx
        }
    }

    fun requestPrimaryActionWithEligibility(fx: TournamentFixture, canScore: Boolean) {
        if (!fx.linkedMatchId.isNullOrBlank() || fx.isCompleted || fx.isManualResult) {
            launchPrimaryAction(fx, canScore)
            return
        }
        val eligibility = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = fx,
            allFixtures = overview.fixtures,
            linkedMatchStatusById = linkedMatchStatusById,
        )
        when {
            !eligibility.canStart -> {
                blockedStartDialog = fx to (eligibility.blockingReason ?: "Match cannot start yet.")
            }
            eligibility.isOutsideScheduledWindow -> {
                outsideScheduleDialog = fx to (eligibility.outsideScheduleNote ?: "Start this match ahead of schedule?")
            }
            else -> launchPrimaryAction(fx, canScore)
        }
    }

    fun removeAssignedTeamWithUndo(fx: TournamentFixture, slot: String) {
        val teamName = if (slot == "A") fx.teamAName else fx.teamBName
        val teamRegId = if (slot == "A") fx.teamARegId else fx.teamBRegId
        if (TournamentFixture.isSlotPlaceholderName(teamName)) return
        scope.launch {
            val result = if (onRemoveTeamFromSlot != null) {
                onRemoveTeamFromSlot(fx.id, slot, "Removed from bracket slot")
            } else {
                val cleared = if (slot == "A") {
                    fx.copy(teamAName = "TBD", teamARegId = null, slotALocked = false)
                } else {
                    fx.copy(teamBName = "TBD", teamBRegId = null, slotBLocked = false)
                }
                onSaveManualFixture(cleared, null, null).map { Unit }
            }
            result.onSuccess {
                val snackResult = snackbarHostState.showSnackbar(
                    message = context.getString(R.string.fixtures_team_removed_msg, teamName, fx.matchNumber),
                    actionLabel = context.getString(R.string.fixtures_undo),
                    duration = SnackbarDuration.Short,
                )
                if (snackResult == SnackbarResult.ActionPerformed) {
                    if (onAssignTeamToSlot != null) {
                        onAssignTeamToSlot(fx.id, slot, teamName, teamRegId, false)
                    } else {
                        val restored = if (slot == "A") {
                            fx.copy(teamAName = teamName, teamARegId = teamRegId, slotALocked = true)
                        } else {
                            fx.copy(teamBName = teamName, teamBRegId = teamRegId, slotBLocked = true)
                        }
                        onSaveManualFixture(restored, null, null)
                    }
                }
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Unable to remove team", Toast.LENGTH_SHORT).show()
            }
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
            appendLine("${overview.entity.name} — Match ${fx.matchNumber} (${fx.roundName})")
            appendLine("${fx.teamAName} vs ${fx.teamBName}")
            if (slot.isNotBlank()) appendLine("Schedule: $slot · ${fx.effectiveOversQuota} overs")
            if (!fx.resultSummary.isNullOrBlank()) appendLine("Result: ${fx.resultSummary}")
        }.trim()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Compact Fixture Summary Strip + 3 Counters
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("matches_summary_card"),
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
                        Text(
                            text = fixtureConfig.template.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.95f),
                        )
                        Spacer(Modifier.width(8.dp))
                        val metaSummary = buildString {
                            append("$expectedTeamsCount teams")
                            append(" · ${overview.fixtures.size} ${if (overview.fixtures.size == 1) "match" else "matches"}")
                            append(" · $durationDays ${if (durationDays == 1) "day" else "days"}")
                        }
                        Text(
                            text = metaSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CompactCounterPill(
                            label = stringResource(R.string.fixtures_counter_live),
                            count = liveCount,
                            accent = semantic.liveDot,
                            highlight = liveCount > 0,
                            modifier = Modifier.weight(1f).testTag("counter_live"),
                        )
                        CompactCounterPill(
                            label = stringResource(R.string.fixtures_counter_upcoming),
                            count = upcomingCount,
                            accent = MaterialTheme.colorScheme.onSurface,
                            highlight = false,
                            modifier = Modifier.weight(1f).testTag("counter_upcoming"),
                        )
                        CompactCounterPill(
                            label = stringResource(R.string.fixtures_counter_done),
                            count = completedCount,
                            accent = semantic.live,
                            highlight = false,
                            modifier = Modifier.weight(1f).testTag("counter_done"),
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)

            if (overview.fixtures.isEmpty()) {
                // 2. Minimal Empty State (no clutter buttons or toolbar before fixtures exist)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(28.dp)
                        .testTag("fixtures_empty_state"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.mintTint,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.Bracket,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.fixtures_empty_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (canEditFixtures) {
                                stringResource(R.string.fixtures_empty_desc)
                            } else {
                                "Fixtures created by tournament organizers will appear here."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (canEditFixtures) {
                            Button(
                                onClick = {
                                    configSheetInitialMode = true
                                    showConfigureSheet = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("generate_fixtures_cta"),
                            ) {
                                Text(stringResource(R.string.fixtures_empty_cta))
                            }
                        }
                    }
                }
            } else {
                // 3. Single Compact Toolbar: Bracket | Schedule on left, Shuffle & Settings icons on right (all 38dp visual height)
                val toolbarControlHeight = 38.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("fixtures_toolbar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val bracketSelected = viewMode == FixturesViewMode.BRACKET
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { viewMode = FixturesViewMode.BRACKET }
                                .testTag("view_mode_bracket"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (bracketSelected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (bracketSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else semantic.cardBorder,
                                ),
                                modifier = Modifier.height(toolbarControlHeight),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Bracket,
                                        contentDescription = null,
                                        tint = if (bracketSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.fixtures_toolbar_bracket),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (bracketSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        val scheduleSelected = viewMode == FixturesViewMode.SCHEDULE
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { viewMode = FixturesViewMode.SCHEDULE }
                                .testTag("view_mode_schedule"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (scheduleSelected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (scheduleSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else semantic.cardBorder,
                                ),
                                modifier = Modifier.height(toolbarControlHeight),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Calendar,
                                        contentDescription = null,
                                        tint = if (scheduleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.fixtures_toolbar_schedule),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (scheduleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    if (canEditFixtures) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val autoAssignLabel = stringResource(R.string.fixtures_toolbar_auto_assign_cd)
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                tooltip = { PlainTooltip { Text(autoAssignLabel) } },
                                state = rememberTooltipState(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(role = Role.Button) { showAssignTeamsSheet = true }
                                        .semantics { contentDescription = autoAssignLabel }
                                        .testTag("toolbar_auto_assign_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        modifier = Modifier.size(toolbarControlHeight),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = CricHubIcons.Shuffle,
                                                contentDescription = autoAssignLabel,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            val settingsLabel = stringResource(R.string.fixtures_toolbar_settings_cd)
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                tooltip = { PlainTooltip { Text(settingsLabel) } },
                                state = rememberTooltipState(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(role = Role.Button) {
                                            configSheetInitialMode = false
                                            showConfigureSheet = true
                                        }
                                        .semantics { contentDescription = settingsLabel }
                                        .testTag("toolbar_fixture_settings_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        modifier = Modifier.size(toolbarControlHeight),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = CricHubIcons.Sliders,
                                                contentDescription = settingsLabel,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)

                // 4. Primary Canvas (Bracket) OR Schedule List
                if (viewMode == FixturesViewMode.BRACKET) {
                    val selectedFixture = selectedBracketFixtureId?.let { id ->
                        overview.fixtures.firstOrNull { it.id == id }
                    }
                    TournamentBracketView(
                        fixtures = overview.fixtures,
                        matchById = matchById,
                        canEditSlots = canEditFixtures,
                        viewportState = bracketViewportState,
                        selectedFixtureId = selectedBracketFixtureId,
                        onClearSelection = { selectedBracketFixtureId = null },
                        onTapMatch = { fx ->
                            selectedBracketFixtureId = if (selectedBracketFixtureId == fx.id) null else fx.id
                        },
                        onTapSlot = { fx, slot ->
                            if (canEditFixtures) {
                                slotPickerTarget = fx to slot
                            } else {
                                selectedBracketFixtureId = fx.id
                            }
                        },
                        onRemoveAssignedSlot = if (canEditFixtures) {
                            { fx, slot -> removeAssignedTeamWithUndo(fx, slot) }
                        } else null,
                        onPlayMatch = { fx ->
                            val lm = fx.linkedMatchId?.let { matchById[it] }
                            if (canScoreFixture(lm)) {
                                requestPrimaryActionWithEligibility(fx, true)
                            }
                        },
                        canPlayFixture = { _, lm -> canScoreFixture(lm) },
                        contextualActionBar = if (selectedFixture != null) {
                            {
                                val linkedMatch = selectedFixture.linkedMatchId?.let { matchById[it] }
                                val canScore = canScoreFixture(linkedMatch)
                                BracketContextualActionBar(
                                    fixture = selectedFixture,
                                    allFixtures = overview.fixtures,
                                    linkedMatch = linkedMatch,
                                    linkedMatchStatusById = linkedMatchStatusById,
                                    canEditFixtures = canEditFixtures,
                                    canScore = canScore,
                                    hasManualResultHandler = onSubmitManualResult != null,
                                    onClearSelection = { selectedBracketFixtureId = null },
                                    onPrimaryAction = {
                                        requestPrimaryActionWithEligibility(selectedFixture, canScore)
                                    },
                                    onSubmitResult = {
                                        manualResultTarget = selectedFixture to false
                                    },
                                    onEditSchedule = {
                                        reschedulingFixture = selectedFixture
                                    },
                                    onResolveFixture = {
                                        detailSheetFixture = selectedFixture
                                    },
                                )
                            }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                } else {
                    val sortedAll = remember(overview.fixtures) {
                        TournamentEngine.sortFixturesForSchedule(overview.fixtures)
                    }
                    val shown = remember(sortedAll, selectedDayFilter, statusFilter, searchQuery, matchById) {
                        val q = searchQuery.trim().lowercase()
                        sortedAll.filter { fx ->
                            val matchesDay = selectedDayFilter == 0 || fx.dayNumber.coerceAtLeast(1) == selectedDayFilter
                            val matchesStatus = when (statusFilter) {
                                MatchesStatusFilter.ALL -> true
                                MatchesStatusFilter.LIVE -> isFixtureLive(fx)
                                MatchesStatusFilter.UPCOMING -> !fx.isTerminalStatus && !isFixtureLive(fx)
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

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("fixtures_schedule_list"),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "schedule_day_filters") {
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
                        }

                        if (overview.fixtures.size > 3 || searchQuery.isNotBlank()) {
                            item(key = "schedule_search") {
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
                        }

                        item(key = "schedule_status_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MatchesStatusFilter.entries.forEach { st ->
                                    val count = when (st) {
                                        MatchesStatusFilter.ALL -> overview.fixtures.size
                                        MatchesStatusFilter.LIVE -> liveCount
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
                        }

                        if (shown.isEmpty()) {
                            item(key = "schedule_empty_filtered") {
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
                            }
                        } else if (isMultiDay && selectedDayFilter == 0) {
                            val groupedByDay = shown.groupBy { it.dayNumber.coerceAtLeast(1) }.toSortedMap()
                            groupedByDay.forEach { (dayNo, dayFixtures) ->
                                val headerLabel = dayChips.firstOrNull { it.first == dayNo }?.second ?: "Day $dayNo"
                                item(key = "day_header_$dayNo") {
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
                                }
                                items(dayFixtures, key = { it.id }) { fx ->
                                    val globalIdx = sortedAll.indexOfFirst { it.id == fx.id }
                                    val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
                                    val canScore = canScoreFixture(linkedMatch)
                                    OrganizerFixtureCard(
                                        fixture = fx,
                                        linkedMatch = linkedMatch,
                                        canScore = canScore,
                                        canEditFixtures = canEditFixtures,
                                        hasConflict = false,
                                        canMoveUp = globalIdx > 0,
                                        canMoveDown = globalIdx >= 0 && globalIdx < sortedAll.lastIndex,
                                        onEditFixture = { editingManualFixture = fx },
                                        onReschedule = { reschedulingFixture = fx },
                                        onMoveUp = {
                                            if (globalIdx > 0) {
                                                val mutable = sortedAll.toMutableList()
                                                val prev = mutable[globalIdx - 1]
                                                mutable[globalIdx - 1] = fx
                                                mutable[globalIdx] = prev
                                                scope.launch { onReorderFixtures(mutable) }
                                            }
                                        },
                                        onMoveDown = {
                                            if (globalIdx >= 0 && globalIdx < sortedAll.lastIndex) {
                                                val mutable = sortedAll.toMutableList()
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
                                        onPrimaryAction = { requestPrimaryActionWithEligibility(fx, canScore) },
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
                            items(shown, key = { it.id }) { fx ->
                                val globalIdx = sortedAll.indexOfFirst { it.id == fx.id }
                                val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
                                val canScore = canScoreFixture(linkedMatch)
                                OrganizerFixtureCard(
                                    fixture = fx,
                                    linkedMatch = linkedMatch,
                                    canScore = canScore,
                                    canEditFixtures = canEditFixtures,
                                    hasConflict = false,
                                    canMoveUp = globalIdx > 0,
                                    canMoveDown = globalIdx >= 0 && globalIdx < sortedAll.lastIndex,
                                    onEditFixture = { editingManualFixture = fx },
                                    onReschedule = { reschedulingFixture = fx },
                                    onMoveUp = {
                                        if (globalIdx > 0) {
                                            val mutable = sortedAll.toMutableList()
                                            val prev = mutable[globalIdx - 1]
                                            mutable[globalIdx - 1] = fx
                                            mutable[globalIdx] = prev
                                            scope.launch { onReorderFixtures(mutable) }
                                        }
                                    },
                                    onMoveDown = {
                                        if (globalIdx >= 0 && globalIdx < sortedAll.lastIndex) {
                                            val mutable = sortedAll.toMutableList()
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
                                    onPrimaryAction = { requestPrimaryActionWithEligibility(fx, canScore) },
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
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }

    // Dialogs & Sheets
    blockedStartDialog?.let { (fx, reason) ->
        AlertDialog(
            onDismissRequest = { blockedStartDialog = null },
            title = { Text("Cannot start M${fx.matchNumber} yet") },
            text = {
                Text(
                    text = reason,
                    modifier = Modifier.testTag("match_start_blocked_dialog"),
                )
            },
            confirmButton = {
                if (!fx.isTeamsResolved && canEditFixtures && fx.teamASourceFixtureId.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            blockedStartDialog = null
                            slotPickerTarget = fx to "A"
                        },
                    ) { Text("Assign teams") }
                } else {
                    TextButton(onClick = { blockedStartDialog = null }) { Text("OK") }
                }
            },
            dismissButton = if (!fx.isTeamsResolved && canEditFixtures && fx.teamASourceFixtureId.isNullOrBlank()) {
                { TextButton(onClick = { blockedStartDialog = null }) { Text("Close") } }
            } else null,
        )
    }

    outsideScheduleDialog?.let { (fx, message) ->
        val linkedMatch = fx.linkedMatchId?.let { matchById[it] }
        val canScore = canScoreFixture(linkedMatch)
        AlertDialog(
            onDismissRequest = { outsideScheduleDialog = null },
            title = { Text("Start M${fx.matchNumber} now?") },
            text = {
                Text(
                    text = message,
                    modifier = Modifier.testTag("match_start_outside_schedule_dialog"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        outsideScheduleDialog = null
                        launchPrimaryAction(fx, canScore)
                    },
                    modifier = Modifier.testTag("confirm_start_outside_schedule_btn"),
                ) { Text("Start match") }
            },
            dismissButton = {
                TextButton(onClick = { outsideScheduleDialog = null }) { Text("Cancel") }
            },
        )
    }

    if (showConfigureSheet) {
        FixtureConfigSheet(
            overview = overview,
            isInitialGenerationMode = configSheetInitialMode || overview.fixtures.isEmpty(),
            onDismiss = { showConfigureSheet = false },
            onAddCustomFixture = { showAddManualSheet = true },
            onEditUnstartedFixture = { fx -> editingManualFixture = fx },
            onOpenScheduleSettings = { showScheduleConfigSheet = true },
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
                    onAutoPopulateSlots(mode, overwriteUnlockedOnly)
                } else {
                    Result.failure(IllegalStateException("Auto team assignment unavailable."))
                }
            },
            onAutoAssignWithSummary = onAutoPopulateSlotsWithSummary,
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
            onRescheduleWithCascade = if (onRescheduleFixtureWithCascade != null) {
                { dayNo, dateLbl, timeLbl, venue, shifts ->
                    onRescheduleFixtureWithCascade(freshFx.id, dayNo, dateLbl, timeLbl, venue, shifts)
                }
            } else null,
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
                requestPrimaryActionWithEligibility(freshFx, canScore)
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
            onSaveWithCascade = if (onRescheduleFixtureWithCascade != null) {
                { dayNo, dateLbl, timeLbl, venue, shifts ->
                    onRescheduleFixtureWithCascade(target.id, dayNo, dateLbl, timeLbl, venue, shifts)
                }
            } else null,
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
private fun CompactCounterPill(
    label: String,
    count: Int,
    accent: Color,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) semantic.wicketBg else semantic.subtleSurface,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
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
