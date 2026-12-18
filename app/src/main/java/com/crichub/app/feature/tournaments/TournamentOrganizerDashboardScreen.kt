package com.crichub.app.feature.tournaments

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import android.widget.Toast
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.SyncStatusBadge
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.network.FirestoreTournamentRequest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.PlayerIdentityUpdateReport
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.OrganizerInvitationEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ProgressionResolutionAction
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.SquadPolicy
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TournamentAnnouncement
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentScheduleConfig
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.UserSearchResult
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.R
import androidx.compose.material3.RadioButton
import androidx.compose.ui.res.stringResource
import com.crichub.app.domain.scoring.AutoAssignSummary
import com.crichub.app.domain.scoring.CascadeScheduleShift
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald

enum class OrganizerWorkspaceTab(
    val label: String,
    val icon: ImageVector,
) {
    OVERVIEW("Overview", CricHubIcons.Dashboard),
    TEAMS("Teams", CricHubIcons.Teams),
    MATCHES("Fixtures", CricHubIcons.Matches),
    FINANCE("Finance", CricHubIcons.Wallet),
}

private fun resolveInitialWorkspaceRoute(
    initialTab: String,
): Pair<OrganizerWorkspaceTab, OrganizerMoreDestination?> {
    return when (initialTab.uppercase()) {
        "TEAMS" -> OrganizerWorkspaceTab.TEAMS to null
        "FIXTURES", "MATCHES" -> OrganizerWorkspaceTab.MATCHES to null
        "FINANCE" -> OrganizerWorkspaceTab.FINANCE to null
        "STANDINGS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.STANDINGS
        "STATISTICS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.STATISTICS
        "AWARDS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.AWARDS
        "ANNOUNCEMENTS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.ANNOUNCEMENTS
        "PERMISSIONS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.PERMISSIONS
        "SETTINGS" -> OrganizerWorkspaceTab.OVERVIEW to OrganizerMoreDestination.SETTINGS
        else -> OrganizerWorkspaceTab.OVERVIEW to null
    }
}

@Composable
fun TournamentOrganizerDashboardScreen(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    incomingRequests: List<FirestoreTournamentRequest>,
    currentAuthUid: String? = overview.entity.ownerUid,
    initialTab: String = "OVERVIEW",
    justPublished: Boolean = false,
    onPublishDraft: suspend () -> Unit = {},
    onOpenPublicPage: () -> Unit,
    onEditDetails: () -> Unit,
    onOpenPosterStudio: (mode: String) -> Unit,
    onAddTeam: suspend (
        slot: SelectedTeamSlot?,
        manualName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        squadNames: List<String>,
        saveNewTeamToLibrary: Boolean,
    ) -> Result<TournamentRegistration>,
    onAddTeamWithAdvance: (suspend (
        slot: SelectedTeamSlot?,
        manualName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        squadNames: List<String>,
        saveNewTeamToLibrary: Boolean,
        advanceAmountInr: Int,
        advanceMethod: PaymentMethod,
        advanceNote: String,
    ) -> Result<TournamentRegistration>)? = null,
    onUpdateRegistrationStatus: suspend (
        regId: String,
        newStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean,
    ) -> Result<Unit>,
    onProcessRemoteRequest: suspend (
        request: FirestoreTournamentRequest,
        targetStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean,
    ) -> Result<Unit>,
    onUpdateTeamSquad: suspend (regId: String, squadNames: List<String>) -> Unit,
    onRecordTransaction: suspend (
        kind: TransactionKind,
        amountInr: Int,
        teamRegId: String?,
        category: String,
        method: PaymentMethod,
        referenceNote: String,
        isPlanned: Boolean,
    ) -> Result<TournamentTransaction>,
    onReverseTransaction: suspend (originalTxId: String) -> Result<Unit>,
    onGenerateFixtures: suspend (
        format: TournamentFormat,
        startDateLabel: String,
        firstTimeSlot: String,
        randomizeSeeding: Boolean,
        publishImmediately: Boolean,
    ) -> Result<List<TournamentFixture>>,
    onUpdateSchedule: suspend (FixtureSetupMode, TournamentScheduleConfig) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onSaveManualFixture: suspend (TournamentFixture, FixtureSlotSpec?, FixtureSlotSpec?) -> Result<TournamentFixture> = { fx, _, _ -> Result.success(fx) },
    onReorderFixtures: suspend (List<TournamentFixture>) -> Result<Unit> = { Result.success(Unit) },
    onRescheduleFixture: suspend (fixtureId: String, dayNumber: Int, dateLabel: String, timeSlotLabel: String, venue: String) -> Result<Unit> = { _, _, _, _, _ -> Result.success(Unit) },
    onApplyFixtureStatus: suspend (fixtureId: String, status: FixtureStatus, awardedWinnerName: String?, note: String) -> Result<List<ProgressionConflict>> = { _, _, _, _ -> Result.success(emptyList()) },
    onSetFixturesPublished: suspend (Boolean) -> Unit = {},
    onDeleteUnstartedFixture: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onGetLinkableMatches: suspend (fixtureId: String) -> List<MatchOverview> = { emptyList() },
    onLinkExistingMatch: suspend (fixtureId: String, matchId: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onBeginOrResumeSetup: suspend (fixtureId: String) -> Result<String> = { Result.success("dummy-match") },
    onUpdateMatchSetup: suspend (
        matchId: String,
        oversOverride: Int?,
        rulesOverride: MatchRules?,
        tossWinner: String?,
        tossDecision: String?,
        physicalToss: Boolean?,
        initialStriker: String?,
        initialNonStriker: String?,
        initialBowler: String?,
        initialStrikerMpId: String?,
        initialNonStrikerMpId: String?,
        initialBowlerMpId: String?,
        finalizeSetup: Boolean,
    ) -> Result<Unit> = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
    onSaveFixture: ((TournamentFixture, Boolean?) -> Unit)? = null,
    onDeleteFixture: ((String) -> Unit)? = null,
    onStartFixtureMatch: ((String, String, String) -> String)? = null,
    progressionConflicts: List<ProgressionConflict> = emptyList(),
    onResolveProgressionConflict: suspend (ProgressionConflict, ProgressionResolutionAction) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDismissProgressionConflicts: () -> Unit = {},
    onOpenLiveScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onSaveAwardsAndComplete: suspend (
        awards: TournamentAwardsConfig,
        prizesDistributed: Boolean,
        markCompleted: Boolean,
    ) -> Unit,
    onSaveAnnouncements: suspend (List<TournamentAnnouncement>) -> Unit = {},
    tournamentInvitations: List<OrganizerInvitationEntity> = emptyList(),
    onSearchUsers: suspend (String) -> List<UserSearchResult> = { emptyList() },
    onInviteStaff: suspend (UserSearchResult, TournamentRole) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onChangeStaffRole: suspend (targetUid: String, newRole: TournamentRole) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRevokeStaff: suspend (targetUid: String) -> Result<Unit> = { Result.success(Unit) },
    onCancelInvitation: suspend (inviteeUid: String) -> Result<Unit> = { Result.success(Unit) },
    onSaveSettings: suspend (
        name: String,
        status: TournamentStatus,
        organizerContactName: String,
        organizerMobile: String,
        squadPolicy: SquadPolicy,
        registrationOpen: Boolean,
        fixturesPublished: Boolean,
        publicShowPhone: Boolean,
        publicShowWhatsapp: Boolean,
        publicShowName: Boolean,
        coOrganizerUids: List<String>,
        playingFormat: com.crichub.app.domain.scoring.PlayingFormat?,
        playingConditions: com.crichub.app.domain.scoring.PlayingConditions?,
        formatChangeReason: String?,
        allowAdminOverrideAfterStart: Boolean,
    ) -> Unit,
    onToggleArchive: suspend (Boolean) -> Unit,
    onDeleteTournament: suspend () -> Unit,
    onBack: () -> Unit,
    matchPlayersByMatch: Map<String, List<MatchPlayerEntity>> = emptyMap(),
    matchPlayerAttributionsByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
    onUpdateTeamSquadOptions: (suspend (regId: String, squadPlayers: List<TeamPlayerOption>) -> Unit)? = null,
    onRenameTournamentPlayer: (suspend (regId: String, teamPlayerId: String, newName: String) -> Result<PlayerIdentityUpdateReport>)? = null,
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onUpdateBanner: (suspend (String?) -> Unit)? = null,
    onUpdateExpectedTeamsCount: (suspend (Int) -> Result<Unit>)? = null,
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
    onMarkTeamAttendance: (suspend (
        teamRegId: String,
        dayNumber: Int,
        status: AttendanceStatus,
        note: String,
    ) -> Result<Unit>)? = null,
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
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userRole = remember(overview, currentAuthUid) {
        CricHubParticipationResolver.resolveTournamentRole(overview, currentAuthUid)
    }
    val visibleTabs = remember(userRole) {
        OrganizerWorkspaceTab.entries
    }
    val initialResolved = remember(initialTab) { resolveInitialWorkspaceRoute(initialTab) }

    var currentTabName by rememberSaveable(overview.entity.id, initialTab) {
        mutableStateOf(initialResolved.first.name)
    }
    var activeMoreDestName by rememberSaveable(overview.entity.id, initialTab) {
        mutableStateOf(initialResolved.second?.name)
    }

    val currentTab = OrganizerWorkspaceTab.entries.firstOrNull { it.name == currentTabName }
        ?.takeIf { it in visibleTabs }
        ?: OrganizerWorkspaceTab.OVERVIEW
    val activeMoreDest = activeMoreDestName?.let { name ->
        OrganizerMoreDestination.entries.firstOrNull { it.name == name }
    }?.takeIf { dest ->
        when (dest) {
            OrganizerMoreDestination.PERMISSIONS -> userRole == TournamentRole.OWNER
            OrganizerMoreDestination.AWARDS,
            OrganizerMoreDestination.ANNOUNCEMENTS,
            OrganizerMoreDestination.POSTER_STUDIO,
            OrganizerMoreDestination.SETTINGS -> userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
            else -> true
        }
    }

    LaunchedEffect(userRole, currentTabName, activeMoreDestName) {
        val rawTab = OrganizerWorkspaceTab.entries.firstOrNull { it.name == currentTabName }
        if (rawTab != null && rawTab !in visibleTabs) {
            currentTabName = OrganizerWorkspaceTab.OVERVIEW.name
        }
        val rawMore = activeMoreDestName?.let { n -> OrganizerMoreDestination.entries.firstOrNull { it.name == n } }
        if (rawMore != null && rawMore != activeMoreDest) {
            activeMoreDestName = null
        }
    }

    var activeSetupMatchId by remember { mutableStateOf<String?>(null) }
    var activeSetupFixtureId by remember { mutableStateOf<String?>(null) }
    var activeConflicts by remember(progressionConflicts) { mutableStateOf(progressionConflicts) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    val startOrResumeFixtureSetup: suspend (TournamentFixture) -> Unit = { fx ->
        val res = onBeginOrResumeSetup(fx.id)
        res.onSuccess { matchId ->
            val existingMatch = linkedMatches.firstOrNull { it.entity.id == matchId }
            if (existingMatch != null && existingMatch.entity.setupCompleted) {
                onOpenLiveScoring(matchId)
            } else {
                activeSetupMatchId = matchId
                activeSetupFixtureId = fx.id
            }
        }.onFailure { err ->
            Toast.makeText(
                context,
                err.message ?: "Unable to start match setup",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    var financePreselectedTeamRegId by remember { mutableStateOf<String?>(null) }
    var financeInitialModal by remember { mutableStateOf<FinanceModalKind?>(null) }

    val confirmedCount = remember(overview.registrations, overview.teams) {
        val regCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
        if (regCount > 0) regCount else overview.teams.size
    }
    val pendingCount = remember(overview.registrations, incomingRequests) {
        val localPending = overview.registrations.count {
            it.status == RegistrationStatus.REQUESTED || it.status == RegistrationStatus.PENDING_CONFIRMATION
        }
        val remoteIds = overview.registrations.map { it.id }.toSet()
        val remotePending = incomingRequests.count { it.status == "PENDING" && it.id !in remoteIds }
        localPending + remotePending
    }

    var justPublishedBannerVisible by remember(overview.entity.id, justPublished) {
        mutableStateOf(justPublished && !overview.entity.isDraft && overview.status != TournamentStatus.DRAFT)
    }

    // Separate scroll states per section preserve scroll position across tab switches.
    val overviewListState = rememberLazyListState()
    val teamsListState = rememberLazyListState()
    val matchesListState = rememberLazyListState()
    val financeListState = rememberLazyListState()
    val moreDetailListState = rememberLazyListState()

    val activeListState = when {
        activeMoreDest != null -> moreDetailListState
        currentTab == OrganizerWorkspaceTab.OVERVIEW -> overviewListState
        currentTab == OrganizerWorkspaceTab.TEAMS -> teamsListState
        currentTab == OrganizerWorkspaceTab.MATCHES -> matchesListState
        else -> financeListState
    }

    val isHeaderCollapsed by remember(activeListState, activeMoreDest, currentTab) {
        derivedStateOf {
            if (activeMoreDest == null && currentTab == OrganizerWorkspaceTab.MATCHES) {
                false
            } else {
                activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 48
            }
        }
    }

    val navigateToTab: (OrganizerWorkspaceTab) -> Unit = { tab ->
        activeMoreDestName = null
        currentTabName = tab.name
    }

    val openMoreDestination: (OrganizerMoreDestination) -> Unit = { dest ->
        if (dest == OrganizerMoreDestination.POSTER_STUDIO) {
            onOpenPosterStudio("ANNOUNCEMENT")
        } else {
            activeMoreDestName = dest.name
        }
    }

    val handleBackNavigation: () -> Unit = {
        when {
            activeMoreDest != null -> {
                activeMoreDestName = null
            }
            currentTab != OrganizerWorkspaceTab.OVERVIEW -> {
                currentTabName = OrganizerWorkspaceTab.OVERVIEW.name
            }
            else -> onBack()
        }
    }

    BackHandler(onBack = handleBackNavigation)

    val shareTournamentInfo: () -> Unit = {
        val playingFormatName = playingFormatDisplayName(context, overview.playingConditions)
        val shareText = buildString {
            appendLine("${overview.entity.name} ($playingFormatName)")
            appendLine("${overview.format.label} · ${overview.entity.oversPerMatch} overs · ${overview.ballType.displayName}")
            if (overview.entity.venue.isNotBlank() || overview.entity.cityRegion.isNotBlank()) {
                appendLine("Ground: ${listOf(overview.entity.venue, overview.entity.cityRegion).filter { it.isNotBlank() }.joinToString(", ")}")
            }
            appendLine("Dates: ${listOf(overview.entity.startDateLabel, overview.config.endDateLabel).filter { it.isNotBlank() }.joinToString(" - ")}")
            if (overview.entity.entryFeeInr > 0) {
                appendLine("Entry fee: ₹${formatInr(overview.entity.entryFeeInr)} / team")
            }
            if (overview.config.prizes.winnerCashInr > 0) {
                appendLine("Winner prize: ${overview.config.prizes.winnerDisplayText}")
            }
            appendLine("Managed on CricHub")
        }
        CardShareManager.launchTextShare(context, shareText)
    }

    DismissFocusContainer(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            if (useNavRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .statusBarsPadding()
                            .testTag("workspace_navigation_rail"),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    WorkspaceTabIconWithBadge(
                                        tab = tab,
                                        pendingCount = pendingCount,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("organizer_nav_${tab.name.lowercase()}"),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        WorkspaceCompactHeader(
                            overview = overview,
                            userRole = userRole,
                            confirmedCount = confirmedCount,
                            activeMoreDestination = activeMoreDest,
                            collapsed = isHeaderCollapsed,
                            onBackClick = {
                                if (activeMoreDest != null) {
                                    activeMoreDestName = null
                                } else {
                                    onBack()
                                }
                            },
                            onOpenPublicPage = onOpenPublicPage,
                            onShareTournament = shareTournamentInfo,
                            onOpenPosterStudio = { onOpenPosterStudio("ANNOUNCEMENT") },
                            onEditDetails = onEditDetails,
                            onPublishDraft = onPublishDraft,
                            onSetFixturesPublished = onSetFixturesPublished,
                            onOpenMoreDestination = openMoreDestination,
                            onDeleteClick = { showDeleteDialog = true },
                        )

                        WorkspaceContentList(
                            overview = overview,
                            userRole = userRole,
                            linkedMatches = linkedMatches,
                            deliveriesByMatch = deliveriesByMatch,
                            savedTeams = savedTeams,
                            recentTeamIds = recentTeamIds,
                            incomingRequests = incomingRequests,
                            currentAuthUid = currentAuthUid,
                            currentTab = currentTab,
                            activeMoreDestination = activeMoreDest,
                            listState = activeListState,
                            confirmedCount = confirmedCount,
                            pendingCount = pendingCount,
                            justPublishedBannerVisible = justPublishedBannerVisible,
                            onDismissJustPublished = { justPublishedBannerVisible = false },
                            onPublishDraft = onPublishDraft,
                            onNavigateToTab = navigateToTab,
                            onOpenMoreDestination = openMoreDestination,
                            onQuickRecordPayment = { regId ->
                                financePreselectedTeamRegId = regId
                                financeInitialModal = FinanceModalKind.RECORD_PAYMENT
                                currentTabName = OrganizerWorkspaceTab.FINANCE.name
                            },
                            financePreselectedTeamRegId = financePreselectedTeamRegId,
                            financeInitialModal = financeInitialModal,
                            onConsumeFinanceInitialModal = {
                                financeInitialModal = null
                                financePreselectedTeamRegId = null
                            },
                            onOpenPosterStudio = onOpenPosterStudio,
                            onAddTeam = onAddTeam,
                            onAddTeamWithAdvance = onAddTeamWithAdvance,
                            onUpdateRegistrationStatus = onUpdateRegistrationStatus,
                            onProcessRemoteRequest = onProcessRemoteRequest,
                            onUpdateTeamSquad = onUpdateTeamSquad,
                            onRecordTransaction = onRecordTransaction,
                            onReverseTransaction = onReverseTransaction,
                            onGenerateFixtures = onGenerateFixtures,
                            onUpdateSchedule = onUpdateSchedule,
                            onSaveManualFixture = onSaveManualFixture,
                            onReorderFixtures = onReorderFixtures,
                            onRescheduleFixture = onRescheduleFixture,
                            onApplyFixtureStatus = { fxId, st, winner, note ->
                                val res = onApplyFixtureStatus(fxId, st, winner, note)
                                res.onSuccess { list ->
                                    if (list.isNotEmpty()) activeConflicts = list
                                }
                                res
                            },
                            onSetFixturesPublished = onSetFixturesPublished,
                            onDeleteUnstartedFixture = onDeleteUnstartedFixture,
                            onGetLinkableMatches = onGetLinkableMatches,
                            onLinkExistingMatch = onLinkExistingMatch,
                            onStartOrResumeFixtureSetup = startOrResumeFixtureSetup,
                            onOpenLiveScoring = onOpenLiveScoring,
                            onOpenSpectator = onOpenSpectator,
                            onSaveAwardsAndComplete = onSaveAwardsAndComplete,
                            onSaveAnnouncements = onSaveAnnouncements,
                            tournamentInvitations = tournamentInvitations,
                            onSearchUsers = onSearchUsers,
                            onInviteStaff = onInviteStaff,
                            onChangeStaffRole = onChangeStaffRole,
                            onRevokeStaff = onRevokeStaff,
                            onCancelInvitation = onCancelInvitation,
                            onSaveSettings = onSaveSettings,
                            onEditDetails = onEditDetails,
                            onToggleArchive = onToggleArchive,
                            onDeleteTournament = onDeleteTournament,
                            onBackToListing = onBack,
                            matchPlayersByMatch = matchPlayerAttributionsByMatch,
                            onUpdateTeamSquadOptions = onUpdateTeamSquadOptions,
                            onRenameTournamentPlayer = onRenameTournamentPlayer,
                            cloudinaryMedia = cloudinaryMedia,
                            onUpdateBanner = onUpdateBanner,
                            onUpdateExpectedTeamsCount = onUpdateExpectedTeamsCount,
                            onGenerateFromConfig = onGenerateFromConfig,
                            onAssignTeamToSlot = onAssignTeamToSlot,
                            onAutoPopulateSlots = onAutoPopulateSlots,
                            onMarkTeamAttendance = onMarkTeamAttendance,
                            onResolveVacantSlot = onResolveVacantSlot,
                            onCorrectFixtureResult = onCorrectFixtureResult,
                            onRemoveTeamFromSlot = onRemoveTeamFromSlot,
                            onRegisterAndAssignTeamToSlot = onRegisterAndAssignTeamToSlot,
                            onSubmitManualResult = { submission, isCorrection ->
                                val handler = onSubmitManualResult
                                    ?: return@WorkspaceContentList Result.failure(IllegalStateException("Manual result unavailable."))
                                handler(submission, isCorrection).onSuccess { list ->
                                    if (list.isNotEmpty()) activeConflicts = list
                                }
                            },
                            onRescheduleFixtureWithCascade = onRescheduleFixtureWithCascade,
                            onAutoPopulateSlotsWithSummary = onAutoPopulateSlotsWithSummary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            WorkspaceCompactHeader(
                                overview = overview,
                                userRole = userRole,
                                confirmedCount = confirmedCount,
                                activeMoreDestination = activeMoreDest,
                                collapsed = isHeaderCollapsed,
                                onBackClick = {
                                    if (activeMoreDest != null) {
                                        activeMoreDestName = null
                                    } else {
                                        onBack()
                                    }
                                },
                                onOpenPublicPage = onOpenPublicPage,
                                onShareTournament = shareTournamentInfo,
                                onOpenPosterStudio = { onOpenPosterStudio("ANNOUNCEMENT") },
                                onEditDetails = onEditDetails,
                                onPublishDraft = onPublishDraft,
                                onSetFixturesPublished = onSetFixturesPublished,
                                onOpenMoreDestination = openMoreDestination,
                                onDeleteClick = { showDeleteDialog = true },
                            )
                            if (activeMoreDest == null) {
                                TournamentWorkspaceTopTabs(
                                    tabs = visibleTabs,
                                    selectedTab = currentTab,
                                    pendingCount = pendingCount,
                                    onSelectTab = navigateToTab,
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    WorkspaceContentList(
                        overview = overview,
                        userRole = userRole,
                        linkedMatches = linkedMatches,
                        deliveriesByMatch = deliveriesByMatch,
                        savedTeams = savedTeams,
                        recentTeamIds = recentTeamIds,
                        incomingRequests = incomingRequests,
                        currentAuthUid = currentAuthUid,
                        currentTab = currentTab,
                        activeMoreDestination = activeMoreDest,
                        listState = activeListState,
                        confirmedCount = confirmedCount,
                        pendingCount = pendingCount,
                        justPublishedBannerVisible = justPublishedBannerVisible,
                        onDismissJustPublished = { justPublishedBannerVisible = false },
                        onPublishDraft = onPublishDraft,
                        onNavigateToTab = navigateToTab,
                        onOpenMoreDestination = openMoreDestination,
                        onQuickRecordPayment = { regId ->
                            financePreselectedTeamRegId = regId
                            financeInitialModal = FinanceModalKind.RECORD_PAYMENT
                            currentTabName = OrganizerWorkspaceTab.FINANCE.name
                        },
                        financePreselectedTeamRegId = financePreselectedTeamRegId,
                        financeInitialModal = financeInitialModal,
                        onConsumeFinanceInitialModal = {
                            financeInitialModal = null
                            financePreselectedTeamRegId = null
                        },
                        onOpenPosterStudio = onOpenPosterStudio,
                        onAddTeam = onAddTeam,
                        onAddTeamWithAdvance = onAddTeamWithAdvance,
                        onUpdateRegistrationStatus = onUpdateRegistrationStatus,
                        onProcessRemoteRequest = onProcessRemoteRequest,
                        onUpdateTeamSquad = onUpdateTeamSquad,
                        onRecordTransaction = onRecordTransaction,
                        onReverseTransaction = onReverseTransaction,
                        onGenerateFixtures = onGenerateFixtures,
                        onUpdateSchedule = onUpdateSchedule,
                        onSaveManualFixture = onSaveManualFixture,
                        onReorderFixtures = onReorderFixtures,
                        onRescheduleFixture = onRescheduleFixture,
                        onApplyFixtureStatus = { fxId, st, winner, note ->
                            val res = onApplyFixtureStatus(fxId, st, winner, note)
                            res.onSuccess { list ->
                                if (list.isNotEmpty()) activeConflicts = list
                            }
                            res
                        },
                        onSetFixturesPublished = onSetFixturesPublished,
                        onDeleteUnstartedFixture = onDeleteUnstartedFixture,
                        onGetLinkableMatches = onGetLinkableMatches,
                        onLinkExistingMatch = onLinkExistingMatch,
                        onStartOrResumeFixtureSetup = startOrResumeFixtureSetup,
                        onOpenLiveScoring = onOpenLiveScoring,
                        onOpenSpectator = onOpenSpectator,
                        onSaveAwardsAndComplete = onSaveAwardsAndComplete,
                        onSaveAnnouncements = onSaveAnnouncements,
                        tournamentInvitations = tournamentInvitations,
                        onSearchUsers = onSearchUsers,
                        onInviteStaff = onInviteStaff,
                        onChangeStaffRole = onChangeStaffRole,
                        onRevokeStaff = onRevokeStaff,
                        onCancelInvitation = onCancelInvitation,
                        onSaveSettings = onSaveSettings,
                        onEditDetails = onEditDetails,
                        onToggleArchive = onToggleArchive,
                        onDeleteTournament = onDeleteTournament,
                        onBackToListing = onBack,
                        matchPlayersByMatch = matchPlayerAttributionsByMatch,
                        onUpdateTeamSquadOptions = onUpdateTeamSquadOptions,
                        onRenameTournamentPlayer = onRenameTournamentPlayer,
                        cloudinaryMedia = cloudinaryMedia,
                        onUpdateBanner = onUpdateBanner,
                        onUpdateExpectedTeamsCount = onUpdateExpectedTeamsCount,
                        onGenerateFromConfig = onGenerateFromConfig,
                        onAssignTeamToSlot = onAssignTeamToSlot,
                        onAutoPopulateSlots = onAutoPopulateSlots,
                        onMarkTeamAttendance = onMarkTeamAttendance,
                        onResolveVacantSlot = onResolveVacantSlot,
                        onCorrectFixtureResult = onCorrectFixtureResult,
                        onRemoveTeamFromSlot = onRemoveTeamFromSlot,
                        onRegisterAndAssignTeamToSlot = onRegisterAndAssignTeamToSlot,
                        onSubmitManualResult = { submission, isCorrection ->
                            val handler = onSubmitManualResult
                                ?: return@WorkspaceContentList Result.failure(IllegalStateException("Manual result unavailable."))
                            handler(submission, isCorrection).onSuccess { list ->
                                if (list.isNotEmpty()) activeConflicts = list
                            }
                        },
                        onRescheduleFixtureWithCascade = onRescheduleFixtureWithCascade,
                        onAutoPopulateSlotsWithSummary = onAutoPopulateSlotsWithSummary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        }
    }

    // Unified Resumable Match Initialization & Toss Flow
    val setupMatchId = activeSetupMatchId
    if (setupMatchId != null) {
        val setupMatch = linkedMatches.firstOrNull { it.entity.id == setupMatchId }
        val setupFixture = activeSetupFixtureId?.let { fId ->
            overview.fixtures.firstOrNull { it.id == fId }
        }
        val setupPlayers = matchPlayersByMatch[setupMatchId].orEmpty()
        if (setupMatch != null) {
            FixtureMatchSetupSheet(
                matchOverview = setupMatch,
                matchPlayers = setupPlayers,
                fixture = setupFixture,
                onSaveStep = { oversOverride, rulesOverride, tossWinner, tossDecision, physicalToss, striker, nonStriker, bowler, strikerMpId, nonStrikerMpId, bowlerMpId, finalizeSetup ->
                    onUpdateMatchSetup(
                        setupMatchId,
                        oversOverride,
                        rulesOverride,
                        tossWinner,
                        tossDecision,
                        physicalToss,
                        striker,
                        nonStriker,
                        bowler,
                        strikerMpId,
                        nonStrikerMpId,
                        bowlerMpId,
                        finalizeSetup,
                    )
                },
                onDismiss = {
                    activeSetupMatchId = null
                    activeSetupFixtureId = null
                },
                onSetupCompleted = { completedMatchId ->
                    activeSetupMatchId = null
                    activeSetupFixtureId = null
                    onOpenLiveScoring(completedMatchId)
                },
            )
        }
    }

    if (activeConflicts.isNotEmpty()) {
        ProgressionConflictDialog(
            conflicts = activeConflicts,
            onResolve = { conflict, action ->
                onResolveProgressionConflict(conflict, action).onSuccess {
                    activeConflicts = activeConflicts.filterNot { it.downstreamFixtureId == conflict.downstreamFixtureId }
                    if (activeConflicts.isEmpty()) onDismissProgressionConflicts()
                }
            },
            onDismissAll = {
                activeConflicts = emptyList()
                onDismissProgressionConflicts()
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Delete tournament?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = "This permanently deletes ${overview.entity.name}, including registrations, fixtures, finance entries, and synced cloud data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isDeleting) {
                            isDeleting = true
                            scope.launch {
                                try {
                                    onDeleteTournament()
                                    showDeleteDialog = false
                                    Toast.makeText(context, "Tournament deleted", Toast.LENGTH_SHORT).show()
                                    onBack()
                                } catch (e: Exception) {
                                    isDeleting = false
                                    showDeleteDialog = false
                                    Toast.makeText(context, e.message ?: "Failed to delete tournament", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(if (isDeleting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, enabled = !isDeleting) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun WorkspaceCompactHeader(
    overview: TournamentOverview,
    userRole: TournamentRole,
    confirmedCount: Int,
    activeMoreDestination: OrganizerMoreDestination?,
    collapsed: Boolean,
    onBackClick: () -> Unit,
    onOpenPublicPage: () -> Unit,
    onShareTournament: () -> Unit,
    onOpenPosterStudio: () -> Unit,
    onEditDetails: () -> Unit,
    onPublishDraft: suspend () -> Unit,
    onSetFixturesPublished: suspend (Boolean) -> Unit = {},
    onOpenMoreDestination: (OrganizerMoreDestination) -> Unit,
    onDeleteClick: () -> Unit,
) {
    val canManageTournament = userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
    val isOwner = userRole == TournamentRole.OWNER
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFixtureVisibilityDialog by remember { mutableStateOf(false) }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDarkTheme) semantic.scoreboardBg else PitchEmerald
    val headerFg = if (isDarkTheme) semantic.scoreboardText else Color.White
    val headerMuted = headerFg.copy(alpha = 0.85f)
    val isDraft = overview.entity.isDraft || overview.status == TournamentStatus.DRAFT

    val syncMeta = when (overview.entity.syncState) {
        LocalSyncState.PENDING_SYNC.name -> SyncVisualState.WAITING_SYNC to "Sync pending"
        LocalSyncState.SYNCING.name -> SyncVisualState.SYNCING to "Syncing"
        LocalSyncState.FAILED.name -> SyncVisualState.FAILED to "Sync error"
        LocalSyncState.LOCAL_ONLY.name -> SyncVisualState.OFFLINE_DEVICE to "Offline"
        else -> null
    }
    val showMetaStrip = !collapsed && activeMoreDestination == null && overview.config.archived

    Surface(
        color = headerBg,
        contentColor = headerFg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_compact_header"),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = if (showMetaStrip) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("organizer_back_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.ChevronLeft,
                        contentDescription = if (activeMoreDestination != null) "Back to workspace" else "Back to tournaments",
                        tint = headerFg,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = activeMoreDestination?.label ?: overview.entity.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = headerFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("workspace_header_title"),
                        )
                        if (syncMeta != null) {
                            val dotColor = when (syncMeta.first) {
                                SyncVisualState.WAITING_SYNC -> semantic.gold
                                SyncVisualState.SYNCING -> semantic.four
                                SyncVisualState.FAILED -> semantic.wicket
                                SyncVisualState.SYNCED -> semantic.live
                                SyncVisualState.OFFLINE_DEVICE -> headerMuted
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .testTag("workspace_sync_badge")
                                    .semantics {
                                        contentDescription = syncMeta.second
                                    },
                            )
                        }
                    }
                    when {
                        activeMoreDestination != null -> {
                            Text(
                                text = overview.entity.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = headerMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        collapsed -> {
                            Text(
                                text = "${overview.status.label} · $confirmedCount/${overview.config.maxTeams} teams",
                                style = MaterialTheme.typography.labelSmall,
                                color = headerMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("workspace_header_collapsed_summary"),
                            )
                        }
                        else -> {
                            Text(
                                text = "Organizer workspace",
                                style = MaterialTheme.typography.labelMedium,
                                color = headerMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenPublicPage,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("organizer_to_public_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Globe,
                        contentDescription = "Open public tournament page",
                        tint = headerFg,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("organizer_overflow_menu_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.MoreVert,
                            contentDescription = "Workspace options",
                            tint = headerFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    val menuItemColors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.primary,
                    )
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("organizer_overflow_menu"),
                    ) {
                        if (canManageTournament) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Edit tournament",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                },
                                leadingIcon = { Icon(CricHubIcons.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                colors = menuItemColors,
                                onClick = {
                                    showOverflowMenu = false
                                    onEditDetails()
                                },
                                modifier = Modifier.testTag("overflow_edit_tournament"),
                            )
                            if (isDraft) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Publish tournament",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    },
                                    leadingIcon = { Icon(CricHubIcons.Globe, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    colors = menuItemColors,
                                    onClick = {
                                        showOverflowMenu = false
                                        scope.launch {
                                            onPublishDraft()
                                            Toast.makeText(context, "Tournament published", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("overflow_publish_tournament"),
                                )
                            }
                            HorizontalDivider(
                                color = semantic.cardBorder,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "View public page",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            leadingIcon = { Icon(CricHubIcons.Globe, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = menuItemColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenPublicPage()
                            },
                            modifier = Modifier.testTag("overflow_public_view"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Share tournament",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            leadingIcon = { Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = menuItemColors,
                            onClick = {
                                showOverflowMenu = false
                                onShareTournament()
                            },
                            modifier = Modifier.testTag("overflow_share_tournament"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Standings",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            leadingIcon = { Icon(CricHubIcons.Trophy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = menuItemColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenMoreDestination(OrganizerMoreDestination.STANDINGS)
                            },
                            modifier = Modifier.testTag("overflow_standings"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Statistics",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            leadingIcon = { Icon(CricHubIcons.BarChart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = menuItemColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenMoreDestination(OrganizerMoreDestination.STATISTICS)
                            },
                            modifier = Modifier.testTag("overflow_statistics"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (overview.status == TournamentStatus.COMPLETED) "Awards & Honours" else "Awards & Complete",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            leadingIcon = { Icon(CricHubIcons.Award, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = menuItemColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenMoreDestination(OrganizerMoreDestination.AWARDS)
                            },
                            modifier = Modifier.testTag("overflow_awards"),
                        )
                        HorizontalDivider(
                            color = semantic.cardBorder,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        )
                        if (canManageTournament) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Poster Studio",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    )
                                },
                                leadingIcon = { Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                colors = menuItemColors,
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenPosterStudio()
                                },
                                modifier = Modifier.testTag("overflow_poster_studio"),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Announcements",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    )
                                },
                                leadingIcon = { Icon(CricHubIcons.Megaphone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                colors = menuItemColors,
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMoreDestination(OrganizerMoreDestination.ANNOUNCEMENTS)
                                },
                                modifier = Modifier.testTag("overflow_announcements"),
                            )
                            if (isOwner) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Manage Organizers",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        )
                                    },
                                    leadingIcon = { Icon(CricHubIcons.Shield, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    colors = menuItemColors,
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenMoreDestination(OrganizerMoreDestination.PERMISSIONS)
                                    },
                                    modifier = Modifier.testTag("overflow_permissions"),
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fixtures_visibility_menu_item),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (overview.config.fixturesPublished) {
                                                stringResource(R.string.fixtures_visibility_public)
                                            } else {
                                                "Private"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (overview.config.fixturesPublished) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (overview.config.fixturesPublished) CricHubIcons.Globe else CricHubIcons.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                colors = menuItemColors,
                                onClick = {
                                    showOverflowMenu = false
                                    showFixtureVisibilityDialog = true
                                },
                                modifier = Modifier.testTag("overflow_fixture_visibility"),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Tournament settings & visibility",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    )
                                },
                                leadingIcon = { Icon(CricHubIcons.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                colors = menuItemColors,
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMoreDestination(OrganizerMoreDestination.SETTINGS)
                                },
                                modifier = Modifier.testTag("overflow_settings"),
                            )
                            HorizontalDivider(
                                color = semantic.cardBorder,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete tournament",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error),
                                    )
                                },
                                leadingIcon = { Icon(CricHubIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                                colors = MenuDefaults.itemColors(
                                    textColor = MaterialTheme.colorScheme.error,
                                    leadingIconColor = MaterialTheme.colorScheme.error,
                                ),
                                onClick = {
                                    showOverflowMenu = false
                                    onDeleteClick()
                                },
                                modifier = Modifier.testTag("overflow_delete_tournament"),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showMetaStrip,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .testTag("workspace_header_meta_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (overview.config.archived) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = headerFg.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "Archived",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                color = headerFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFixtureVisibilityDialog && canManageTournament) {
        var selectedPublic by remember(overview.config.fixturesPublished, showFixtureVisibilityDialog) {
            mutableStateOf(overview.config.fixturesPublished)
        }
        var isUpdatingVisibility by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!isUpdatingVisibility) showFixtureVisibilityDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.testTag("fixture_visibility_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.fixtures_visibility_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(
                            true,
                            stringResource(R.string.fixtures_visibility_public),
                            stringResource(R.string.fixtures_visibility_public_desc),
                        ),
                        Triple(
                            false,
                            stringResource(R.string.fixtures_visibility_private),
                            stringResource(R.string.fixtures_visibility_private_desc),
                        ),
                    ).forEach { (isPub, label, desc) ->
                        val isSelected = selectedPublic == isPub
                        Surface(
                            onClick = { if (!isUpdatingVisibility) selectedPublic = isPub },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag(if (isPub) "fixture_visibility_option_public" else "fixture_visibility_option_private"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RadioButton(selected = isSelected, onClick = null)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isUpdatingVisibility) return@Button
                        isUpdatingVisibility = true
                        scope.launch {
                            onSetFixturesPublished(selectedPublic)
                            isUpdatingVisibility = false
                            showFixtureVisibilityDialog = false
                            Toast.makeText(
                                context,
                                if (selectedPublic) "Fixtures are now Public" else "Fixtures set to Private",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    enabled = !isUpdatingVisibility,
                    modifier = Modifier.testTag("save_fixture_visibility_button"),
                ) {
                    Text(if (isUpdatingVisibility) "Saving…" else "Apply")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showFixtureVisibilityDialog = false },
                    enabled = !isUpdatingVisibility,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun TournamentWorkspaceTopTabs(
    tabs: List<OrganizerWorkspaceTab>,
    selectedTab: OrganizerWorkspaceTab,
    pendingCount: Int,
    onSelectTab: (OrganizerWorkspaceTab) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val density = LocalDensity.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_top_tabs"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useScrollable = density.fontScale > 1.18f || maxWidth < 330.dp
            Column(modifier = Modifier.fillMaxWidth()) {
                val rowModifier = if (useScrollable) {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp)
                } else {
                    Modifier.fillMaxWidth()
                }
                Row(
                    modifier = rowModifier,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val selected = selectedTab == tab
                        val textColor = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = (if (useScrollable) Modifier.widthIn(min = 84.dp) else Modifier.weight(1f))
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectTab(tab) }
                                .testTag("organizer_nav_${tab.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = tab.label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp,
                                    ),
                                    color = textColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (tab == OrganizerWorkspaceTab.TEAMS && pendingCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(semantic.wicket),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    ),
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.9.dp, color = semantic.cardBorder)
            }
        }
    }
}

@Composable
private fun WorkspaceTabIconWithBadge(
    tab: OrganizerWorkspaceTab,
    pendingCount: Int,
    tint: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    val semantic = CricHubThemeTokens.colors
    val effectiveTint = if (tint == androidx.compose.ui.graphics.Color.Unspecified) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        tint
    }
    Box {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = effectiveTint,
            modifier = Modifier.size(21.dp),
        )
        if (tab == OrganizerWorkspaceTab.TEAMS && pendingCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(semantic.wicket),
            )
        }
    }
}

@Composable
private fun WorkspaceContentList(
    overview: TournamentOverview,
    userRole: TournamentRole,
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    incomingRequests: List<FirestoreTournamentRequest>,
    currentAuthUid: String?,
    currentTab: OrganizerWorkspaceTab,
    activeMoreDestination: OrganizerMoreDestination?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    confirmedCount: Int,
    pendingCount: Int,
    justPublishedBannerVisible: Boolean,
    onDismissJustPublished: () -> Unit,
    onPublishDraft: suspend () -> Unit,
    onNavigateToTab: (OrganizerWorkspaceTab) -> Unit,
    onOpenMoreDestination: (OrganizerMoreDestination) -> Unit,
    onQuickRecordPayment: (regId: String?) -> Unit,
    financePreselectedTeamRegId: String?,
    financeInitialModal: FinanceModalKind?,
    onConsumeFinanceInitialModal: () -> Unit,
    onOpenPosterStudio: (mode: String) -> Unit,
    onAddTeam: suspend (
        slot: SelectedTeamSlot?,
        manualName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        squadNames: List<String>,
        saveNewTeamToLibrary: Boolean,
    ) -> Result<TournamentRegistration>,
    onAddTeamWithAdvance: (suspend (
        slot: SelectedTeamSlot?,
        manualName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        squadNames: List<String>,
        saveNewTeamToLibrary: Boolean,
        advanceAmountInr: Int,
        advanceMethod: PaymentMethod,
        advanceNote: String,
    ) -> Result<TournamentRegistration>)? = null,
    onUpdateRegistrationStatus: suspend (
        regId: String,
        newStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean,
    ) -> Result<Unit>,
    onProcessRemoteRequest: suspend (
        request: FirestoreTournamentRequest,
        targetStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean,
    ) -> Result<Unit>,
    onUpdateTeamSquad: suspend (regId: String, squadNames: List<String>) -> Unit,
    onRecordTransaction: suspend (
        kind: TransactionKind,
        amountInr: Int,
        teamRegId: String?,
        category: String,
        method: PaymentMethod,
        referenceNote: String,
        isPlanned: Boolean,
    ) -> Result<TournamentTransaction>,
    onReverseTransaction: suspend (originalTxId: String) -> Result<Unit>,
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
    onSaveAwardsAndComplete: suspend (
        awards: TournamentAwardsConfig,
        prizesDistributed: Boolean,
        markCompleted: Boolean,
    ) -> Unit,
    onSaveAnnouncements: suspend (List<TournamentAnnouncement>) -> Unit,
    tournamentInvitations: List<OrganizerInvitationEntity>,
    onSearchUsers: suspend (String) -> List<UserSearchResult>,
    onInviteStaff: suspend (UserSearchResult, TournamentRole) -> Result<Unit>,
    onChangeStaffRole: suspend (targetUid: String, newRole: TournamentRole) -> Result<Unit>,
    onRevokeStaff: suspend (targetUid: String) -> Result<Unit>,
    onCancelInvitation: suspend (inviteeUid: String) -> Result<Unit>,
    onSaveSettings: suspend (
        name: String,
        status: TournamentStatus,
        organizerContactName: String,
        organizerMobile: String,
        squadPolicy: SquadPolicy,
        registrationOpen: Boolean,
        fixturesPublished: Boolean,
        publicShowPhone: Boolean,
        publicShowWhatsapp: Boolean,
        publicShowName: Boolean,
        coOrganizerUids: List<String>,
        playingFormat: com.crichub.app.domain.scoring.PlayingFormat?,
        playingConditions: com.crichub.app.domain.scoring.PlayingConditions?,
        formatChangeReason: String?,
        allowAdminOverrideAfterStart: Boolean,
    ) -> Unit,
    onEditDetails: () -> Unit,
    onToggleArchive: suspend (Boolean) -> Unit,
    onDeleteTournament: suspend () -> Unit,
    onBackToListing: () -> Unit,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
    onUpdateTeamSquadOptions: (suspend (regId: String, squadPlayers: List<TeamPlayerOption>) -> Unit)? = null,
    onRenameTournamentPlayer: (suspend (regId: String, teamPlayerId: String, newName: String) -> Result<PlayerIdentityUpdateReport>)? = null,
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onUpdateBanner: (suspend (String?) -> Unit)? = null,
    onUpdateExpectedTeamsCount: (suspend (Int) -> Result<Unit>)? = null,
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
    onMarkTeamAttendance: (suspend (
        teamRegId: String,
        dayNumber: Int,
        status: AttendanceStatus,
        note: String,
    ) -> Result<Unit>)? = null,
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
    if (activeMoreDestination == null && currentTab == OrganizerWorkspaceTab.MATCHES) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                    .testTag("workspace_content_container"),
            ) {
                OrganizerFixturesTab(
                    overview = overview,
                    linkedMatches = linkedMatches,
                    userRole = userRole,
                    onGenerateFixtures = onGenerateFixtures,
                    onUpdateSchedule = onUpdateSchedule,
                    onSaveManualFixture = onSaveManualFixture,
                    onReorderFixtures = onReorderFixtures,
                    onRescheduleFixture = onRescheduleFixture,
                    onApplyFixtureStatus = onApplyFixtureStatus,
                    onSetFixturesPublished = onSetFixturesPublished,
                    onDeleteUnstartedFixture = onDeleteUnstartedFixture,
                    onGetLinkableMatches = onGetLinkableMatches,
                    onLinkExistingMatch = onLinkExistingMatch,
                    onStartOrResumeFixtureSetup = onStartOrResumeFixtureSetup,
                    onOpenLiveScoring = onOpenLiveScoring,
                    onOpenSpectator = onOpenSpectator,
                    currentAuthUid = currentAuthUid,
                    onGenerateFromConfig = onGenerateFromConfig,
                    onAssignTeamToSlot = onAssignTeamToSlot,
                    onAutoPopulateSlots = onAutoPopulateSlots,
                    onResolveVacantSlot = onResolveVacantSlot,
                    onCorrectFixtureResult = onCorrectFixtureResult,
                    onRemoveTeamFromSlot = onRemoveTeamFromSlot,
                    onRegisterAndAssignTeamToSlot = onRegisterAndAssignTeamToSlot,
                    onSubmitManualResult = onSubmitManualResult,
                    onRescheduleFixtureWithCascade = onRescheduleFixtureWithCascade,
                    onAutoPopulateSlotsWithSummary = onAutoPopulateSlotsWithSummary,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .testTag("workspace_lazy_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .testTag("workspace_content_container"),
                ) {
                    when {
                        activeMoreDestination != null -> when (activeMoreDestination) {
                            OrganizerMoreDestination.STANDINGS -> OrganizerStandingsTab(overview = overview)
                            OrganizerMoreDestination.STATISTICS -> OrganizerStatisticsTab(
                                linkedMatches = linkedMatches,
                                deliveriesByMatch = deliveriesByMatch,
                                tournamentName = overview.entity.name,
                                matchPlayersByMatch = matchPlayersByMatch,
                            )
                            OrganizerMoreDestination.AWARDS -> OrganizerAwardsTab(
                                overview = overview,
                                linkedMatches = linkedMatches,
                                deliveriesByMatch = deliveriesByMatch,
                                onSaveAwardsAndComplete = onSaveAwardsAndComplete,
                                onOpenWinnerPoster = { onOpenPosterStudio("CHAMPIONS_AWARD") },
                                onOpenFinance = { onNavigateToTab(OrganizerWorkspaceTab.FINANCE) },
                                matchPlayersByMatch = matchPlayersByMatch,
                            )
                            OrganizerMoreDestination.ANNOUNCEMENTS -> OrganizerAnnouncementsSection(
                                overview = overview,
                                currentAuthUid = currentAuthUid,
                                onSaveAnnouncements = onSaveAnnouncements,
                            )
                            OrganizerMoreDestination.PERMISSIONS -> OrganizerManageStaffSection(
                                overview = overview,
                                userRole = userRole,
                                invitations = tournamentInvitations,
                                onSearchUsers = onSearchUsers,
                                onInviteStaff = onInviteStaff,
                                onChangeStaffRole = onChangeStaffRole,
                                onRevokeStaff = onRevokeStaff,
                                onCancelInvitation = onCancelInvitation,
                            )
                            OrganizerMoreDestination.SETTINGS -> OrganizerSettingsTab(
                                overview = overview,
                                userRole = userRole,
                                onSaveSettings = onSaveSettings,
                                onEditDetails = onEditDetails,
                                onOpenPosterStudio = { onOpenPosterStudio("ANNOUNCEMENT") },
                                onToggleArchive = onToggleArchive,
                                onDeleteTournament = onDeleteTournament,
                                onDeletedBack = onBackToListing,
                            )
                            OrganizerMoreDestination.POSTER_STUDIO -> {}
                        }
                        else -> when (currentTab) {
                            OrganizerWorkspaceTab.OVERVIEW -> OrganizerOverviewTabContent(
                                overview = overview,
                                confirmedCount = confirmedCount,
                                pendingCount = pendingCount,
                                justPublishedBannerVisible = justPublishedBannerVisible,
                                onDismissJustPublished = onDismissJustPublished,
                                onPublishDraft = onPublishDraft,
                                onGoToTab = onNavigateToTab,
                                onOpenMoreDestination = onOpenMoreDestination,
                                onQuickRecordPayment = { onQuickRecordPayment(null) },
                                onOpenPosterStudio = { onOpenPosterStudio("ANNOUNCEMENT") },
                                onStartOrResumeFixtureSetup = onStartOrResumeFixtureSetup,
                                onOpenLiveScoring = onOpenLiveScoring,
                                userRole = userRole,
                                linkedMatches = linkedMatches,
                                cloudinaryMedia = cloudinaryMedia,
                                onUpdateBanner = onUpdateBanner,
                                onUpdateExpectedTeamsCount = onUpdateExpectedTeamsCount,
                            )
                            OrganizerWorkspaceTab.TEAMS -> OrganizerTeamsTab(
                                overview = overview,
                                savedTeams = savedTeams,
                                recentTeamIds = recentTeamIds,
                                incomingRequests = incomingRequests,
                                onAddTeam = onAddTeam,
                                onAddTeamWithAdvance = onAddTeamWithAdvance,
                                onUpdateRegistrationStatus = onUpdateRegistrationStatus,
                                onProcessRemoteRequest = onProcessRemoteRequest,
                                onUpdateTeamSquad = onUpdateTeamSquad,
                                onQuickRecordPaymentForTeam = { regId -> onQuickRecordPayment(regId) },
                                onUpdateTeamSquadOptions = onUpdateTeamSquadOptions,
                                onRenameTournamentPlayer = onRenameTournamentPlayer,
                                onMarkTeamAttendance = onMarkTeamAttendance,
                                onResolveVacantSlot = onResolveVacantSlot,
                                onUpdateExpectedTeamsCount = onUpdateExpectedTeamsCount,
                            )
                            OrganizerWorkspaceTab.MATCHES -> OrganizerFixturesTab(
                                overview = overview,
                                linkedMatches = linkedMatches,
                                userRole = userRole,
                                onGenerateFixtures = onGenerateFixtures,
                                onUpdateSchedule = onUpdateSchedule,
                                onSaveManualFixture = onSaveManualFixture,
                                onReorderFixtures = onReorderFixtures,
                                onRescheduleFixture = onRescheduleFixture,
                                onApplyFixtureStatus = onApplyFixtureStatus,
                                onSetFixturesPublished = onSetFixturesPublished,
                                onDeleteUnstartedFixture = onDeleteUnstartedFixture,
                                onGetLinkableMatches = onGetLinkableMatches,
                                onLinkExistingMatch = onLinkExistingMatch,
                                onStartOrResumeFixtureSetup = onStartOrResumeFixtureSetup,
                                onOpenLiveScoring = onOpenLiveScoring,
                                onOpenSpectator = onOpenSpectator,
                                currentAuthUid = currentAuthUid,
                                onGenerateFromConfig = onGenerateFromConfig,
                                onAssignTeamToSlot = onAssignTeamToSlot,
                                onAutoPopulateSlots = onAutoPopulateSlots,
                                onResolveVacantSlot = onResolveVacantSlot,
                                onCorrectFixtureResult = onCorrectFixtureResult,
                                onRemoveTeamFromSlot = onRemoveTeamFromSlot,
                                onRegisterAndAssignTeamToSlot = onRegisterAndAssignTeamToSlot,
                                onSubmitManualResult = onSubmitManualResult,
                            )
                            OrganizerWorkspaceTab.FINANCE -> OrganizerFinanceTab(
                                overview = overview,
                                preselectedTeamRegId = financePreselectedTeamRegId,
                                initialModal = financeInitialModal,
                                onConsumeInitialModal = onConsumeFinanceInitialModal,
                                onRecordTransaction = onRecordTransaction,
                                onReverseTransaction = onReverseTransaction,
                            )
                        }
                    }
                }
            }
        }
    }
}

