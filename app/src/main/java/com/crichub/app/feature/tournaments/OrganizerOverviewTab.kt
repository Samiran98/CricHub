package com.crichub.app.feature.tournaments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.DefaultBannerPresetPicker
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.playingFormatConditionsSummary
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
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
    onStartFixtureMatch: suspend (String) -> String,
    onOpenLiveScoring: (String) -> Unit,
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onUpdateBanner: (suspend (String?) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val summary = overview.financialSummary
    val completedFixtures = remember(overview.fixtures) { overview.fixtures.count { it.isCompleted } }
    val conflicts = remember(overview.fixtures) { TournamentEngine.detectScheduleConflicts(overview.fixtures) }
    val nextFixture = remember(overview.fixtures) {
        overview.fixtures.firstOrNull { !it.isCompleted && it.isTeamsResolved }
    }
    var isPublishingDraft by remember { mutableStateOf(false) }

    val maxTeams = overview.config.maxTeams
    val slotsRemaining = (maxTeams - confirmedCount).coerceAtLeast(0)
    val capacityFraction = if (maxTeams > 0) (confirmedCount.toFloat() / maxTeams).coerceIn(0f, 1f) else 0f
    val joinCode = remember(overview.entity.id) { overview.entity.id.take(6).uppercase() }
    val isDraft = overview.entity.isDraft || overview.status == TournamentStatus.DRAFT

    fun copyJoinCode() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Tournament Code", joinCode))
            Toast.makeText(context, "Join code $joinCode copied", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareTournament() {
        val playingFormatName = playingFormatDisplayName(context, overview.playingConditions)
        val msg = """
            🏏 Tournament Invite: ${overview.entity.name}
            Playing Format: $playingFormatName
            Dates: ${overview.entity.startDateLabel} · Venue: ${overview.entity.venue}
            Schedule: ${overview.format.label} · ${overview.entity.oversPerMatch} overs
            Entry Fee: ₹${formatInr(overview.entity.entryFeeInr)} / team
            
            Join using code $joinCode in CricHub!
        """.trimIndent()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    fun publishDraftAction() {
        if (!isPublishingDraft) {
            isPublishingDraft = true
            scope.launch {
                onPublishDraft()
                isPublishingDraft = false
                Toast.makeText(context, "Tournament published!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Forest Emerald Hero Tournament Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = semantic.scoreboardBg,
            border = BorderStroke(1.dp, semantic.scoreboardDeep),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_tournament_summary_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            val statusDotColor = when {
                                isDraft -> semantic.gold
                                overview.status == TournamentStatus.COMPLETED -> semantic.scoreboardMuted
                                else -> semantic.limeAccent
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor),
                            )
                            Text(
                                text = if (isDraft) "Draft · Private" else overview.status.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = semantic.scoreboardText.copy(alpha = 0.9f),
                            )
                        }

                        IconButton(
                            onClick = { shareTournament() },
                            modifier = Modifier
                                .size(36.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("overview_hero_share_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Share,
                                contentDescription = "Share tournament",
                                tint = semantic.scoreboardText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PlayingFormatBadge(
                        conditions = overview.playingConditions,
                        onDarkSurface = true,
                        showIfUnspecified = true,
                        compact = false,
                    )
                    Text(
                        text = overview.entity.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = semantic.scoreboardText,
                    )
                    val venueDateStr = listOfNotNull(
                        overview.entity.startDateLabel.takeIf { it.isNotBlank() },
                        overview.entity.venue.ifBlank { overview.entity.cityRegion }.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (venueDateStr.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Calendar,
                                contentDescription = null,
                                tint = semantic.scoreboardMuted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = venueDateStr,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.scoreboardMuted,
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
                    Text(
                        text = listOfNotNull(
                            overview.format.label,
                            "${overview.entity.oversPerMatch} overs",
                            ballLabel,
                            condSummary.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.scoreboardMuted,
                    )
                }

                HorizontalDivider(color = semantic.scoreboardText.copy(alpha = 0.14f))

                // Confirmation progress & primary hero CTA
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$confirmedCount / $maxTeams",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = semantic.scoreboardText,
                            )
                            Text(
                                text = "Teams confirmed",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.scoreboardMuted,
                            )
                        }
                        Text(
                            text = if (slotsRemaining > 0) "$slotsRemaining slots available" else "Full capacity",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (slotsRemaining > 0) semantic.limeAccent else semantic.gold,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { capacityFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (confirmedCount >= maxTeams) semantic.gold else semantic.limeAccent,
                        trackColor = semantic.scoreboardText.copy(alpha = 0.16f),
                    )

                    Spacer(Modifier.height(2.dp))

                    when {
                        isDraft -> {
                            Button(
                                onClick = { publishDraftAction() },
                                enabled = !isPublishingDraft,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.scoreboardText,
                                    contentColor = semantic.scoreboardBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_publish_draft_button"),
                            ) {
                                Text(
                                    text = if (isPublishingDraft) "Publishing..." else "Publish tournament",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }

                        overview.status == TournamentStatus.ONGOING -> {
                            Button(
                                onClick = {
                                    if (nextFixture != null) {
                                        val existingId = nextFixture.linkedMatchId
                                        if (!existingId.isNullOrBlank()) {
                                            onOpenLiveScoring(existingId)
                                        } else {
                                            scope.launch {
                                                runCatching { onStartFixtureMatch(nextFixture.id) }
                                                    .onSuccess { onOpenLiveScoring(it) }
                                                    .onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "Could not start match",
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                    }
                                            }
                                        }
                                    } else {
                                        onGoToTab(OrganizerWorkspaceTab.MATCHES)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.scoreboardText,
                                    contentColor = semantic.scoreboardBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_hero_primary_button"),
                            ) {
                                Text(
                                    text = when {
                                        nextFixture != null && !nextFixture.linkedMatchId.isNullOrBlank() ->
                                            "Resume M${nextFixture.matchNumber} scoring"
                                        nextFixture != null ->
                                            "Start M${nextFixture.matchNumber}: ${nextFixture.teamAName} vs ${nextFixture.teamBName}"
                                        else -> "Manage matches"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        overview.status == TournamentStatus.COMPLETED -> {
                            Button(
                                onClick = { onOpenMoreDestination(OrganizerMoreDestination.AWARDS) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.scoreboardText,
                                    contentColor = semantic.scoreboardBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_hero_primary_button"),
                            ) {
                                Text(
                                    text = "View awards & results",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }

                        else -> {
                            Button(
                                onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.scoreboardText,
                                    contentColor = semantic.scoreboardBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("overview_hero_add_team_button"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Plus,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Add team",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1b. Tournament Cover Banner Card
        if (onUpdateBanner != null) {
            var isUploadingCover by remember { mutableStateOf(false) }
            val photoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia(),
            ) { uri: Uri? ->
                if (uri != null && cloudinaryMedia != null && !isUploadingCover) {
                    scope.launch {
                        isUploadingCover = true
                        try {
                            when (val res = cloudinaryMedia.uploadImageOrFallback(uri, folder = "crichub/tournaments")) {
                                is MediaUploadResult.CloudUploaded -> onUpdateBanner(res.secureUrl)
                                is MediaUploadResult.LocalFallback -> onUpdateBanner(res.localUriString)
                            }
                        } finally {
                            isUploadingCover = false
                        }
                    }
                }
            }

            CricHubCard(modifier = Modifier.fillMaxWidth().testTag("overview_banner_card")) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tournament cover",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!overview.entity.bannerUrl.isNullOrBlank() && !MediaUrlResolver.isPresetBanner(overview.entity.bannerUrl)) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val defaultUri = MediaUrlResolver.defaultTournamentPresetUri(
                                                overview.category,
                                                overview.playingFormat,
                                                overview.ballType,
                                            )
                                            onUpdateBanner(defaultUri)
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(stringResource(R.string.banner_reset_default))
                                }
                            }
                            if (cloudinaryMedia != null) {
                                TextButton(
                                    onClick = {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    enabled = !isUploadingCover,
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(CricHubIcons.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isUploadingCover) "Uploading..." else "Change cover")
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        TournamentBannerImage(
                            title = overview.entity.name,
                            category = overview.category,
                            bannerUrl = overview.entity.bannerUrl,
                            playingFormat = overview.playingFormat,
                            ballType = overview.ballType,
                            posterConfig = overview.config.posterConfig,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    DefaultBannerPresetPicker(
                        selectedBannerUrl = overview.entity.bannerUrl,
                        effectiveDefaultUri = MediaUrlResolver.defaultTournamentPresetUri(
                            category = overview.category,
                            playingFormat = overview.playingFormat,
                            ballType = overview.ballType,
                        ),
                        onSelectPreset = { presetUri ->
                            scope.launch { onUpdateBanner(presetUri) }
                        },
                    )
                }
            }
        }

        // 2. 2x2 KPI Summary Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OverviewKpiTile(
                label = "Entry fees collected",
                value = "₹${formatInr(summary.totalCollectedInr)}",
                subtitle = "₹${formatInr(summary.outstandingEntryFeesInr)} confirmed dues",
                trailingIcon = CricHubIcons.Wallet,
                onClick = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_kpi_collected"),
            )
            OverviewKpiTile(
                label = "Money in hand",
                value = "₹${formatInr(summary.availableCashBalanceInr)}",
                subtitle = "View transactions",
                trailingText = "₹",
                onClick = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_kpi_balance"),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OverviewKpiTile(
                label = "Matches completed",
                value = "$completedFixtures",
                subtitle = if (overview.fixtures.isEmpty()) {
                    "Fixtures not generated"
                } else {
                    "${overview.fixtures.size} scheduled · ${overview.format.label}"
                },
                trailingIcon = CricHubIcons.Calendar,
                onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_kpi_matches"),
            )
            OverviewKpiTile(
                label = "Pending requests",
                value = "$pendingCount",
                subtitle = if (pendingCount > 0) "Tap to review" else "No requests yet",
                trailingIcon = CricHubIcons.Teams,
                onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_kpi_requests"),
            )
        }

        // 3. Budget / Financial Insight Alert Banner
        val isDeficit = summary.projectedSurplusDeficitInr < 0
        val insightBg = if (isDeficit) semantic.gold.copy(alpha = 0.10f) else semantic.mintTint
        val insightBorder = if (isDeficit) semantic.gold.copy(alpha = 0.28f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        val insightAccent = if (isDeficit) semantic.gold else MaterialTheme.colorScheme.primary

        Surface(
            onClick = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
            shape = RoundedCornerShape(14.dp),
            color = insightBg,
            border = BorderStroke(1.dp, insightBorder),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("overview_financial_insight"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isDeficit) CricHubIcons.Warning else CricHubIcons.Info,
                        contentDescription = null,
                        tint = insightAccent,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = when {
                            summary.projectedSurplusDeficitInr < 0 ->
                                "Money still needed: ₹${formatInr(-summary.projectedSurplusDeficitInr)}"
                            summary.projectedSurplusDeficitInr > 0 ->
                                "Expected money left: ₹${formatInr(summary.projectedSurplusDeficitInr)}"
                            else -> "Break-even budget projected"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = insightAccent,
                    )
                }
                Text(
                    text = when {
                        summary.projectedSurplusDeficitInr < 0 ->
                            "Expected income may not cover planned costs."
                        summary.projectedSurplusDeficitInr > 0 ->
                            "Expected income comfortably covers prizes and planned costs."
                        else -> "Expected income matches prizes and planned costs."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = insightAccent.copy(alpha = 0.9f),
                )
                Text(
                    text = "Review budget →",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = insightAccent,
                )
            }
        }

        // 4. Contextual Lifecycle Callouts (Published banner, Pending Requests, Ongoing Match/Conflicts/Dues, Completed Summary)
        OverviewLifecycleContextualSection(
            overview = overview,
            pendingCount = pendingCount,
            conflictsCount = conflicts.size,
            firstConflictReason = conflicts.firstOrNull()?.reason,
            nextFixture = nextFixture,
            justPublishedBannerVisible = justPublishedBannerVisible,
            onDismissJustPublished = onDismissJustPublished,
            onGoToTeams = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
            onGoToMatches = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
            onGoToFinance = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
            onOpenAwards = { onOpenMoreDestination(OrganizerMoreDestination.AWARDS) },
            onOpenPosterStudio = onOpenPosterStudio,
            onStartFixtureMatch = onStartFixtureMatch,
            onOpenLiveScoring = onOpenLiveScoring,
        )

        // 5. Tournament Readiness Card (Recommended Next Step + Expandable 6 Steps)
        TournamentReadinessCard(
            overview = overview,
            confirmedCount = confirmedCount,
            completedFixtures = completedFixtures,
            onPublishDraft = { publishDraftAction() },
            onGoToTeams = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
            onGoToMatches = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
            onGoToFinance = { onGoToTab(OrganizerWorkspaceTab.FINANCE) },
            onOpenPosterStudio = onOpenPosterStudio,
        )

        // 6. Horizontal 4-Tile Quick Actions Card
        CricHubCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_quick_actions_card"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Quick actions",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverviewQuickActionTile(
                        label = "Add team",
                        icon = CricHubIcons.UserPlus,
                        onClick = { onGoToTab(OrganizerWorkspaceTab.TEAMS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_quick_add_team"),
                    )
                    OverviewQuickActionTile(
                        label = "Payment",
                        icon = CricHubIcons.Wallet,
                        onClick = onQuickRecordPayment,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_quick_record_payment"),
                    )
                    OverviewQuickActionTile(
                        label = "Fixtures",
                        icon = CricHubIcons.Calendar,
                        onClick = { onGoToTab(OrganizerWorkspaceTab.MATCHES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_quick_manage_matches"),
                    )
                    OverviewQuickActionTile(
                        label = "Invite",
                        icon = CricHubIcons.Share,
                        onClick = { shareTournament() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_quick_poster_studio"),
                    )
                }
            }
        }

        // 7. Captain Registration Code Card
        CricHubCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_captain_code_card"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "CAPTAIN REGISTRATION CODE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = joinCode,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { copyJoinCode() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("overview_copy_join_code"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Copy,
                            contentDescription = "Copy registration code",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Surface(
                        onClick = { shareTournament() },
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.mintTint,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("overview_share_invite_button"),
                    ) {
                        Text(
                            text = "Share invite",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewKpiTile(
    label: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingText: String? = null,
) {
    CricHubCard(
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(4.dp))
                if (trailingIcon != null) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                } else if (trailingText != null) {
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OverviewQuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(semantic.mintTint),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class ReadinessNextStep(
    val title: String,
    val subtitle: String,
    val ctaLabel: String,
    val icon: ImageVector,
    val onAction: () -> Unit,
)

@Composable
private fun TournamentReadinessCard(
    overview: TournamentOverview,
    confirmedCount: Int,
    completedFixtures: Int,
    onPublishDraft: () -> Unit,
    onGoToTeams: () -> Unit,
    onGoToMatches: () -> Unit,
    onGoToFinance: () -> Unit,
    onOpenPosterStudio: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors

    val isPublished = !overview.entity.isDraft && overview.status != TournamentStatus.DRAFT
    val isPromoted = overview.registrations.isNotEmpty() || overview.fixtures.isNotEmpty()
    val teamsConfirmed = confirmedCount >= 2
    val feesCollected = overview.financialSummary.totalCollectedInr > 0
    val fixturesGenerated = overview.fixtures.isNotEmpty()
    val matchDayReady = completedFixtures > 0 || overview.fixtures.any { !it.linkedMatchId.isNullOrBlank() }

    val completedSteps = listOf(
        isPublished,
        isPromoted,
        teamsConfirmed,
        feesCollected,
        fixturesGenerated,
        matchDayReady,
    ).count { it }

    var showAllSteps by remember(overview.entity.id) { mutableStateOf(false) }

    val nextStep = when {
        !isPublished -> ReadinessNextStep(
            title = "Publish your tournament",
            subtitle = "Make your tournament visible in Explore for captains.",
            ctaLabel = "Publish tournament",
            icon = CricHubIcons.Globe,
            onAction = onPublishDraft,
        )
        !isPromoted -> ReadinessNextStep(
            title = "Promote your tournament",
            subtitle = "Generate custom AI promotional posters or invite teams.",
            ctaLabel = "AI Poster Studio",
            icon = CricHubIcons.Image,
            onAction = onOpenPosterStudio,
        )
        !teamsConfirmed -> ReadinessNextStep(
            title = "Confirm participating teams",
            subtitle = "Confirm at least 2 teams to generate fixtures.",
            ctaLabel = "Manage teams",
            icon = CricHubIcons.Teams,
            onAction = onGoToTeams,
        )
        !feesCollected -> ReadinessNextStep(
            title = "Collect entry fees",
            subtitle = "Record team advances or entry fees in Finance.",
            ctaLabel = "Open finance ledger",
            icon = CricHubIcons.Wallet,
            onAction = onGoToFinance,
        )
        !fixturesGenerated -> ReadinessNextStep(
            title = "Generate match fixtures",
            subtitle = "Schedule knockout or league matches for squads.",
            ctaLabel = "Generate fixtures",
            icon = CricHubIcons.Calendar,
            onAction = onGoToMatches,
        )
        !matchDayReady -> ReadinessNextStep(
            title = "Start match day scoring",
            subtitle = "Open the first fixture and begin live scoring.",
            ctaLabel = "Go to matches",
            icon = CricHubIcons.Matches,
            onAction = onGoToMatches,
        )
        else -> ReadinessNextStep(
            title = "Tournament ready for match day",
            subtitle = "All 6 setup milestones completed.",
            ctaLabel = "Open matches",
            icon = CricHubIcons.Check,
            onAction = onGoToMatches,
        )
    }

    CricHubCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overview_setup_checklist_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Tournament readiness",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$completedSteps of 6",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { (completedSteps / 6f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (completedSteps == 6) semantic.live else MaterialTheme.colorScheme.primary,
                trackColor = semantic.subtleSurface,
            )

            Text(
                text = "RECOMMENDED NEXT STEP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(semantic.mintTint),
                ) {
                    Icon(
                        imageVector = nextStep.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = nextStep.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = nextStep.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = nextStep.onAction,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("overview_readiness_primary_cta"),
            ) {
                Text(
                    text = nextStep.ctaLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(
                    onClick = { showAllSteps = !showAllSteps },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("overview_readiness_toggle"),
                ) {
                    Text(
                        text = if (showAllSteps) "Hide setup steps" else "View all setup steps",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = CricHubIcons.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            AnimatedVisibility(visible = showAllSteps) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = semantic.cardBorder)
                    ReadinessChecklistItemRow(
                        title = "1. Publish tournament",
                        subtitle = if (isPublished) "Published and visible in Explore" else "Private draft — publish to invite teams",
                        isCompleted = isPublished,
                        actionLabel = if (!isPublished) "Publish" else null,
                        onAction = onPublishDraft,
                    )
                    ReadinessChecklistItemRow(
                        title = "2. Promote tournament",
                        subtitle = if (isPromoted) "Teams received invite" else "AI Poster Studio & team registration invites",
                        isCompleted = isPromoted,
                        actionLabel = "AI Poster",
                        onAction = onOpenPosterStudio,
                    )
                    ReadinessChecklistItemRow(
                        title = "3. Confirm teams",
                        subtitle = "$confirmedCount of ${overview.config.maxTeams} teams confirmed",
                        isCompleted = teamsConfirmed,
                        actionLabel = "Teams",
                        onAction = onGoToTeams,
                    )
                    ReadinessChecklistItemRow(
                        title = "4. Collect entry fees / advances",
                        subtitle = "₹${formatInr(overview.financialSummary.totalCollectedInr)} collected of ₹${formatInr(overview.financialSummary.expectedEntryFeesInr)}",
                        isCompleted = feesCollected,
                        actionLabel = "Finance",
                        onAction = onGoToFinance,
                    )
                    ReadinessChecklistItemRow(
                        title = "5. Generate fixtures & schedule",
                        subtitle = if (fixturesGenerated) "${overview.fixtures.size} matches scheduled" else "Create knockout or league schedule",
                        isCompleted = fixturesGenerated,
                        actionLabel = "Fixtures",
                        onAction = onGoToMatches,
                    )
                    ReadinessChecklistItemRow(
                        title = "6. Match day ready & live scoring",
                        subtitle = if (matchDayReady) "Live scoring active or completed" else "Start first match when teams arrive",
                        isCompleted = matchDayReady,
                        actionLabel = "Matches",
                        onAction = onGoToMatches,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessChecklistItemRow(
    title: String,
    subtitle: String,
    isCompleted: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isCompleted) semantic.mintTint else semantic.subtleSurface,
                modifier = Modifier.size(22.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CricHubIcons.Check,
                        contentDescription = if (isCompleted) "Completed" else "Pending",
                        tint = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actionLabel != null && !isCompleted) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun OverviewLifecycleContextualSection(
    overview: TournamentOverview,
    pendingCount: Int,
    conflictsCount: Int,
    firstConflictReason: String?,
    nextFixture: TournamentFixture?,
    justPublishedBannerVisible: Boolean,
    onDismissJustPublished: () -> Unit,
    onGoToTeams: () -> Unit,
    onGoToMatches: () -> Unit,
    onGoToFinance: () -> Unit,
    onOpenAwards: () -> Unit,
    onOpenPosterStudio: () -> Unit,
    onStartFixtureMatch: suspend (String) -> String,
    onOpenLiveScoring: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (overview.status == TournamentStatus.REGISTRATION_OPEN) {
        if (justPublishedBannerVisible) {
            CricHubCard(
                containerColor = semantic.mintTint,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "TOURNAMENT PUBLISHED & LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = onDismissJustPublished,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Dismiss")
                        }
                    }
                    Text(
                        text = "Share your registration code or invite link to fill available team slots.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onOpenPosterStudio,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overview_just_published_generate_poster_button"),
                    ) {
                        Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate AI Poster", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (pendingCount > 0) {
            Surface(
                onClick = onGoToTeams,
                shape = RoundedCornerShape(14.dp),
                color = semantic.mintTint,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$pendingCount team request(s) awaiting decision",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Approve, waitlist, or verify advance payments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    } else if (overview.status == TournamentStatus.ONGOING) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (conflictsCount > 0) {
                Surface(
                    onClick = onGoToMatches,
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.wicketBg,
                    border = BorderStroke(1.dp, semantic.wicketBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$conflictsCount schedule overlap(s) found",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.wicket,
                            )
                            Text(
                                text = firstConflictReason ?: "Teams scheduled simultaneously",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(imageVector = CricHubIcons.ChevronRight, contentDescription = null, tint = semantic.wicket)
                    }
                }
            }

            CricHubCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "LIVE / NEXT SCHEDULED MATCH",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (nextFixture == null) {
                        Text(
                            text = if (overview.fixtures.isEmpty()) {
                                "Confirm at least 2 teams and generate fixtures to start live scoring."
                            } else {
                                "No unresolved matches remaining."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "M${nextFixture.matchNumber} · ${nextFixture.roundName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${nextFixture.teamAName} vs ${nextFixture.teamBName}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = listOfNotNull(
                                nextFixture.dateLabel.takeIf { it.isNotBlank() },
                                nextFixture.timeSlotLabel.takeIf { it.isNotBlank() },
                                nextFixture.venue.takeIf { it.isNotBlank() },
                            ).joinToString(" · ").ifBlank { "${nextFixture.oversQuota} overs" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                val existingId = nextFixture.linkedMatchId
                                if (!existingId.isNullOrBlank()) {
                                    onOpenLiveScoring(existingId)
                                } else {
                                    scope.launch {
                                        runCatching { onStartFixtureMatch(nextFixture.id) }
                                            .onSuccess { onOpenLiveScoring(it) }
                                            .onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Could not start match", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("overview_start_next_match"),
                        ) {
                            Text(if (!nextFixture.linkedMatchId.isNullOrBlank()) "Resume Scoring" else "Start Match")
                        }
                    }
                }
            }

            if (overview.financialSummary.outstandingEntryFeesInr > 0) {
                Surface(
                    onClick = onGoToFinance,
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.gold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("overview_ongoing_dues_alert"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "₹${formatInr(overview.financialSummary.outstandingEntryFeesInr)} entry fees outstanding",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.gold,
                            )
                            Text(
                                text = "Send WhatsApp reminders or record team payments.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(imageVector = CricHubIcons.ChevronRight, contentDescription = null, tint = semantic.gold)
                    }
                }
            }
        }
    } else if (overview.status == TournamentStatus.COMPLETED) {
        CricHubCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_completed_summary_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "TOURNAMENT COMPLETED · CHAMPIONS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = semantic.gold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = overview.config.awards.championTeam ?: "Champions not announced",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Runner-Up: ${overview.config.awards.runnerUpTeam ?: "TBD"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = CricHubIcons.Trophy,
                        contentDescription = "Trophy",
                        tint = semantic.gold,
                        modifier = Modifier.size(36.dp),
                    )
                }

                val prizesSettled = overview.config.prizes.prizesDistributed
                val prizePoolInr = overview.config.prizes.totalCashPoolInr
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (prizesSettled) semantic.mintTint else semantic.gold.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (prizesSettled) "Prize settlement completed" else "Prize settlement pending",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (prizesSettled) MaterialTheme.colorScheme.primary else semantic.gold,
                        )
                        if (prizePoolInr > 0) {
                            Text(
                                text = "Pool ₹${formatInr(prizePoolInr)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenAwards,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Awards & Honours")
                    }
                    OutlinedButton(
                        onClick = onOpenPosterStudio,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Result Poster")
                    }
                }
                OutlinedButton(
                    onClick = onGoToFinance,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("overview_completed_financial_report"),
                ) {
                    Text("Financial Report · Balance ₹${formatInr(overview.financialSummary.availableCashBalanceInr)}")
                }
            }
        }
    }
}
