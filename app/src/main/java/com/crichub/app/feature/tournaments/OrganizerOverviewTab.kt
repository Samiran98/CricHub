package com.crichub.app.feature.tournaments

import android.widget.Toast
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
internal fun OrganizerOverviewTabContent(
    overview: TournamentOverview,
    confirmedCount: Int,
    pendingCount: Int,
    justPublishedBannerVisible: Boolean,
    onDismissJustPublished: () -> Unit,
    onPublishDraft: suspend () -> Unit,
    onGoToTab: (OrganizerWorkspaceTab) -> Unit,
    onOpenMoreDestination: (OrganizerMoreDestination) -> Unit,
    onQuickRecordPayment: () -> Unit,
    onOpenPosterStudio: () -> Unit,
    onStartOrResumeFixtureSetup: suspend (TournamentFixture) -> Unit,
    onOpenLiveScoring: (String) -> Unit,
    userRole: TournamentRole = TournamentRole.OWNER,
    linkedMatches: List<MatchOverview> = emptyList(),
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onUpdateBanner: (suspend (String?) -> Unit)? = null,
    onUpdateExpectedTeamsCount: (suspend (Int) -> Result<Unit>)? = null,
) {
    val canManageFinancesAndTeams = userRole == TournamentRole.OWNER || userRole == TournamentRole.CO_ORGANIZER
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val summary = overview.financialSummary
    val matchById = remember(linkedMatches) { linkedMatches.associateBy { it.entity.id } }

    val completedFixtures = remember(overview.fixtures) { overview.fixtures.count { it.isCompleted } }
    val conflicts = remember(overview.fixtures) { TournamentEngine.detectScheduleConflicts(overview.fixtures) }
    val unassignedFixturesCount = remember(overview.fixtures) {
        overview.fixtures.count { fx ->
            !fx.isCompleted && !fx.isTerminalStatus &&
                (TournamentFixture.isSlotPlaceholderName(fx.teamAName) || TournamentFixture.isSlotPlaceholderName(fx.teamBName))
        }
    }

    val liveFixture = remember(overview.fixtures, matchById) {
        overview.fixtures.firstOrNull { fx ->
            val lm = fx.linkedMatchId?.let { matchById[it] }
            !fx.isCompleted && !fx.isTerminalStatus && lm != null && lm.entity.setupCompleted
        }
    }
    val setupInProgressFixture = remember(overview.fixtures, matchById) {
        overview.fixtures.firstOrNull { fx ->
            val lm = fx.linkedMatchId?.let { matchById[it] }
            !fx.isCompleted && !fx.isTerminalStatus &&
                (fx.status == FixtureStatus.SETUP_IN_PROGRESS || (lm != null && !lm.entity.setupCompleted))
        }
    }
    val nextReadyFixture = remember(overview.fixtures) {
        overview.fixtures.firstOrNull { fx ->
            !fx.isCompleted && !fx.isTerminalStatus && fx.linkedMatchId.isNullOrBlank() &&
                !TournamentFixture.isSlotPlaceholderName(fx.teamAName) &&
                !TournamentFixture.isSlotPlaceholderName(fx.teamBName)
        }
    }
    val unsyncedMatchesCount = remember(linkedMatches) {
        linkedMatches.count {
            it.entity.syncState == LocalSyncState.PENDING_SYNC.name || it.entity.syncState == LocalSyncState.FAILED.name
        }
    }

    // Determine current tournament day
    val totalDays = remember(overview.config, overview.fixtures) {
        maxOf(
            overview.config.fixtureConfig.daysCount,
            overview.config.scheduleConfig.days.size,
            overview.fixtures.maxOfOrNull { it.dayNumber } ?: 1,
            1,
        )
    }
    val currentDayNumber = remember(overview.fixtures, totalDays) {
        val nextActiveDay = overview.fixtures
            .firstOrNull { !it.isCompleted && !it.isTerminalStatus }
            ?.dayNumber
        (nextActiveDay ?: 1).coerceIn(1, totalDays)
    }

    // Match-day attendance tracking stats
    val dayAttendanceRecords = remember(overview.config.attendanceRecords, currentDayNumber) {
        overview.config.attendanceRecords.filter { it.dayNumber == currentDayNumber }
    }
    val attendanceTracked = dayAttendanceRecords.isNotEmpty()
    val presentTodayCount = remember(dayAttendanceRecords) {
        dayAttendanceRecords.count { it.status == AttendanceStatus.PRESENT }
    }
    val unavailableTeamsWithAffectedFixtures = remember(
        overview.registrations,
        overview.config.attendanceRecords,
        overview.fixtures,
        currentDayNumber,
    ) {
        overview.registrations.mapNotNull { reg ->
            val att = FlexibleFixtureEngine.getAttendanceStatus(overview.config.attendanceRecords, reg.id, currentDayNumber)
            if (att == AttendanceStatus.NOT_ARRIVED || att == AttendanceStatus.WITHDRAWN) {
                val affected = FlexibleFixtureEngine.findAffectedFixturesForTeam(
                    fixtures = overview.fixtures,
                    teamRegId = reg.id,
                    teamName = reg.teamName,
                    dayNumber = currentDayNumber,
                )
                if (affected.isNotEmpty()) reg to affected.size else null
            } else null
        }
    }

    var isPublishingDraft by remember { mutableStateOf(false) }
    var showEditExpectedDialog by remember { mutableStateOf(false) }
    var expectedTeamsInput by remember(overview.config.maxTeams) { mutableStateOf(overview.config.maxTeams.toString()) }

    val maxTeams = overview.config.maxTeams
    val isDraft = overview.entity.isDraft || overview.status == TournamentStatus.DRAFT

    fun shareTournament() {
        val playingFormatName = playingFormatDisplayName(context, overview.playingConditions)
        val msg = """
            Tournament: ${overview.entity.name} ($playingFormatName)
            Dates: ${listOf(overview.entity.startDateLabel, overview.config.endDateLabel).filter { it.isNotBlank() }.joinToString(" - ")}
            Venue: ${overview.entity.venue.ifBlank { overview.entity.cityRegion }}
            Format: ${overview.format.label} · ${overview.entity.oversPerMatch} overs
            Entry Fee: ₹${formatInr(overview.entity.entryFeeInr)} / team
        """.trimIndent()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    fun publishDraftAction() {
        if (!isPublishingDraft) {
            isPublishingDraft = true
            scope.launch {
                onPublishDraft()
                isPublishingDraft = false
                Toast.makeText(context, "Tournament published", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Compact Cricbuzz-style Tournament Info Section
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_tournament_summary_card"),
        ) {
            Column {
                // Subtle green-tinted status strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(semantic.mintTint)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val statusDotColor = when {
                            isDraft -> semantic.gold
                            overview.status == TournamentStatus.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> semantic.live
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDotColor),
                        )
                        Text(
                            text = if (isDraft) "Draft · Private" else overview.status.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (totalDays > 1 || overview.fixtures.isNotEmpty()) {
                            Text(
                                text = "· Day $currentDayNumber of $totalDays",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PlayingFormatBadge(
                        conditions = overview.playingConditions,
                        onDarkSurface = false,
                        showIfUnspecified = true,
                        compact = true,
                    )
                }

                HorizontalDivider(color = semantic.cardBorder)

                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = overview.entity.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { shareTournament() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("overview_hero_share_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Share,
                                contentDescription = "Share tournament",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    val dateText = listOf(
                        overview.entity.startDateLabel.takeIf { it.isNotBlank() },
                        overview.config.endDateLabel.takeIf { it.isNotBlank() && it != overview.entity.startDateLabel },
                    ).filterNotNull().joinToString(" – ")
                    val groundText = overview.entity.venue.ifBlank { overview.entity.cityRegion }
                    val locationAndDate = listOfNotNull(
                        groundText.takeIf { it.isNotBlank() },
                        dateText.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (locationAndDate.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Calendar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = locationAndDate,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    val ballLabel = if (overview.ballType.displayName.contains("ball", ignoreCase = true)) {
                        overview.ballType.displayName
                    } else {
                        "${overview.ballType.displayName} ball"
                    }
                    val condSummary = playingFormatConditionsSummary(context, overview.playingConditions)
                    val structureLabel = overview.config.fixtureConfig.template.label.takeIf {
                        overview.fixtures.isNotEmpty()
                    } ?: overview.format.label
                    Text(
                        text = listOfNotNull(
                            structureLabel,
                            "${overview.entity.oversPerMatch} overs",
                            ballLabel,
                            condSummary.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Just published banner
        if (justPublishedBannerVisible) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.mintTint,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tournament is now live",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Share the invite or open Poster Studio to announce.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onOpenPosterStudio,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("overview_just_published_generate_poster_button"),
                        ) { Text("Poster") }
                        TextButton(
                            onClick = onDismissJustPublished,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Dismiss") }
                    }
                }
            }
        }

        // 2. Prominent Single Contextual Action Section (State-driven, zero duplication)
        OverviewContextualStateSection(
            overview = overview,
            isDraft = isDraft,
            isPublishingDraft = isPublishingDraft,
            canManage = canManageFinancesAndTeams,
            confirmedCount = confirmedCount,
            liveFixture = liveFixture,
            setupInProgressFixture = setupInProgressFixture,
            nextReadyFixture = nextReadyFixture,
            unassignedFixturesCount = unassignedFixturesCount,
            onPublishDraft = { publishDraftAction() },
            onGoToFixtures = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
            onGoToTeams = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
            onOpenAwards = { onOpenMoreDestination(OrganizerMoreDestination.AWARDS) },
            onStartOrResumeFixtureSetup = { fx ->
                scope.launch {
                    runCatching { onStartOrResumeFixtureSetup(fx) }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Unable to open match setup", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenLiveScoring = onOpenLiveScoring,
        )

        // 3. Compact Statistics Strip / Grid
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_stats_section"),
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
                        text = "TOURNAMENT SNAPSHOT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (canManageFinancesAndTeams && onUpdateExpectedTeamsCount != null) {
                        Text(
                            text = "Edit slots",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    expectedTeamsInput = maxTeams.toString()
                                    showEditExpectedDialog = true
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("overview_edit_expected_teams"),
                        )
                    }
                }
                HorizontalDivider(color = semantic.cardBorder)

                Row(modifier = Modifier.fillMaxWidth()) {
                    OverviewCompactStatCell(
                        label = "Teams confirmed",
                        value = "$confirmedCount / $maxTeams",
                        subtitle = if (attendanceTracked) "$presentTodayCount present today" else "Expected $maxTeams slots",
                        onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_kpi_teams"),
                    )
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .height(64.dp)
                            .background(semantic.cardBorder),
                    )
                    OverviewCompactStatCell(
                        label = "Fixtures played",
                        value = if (overview.fixtures.isEmpty()) "0" else "$completedFixtures / ${overview.fixtures.size}",
                        subtitle = when {
                            overview.fixtures.isEmpty() -> "Tap to configure"
                            unassignedFixturesCount > 0 -> "$unassignedFixturesCount unassigned"
                            else -> overview.config.fixtureConfig.template.label
                        },
                        onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_kpi_matches"),
                    )
                }

                if (attendanceTracked || pendingCount > 0) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (attendanceTracked) {
                            OverviewCompactStatCell(
                                label = "Teams present (Day $currentDayNumber)",
                                value = "$presentTodayCount / ${dayAttendanceRecords.size}",
                                subtitle = "Tap to update attendance",
                                onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_kpi_attendance"),
                            )
                        }
                        if (attendanceTracked && pendingCount > 0) {
                            Spacer(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(60.dp)
                                    .background(semantic.cardBorder),
                            )
                        }
                        if (pendingCount > 0) {
                            OverviewCompactStatCell(
                                label = "Pending requests",
                                value = "$pendingCount",
                                subtitle = "Tap to approve or waitlist",
                                onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_kpi_requests"),
                            )
                        }
                    }
                }
            }
        }

        // 4. Compact Financial Summary (Owner / Co-organizer only — clearly distinguishing cash vs projected)
        if (canManageFinancesAndTeams) {
            val isDeficit = summary.projectedSurplusDeficitInr < 0
            Surface(
                onClick = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("overview_financial_insight"),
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
                            text = "FINANCE SNAPSHOT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Open ledger →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)

                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            FinanceMiniMetric(
                                label = "Fees collected",
                                value = "₹${formatInr(summary.totalCollectedInr)}",
                                valueColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_kpi_collected"),
                            )
                            FinanceMiniMetric(
                                label = "Outstanding dues",
                                value = "₹${formatInr(summary.outstandingEntryFeesInr)}",
                                valueColor = if (summary.outstandingEntryFeesInr > 0) semantic.wicket else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            FinanceMiniMetric(
                                label = "Money in hand",
                                value = "₹${formatInr(summary.availableCashBalanceInr)}",
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_kpi_balance"),
                            )
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = if (isDeficit) "Projected deficit" else "Projected surplus",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDeficit) semantic.gold else MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Projection only (based on pending fees & planned items, not guaranteed cash).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isDeficit) "-₹${formatInr(-summary.projectedSurplusDeficitInr)}" else "+₹${formatInr(summary.projectedSurplusDeficitInr)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (isDeficit) semantic.gold else MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (summary.securityDepositsHeldInr > 0) {
                            Text(
                                text = "Refundable security deposits held separately: ₹${formatInr(summary.securityDepositsHeldInr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 5. Contextual Alerts (only render actionable real issues)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (unavailableTeamsWithAffectedFixtures.isNotEmpty()) {
                val names = unavailableTeamsWithAffectedFixtures.joinToString(", ") { it.first.teamName }
                val totalFx = unavailableTeamsWithAffectedFixtures.sumOf { it.second }
                OverviewAlertRow(
                    title = "Missing / unavailable teams on Day $currentDayNumber",
                    subtitle = "$names affecting $totalFx fixture slot(s). Replace, bye, or use Second Chance.",
                    isCritical = true,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                    modifier = Modifier.testTag("overview_missing_teams_alert"),
                )
            }

            if (unassignedFixturesCount > 0 && overview.fixtures.isNotEmpty()) {
                OverviewAlertRow(
                    title = "$unassignedFixturesCount fixture slot(s) need team assignment",
                    subtitle = "Tap Fixtures to assign registered teams or auto-populate open slots.",
                    isCritical = false,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                    modifier = Modifier.testTag("overview_unassigned_fixtures_alert"),
                )
            }

            if (conflicts.isNotEmpty()) {
                OverviewAlertRow(
                    title = "${conflicts.size} schedule overlap(s) detected",
                    subtitle = conflicts.first().reason,
                    isCritical = true,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                    modifier = Modifier.testTag("overview_schedule_conflicts_alert"),
                )
            }

            if (canManageFinancesAndTeams && pendingCount > 0) {
                OverviewAlertRow(
                    title = "$pendingCount pending registration request(s)",
                    subtitle = "Review and approve or waitlist incoming teams.",
                    isCritical = false,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                    modifier = Modifier.testTag("overview_pending_requests_alert"),
                )
            }

            if (canManageFinancesAndTeams && summary.outstandingEntryFeesInr > 0) {
                OverviewAlertRow(
                    title = "₹${formatInr(summary.outstandingEntryFeesInr)} entry fees outstanding",
                    subtitle = "Collect remaining dues or send payment reminders.",
                    isCritical = false,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
                    modifier = Modifier.testTag("overview_ongoing_dues_alert"),
                )
            }

            if (unsyncedMatchesCount > 0 || overview.entity.syncState == LocalSyncState.FAILED.name) {
                OverviewAlertRow(
                    title = if (unsyncedMatchesCount > 0) "$unsyncedMatchesCount match(es) pending cloud sync" else "Tournament sync retry pending",
                    subtitle = "Updates will upload automatically when connected.",
                    isCritical = false,
                    onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                    modifier = Modifier.testTag("overview_sync_alert"),
                )
            }
        }
    }

    if (showEditExpectedDialog && onUpdateExpectedTeamsCount != null) {
        val parsed = expectedTeamsInput.toIntOrNull()
        val isValid = parsed != null && parsed in 2..64
        AlertDialog(
            onDismissRequest = { showEditExpectedDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Expected team slots", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Adjusting expected slots updates target bracket/capacity without deleting existing registrations, payments, or completed matches.",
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
                            .testTag("overview_expected_teams_input"),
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
                                    showEditExpectedDialog = false
                                    Toast.makeText(context, "Expected teams updated to $value", Toast.LENGTH_SHORT).show()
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
                TextButton(onClick = { showEditExpectedDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun OverviewContextualStateSection(
    overview: TournamentOverview,
    isDraft: Boolean,
    isPublishingDraft: Boolean,
    canManage: Boolean,
    confirmedCount: Int,
    liveFixture: TournamentFixture?,
    setupInProgressFixture: TournamentFixture?,
    nextReadyFixture: TournamentFixture?,
    unassignedFixturesCount: Int,
    onPublishDraft: () -> Unit,
    onGoToFixtures: () -> Unit,
    onGoToTeams: () -> Unit,
    onOpenAwards: () -> Unit,
    onStartOrResumeFixtureSetup: (TournamentFixture) -> Unit,
    onOpenLiveScoring: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overview_contextual_action_section"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                overview.status == TournamentStatus.COMPLETED -> {
                    Column(
                        modifier = Modifier.testTag("overview_completed_summary_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TOURNAMENT COMPLETED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                                    color = semantic.gold,
                                )
                                Text(
                                    text = overview.config.awards.championTeam ?: "Champions not set",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Runner-up: ${overview.config.awards.runnerUpTeam ?: "TBD"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = CricHubIcons.Trophy,
                                contentDescription = "Champion trophy",
                                tint = semantic.gold,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Button(
                            onClick = onOpenAwards,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("overview_hero_primary_button"),
                        ) {
                            Text("View results & champion", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                liveFixture != null -> {
                    Text(
                        text = "LIVE MATCH IN PROGRESS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = semantic.liveDot,
                    )
                    Text(
                        text = "M${liveFixture.matchNumber}: ${liveFixture.teamAName} vs ${liveFixture.teamBName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Button(
                        onClick = { liveFixture.linkedMatchId?.let(onOpenLiveScoring) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.liveDot),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_hero_primary_button"),
                    ) {
                        Text("Resume scoring (M${liveFixture.matchNumber})", fontWeight = FontWeight.Bold)
                    }
                }

                setupInProgressFixture != null -> {
                    Text(
                        text = "SETUP IN PROGRESS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = semantic.gold,
                    )
                    Text(
                        text = "M${setupInProgressFixture.matchNumber}: ${setupInProgressFixture.teamAName} vs ${setupInProgressFixture.teamBName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Button(
                        onClick = { onStartOrResumeFixtureSetup(setupInProgressFixture) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_hero_primary_button"),
                    ) {
                        Text("Continue setup (M${setupInProgressFixture.matchNumber})", fontWeight = FontWeight.Bold)
                    }
                }

                nextReadyFixture != null -> {
                    Text(
                        text = "READY TO START · M${nextReadyFixture.matchNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${nextReadyFixture.teamAName} vs ${nextReadyFixture.teamBName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = listOfNotNull(
                            nextReadyFixture.roundName,
                            nextReadyFixture.dateLabel.takeIf { it.isNotBlank() },
                            nextReadyFixture.timeSlotLabel.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onStartOrResumeFixtureSetup(nextReadyFixture) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_start_next_match"),
                    ) {
                        Text("Start match", fontWeight = FontWeight.Bold)
                    }
                }

                overview.fixtures.isEmpty() -> {
                    Text(
                        text = if (isDraft) "DRAFT SETUP" else "NEXT STEP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (confirmedCount == 0) {
                            "Create fixtures or brackets now — teams can be assigned anytime before a match."
                        } else {
                            "$confirmedCount teams ready. Configure your fixture schedule or bracket."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onGoToFixtures,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("overview_hero_primary_button"),
                        ) {
                            Text("Create fixtures", fontWeight = FontWeight.Bold)
                        }
                        if (isDraft && canManage) {
                            OutlinedButton(
                                onClick = onPublishDraft,
                                enabled = !isPublishingDraft,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_publish_draft_button"),
                            ) {
                                Text(if (isPublishingDraft) "Publishing..." else "Publish")
                            }
                        } else if (canManage && confirmedCount == 0) {
                            OutlinedButton(
                                onClick = onGoToTeams,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_hero_add_team_button"),
                            ) {
                                Text("Add team")
                            }
                        }
                    }
                }

                unassignedFixturesCount > 0 -> {
                    Text(
                        text = "FIXTURES GENERATED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "$unassignedFixturesCount match(es) have open team slots waiting for assignment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onGoToFixtures,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_hero_primary_button"),
                    ) {
                        Text("Assign teams", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Text(
                        text = "FIXTURES & RESULTS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Button(
                        onClick = onGoToFixtures,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_hero_primary_button"),
                    ) {
                        Text("Open fixtures", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewCompactStatCell(
    label: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FinanceMiniMetric(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun OverviewAlertRow(
    title: String,
    subtitle: String,
    isCritical: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val accent = if (isCritical) semantic.wicket else semantic.gold
    val bg = if (isCritical) semantic.wicketBg else semantic.gold.copy(alpha = 0.08f)
    val border = if (isCritical) semantic.wicketBorder else semantic.gold.copy(alpha = 0.32f)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = CricHubIcons.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
