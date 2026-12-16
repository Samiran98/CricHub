package com.crichub.app.feature.tournaments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.TeamComboBox
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.designsystem.toCandidate
import com.crichub.app.core.network.FirestoreTournamentRequest
import com.crichub.app.core.sync.PlayerIdentityUpdateReport
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TeamFinanceBreakdown
import com.crichub.app.domain.scoring.TeamPaymentStatus
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class TeamsSubFilter(val label: String) {
    CONFIRMED("Confirmed"),
    PENDING("Pending"),
    WAITLISTED("Waitlisted"),
    NOT_ARRIVED("Not arrived"),
    WITHDRAWN("Withdrawn"),
}

private enum class TeamsSortOption(val label: String) {
    NAME("Name A–Z"),
    DUES("Pending Dues"),
    RECENT("Recently Added"),
}

private sealed interface AdvanceOverridePending {
    data class LocalReg(val regId: String, val teamName: String, val message: String) : AdvanceOverridePending
    data class RemoteReq(val request: FirestoreTournamentRequest, val message: String) : AdvanceOverridePending
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerTeamsTab(
    overview: TournamentOverview,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    incomingRequests: List<FirestoreTournamentRequest>,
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
    onQuickRecordPaymentForTeam: (regId: String) -> Unit,
    onUpdateTeamSquadOptions: (suspend (regId: String, squadPlayers: List<TeamPlayerOption>) -> Unit)? = null,
    onRenameTournamentPlayer: (suspend (regId: String, teamPlayerId: String, newName: String) -> Result<PlayerIdentityUpdateReport>)? = null,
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
    onUpdateExpectedTeamsCount: (suspend (Int) -> Result<Unit>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val totalDays = remember(overview.config, overview.fixtures) {
        maxOf(
            overview.config.fixtureConfig.daysCount,
            overview.config.scheduleConfig.days.size,
            overview.fixtures.maxOfOrNull { it.dayNumber } ?: 1,
            1,
        )
    }
    var selectedDay by remember(overview.entity.id) { mutableIntStateOf(1) }
    var subFilter by remember { mutableStateOf(TeamsSubFilter.CONFIRMED) }
    var sortOption by remember { mutableStateOf(TeamsSortOption.NAME) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddTeamSheet by remember { mutableStateOf(false) }
    var showExpectedTeamsDialog by remember { mutableStateOf(false) }
    var expectedTeamsInput by remember(overview.config.maxTeams) { mutableStateOf(overview.config.maxTeams.toString()) }
    var selectedTeamForDetail by remember { mutableStateOf<TournamentRegistration?>(null) }
    var vacantResolutionTarget by remember { mutableStateOf<Pair<TournamentFixture, String>?>(null) }
    var advanceOverrideDialog by remember { mutableStateOf<AdvanceOverridePending?>(null) }
    var capacityOverrideDialog by remember { mutableStateOf<TournamentRegistration?>(null) }

    val confirmedRegs = remember(overview.registrations) {
        overview.registrations.filter { it.status == RegistrationStatus.CONFIRMED }
    }
    val localPendingRegs = remember(overview.registrations) {
        overview.registrations.filter {
            it.status == RegistrationStatus.REQUESTED || it.status == RegistrationStatus.PENDING_CONFIRMATION
        }
    }
    val waitlistedRegs = remember(overview.registrations) {
        overview.registrations.filter { it.status == RegistrationStatus.WAITLISTED }
    }
    val remotePendingOnly = remember(incomingRequests, overview.registrations) {
        val localNames = overview.registrations.map { it.teamName.trim().lowercase() }.toSet()
        val localIds = overview.registrations.map { it.id }.toSet()
        incomingRequests.filter { req ->
            req.status.equals("PENDING", ignoreCase = true) &&
                req.id !in localIds &&
                req.teamName.trim().lowercase() !in localNames
        }
    }
    val pendingTotal = localPendingRegs.size + remotePendingOnly.size
    val breakdownByRegId = remember(overview.financialSummary) {
        overview.financialSummary.teamBreakdowns.associateBy { it.registration.id }
    }

    val maxTeams = overview.config.maxTeams
    val slotsRemaining = (maxTeams - confirmedRegs.size).coerceAtLeast(0)
    val capacityFraction = if (maxTeams > 0) (confirmedRegs.size.toFloat() / maxTeams).coerceIn(0f, 1f) else 0f

    fun handleLocalStatusChange(reg: TournamentRegistration, target: RegistrationStatus, override: Boolean = false) {
        scope.launch {
            val res = onUpdateRegistrationStatus(reg.id, target, override)
            res.onFailure { err ->
                val msg = err.message ?: "Unable to update team."
                if (msg.startsWith("ADVANCE_REQUIRED:") && target == RegistrationStatus.CONFIRMED && !override) {
                    advanceOverrideDialog = AdvanceOverridePending.LocalReg(
                        regId = reg.id,
                        teamName = reg.teamName,
                        message = msg.removePrefix("ADVANCE_REQUIRED:"),
                    )
                } else {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun handleRemoteRequestAction(req: FirestoreTournamentRequest, target: RegistrationStatus, override: Boolean = false) {
        scope.launch {
            val res = onProcessRemoteRequest(req, target, override)
            res.onFailure { err ->
                val msg = err.message ?: "Unable to process request."
                if (msg.startsWith("ADVANCE_REQUIRED:") && target == RegistrationStatus.CONFIRMED && !override) {
                    advanceOverrideDialog = AdvanceOverridePending.RemoteReq(
                        request = req,
                        message = msg.removePrefix("ADVANCE_REQUIRED:"),
                    )
                } else {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun dialCaptain(phone: String) {
        if (phone.isBlank()) return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }.onFailure {
            Toast.makeText(context, "Could not launch phone dialer", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendCaptainWhatsApp(teamName: String, captainName: String, phone: String, duesInr: Int) {
        val targetName = captainName.ifBlank { teamName }
        val msg = if (duesInr > 0) {
            "Hi $targetName, reminder for ${overview.entity.name}: your pending entry fee is ₹${formatInr(duesInr)}. Organizer: ${overview.config.organizer.contactName} (${overview.config.organizer.primaryMobile})."
        } else {
            "Hi $targetName, team $teamName is confirmed for ${overview.entity.name}! Tournament begins on ${overview.entity.startDateLabel}."
        }
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true, phoneForWhatsApp = phone)
    }



    val withdrawnRegs = remember(overview.registrations) {
        overview.registrations.filter { it.status == RegistrationStatus.WITHDRAWN }
    }
    val notArrivedRegs = remember(overview.registrations, overview.config.attendanceRecords, selectedDay) {
        overview.registrations.filter { reg ->
            reg.status == RegistrationStatus.CONFIRMED &&
                FlexibleFixtureEngine.getAttendanceStatus(overview.config.attendanceRecords, reg.id, selectedDay) == AttendanceStatus.NOT_ARRIVED
        }
    }
    val presentTodayCount = remember(overview.registrations, overview.config.attendanceRecords, selectedDay) {
        overview.registrations.count { reg ->
            FlexibleFixtureEngine.getAttendanceStatus(overview.config.attendanceRecords, reg.id, selectedDay) == AttendanceStatus.PRESENT
        }
    }

    // Filter and Sort confirmed teams
    val displayedConfirmedRegs = remember(confirmedRegs, searchQuery, sortOption, breakdownByRegId) {
        val query = searchQuery.trim().lowercase()
        val filtered = if (query.isBlank()) {
            confirmedRegs
        } else {
            confirmedRegs.filter {
                it.teamName.lowercase().contains(query) ||
                    it.captainName.lowercase().contains(query) ||
                    it.captainMobile.contains(query)
            }
        }
        when (sortOption) {
            TeamsSortOption.NAME -> filtered.sortedBy { it.teamName.lowercase() }
            TeamsSortOption.DUES -> filtered.sortedByDescending { breakdownByRegId[it.id]?.outstandingInr ?: 0 }
            TeamsSortOption.RECENT -> filtered.sortedByDescending { it.registeredAtMillis }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Compact Registration Summary + Add Team Header
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("teams_capacity_summary_card"),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(semantic.mintTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TEAMS & ATTENDANCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (onUpdateExpectedTeamsCount != null) {
                        TextButton(
                            onClick = {
                                expectedTeamsInput = maxTeams.toString()
                                showExpectedTeamsDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("teams_edit_expected_btn"),
                        ) {
                            Text(
                                text = "Target: $maxTeams",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
                HorizontalDivider(color = semantic.cardBorder)

                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${confirmedRegs.size} / $maxTeams",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "confirmed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = listOfNotNull(
                                    if (slotsRemaining > 0) "$slotsRemaining open" else "Full",
                                    if (presentTodayCount > 0) "$presentTodayCount present (Day $selectedDay)" else null,
                                    if (pendingTotal > 0) "$pendingTotal pending" else null,
                                    if (waitlistedRegs.isNotEmpty()) "${waitlistedRegs.size} waitlisted" else null,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Button(
                            onClick = { showAddTeamSheet = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("organizer_add_team_button"),
                        ) {
                            Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add team",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { capacityFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .testTag("teams_capacity_progress_bar"),
                        color = if (confirmedRegs.size >= maxTeams) semantic.gold else MaterialTheme.colorScheme.primary,
                        trackColor = semantic.subtleSurface,
                    )
                }
            }
        }

        // Day Selector (if multi-day)
        if (totalDays > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Attendance Day:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (day in 1..totalDays) {
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text("Day $day", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }
        }

        // 2. Compact Search + Sort Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CricHubOutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search teams or captains...") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = CricHubIcons.Search,
                        contentDescription = "Search",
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
                            Icon(
                                imageVector = CricHubIcons.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else null,
                modifier = Modifier
                    .weight(1f)
                    .testTag("teams_search_input"),
            )

            Box {
                OutlinedButton(
                    onClick = { sortMenuExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("teams_sort_menu_btn"),
                ) {
                    Text(
                        text = sortOption.label.substringBefore(" "),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(CricHubIcons.ChevronDown, contentDescription = "Sort options", modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    TeamsSortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = opt.label,
                                    fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                sortOption = opt
                                sortMenuExpanded = false
                            },
                            modifier = Modifier.testTag("teams_sort_${opt.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // 3. Sub-Filter Pills (Confirmed / Pending / Waitlisted / Not arrived / Withdrawn)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TeamsSubFilter.entries.forEach { tab ->
                val count = when (tab) {
                    TeamsSubFilter.CONFIRMED -> confirmedRegs.size
                    TeamsSubFilter.PENDING -> pendingTotal
                    TeamsSubFilter.WAITLISTED -> waitlistedRegs.size
                    TeamsSubFilter.NOT_ARRIVED -> notArrivedRegs.size
                    TeamsSubFilter.WITHDRAWN -> withdrawnRegs.size
                }
                val selected = subFilter == tab
                Surface(
                    onClick = { subFilter = tab },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("teams_filter_tab_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = "${tab.label} ($count)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // 4. Filtered Lists Content (Flat divider-separated rows)
        when (subFilter) {
            TeamsSubFilter.CONFIRMED -> {
                if (displayedConfirmedRegs.isEmpty()) {
                    if (searchQuery.isNotBlank()) {
                        EmptyStateCard(
                            title = "No teams matching \"$searchQuery\"",
                            description = "Try a different team name or captain mobile search query.",
                            icon = CricHubIcons.Search,
                            actionLabel = "Clear search",
                            onAction = { searchQuery = "" },
                        )
                    } else {
                        EmptyStateCard(
                            title = "No confirmed teams yet.",
                            description = "Use Add team above or confirm requests. Fixtures can still be created before teams register.",
                            icon = CricHubIcons.Teams,
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            displayedConfirmedRegs.forEachIndexed { idx, reg ->
                                val br = breakdownByRegId[reg.id]
                                val attendance = FlexibleFixtureEngine.getAttendanceStatus(
                                    records = overview.config.attendanceRecords,
                                    teamRegId = reg.id,
                                    dayNumber = selectedDay,
                                )
                                FlatTeamListRow(
                                    reg = reg,
                                    breakdown = br,
                                    attendanceStatus = attendance,
                                    onClick = { selectedTeamForDetail = reg },
                                    onQuickAttendanceToggle = onMarkTeamAttendance?.let { cb ->
                                        { nextStatus ->
                                            scope.launch {
                                                cb(reg.id, selectedDay, nextStatus, "").onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Unable to update attendance", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    },
                                )
                                if (idx < displayedConfirmedRegs.lastIndex) {
                                    HorizontalDivider(color = semantic.cardBorder)
                                }
                            }
                        }
                    }
                }
            }

            TeamsSubFilter.PENDING -> {
                if (pendingTotal == 0) {
                    EmptyStateCard(
                        title = "No pending requests.",
                        description = "Incoming team participation requests appear here.",
                        icon = CricHubIcons.Teams,
                    )
                } else {
                    remotePendingOnly.forEach { req ->
                        PendingRemoteRequestCard(
                            request = req,
                            onConfirm = { handleRemoteRequestAction(req, RegistrationStatus.CONFIRMED) },
                            onWaitlist = { handleRemoteRequestAction(req, RegistrationStatus.WAITLISTED) },
                            onReject = { handleRemoteRequestAction(req, RegistrationStatus.REJECTED) },
                            onCall = { phone -> dialCaptain(phone) },
                        )
                    }
                    localPendingRegs.forEach { reg ->
                        PendingLocalRegCard(
                            reg = reg,
                            onOpenDetails = { selectedTeamForDetail = reg },
                            onConfirm = { handleLocalStatusChange(reg, RegistrationStatus.CONFIRMED) },
                            onWaitlist = { handleLocalStatusChange(reg, RegistrationStatus.WAITLISTED) },
                            onReject = { handleLocalStatusChange(reg, RegistrationStatus.REJECTED) },
                            onCall = { phone -> dialCaptain(phone) },
                        )
                    }
                }
            }

            TeamsSubFilter.WAITLISTED -> {
                if (waitlistedRegs.isEmpty()) {
                    EmptyStateCard(
                        title = "Waitlist is empty.",
                        description = "Teams waitlisted when confirmed slots fill up can be promoted from here.",
                        icon = CricHubIcons.Teams,
                    )
                } else {
                    waitlistedRegs.forEach { reg ->
                        WaitlistedTeamCard(
                            reg = reg,
                            confirmedCount = confirmedRegs.size,
                            maxTeams = maxTeams,
                            onPromote = {
                                if (confirmedRegs.size >= maxTeams) {
                                    capacityOverrideDialog = reg
                                } else {
                                    handleLocalStatusChange(reg, RegistrationStatus.CONFIRMED)
                                }
                            },
                            onWithdraw = { handleLocalStatusChange(reg, RegistrationStatus.WITHDRAWN) },
                            onClick = { selectedTeamForDetail = reg },
                            onCall = { phone -> dialCaptain(phone) },
                        )
                    }
                }
            }

            TeamsSubFilter.NOT_ARRIVED -> {
                if (notArrivedRegs.isEmpty()) {
                    EmptyStateCard(
                        title = "No teams marked Not arrived on Day $selectedDay.",
                        description = "Mark attendance inside any team's detail sheet if a confirmed team fails to arrive at the ground.",
                        icon = CricHubIcons.Teams,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            notArrivedRegs.forEachIndexed { idx, reg ->
                                val affectedCount = FlexibleFixtureEngine.findAffectedFixturesForTeam(
                                    fixtures = overview.fixtures,
                                    teamRegId = reg.id,
                                    teamName = reg.teamName,
                                    dayNumber = selectedDay,
                                ).size
                                UnavailableTeamRow(
                                    reg = reg,
                                    statusLabel = "Not arrived · Day $selectedDay",
                                    affectedFixturesCount = affectedCount,
                                    onClick = { selectedTeamForDetail = reg },
                                )
                                if (idx < notArrivedRegs.lastIndex) {
                                    HorizontalDivider(color = semantic.cardBorder)
                                }
                            }
                        }
                    }
                }
            }

            TeamsSubFilter.WITHDRAWN -> {
                if (withdrawnRegs.isEmpty()) {
                    EmptyStateCard(
                        title = "No withdrawn teams.",
                        description = "Withdrawn teams preserve their payment and match history for audit records.",
                        icon = CricHubIcons.Teams,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            withdrawnRegs.forEachIndexed { idx, reg ->
                                val affectedCount = FlexibleFixtureEngine.findAffectedFixturesForTeam(
                                    fixtures = overview.fixtures,
                                    teamRegId = reg.id,
                                    teamName = reg.teamName,
                                ).size
                                UnavailableTeamRow(
                                    reg = reg,
                                    statusLabel = "Withdrawn",
                                    affectedFixturesCount = affectedCount,
                                    onClick = { selectedTeamForDetail = reg },
                                )
                                if (idx < withdrawnRegs.lastIndex) {
                                    HorizontalDivider(color = semantic.cardBorder)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Sheet: Add Team
    if (showAddTeamSheet) {
        AddTeamModalSheet(
            overview = overview,
            savedTeams = savedTeams,
            recentTeamIds = recentTeamIds,
            confirmedCount = confirmedRegs.size,
            onDismiss = { showAddTeamSheet = false },
            onSave = { slot, manual, capName, capMobile, status, saveToLib, advAmt, advMethod, advNote ->
                scope.launch {
                    val squad = slot?.players?.map { it.name }.orEmpty()
                    val res = if (onAddTeamWithAdvance != null) {
                        onAddTeamWithAdvance(slot, manual, capName, capMobile, status, squad, saveToLib, advAmt, advMethod, advNote)
                    } else {
                        onAddTeam(slot, manual, capName, capMobile, status, squad, saveToLib)
                    }
                    res.fold(
                        onSuccess = { reg ->
                            showAddTeamSheet = false
                            Toast.makeText(context, "${reg.teamName} added (${reg.status.label})", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { err ->
                            Toast.makeText(context, err.message ?: "Could not add team.", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            },
        )
    }

    // Modal Sheet: Team Detail
    selectedTeamForDetail?.let { reg ->
        val freshReg = overview.registrations.firstOrNull { it.id == reg.id } ?: reg
        TeamDetailModalSheet(
            overview = overview,
            reg = freshReg,
            breakdown = breakdownByRegId[freshReg.id],
            teamTransactions = overview.transactions.filter {
                it.teamRegId == freshReg.id || it.teamName.equals(freshReg.teamName, ignoreCase = true)
            },
            initialDayNumber = selectedDay,
            totalDays = totalDays,
            onDismiss = { selectedTeamForDetail = null },
            onCallCaptain = { phone -> dialCaptain(phone) },
            onSendReminder = { phone ->
                val balance = breakdownByRegId[freshReg.id]?.outstandingInr ?: overview.entity.entryFeeInr
                sendCaptainWhatsApp(freshReg.teamName, freshReg.captainName, phone, balance)
            },
            onQuickRecordPayment = {
                selectedTeamForDetail = null
                onQuickRecordPaymentForTeam(freshReg.id)
            },
            onSaveSquad = { updatedNames ->
                scope.launch {
                    onUpdateTeamSquad(freshReg.id, updatedNames)
                    Toast.makeText(context, "Squad updated", Toast.LENGTH_SHORT).show()
                }
            },
            onSaveSquadOptions = { updatedOptions ->
                scope.launch {
                    if (onUpdateTeamSquadOptions != null) {
                        onUpdateTeamSquadOptions(freshReg.id, updatedOptions)
                    } else {
                        onUpdateTeamSquad(freshReg.id, updatedOptions.map { it.name })
                    }
                    Toast.makeText(context, "Squad updated", Toast.LENGTH_SHORT).show()
                }
            },
            onRenamePlayer = onRenameTournamentPlayer?.let { cb ->
                { tpId, newName -> cb(freshReg.id, tpId, newName) }
            },
            onMarkAttendance = onMarkTeamAttendance?.let { cb ->
                { dayNum, status, note ->
                    scope.launch {
                        cb(freshReg.id, dayNum, status, note).onFailure { err ->
                            Toast.makeText(context, err.message ?: "Unable to save attendance", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onOpenResolveFixtureSlot = if (onResolveVacantSlot != null) {
                { fx, slot ->
                    selectedTeamForDetail = null
                    vacantResolutionTarget = fx to slot
                }
            } else null,
            onChangeStatus = { target ->
                handleLocalStatusChange(freshReg, target)
                selectedTeamForDetail = null
            },
        )
    }

    // Modal Sheet: Resolve Vacant Fixture Slot due to missing/withdrawn team
    vacantResolutionTarget?.let { (fx, slot) ->
        if (onResolveVacantSlot != null) {
            FixtureSlotPickerSheet(
                overview = overview,
                fixture = fx,
                slot = slot,
                onDismiss = { vacantResolutionTarget = null },
                onAssignTeam = { fxId, targetSlot, teamName, teamRegId, _ ->
                    onResolveVacantSlot(
                        fxId,
                        targetSlot,
                        VacantSlotResolutionAction.ASSIGN_REPLACEMENT,
                        teamName,
                        teamRegId,
                        null,
                        null,
                        "Assigned replacement from Teams workspace",
                    ).onSuccess { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }.map { Unit }
                },
                onResolveVacantSlot = { fxId, targetSlot, action, replName, replRegId, waitlistedRegId, candidate, reason ->
                    onResolveVacantSlot(
                        fxId,
                        targetSlot,
                        action,
                        replName,
                        replRegId,
                        waitlistedRegId,
                        candidate,
                        reason,
                    ).onSuccess { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }

    if (showExpectedTeamsDialog && onUpdateExpectedTeamsCount != null) {
        val parsed = expectedTeamsInput.toIntOrNull()
        val isValid = parsed != null && parsed in 2..64
        AlertDialog(
            onDismissRequest = { showExpectedTeamsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Expected team slots", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Modify expected team count safely without deleting existing registrations, payments, or completed fixtures.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CricHubOutlinedTextField(
                        value = expectedTeamsInput,
                        onValueChange = { expectedTeamsInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Expected teams (2–64)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teams_expected_count_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isValid,
                    onClick = {
                        val value = parsed ?: return@Button
                        scope.launch {
                            onUpdateExpectedTeamsCount(value).fold(
                                onSuccess = {
                                    showExpectedTeamsDialog = false
                                    Toast.makeText(context, "Expected slots set to $value", Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(context, err.message ?: "Unable to update", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showExpectedTeamsDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Advance Payment Override Dialog
    advanceOverrideDialog?.let { pending ->
        val teamName = when (pending) {
            is AdvanceOverridePending.LocalReg -> pending.teamName
            is AdvanceOverridePending.RemoteReq -> pending.request.teamName
        }
        val msg = when (pending) {
            is AdvanceOverridePending.LocalReg -> pending.message
            is AdvanceOverridePending.RemoteReq -> pending.message
        }
        AlertDialog(
            onDismissRequest = { advanceOverrideDialog = null },
            title = { Text("Advance payment required") },
            text = { Text("$msg\n\nDo you want to confirm $teamName anyway?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (pending) {
                            is AdvanceOverridePending.LocalReg -> {
                                val target = overview.registrations.firstOrNull { it.id == pending.regId }
                                if (target != null) handleLocalStatusChange(target, RegistrationStatus.CONFIRMED, override = true)
                            }
                            is AdvanceOverridePending.RemoteReq -> {
                                handleRemoteRequestAction(pending.request, RegistrationStatus.CONFIRMED, override = true)
                            }
                        }
                        advanceOverrideDialog = null
                    },
                    modifier = Modifier.testTag("dialog_confirm_advance_override"),
                ) { Text("Confirm anyway") }
            },
            dismissButton = {
                TextButton(onClick = { advanceOverrideDialog = null }) { Text("Cancel") }
            },
        )
    }

    // Capacity Full Dialog for Waitlist Promotion (prevents overbooking)
    capacityOverrideDialog?.let { targetReg ->
        AlertDialog(
            onDismissRequest = { capacityOverrideDialog = null },
            title = { Text("Slots full") },
            text = {
                Text(
                    "All ${confirmedRegs.size} of $maxTeams confirmed slots are filled. " +
                        "Withdraw or waitlist an existing team, or increase Max teams in Settings before promoting ${targetReg.teamName}.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { capacityOverrideDialog = null },
                    modifier = Modifier.testTag("dialog_capacity_full_ok"),
                ) {
                    Text("Got it", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun FlatTeamListRow(
    reg: TournamentRegistration,
    breakdown: TeamFinanceBreakdown?,
    attendanceStatus: AttendanceStatus,
    onClick: () -> Unit,
    onQuickAttendanceToggle: ((AttendanceStatus) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val payStatus = breakdown?.paymentStatus ?: TeamPaymentStatus.UNPAID
    val outstanding = breakdown?.outstandingInr ?: 0
    val (payBg, payFg) = when (payStatus) {
        TeamPaymentStatus.PAID, TeamPaymentStatus.WAIVED -> semantic.mintTint to MaterialTheme.colorScheme.primary
        TeamPaymentStatus.ADVANCE_PAID, TeamPaymentStatus.PARTIAL -> semantic.gold.copy(alpha = 0.14f) to semantic.gold
        else -> semantic.wicketBg to semantic.wicket
    }

    val (attBg, attFg) = when (attendanceStatus) {
        AttendanceStatus.PRESENT -> semantic.mintTint to MaterialTheme.colorScheme.primary
        AttendanceStatus.NOT_ARRIVED -> semantic.gold.copy(alpha = 0.16f) to semantic.gold
        AttendanceStatus.WITHDRAWN -> semantic.wicketBg to semantic.wicket
        AttendanceStatus.NOT_MARKED -> semantic.subtleSurface to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("organizer_team_card_${reg.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TeamCrest(name = reg.teamName, size = 34.dp)

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = reg.teamName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val playerCount = reg.resolvedSquadPlayers().size
                    val meta = listOfNotNull(
                        if (playerCount > 0) "$playerCount players" else "No squad added",
                        reg.captainName.takeIf { it.isNotBlank() }?.let { "Cap: $it" },
                    ).joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = attBg,
                            onClick = if (onQuickAttendanceToggle != null) {
                                {
                                    val next = when (attendanceStatus) {
                                        AttendanceStatus.NOT_MARKED -> AttendanceStatus.PRESENT
                                        AttendanceStatus.PRESENT -> AttendanceStatus.NOT_ARRIVED
                                        else -> AttendanceStatus.NOT_MARKED
                                    }
                                    onQuickAttendanceToggle(next)
                                }
                            } else {
                                onClick
                            },
                            modifier = Modifier.testTag("team_attendance_chip_${reg.id}"),
                        ) {
                            Text(
                                text = attendanceStatus.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = attFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(shape = RoundedCornerShape(6.dp), color = payBg) {
                    Text(
                        text = payStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = payFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (outstanding > 0) {
                    Text(
                        text = "Due ₹${formatInr(outstanding)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.wicket,
                    )
                } else if ((breakdown?.netReceivedInr ?: 0) > 0) {
                    Text(
                        text = "₹${formatInr(breakdown?.netReceivedInr ?: 0)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnavailableTeamRow(
    reg: TournamentRegistration,
    statusLabel: String,
    affectedFixturesCount: Int,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("organizer_unavailable_team_${reg.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TeamCrest(name = reg.teamName, size = 32.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = reg.teamName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (affectedFixturesCount > 0) {
                            "$statusLabel · $affectedFixturesCount fixture(s) need resolution"
                        } else {
                            statusLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (affectedFixturesCount > 0) semantic.wicket else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = if (affectedFixturesCount > 0) "Resolve →" else "Details →",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun WaitlistedTeamCard(
    reg: TournamentRegistration,
    confirmedCount: Int,
    maxTeams: Int,
    onPromote: () -> Unit,
    onWithdraw: () -> Unit,
    onClick: () -> Unit,
    onCall: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(reg.teamName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    if (reg.captainName.isNotBlank() || reg.captainMobile.isNotBlank()) {
                        Text(
                            text = listOf(reg.captainName, reg.captainMobile).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = semantic.gold.copy(alpha = 0.14f)) {
                    Text(
                        text = "Waitlisted",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.gold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPromote,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("waitlist_promote_${reg.id}"),
                ) {
                    Text(if (confirmedCount >= maxTeams) "Slots full ($confirmedCount/$maxTeams)" else "Promote to Confirmed")
                }
                OutlinedButton(
                    onClick = onWithdraw,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("waitlist_withdraw_${reg.id}"),
                ) {
                    Text("Withdraw")
                }
                if (reg.captainMobile.isNotBlank()) {
                    IconButton(
                        onClick = { onCall(reg.captainMobile) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(CricHubIcons.Phone, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingLocalRegCard(
    reg: TournamentRegistration,
    onOpenDetails: () -> Unit,
    onConfirm: () -> Unit,
    onWaitlist: () -> Unit,
    onReject: () -> Unit,
    onCall: (String) -> Unit,
) {
    CricHubCard(onClick = onOpenDetails) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(reg.teamName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            val capInfo = listOf(reg.captainName, reg.captainMobile).filter { it.isNotBlank() }.joinToString(" · ")
            if (capInfo.isNotBlank()) {
                Text(capInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (reg.notes.isNotBlank()) {
                Text(reg.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("pending_confirm_${reg.id}"),
                ) {
                    Text("Confirm")
                }
                OutlinedButton(
                    onClick = onWaitlist,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pending_waitlist_${reg.id}"),
                ) {
                    Text("Waitlist")
                }
                TextButton(
                    onClick = onReject,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pending_reject_${reg.id}"),
                ) {
                    Text("Reject", color = CricHubThemeTokens.colors.wicket)
                }
                if (reg.captainMobile.isNotBlank()) {
                    IconButton(
                        onClick = { onCall(reg.captainMobile) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(CricHubIcons.Phone, contentDescription = "Call captain", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRemoteRequestCard(
    request: FirestoreTournamentRequest,
    onConfirm: () -> Unit,
    onWaitlist: () -> Unit,
    onReject: () -> Unit,
    onCall: (String) -> Unit,
) {
    CricHubCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(request.teamName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Surface(shape = RoundedCornerShape(999.dp), color = CricHubThemeTokens.colors.mintTint) {
                    Text(
                        text = "Online request",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = "${request.captainName} · ${request.captainMobile} · ${request.playerCount} players",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!request.note.isNullOrBlank()) {
                Text(request.note, style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                ) {
                    Text("Confirm")
                }
                OutlinedButton(
                    onClick = onWaitlist,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Waitlist")
                }
                TextButton(onClick = onReject, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Reject", color = CricHubThemeTokens.colors.wicket)
                }
                if (request.captainMobile.isNotBlank()) {
                    IconButton(
                        onClick = { onCall(request.captainMobile) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(CricHubIcons.Phone, contentDescription = "Call captain", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTeamModalSheet(
    overview: TournamentOverview,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    confirmedCount: Int,
    onDismiss: () -> Unit,
    onSave: (
        slot: SelectedTeamSlot?,
        manualName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        saveNewTeamToLibrary: Boolean,
        advanceAmountInr: Int,
        advanceMethod: PaymentMethod,
        advanceNote: String,
    ) -> Unit,
) {
    val candidates = remember(savedTeams) { savedTeams.map { it.toCandidate() } }
    var selectedSlot by remember { mutableStateOf<SelectedTeamSlot?>(null) }
    var captainName by remember { mutableStateOf("") }
    var captainMobile by remember { mutableStateOf("") }
    var saveToLibrary by remember { mutableStateOf(true) }
    var advanceInput by remember { mutableStateOf("") }
    var advanceMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var advanceNote by remember { mutableStateOf("") }

    val isAtCapacity = confirmedCount >= overview.config.maxTeams
    var initialStatus by remember {
        mutableStateOf(if (isAtCapacity) RegistrationStatus.WAITLISTED else RegistrationStatus.CONFIRMED)
    }
    var duplicateError by remember { mutableStateOf<String?>(null) }

    fun checkDuplicate(name: String): Boolean {
        val trimmed = name.trim().lowercase()
        return overview.registrations.any {
            it.status != RegistrationStatus.WITHDRAWN &&
                it.status != RegistrationStatus.REJECTED &&
                it.teamName.trim().lowercase() == trimmed
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(title = "Add team to tournament", onDismiss = onDismiss)

                if (isAtCapacity) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CricHubThemeTokens.colors.gold.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Tournament capacity reached ($confirmedCount/${overview.config.maxTeams} confirmed). New team defaults to Waitlist.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = CricHubThemeTokens.colors.gold,
                            )
                        }
                    }
                }

                TeamComboBox(
                    label = "Select or create team",
                    selectedTeam = selectedSlot,
                    opposingTeam = null,
                    availableTeams = candidates,
                    recentTeamIds = recentTeamIds,
                    isTeamA = true,
                    defaultSquadSize = overview.config.playersPerTeam,
                    showSaveToMyTeamsAction = false,
                    onSelectExisting = { cand ->
                        if (checkDuplicate(cand.name)) {
                            duplicateError = "Team \"${cand.name}\" is already registered in this tournament."
                        } else {
                            duplicateError = null
                            TeamSelectionEngine.selectExistingTeam(cand, null).onSuccess { slot ->
                                selectedSlot = slot
                                if (captainName.isBlank()) captainName = cand.players.firstOrNull()?.name.orEmpty()
                            }
                        }
                    },
                    onCreateInlineNewTeam = { name ->
                        if (checkDuplicate(name)) {
                            duplicateError = "A team named \"$name\" already exists in this tournament."
                        } else {
                            duplicateError = null
                            TeamSelectionEngine.createInlineNewTeam(
                                rawName = name,
                                opposingSlot = null,
                                isTeamA = true,
                                squadSize = overview.config.playersPerTeam,
                            ).onSuccess { selectedSlot = it }
                        }
                    },
                    onClearSelection = {
                        selectedSlot = null
                        duplicateError = null
                    },
                    testTag = "organizer_add_team_combobox",
                )

                if (duplicateError != null) {
                    Text(
                        text = duplicateError!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = CricHubThemeTokens.colors.wicket,
                    )
                }

                if (selectedSlot != null && !selectedSlot!!.isExisting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Save new team to My Teams library", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = saveToLibrary, onCheckedChange = { saveToLibrary = it })
                    }
                }

                CricHubOutlinedTextField(
                    value = captainName,
                    onValueChange = { captainName = it },
                    label = { Text("Captain name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                CricHubOutlinedTextField(
                    value = captainMobile,
                    onValueChange = { captainMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                    label = { Text("Captain mobile (for call & WhatsApp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Optional advance fee received
                CricHubOutlinedTextField(
                    value = advanceInput,
                    onValueChange = { advanceInput = it.filter(Char::isDigit).take(7) },
                    label = { Text("Advance fee received (optional ₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                if ((advanceInput.toIntOrNull() ?: 0) > 0) {
                    Text("Payment method for advance", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = advanceMethod == pm,
                                onClick = { advanceMethod = pm },
                                label = { Text(pm.label) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                    CricHubOutlinedTextField(
                        value = advanceNote,
                        onValueChange = { advanceNote = it },
                        label = { Text("Advance note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Text("Registration Status", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RegistrationStatus.CONFIRMED,
                        RegistrationStatus.PENDING_CONFIRMATION,
                        RegistrationStatus.WAITLISTED,
                    ).forEach { st ->
                        val chipEnabled = !(isAtCapacity && st == RegistrationStatus.CONFIRMED)
                        FilterChip(
                            selected = initialStatus == st,
                            onClick = { if (chipEnabled) initialStatus = st },
                            enabled = chipEnabled,
                            label = {
                                Text(
                                    if (!chipEnabled) "${st.label} (Full)" else st.label,
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_team_status_${st.name.lowercase()}"),
                        )
                    }
                }

                Button(
                    onClick = {
                        val slot = selectedSlot
                        if (slot != null && duplicateError == null) {
                            val advAmt = advanceInput.toIntOrNull() ?: 0
                            onSave(
                                slot,
                                slot.name,
                                captainName.trim(),
                                captainMobile.trim(),
                                initialStatus,
                                saveToLibrary,
                                advAmt,
                                advanceMethod,
                                advanceNote,
                            )
                        }
                    },
                    enabled = selectedSlot != null && duplicateError == null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("save_team_to_tournament_button"),
                ) {
                    Text("Save team to tournament")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamDetailModalSheet(
    overview: TournamentOverview,
    reg: TournamentRegistration,
    breakdown: TeamFinanceBreakdown?,
    teamTransactions: List<TournamentTransaction>,
    initialDayNumber: Int = 1,
    totalDays: Int = 1,
    onDismiss: () -> Unit,
    onCallCaptain: (String) -> Unit,
    onSendReminder: (String) -> Unit,
    onQuickRecordPayment: () -> Unit,
    onSaveSquad: (List<String>) -> Unit,
    onChangeStatus: (RegistrationStatus) -> Unit,
    onSaveSquadOptions: ((List<TeamPlayerOption>) -> Unit)? = null,
    onRenamePlayer: (suspend (teamPlayerId: String, newName: String) -> Result<PlayerIdentityUpdateReport>)? = null,
    onMarkAttendance: ((dayNumber: Int, status: AttendanceStatus, note: String) -> Unit)? = null,
    onOpenResolveFixtureSlot: ((TournamentFixture, String) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val resolvedPlayers = remember(reg.id, reg.squadPlayers, reg.squadNames) { reg.resolvedSquadPlayers() }
    var draftSquadPlayers by remember(reg.id, resolvedPlayers) { mutableStateOf(resolvedPlayers) }
    var newPlayerNameInput by remember(reg.id) { mutableStateOf("") }
    var editingSquad by remember(reg.id) { mutableStateOf(false) }
    var renamingTarget by remember(reg.id) { mutableStateOf<TeamPlayerOption?>(null) }
    var renameInput by remember(reg.id) { mutableStateOf("") }
    var renameError by remember(reg.id) { mutableStateOf<String?>(null) }
    var isRenaming by remember(reg.id) { mutableStateOf(false) }

    var attendanceDay by remember(reg.id, initialDayNumber) { mutableIntStateOf(initialDayNumber) }
    val currentAttendance = FlexibleFixtureEngine.getAttendanceStatus(
        records = overview.config.attendanceRecords,
        teamRegId = reg.id,
        dayNumber = attendanceDay,
    )
    val teamFixtures = remember(overview.fixtures, reg.id, reg.teamName) {
        overview.fixtures.filter { fx ->
            fx.teamARegId == reg.id || fx.teamBRegId == reg.id ||
                fx.teamAName.equals(reg.teamName, ignoreCase = true) ||
                fx.teamBName.equals(reg.teamName, ignoreCase = true)
        }
    }
    val affectedUnstartedFixtures = remember(overview.fixtures, reg.id, reg.teamName, attendanceDay) {
        FlexibleFixtureEngine.findAffectedFixturesForTeam(
            fixtures = overview.fixtures,
            teamRegId = reg.id,
            teamName = reg.teamName,
            dayNumber = if (currentAttendance == AttendanceStatus.NOT_ARRIVED) attendanceDay else null,
        )
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(title = reg.teamName, onDismiss = onDismiss)

                Text(
                    text = "${reg.status.label} · ${listOf(reg.captainName, reg.captainMobile).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "No captain contact" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Match-day Attendance Management (Independent of registration & payment)
                if (onMarkAttendance != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_detail_attendance_section"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "MATCH-DAY ATTENDANCE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (totalDays > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        for (d in 1..totalDays) {
                                            FilterChip(
                                                selected = attendanceDay == d,
                                                onClick = { attendanceDay = d },
                                                label = { Text("D$d", style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AttendanceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = currentAttendance == st,
                                        onClick = { onMarkAttendance(attendanceDay, st, "") },
                                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("team_attendance_${st.name.lowercase()}"),
                                    )
                                }
                            }

                            if ((currentAttendance == AttendanceStatus.NOT_ARRIVED || currentAttendance == AttendanceStatus.WITHDRAWN || reg.status == RegistrationStatus.WITHDRAWN) &&
                                affectedUnstartedFixtures.isNotEmpty()
                            ) {
                                HorizontalDivider(color = semantic.cardBorder)
                                Text(
                                    text = "Affected fixture(s) (${affectedUnstartedFixtures.size}) — team profile & payments are preserved:",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.wicket,
                                )
                                affectedUnstartedFixtures.forEach { fx ->
                                    val vacantSlot = if (fx.teamARegId == reg.id || fx.teamAName.equals(reg.teamName, ignoreCase = true)) "A" else "B"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "M${fx.matchNumber}: ${fx.teamAName} vs ${fx.teamBName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (onOpenResolveFixtureSlot != null) {
                                            OutlinedButton(
                                                onClick = { onOpenResolveFixtureSlot(fx, vacantSlot) },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("team_resolve_fixture_${fx.id}"),
                                            ) {
                                                Text("Resolve slot", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Assigned Fixtures for this Team
                if (teamFixtures.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Assigned fixtures (${teamFixtures.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        teamFixtures.forEach { fx ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "M${fx.matchNumber} · ${fx.roundName} (Day ${fx.dayNumber})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = "${fx.teamAName} vs ${fx.teamBName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = fx.status.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (fx.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Financial Overview Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.subtleSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ENTRY FEE BREAKDOWN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Agreed fee", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "₹${formatInr(breakdown?.agreedFeeInr ?: reg.agreedFeeInr)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Net paid", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "₹${formatInr(breakdown?.netReceivedInr ?: 0)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Balance due", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "₹${formatInr(breakdown?.outstandingInr ?: 0)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if ((breakdown?.outstandingInr ?: 0) > 0) semantic.wicket else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onQuickRecordPayment,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("team_detail_record_payment"),
                    ) {
                        Text("Record payment")
                    }
                    if (reg.captainMobile.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onCallCaptain(reg.captainMobile) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_detail_call"),
                        ) {
                            Icon(CricHubIcons.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call")
                        }
                        OutlinedButton(
                            onClick = { onSendReminder(reg.captainMobile) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_detail_whatsapp"),
                        ) {
                            Icon(CricHubIcons.MessageCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp")
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                // Transaction / Ledger History for this Team
                Text(
                    text = "Payment history (${teamTransactions.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                if (teamTransactions.isEmpty()) {
                    Text(
                        text = "No payment records yet for this team.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    teamTransactions.sortedByDescending { it.timestampMillis }.forEach { tx ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${tx.kind.label} · ${tx.method.label}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = dateFormat.format(Date(tx.timestampMillis)) + if (tx.referenceNote.isNotBlank()) " · ${tx.referenceNote}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = if (tx.kind == TransactionKind.REFUND) "-₹${formatInr(tx.amountInr)}" else "₹${formatInr(tx.amountInr)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (tx.kind == TransactionKind.REFUND) semantic.wicket else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                // Squad Management
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Playing squad (${resolvedPlayers.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    TextButton(
                        onClick = {
                            if (editingSquad) {
                                draftSquadPlayers = resolvedPlayers
                                newPlayerNameInput = ""
                            }
                            editingSquad = !editingSquad
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tournament_edit_squad_toggle"),
                    ) {
                        Text(if (editingSquad) "Cancel" else "Manage roster")
                    }
                }
                if (editingSquad) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        draftSquadPlayers.forEachIndexed { idx, player ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.subtleSurface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${player.name}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (!player.permanentPlayerId.isNullOrBlank()) "Linked CricHub ID" else "Squad ID preserved",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                renamingTarget = player
                                                renameInput = player.name
                                                renameError = null
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("tournament_draft_player_edit_${player.id}"),
                                        ) {
                                            Icon(
                                                imageVector = CricHubIcons.Edit,
                                                contentDescription = "Edit ${player.name}",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                draftSquadPlayers = draftSquadPlayers.filterNot { it.id == player.id }
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("tournament_draft_player_remove_${player.id}"),
                                        ) {
                                            Icon(
                                                imageVector = CricHubIcons.Trash,
                                                contentDescription = "Remove ${player.name}",
                                                tint = semantic.wicket,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CricHubOutlinedTextField(
                                value = newPlayerNameInput,
                                onValueChange = { newPlayerNameInput = it },
                                label = { Text("Add player name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tournament_add_squad_player_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    val clean = newPlayerNameInput.trim()
                                    if (clean.isNotBlank()) {
                                        val newOpt = TeamPlayerOption(
                                            id = "treg_${reg.id}_p_${UUID.randomUUID().toString().take(8)}",
                                            name = clean,
                                            role = "ALL_ROUNDER",
                                            permanentPlayerId = null,
                                        )
                                        draftSquadPlayers = draftSquadPlayers + newOpt
                                        newPlayerNameInput = ""
                                    }
                                },
                                enabled = newPlayerNameInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tournament_add_squad_player_button"),
                            ) {
                                Icon(CricHubIcons.UserPlus, contentDescription = "Add player", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val pendingClean = newPlayerNameInput.trim()
                            val finalPlayers = if (pendingClean.isNotBlank()) {
                                draftSquadPlayers + TeamPlayerOption(
                                    id = "treg_${reg.id}_p_${UUID.randomUUID().toString().take(8)}",
                                    name = pendingClean,
                                    role = "ALL_ROUNDER",
                                    permanentPlayerId = null,
                                )
                            } else {
                                draftSquadPlayers
                            }
                            if (onSaveSquadOptions != null) {
                                onSaveSquadOptions(finalPlayers)
                            } else {
                                onSaveSquad(finalPlayers.map { it.name })
                            }
                            newPlayerNameInput = ""
                            editingSquad = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("tournament_save_squad_button"),
                    ) {
                        Text("Save squad")
                    }
                } else if (resolvedPlayers.isEmpty()) {
                    Text(
                        text = "No squad players listed yet. Squad can also be selected on match day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        resolvedPlayers.forEachIndexed { idx, player ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${player.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!player.permanentPlayerId.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = semantic.mintTint,
                                        ) {
                                            Text(
                                                text = "Linked ID",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (onRenamePlayer != null) {
                                    IconButton(
                                        onClick = {
                                            renamingTarget = player
                                            renameInput = player.name
                                            renameError = null
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("tournament_player_edit_${player.id}"),
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.Edit,
                                            contentDescription = "Edit ${player.name} name",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                // Status Management
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (reg.status != RegistrationStatus.WAITLISTED) {
                        OutlinedButton(
                            onClick = { onChangeStatus(RegistrationStatus.WAITLISTED) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Move to waitlist")
                        }
                    } else {
                        Button(
                            onClick = { onChangeStatus(RegistrationStatus.CONFIRMED) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Promote to Confirmed")
                        }
                    }
                    if (reg.status != RegistrationStatus.WITHDRAWN) {
                        TextButton(
                            onClick = { onChangeStatus(RegistrationStatus.WITHDRAWN) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Withdraw team", color = semantic.wicket)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val activeRenameTarget = renamingTarget
    if (activeRenameTarget != null) {
        AlertDialog(
            onDismissRequest = { if (!isRenaming) renamingTarget = null },
            title = { Text("Edit player name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (!activeRenameTarget.permanentPlayerId.isNullOrBlank()) {
                            "This player is linked to a permanent CricHub profile. Updating their name will synchronize linked matches, teams, and tournaments."
                        } else {
                            "Correcting this player's name preserves their player ID and scoring history."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CricHubOutlinedTextField(
                        value = renameInput,
                        onValueChange = {
                            renameInput = it
                            renameError = null
                        },
                        label = { Text("Player name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tournament_rename_player_input"),
                    )
                    if (!renameError.isNullOrBlank()) {
                        Text(
                            text = renameError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.wicket,
                            modifier = Modifier.testTag("tournament_rename_player_error"),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRenaming && renameInput.isNotBlank(),
                    onClick = {
                        val clean = renameInput.trim()
                        if (clean.isBlank()) {
                            renameError = "Player name cannot be blank."
                            return@Button
                        }
                        if (editingSquad && onRenamePlayer == null) {
                            draftSquadPlayers = draftSquadPlayers.map { opt ->
                                if (opt.id == activeRenameTarget.id) opt.copy(name = clean) else opt
                            }
                            renamingTarget = null
                            return@Button
                        }
                        val cb = onRenamePlayer
                        if (cb == null) {
                            draftSquadPlayers = draftSquadPlayers.map { opt ->
                                if (opt.id == activeRenameTarget.id) opt.copy(name = clean) else opt
                            }
                            renamingTarget = null
                        } else {
                            isRenaming = true
                            scope.launch {
                                val res = cb(activeRenameTarget.id, clean)
                                isRenaming = false
                                res.fold(
                                    onSuccess = { report ->
                                        draftSquadPlayers = draftSquadPlayers.map { opt ->
                                            if (opt.id == activeRenameTarget.id) opt.copy(name = report.newDisplayName) else opt
                                        }
                                        renamingTarget = null
                                    },
                                    onFailure = { err ->
                                        renameError = err.message ?: "Unable to rename player."
                                    },
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tournament_rename_player_save"),
                ) {
                    Text(if (isRenaming) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isRenaming,
                    onClick = { renamingTarget = null },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Cancel")
                }
            },
            modifier = Modifier.testTag("tournament_rename_player_dialog"),
        )
    }
}
