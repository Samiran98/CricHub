package com.crichub.app.feature.tournaments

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.OrganizerInvitationEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.DiscoveryEntryBanner
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.clearFocusOnKeyboardDismiss
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.trackTextInputFocus
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.feature.shared.PersonalTournamentItem
import com.crichub.app.feature.shared.PersonalTournamentRole
import com.crichub.app.ui.theme.CricHubThemeTokens

private enum class PersonalTournamentPrimaryFilter(val labelRes: Int) {
    ALL(R.string.tournaments_filter_all),
    ORGANIZING(R.string.tournaments_filter_organizing),
    PARTICIPATING(R.string.tournaments_filter_participating),
}

private enum class PersonalTournamentStatusFilter(val labelRes: Int) {
    ALL(R.string.tournaments_filter_all),
    UPCOMING(R.string.tournaments_filter_upcoming),
    ONGOING(R.string.tournaments_filter_ongoing),
    COMPLETED(R.string.tournaments_filter_completed),
    DRAFT(R.string.tournaments_filter_drafts),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentsScreen(
    region: String,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    currentAuthUid: String?,
    hasSavedDraft: Boolean,
    localTournaments: List<TournamentOverview>,
    publicTournaments: List<FirestoreTournament> = emptyList(),
    localMatches: List<MatchOverview> = emptyList(),
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    selfPlayerProfile: PlayerProfile? = null,
    onChangeRegion: () -> Unit,
    onSyncClick: () -> Unit,
    onCreateTournament: () -> Unit,
    onContinueDraft: () -> Unit,
    onContinueSavedDraft: (String) -> Unit,
    onDiscardLocalDraft: () -> Unit,
    onOpenPublicTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (tournamentId: String, initialTab: String) -> Unit = { id, _ ->
        onOpenOrganizerDashboard(id)
    },
    onOpenPosterStudio: ((tournamentId: String) -> Unit)? = null,
    onExploreTournaments: () -> Unit = {},
    userDisplayName: String = "",
    userPhotoUrl: String? = null,
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    onProfileClick: (() -> Unit)? = null,
    incomingInvitations: List<OrganizerInvitationEntity> = emptyList(),
    onRespondToInvitation: (suspend (tournamentId: String, accept: Boolean) -> Result<Unit>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val pendingInvitations = remember(incomingInvitations) {
        incomingInvitations.filter { it.status == "PENDING" }
    }
    var busyInvitationId by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var primaryFilter by remember { mutableStateOf(PersonalTournamentPrimaryFilter.ALL) }
    var statusFilter by remember { mutableStateOf(PersonalTournamentStatusFilter.ALL) }
    var showStatusSheet by remember { mutableStateOf(false) }

    val personalTournaments = remember(
        localTournaments,
        publicTournaments,
        localMatches,
        matchPlayers,
        currentAuthUid,
        selfPlayerProfile,
    ) {
        CricHubParticipationResolver.resolvePersonalTournaments(
            localTournaments = localTournaments,
            publicTournaments = publicTournaments,
            localMatches = localMatches,
            matchPlayers = matchPlayers,
            currentAuthUid = currentAuthUid,
            selfPlayerProfile = selfPlayerProfile,
        )
    }

    val filteredItems = remember(personalTournaments, searchQuery, primaryFilter, statusFilter) {
        val q = searchQuery.trim()
        personalTournaments.filter { item ->
            val matchesRole = when (primaryFilter) {
                PersonalTournamentPrimaryFilter.ALL -> true
                PersonalTournamentPrimaryFilter.ORGANIZING -> item.role == PersonalTournamentRole.ORGANIZING
                PersonalTournamentPrimaryFilter.PARTICIPATING -> item.role == PersonalTournamentRole.PARTICIPATING
            }
            val matchesStatus = when (statusFilter) {
                PersonalTournamentStatusFilter.ALL -> true
                PersonalTournamentStatusFilter.UPCOMING -> !item.isDraft && item.status == TournamentStatus.REGISTRATION_OPEN
                PersonalTournamentStatusFilter.ONGOING -> !item.isDraft && item.status == TournamentStatus.ONGOING
                PersonalTournamentStatusFilter.COMPLETED -> !item.isDraft && item.status == TournamentStatus.COMPLETED
                PersonalTournamentStatusFilter.DRAFT -> item.isDraft
            }
            val matchesQuery = q.isBlank() ||
                item.name.contains(q, ignoreCase = true) ||
                item.venue.contains(q, ignoreCase = true) ||
                item.cityRegion.contains(q, ignoreCase = true) ||
                (item.participatingTeamName?.contains(q, ignoreCase = true) == true)
            matchesRole && matchesStatus && matchesQuery
        }
    }

    val draftTournaments = remember(filteredItems) {
        filteredItems.filter { it.isDraft && it.role == PersonalTournamentRole.ORGANIZING }
    }
    val organizingTournaments = remember(filteredItems) {
        filteredItems.filter { !it.isDraft && it.role == PersonalTournamentRole.ORGANIZING }
    }
    val participatingTournaments = remember(filteredItems) {
        filteredItems.filter { !it.isDraft && it.role == PersonalTournamentRole.PARTICIPATING }
    }

    val showWizardDraftBanner = hasSavedDraft &&
        searchQuery.isBlank() &&
        primaryFilter != PersonalTournamentPrimaryFilter.PARTICIPATING &&
        (statusFilter == PersonalTournamentStatusFilter.ALL || statusFilter == PersonalTournamentStatusFilter.DRAFT)

    val shareTournamentInfo: (PersonalTournamentItem) -> Unit = { item ->
        val formatLabel = playingFormatDisplayName(context, item.playingConditions)
        val text = buildString {
            append("${item.name} (${item.category.label} · $formatLabel)\n")
            append("${item.ballType.displayName} · ${item.oversPerMatch} overs · ${item.format.label}\n")
            append("Venue: ${item.venue.ifBlank { item.cityRegion }}\n")
            append("Dates: ${item.startDateLabel.ifBlank { "Upcoming" }}")
        }
        CardShareManager.launchTextShare(context, text)
    }

    DismissFocusContainer(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CricHubHomeTopBar(
                region = region,
                syncState = syncVisualState,
                pendingCount = pendingSyncCount,
                onRegionClick = onChangeRegion,
                onSyncClick = onSyncClick,
                displayName = userDisplayName,
                photoUrl = userPhotoUrl,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                onProfileClick = onProfileClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header: Title + Subtitle + Create Tournament button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            CricHubPeriodTitle(
                                text = stringResource(R.string.tournaments_personal_title),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = stringResource(R.string.tournaments_personal_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onCreateTournament,
                            shape = RoundedCornerShape(999.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = semantic.scoreboardBg,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_tournament_button"),
                        ) {
                            Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Create",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }

                // Search bar + Status Filter BottomSheet trigger
                item {
                    val hasStatusFilter = statusFilter != PersonalTournamentStatusFilter.ALL
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .trackTextInputFocus()
                                .clearFocusOnKeyboardDismiss()
                                .testTag("tournaments_search_input"),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                },
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.tournaments_search_my_hint),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            innerTextField()
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .clickable { searchQuery = "" }
                                                    .testTag("tournaments_clear_search_button"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = CricHubIcons.Close,
                                                    contentDescription = stringResource(R.string.action_clear_input),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        )

                        Surface(
                            onClick = { showStatusSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            color = if (hasStatusFilter) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (hasStatusFilter) 1.4.dp else 1.dp,
                                color = if (hasStatusFilter) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .size(42.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tournaments_filter_button"),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Sliders,
                                    contentDescription = stringResource(R.string.explore_filter_button_cd),
                                    tint = if (hasStatusFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Single primary filter row: All | Organizing | Participating (Figma segmented pill style)
                item {
                    com.crichub.app.core.designsystem.CricHubFilterChipRow(
                        options = PersonalTournamentPrimaryFilter.entries,
                        selectedOption = primaryFilter,
                        onOptionSelected = { primaryFilter = it },
                        labelProvider = { stringResource(it.labelRes) },
                        testTagProvider = { "filter_${it.name.lowercase()}" },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (pendingInvitations.isNotEmpty() && onRespondToInvitation != null) {
                    item(key = "section_invitations_header") {
                        SectionHeadingRow(
                            title = stringResource(R.string.invitations_pending_banner_title),
                            count = pendingInvitations.size,
                        )
                    }
                    items(pendingInvitations, key = { "invite_${it.id}" }) { inv ->
                        val roleLabel = runCatching { TournamentRole.valueOf(inv.role).label }.getOrDefault(inv.role)
                        val isBusy = busyInvitationId == inv.id
                        CricHubCard(
                            containerColor = semantic.mintTint,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invitation_card_${inv.tournamentId}"),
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
                                        text = inv.tournamentName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${inv.ownerName.ifBlank { "Tournament owner" }} invited you to manage as $roleLabel.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            busyInvitationId = inv.id
                                            scope.launch {
                                                val res = onRespondToInvitation(inv.tournamentId, true)
                                                busyInvitationId = null
                                                if (res.isSuccess) {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.invitations_accepted_toast),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        res.exceptionOrNull()?.message ?: "Could not accept invitation",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("accept_invite_${inv.tournamentId}"),
                                    ) {
                                        Text(stringResource(R.string.invitations_accept), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            busyInvitationId = inv.id
                                            scope.launch {
                                                onRespondToInvitation(inv.tournamentId, false)
                                                busyInvitationId = null
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("decline_invite_${inv.tournamentId}"),
                                    ) {
                                        Text(stringResource(R.string.invitations_decline))
                                    }
                                }
                            }
                        }
                    }
                }

                val hasAnyContent = showWizardDraftBanner ||
                    pendingInvitations.isNotEmpty() ||
                    draftTournaments.isNotEmpty() ||
                    organizingTournaments.isNotEmpty() ||
                    participatingTournaments.isNotEmpty()

                if (!hasAnyContent) {
                    item(key = "personal_tournaments_empty") {
                        EmptyStateCard(
                            title = stringResource(R.string.tournaments_empty_personal_title),
                            description = stringResource(R.string.tournaments_empty_personal_desc),
                            icon = CricHubIcons.Trophy,
                            actionLabel = stringResource(R.string.tournaments_empty_create_cta),
                            onAction = onCreateTournament,
                            secondaryActionLabel = stringResource(R.string.tournaments_empty_explore_cta),
                            onSecondaryAction = onExploreTournaments,
                            primaryActionTestTag = "tournaments_empty_create_cta",
                            secondaryActionTestTag = "tournaments_empty_explore_cta",
                        )
                    }
                } else {
                    // Section: Drafts (shown only when drafts exist)
                    if (showWizardDraftBanner || draftTournaments.isNotEmpty()) {
                        item(key = "section_drafts_header") {
                            SectionHeadingRow(
                                title = stringResource(R.string.tournaments_filter_drafts),
                                count = (if (showWizardDraftBanner) 1 else 0) + draftTournaments.size,
                            )
                        }
                        if (showWizardDraftBanner) {
                            item(key = "wizard_draft_banner") {
                                CricHubCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Unfinished tournament setup",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Resume creating your tournament draft or discard it.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = onContinueDraft,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("continue_wizard_draft_button"),
                                            ) {
                                                Text("Continue draft")
                                            }
                                            TextButton(
                                                onClick = onDiscardLocalDraft,
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Text("Discard", color = semantic.wicket)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        items(draftTournaments, key = { "draft_${it.id}" }) { item ->
                            PersonalOrganizingTournamentCard(
                                item = item,
                                onManageClick = { onContinueSavedDraft(item.id) },
                                onContinueDraft = { onContinueSavedDraft(item.id) },
                                onAddTeam = { onContinueSavedDraft(item.id) },
                                onRecordPayment = { onContinueSavedDraft(item.id) },
                                onManageFixtures = { onContinueSavedDraft(item.id) },
                                onShareTournament = { shareTournamentInfo(item) },
                            )
                        }
                    }

                    // Section: Organizing (only shown when non-empty)
                    if (organizingTournaments.isNotEmpty()) {
                        if (primaryFilter == PersonalTournamentPrimaryFilter.ALL) {
                            item(key = "section_organizing_header") {
                                SectionHeadingRow(
                                    title = stringResource(R.string.tournaments_filter_organizing),
                                    count = organizingTournaments.size,
                                )
                            }
                        }
                        items(organizingTournaments, key = { "org_${it.id}" }) { item ->
                            PersonalOrganizingTournamentCard(
                                item = item,
                                onManageClick = { onOpenOrganizerDashboard(item.id) },
                                onAddTeam = { onOpenOrganizerSection(item.id, "TEAMS") },
                                onRecordPayment = { onOpenOrganizerSection(item.id, "FINANCE") },
                                onManageFixtures = { onOpenOrganizerSection(item.id, "FIXTURES") },
                                onGeneratePoster = onOpenPosterStudio?.let { fn -> { fn(item.id) } },
                                onShareTournament = { shareTournamentInfo(item) },
                            )
                        }
                    }

                    // Section: Participating (only shown when non-empty)
                    if (participatingTournaments.isNotEmpty()) {
                        if (primaryFilter == PersonalTournamentPrimaryFilter.ALL) {
                            item(key = "section_participating_header") {
                                SectionHeadingRow(
                                    title = stringResource(R.string.tournaments_filter_participating),
                                    count = participatingTournaments.size,
                                )
                            }
                        }
                        items(participatingTournaments, key = { "part_${it.id}" }) { item ->
                            PersonalParticipatingTournamentCard(
                                item = item,
                                onViewTournament = { onOpenPublicTournament(item.id) },
                            )
                        }
                    }

                    // Subtle bottom discovery entry point
                    item(key = "tournaments_discovery_footer") {
                        DiscoveryEntryBanner(
                            title = stringResource(R.string.tournaments_discovery_title),
                            subtitle = stringResource(R.string.tournaments_discovery_desc),
                            actionLabel = stringResource(R.string.tournaments_discovery_cta),
                            onClick = onExploreTournaments,
                            actionTestTag = "explore_other_tournaments_cta",
                        )
                    }
                }
            }
        }
    }

    if (showStatusSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showStatusSheet = false },
            sheetState = sheetState,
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
                    CricHubBottomSheetHeader(
                        title = stringResource(R.string.tournaments_status_filter_title),
                        onDismiss = { showStatusSheet = false },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PersonalTournamentStatusFilter.entries.forEach { sf ->
                            FilterChip(
                                selected = statusFilter == sf,
                                onClick = { statusFilter = sf },
                                label = { Text(stringResource(sf.labelRes)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tournaments_status_${sf.name.lowercase()}"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { statusFilter = PersonalTournamentStatusFilter.ALL },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Reset all")
                        }
                        Button(
                            onClick = { showStatusSheet = false },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Apply")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionHeadingRow(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
