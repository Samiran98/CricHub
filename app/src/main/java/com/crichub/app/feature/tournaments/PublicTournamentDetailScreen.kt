package com.crichub.app.feature.tournaments

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.OrganizerIdentityRow
import com.crichub.app.core.designsystem.PlayingConditionsDetailsCard
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.ProfileAvatar
import com.crichub.app.core.designsystem.TeamComboBox
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.toCandidate
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

enum class PublicTournamentSection {
    OVERVIEW,
    FIXTURES,
    STANDINGS,
    STATISTICS,
    AWARDS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicTournamentDetailScreen(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    isBookmarked: Boolean,
    initialSection: String = "OVERVIEW",
    onToggleBookmark: () -> Unit,
    onSubmitParticipationRequest: suspend (
        teamSlot: SelectedTeamSlot?,
        teamName: String,
        captainName: String,
        captainMobile: String,
        playerCount: Int,
        note: String,
    ) -> Result<Unit>,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onBack: () -> Unit,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSection by remember(overview.entity.id, initialSection) {
        mutableStateOf(
            PublicTournamentSection.entries.firstOrNull { it.name == initialSection }
                ?: PublicTournamentSection.OVERVIEW
        )
    }
    var showRequestSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = activeSection != PublicTournamentSection.OVERVIEW) {
        activeSection = PublicTournamentSection.OVERVIEW
    }

    DismissFocusContainer(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (activeSection != PublicTournamentSection.OVERVIEW) {
                                            activeSection = PublicTournamentSection.OVERVIEW
                                        } else {
                                            onBack()
                                        }
                                    }
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("public_tournament_back"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.ChevronLeft,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (activeSection == PublicTournamentSection.OVERVIEW) "Back" else overview.entity.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onToggleBookmark,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("public_bookmark_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                        contentDescription = if (isBookmarked) "Remove saved tournament" else "Save tournament",
                                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val formatLabel = playingFormatDisplayName(context, overview.playingConditions)
                                        val shareText = buildString {
                                            append("${overview.entity.name} (${overview.category.label} · $formatLabel)\n")
                                            append("${overview.ballType.displayName} · ${overview.entity.oversPerMatch} overs · ${overview.format.label}\n")
                                            append("Venue: ${overview.entity.venue.ifBlank { overview.entity.cityRegion }}\n")
                                            append("Dates: ${overview.entity.startDateLabel}\n")
                                            append("Entry: ${if (overview.entity.entryFeeInr > 0) "₹${formatInr(overview.entity.entryFeeInr)}" else "Free"} · Winner Prize: ${overview.config.prizes.winnerDisplayText}")
                                        }
                                        CardShareManager.launchTextShare(context, shareText)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("public_share_button"),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Share,
                                        contentDescription = "Share tournament",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = semantic.cardBorder)
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (activeSection == PublicTournamentSection.OVERVIEW) {
                    PublicTournamentOverviewContent(
                        overview = overview,
                        onOpenRequestSheet = { showRequestSheet = true },
                        onCallOrganizer = { phone ->
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                            runCatching { context.startActivity(intent) }
                        },
                        onWhatsAppOrganizer = { phone ->
                            CardShareManager.launchTextShare(
                                context = context,
                                text = "Hi! Inquiring about team registration for ${overview.entity.name} on CricHub.",
                                preferWhatsApp = true,
                                phoneForWhatsApp = phone,
                            )
                        },
                        onSelectSection = { activeSection = it },
                    )
                } else {
                    when (activeSection) {
                        PublicTournamentSection.FIXTURES -> PublicFixturesSection(
                            overview = overview,
                            linkedMatches = linkedMatches,
                            onOpenSpectator = onOpenSpectator,
                            onOpenMatchResult = onOpenMatchResult,
                        )
                        PublicTournamentSection.STANDINGS -> PublicStandingsSection(overview = overview)
                        PublicTournamentSection.STATISTICS -> PublicStatisticsSection(
                            linkedMatches = linkedMatches,
                            deliveriesByMatch = deliveriesByMatch,
                            matchPlayersByMatch = matchPlayersByMatch,
                        )
                        PublicTournamentSection.AWARDS -> PublicAwardsSection(
                            overview = overview,
                            linkedMatches = linkedMatches,
                            deliveriesByMatch = deliveriesByMatch,
                            matchPlayersByMatch = matchPlayersByMatch,
                        )
                        PublicTournamentSection.OVERVIEW -> Unit
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showRequestSheet) {
        RequestParticipationSheet(
            overview = overview,
            savedTeams = savedTeams,
            recentTeamIds = recentTeamIds,
            onDismiss = { showRequestSheet = false },
            onSubmit = { slot, tName, capName, capMobile, count, note ->
                val res = onSubmitParticipationRequest(slot, tName, capName, capMobile, count, note)
                res.fold(
                    onSuccess = {
                        showRequestSheet = false
                        Toast.makeText(
                            context,
                            "Participation request sent to organizer!",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onFailure = { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "Could not submit request.",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
                res
            },
        )
    }
}

@Composable
private fun PublicTournamentOverviewContent(
    overview: TournamentOverview,
    onOpenRequestSheet: () -> Unit,
    onCallOrganizer: (String) -> Unit,
    onWhatsAppOrganizer: (String) -> Unit,
    onSelectSection: (PublicTournamentSection) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val config = overview.config
    val confirmedCount = overview.teams.size
    val slotsOpen = (config.maxTeams - confirmedCount).coerceAtLeast(0)
    val dateRange = buildString {
        append(overview.entity.startDateLabel.ifBlank { "Upcoming" })
        if (config.endDateLabel.isNotBlank() && config.endDateLabel != overview.entity.startDateLabel) {
            append(" – ${config.endDateLabel}")
        }
    }

    val context = LocalContext.current
    val hasCustomBanner = remember(overview.entity.bannerUrl, context) {
        MediaUrlResolver.resolveFullPreviewUrl(overview.entity.bannerUrl, context) != null
    }

    // Hero cover card
    CricHubCard {
        Column {
            if (hasCustomBanner) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    TournamentBannerImage(
                        title = overview.entity.name,
                        category = overview.category,
                        bannerUrl = overview.entity.bannerUrl,
                        playingFormat = overview.playingConditions.format,
                        ballType = overview.ballType,
                        posterConfig = config.posterConfig,
                        widthHintPx = 1440,
                        enableFullScreenPreview = true,
                        preserveAspectRatio = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Image,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.tournament_view_poster),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }
            } else {
                TournamentBannerCanvasHeader(
                    title = overview.entity.name,
                    monogram = config.posterConfig.monogram,
                    categoryLabel = overview.category.label,
                    metaLine = "${overview.ballType.displayName.uppercase()} · ${overview.entity.oversPerMatch} OVERS · ${config.maxTeams} TEAMS",
                    bannerUrl = overview.entity.bannerUrl,
                    status = overview.status,
                    category = overview.category,
                    playingConditions = overview.playingConditions,
                    ballType = overview.ballType,
                    posterConfig = config.posterConfig,
                    height = 176.dp,
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayingFormatBadge(
                        conditions = overview.playingConditions,
                        showIfUnspecified = true,
                        compact = false,
                    )
                    if (hasCustomBanner) {
                        TournamentStatusPill(
                            status = overview.status,
                            compact = true,
                        )
                    }
                }
                Text(
                    text = overview.entity.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${overview.category.label} · ${overview.format.label} · ${overview.ballType.displayName} · ${overview.entity.oversPerMatch} overs",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                val orgDisplay = overview.config.organizer.organizationName
                    .ifBlank { overview.entity.creatorName }
                    .ifBlank { overview.config.organizer.contactName }
                if (orgDisplay.isNotBlank()) {
                    val identityText = if (overview.config.organizer.organizationName.isNotBlank()) {
                        stringResource(R.string.explore_organizer_club_prefix, overview.config.organizer.organizationName)
                    } else {
                        stringResource(R.string.explore_organizer_prefix, orgDisplay)
                    }
                    OrganizerIdentityRow(
                        avatarName = orgDisplay,
                        identityText = identityText,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CricHubIcons.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(
                        text = listOf(overview.entity.venue, overview.entity.cityRegion).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(CricHubIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(
                        text = dateRange,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (config.description.isNotBlank()) {
                    Text(
                        text = config.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    // Dedicated Playing Conditions card
    val ruleItems = buildList {
        add("Last-man batting ${if (config.matchRules.lastManBatting) "allowed" else "not allowed"}")
        add("No-ball free hit ${if (config.matchRules.freeHitOnNoBall) "active" else "off"}")
        if (config.matchRules.powerplayOvers > 0) add("Powerplay: first ${config.matchRules.powerplayOvers} overs")
        if (config.matchRules.maxOversPerBowler > 0) add("Maximum ${config.matchRules.maxOversPerBowler} overs per bowler")
        addAll(config.customRules)
    }
    PlayingConditionsDetailsCard(
        conditions = overview.playingConditions,
        ballType = overview.ballType,
        oversPerMatch = overview.entity.oversPerMatch,
        playersPerTeam = config.playersPerTeam,
        customRules = ruleItems,
        modifier = Modifier.testTag("public_playing_conditions_card"),
    )

    // "Confirmed teams" card
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Confirmed teams",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "$confirmedCount/${config.maxTeams}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (overview.teams.isEmpty()) {
                Text(
                    text = "Be the first team to confirm a spot.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                overview.teams.forEach { teamName ->
                    val short = TeamSelectionEngine.deriveShortName(teamName).take(2)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = semantic.subtleSurface,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                            ) {
                                Text(
                                    text = short,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                )
                            }
                            Text(
                                text = teamName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Text(
                text = if (slotsOpen > 0) "$slotsOpen places still open. Bring your team." else "All ${config.maxTeams} places are filled.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // "PLAY FOR THE PRIDE" card
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "PLAY FOR THE PRIDE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = semantic.warningBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Winner", style = MaterialTheme.typography.bodySmall, color = semantic.warningInk)
                    Text(
                        text = config.prizes.winnerDisplayText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Runner-up", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = config.prizes.runnerUpDisplayText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = ScoreMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val awardsSummary = config.prizes.activeAwardLabels.joinToString(" · ")
            if (awardsSummary.isNotBlank()) {
                Text(
                    text = awardsSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // Entry Fee & Request Participation Card
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Entry fee / team", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (overview.entity.entryFeeInr > 0) "₹${formatInr(overview.entity.entryFeeInr)}" else "Free",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                )
            }
            if (config.advanceRequired && config.requiredAdvanceInr > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Required advance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "₹${formatInr(config.requiredAdvanceInr)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Pay the organizer directly. CricHub does not collect or process payments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Button(
                onClick = onOpenRequestSheet,
                enabled = config.registrationOpen && overview.status != TournamentStatus.COMPLETED,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("request_participation_button"),
            ) {
                Text(
                    text = if (config.registrationOpen) "Request participation" else "Registration closed",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            val phone = config.organizer.primaryMobile.trim()
            val waPhone = config.organizer.whatsappNumber.ifBlank { phone }.trim()
            val canCall = config.organizer.publicShowPhone && phone.isNotBlank()
            val canWa = config.organizer.publicShowWhatsapp && waPhone.isNotBlank()
            if (canCall || canWa) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canCall) {
                        OutlinedButton(
                            onClick = { onCallOrganizer(phone) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("call_organizer_button"),
                        ) {
                            Icon(CricHubIcons.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Call organizer")
                        }
                    }
                    if (canWa) {
                        OutlinedButton(
                            onClick = { onWhatsAppOrganizer(waPhone) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("whatsapp_organizer_button"),
                        ) {
                            Text("WhatsApp")
                        }
                    }
                }
            }

            val orgName = config.organizer.organizationName.trim()
            val contactName = config.organizer.contactName.trim()
                .ifBlank { overview.entity.creatorName.trim() }
            if (config.organizer.publicShowName && (orgName.isNotBlank() || contactName.isNotBlank())) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProfileAvatar(
                            name = orgName.ifBlank { contactName },
                            size = 34.dp,
                            contentDescription = null,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = orgName.ifBlank { contactName },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subMeta = listOfNotNull(
                                contactName.takeIf { orgName.isNotBlank() && it.isNotBlank() },
                                phone.takeIf { config.organizer.publicShowPhone && it.isNotBlank() },
                            ).joinToString(" · ")
                            if (subMeta.isNotBlank()) {
                                Text(
                                    text = subMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // "Follow the tournament" 2x2 grid
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Follow the tournament",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FollowSectionButton("Fixtures", Modifier.weight(1f)) { onSelectSection(PublicTournamentSection.FIXTURES) }
                FollowSectionButton("Standings", Modifier.weight(1f)) { onSelectSection(PublicTournamentSection.STANDINGS) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FollowSectionButton("Statistics", Modifier.weight(1f)) { onSelectSection(PublicTournamentSection.STATISTICS) }
                FollowSectionButton("Results & awards", Modifier.weight(1f)) { onSelectSection(PublicTournamentSection.AWARDS) }
            }
            if (!config.fixturesPublished) {
                Text(
                    text = "Fixtures, live scores and standings will appear once the organizer publishes them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GamePlanCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun FollowSectionButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize()
            .testTag("follow_${label.lowercase().replace(' ', '_')}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestParticipationSheet(
    overview: TournamentOverview,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    onDismiss: () -> Unit,
    onSubmit: suspend (
        slot: SelectedTeamSlot?,
        teamName: String,
        captainName: String,
        captainMobile: String,
        playerCount: Int,
        note: String,
    ) -> Result<Unit>,
) {
    val candidates = remember(savedTeams) { savedTeams.map { it.toCandidate() } }
    val scope = rememberCoroutineScope()
    var isSubmitting by remember { mutableStateOf(false) }
    var selectedSlot by remember { mutableStateOf<SelectedTeamSlot?>(null) }
    var captainName by remember { mutableStateOf("") }
    var captainMobile by remember { mutableStateOf("") }
    var playerCountInput by remember { mutableStateOf(overview.config.playersPerTeam.toString()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                CricHubBottomSheetHeader(
                    title = "Request participation",
                    onDismiss = onDismiss,
                )
                Text(
                    text = "Register your interest for ${overview.entity.name}. The organizer will confirm your spot directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                TeamComboBox(
                    label = "Your team",
                    selectedTeam = selectedSlot,
                    opposingTeam = null,
                    availableTeams = candidates,
                    recentTeamIds = recentTeamIds,
                    isTeamA = true,
                    defaultSquadSize = overview.config.playersPerTeam,
                    showSaveToMyTeamsAction = false,
                    onSelectExisting = { cand ->
                        TeamSelectionEngine.selectExistingTeam(cand, null).onSuccess { slot ->
                            selectedSlot = slot
                            if (captainName.isBlank()) {
                                captainName = cand.players.firstOrNull()?.name.orEmpty()
                            }
                        }
                    },
                    onCreateInlineNewTeam = { name ->
                        TeamSelectionEngine.createInlineNewTeam(
                            rawName = name,
                            opposingSlot = null,
                            isTeamA = true,
                            squadSize = overview.config.playersPerTeam,
                        ).onSuccess { selectedSlot = it }
                    },
                    onClearSelection = { selectedSlot = null },
                    testTag = "request_team_combobox",
                )

                CricHubOutlinedTextField(
                    value = captainName,
                    onValueChange = { captainName = it },
                    label = { Text("Captain / contact name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = captainMobile,
                        onValueChange = { captainMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("Mobile number *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1.4f),
                    )
                    CricHubOutlinedTextField(
                        value = playerCountInput,
                        onValueChange = { playerCountInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Players") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f),
                    )
                }
                CricHubOutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Message to organizer (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = CricHubThemeTokens.colors.wicket,
                    )
                }

                Button(
                    onClick = {
                        val slot = selectedSlot
                        when {
                            slot == null -> errorMsg = "Select or enter your team first."
                            captainName.trim().isBlank() -> errorMsg = "Enter captain name."
                            captainMobile.trim().length < 6 -> errorMsg = "Enter a valid mobile number."
                            else -> {
                                errorMsg = null
                                isSubmitting = true
                                scope.launch {
                                    val res = onSubmit(
                                        slot,
                                        slot.name,
                                        captainName.trim(),
                                        captainMobile.trim(),
                                        (playerCountInput.toIntOrNull() ?: overview.config.playersPerTeam).coerceIn(2, 25),
                                        note.trim(),
                                    )
                                    isSubmitting = false
                                    res.onFailure { err ->
                                        errorMsg = err.message ?: "Could not submit request."
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("submit_participation_request_button"),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sending request...",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    } else {
                        Text(
                            text = "Send participation request",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
