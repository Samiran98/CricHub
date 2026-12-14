package com.crichub.app.feature.explore

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.STALE_LIVE_MATCH_DEFAULT_HOURS
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.SelectablePlayingFormats
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.clearFocusOnKeyboardDismiss
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.trackTextInputFocus
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.feature.home.HomeBoundaryTournamentCardModel
import com.crichub.app.feature.matches.ExploreMatchScoreCard
import com.crichub.app.feature.matches.TournamentMatchGroupHeader
import com.crichub.app.feature.matches.groupMatchesByTournament
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.feature.shared.ExplorePublicMatchItem
import com.crichub.app.feature.tournaments.PublicTournamentCard
import com.crichub.app.feature.tournaments.TournamentCardSkeleton
import com.crichub.app.feature.tournaments.TournamentFilterBottomSheet
import com.crichub.app.feature.tournaments.TournamentQuickFilter
import com.crichub.app.feature.tournaments.TournamentSortOption
import com.crichub.app.ui.theme.CricHubThemeTokens
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    region: String,
    userLatitude: Double?,
    userLongitude: Double?,
    isOnline: Boolean,
    isGuest: Boolean,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    currentAuthUid: String?,
    selectedSection: ExploreSection,
    onSelectSection: (ExploreSection) -> Unit,
    tournamentFilterState: ExploreTournamentsFilterState,
    onTournamentFilterStateChange: (ExploreTournamentsFilterState) -> Unit,
    matchFilterState: ExploreMatchesFilterState,
    onMatchFilterStateChange: (ExploreMatchesFilterState) -> Unit,
    tournamentsListState: LazyListState = rememberLazyListState(),
    matchesListState: LazyListState = rememberLazyListState(),
    savedTournamentIds: Set<String>,
    savedMatchIds: Set<String>,
    localTournaments: List<TournamentOverview>,
    publicTournaments: List<FirestoreTournament>,
    isPublicTournamentsLoading: Boolean,
    publicTournamentsError: String?,
    hasMorePublicTournaments: Boolean,
    localMatches: List<MatchOverview>,
    remotePublicMatches: List<FirestoreMatch>,
    teams: List<TeamEntity>,
    onChangeRegion: () -> Unit,
    onSyncClick: () -> Unit,
    onRefreshPublicTournaments: suspend () -> Unit,
    onLoadMorePublicTournaments: () -> Unit,
    onToggleBookmarkTournament: (String) -> Unit,
    onToggleBookmarkMatch: (String) -> Unit,
    onOpenPublicTournament: (String) -> Unit,
    onResumeScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    userDisplayName: String = "",
    userPhotoUrl: String? = null,
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    onProfileClick: (() -> Unit)? = null,
    staleLiveMatchHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showTournamentsFilterSheet by remember { mutableStateOf(false) }
    var showMatchesFilterSheet by remember { mutableStateOf(false) }
    var showSavedSheet by remember { mutableStateOf(false) }

    var debouncedTournamentQuery by remember { mutableStateOf(tournamentFilterState.searchQuery.trim()) }
    LaunchedEffect(tournamentFilterState.searchQuery) {
        if (tournamentFilterState.searchQuery.isBlank()) {
            debouncedTournamentQuery = ""
        } else {
            delay(250L)
            debouncedTournamentQuery = tournamentFilterState.searchQuery.trim()
        }
    }

    val allPublicTournaments = remember(
        localTournaments,
        publicTournaments,
        savedTournamentIds,
        userLatitude,
        userLongitude,
        region,
    ) {
        CricHubParticipationResolver.resolveExplorePublicTournaments(
            localTournaments = localTournaments,
            publicTournaments = publicTournaments,
            savedTournamentIds = savedTournamentIds,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            userRegion = region,
        )
    }

    val filteredTournaments = remember(allPublicTournaments, debouncedTournamentQuery, tournamentFilterState) {
        val maxFee = tournamentFilterState.filterMaxFeeInput.toIntOrNull()
        val list = allPublicTournaments.filter { item ->
            val qMatch = debouncedTournamentQuery.isBlank() ||
                item.name.contains(debouncedTournamentQuery, ignoreCase = true) ||
                item.venue.contains(debouncedTournamentQuery, ignoreCase = true) ||
                item.locality.contains(debouncedTournamentQuery, ignoreCase = true) ||
                item.creatorName.contains(debouncedTournamentQuery, ignoreCase = true) ||
                item.organizationName.contains(debouncedTournamentQuery, ignoreCase = true) ||
                item.format.label.contains(debouncedTournamentQuery, ignoreCase = true)
            val quickMatch = if (tournamentFilterState.filterStatusCompleted) {
                item.status == TournamentStatus.COMPLETED
            } else {
                when (tournamentFilterState.quickFilter) {
                    TournamentQuickFilter.ALL -> true
                    TournamentQuickFilter.NEARBY -> item.distanceKm != null && item.distanceKm <= 50.0
                    TournamentQuickFilter.REGISTRATION_OPEN -> item.status == TournamentStatus.REGISTRATION_OPEN
                    TournamentQuickFilter.LIVE -> item.status == TournamentStatus.ONGOING
                    TournamentQuickFilter.UPCOMING -> item.status == TournamentStatus.REGISTRATION_OPEN
                }
            }
            val radiusMatch = tournamentFilterState.selectedRadiusKm == null ||
                (item.distanceKm != null && item.distanceKm <= tournamentFilterState.selectedRadiusKm.toDouble())
            val pfMatch = tournamentFilterState.filterPlayingFormat == null ||
                item.playingConditions.format == tournamentFilterState.filterPlayingFormat
            val ballMatch = tournamentFilterState.filterBallType == null ||
                item.ballType == tournamentFilterState.filterBallType
            val fmtMatch = tournamentFilterState.filterFormat == null ||
                item.format == tournamentFilterState.filterFormat
            val catMatch = tournamentFilterState.filterCategory == null ||
                item.category == tournamentFilterState.filterCategory
            val feeMatch = maxFee == null || item.entryFeeInr <= maxFee

            qMatch && quickMatch && radiusMatch && pfMatch && ballMatch && fmtMatch && catMatch && feeMatch
        }

        when (tournamentFilterState.sortOption) {
            TournamentSortOption.NEAREST -> list.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            TournamentSortOption.LOWEST_FEE -> list.sortedBy { it.entryFeeInr }
            TournamentSortOption.HIGHEST_PRIZE -> list.sortedByDescending { item ->
                item.winnerPrizeText.filter(Char::isDigit).toIntOrNull() ?: 0
            }
            TournamentSortOption.RECOMMENDED -> list
        }
    }

    val allPublicMatches = remember(
        localMatches,
        remotePublicMatches,
        teams,
        localTournaments,
        publicTournaments,
        currentAuthUid,
        userLatitude,
        userLongitude,
        region,
        staleLiveMatchHours,
    ) {
        CricHubParticipationResolver.resolveExplorePublicMatches(
            localMatches = localMatches,
            remotePublicMatches = remotePublicMatches,
            teams = teams,
            localTournaments = localTournaments,
            publicTournaments = publicTournaments,
            currentAuthUid = currentAuthUid,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            userRegion = region,
            staleThresholdHours = staleLiveMatchHours,
        )
    }

    val availableMatchTournaments = remember(allPublicMatches) {
        allPublicMatches.mapNotNull { m ->
            val id = m.tournamentId ?: return@mapNotNull null
            val name = m.tournamentName ?: return@mapNotNull null
            id to name
        }.distinctBy { it.first }
    }

    val filteredMatches = remember(allPublicMatches, matchFilterState) {
        val q = matchFilterState.searchQuery.trim()
        val locQ = matchFilterState.filterLocalityQuery.trim()
        allPublicMatches.filter { item ->
            val statusOk = when (matchFilterState.statusFilter) {
                ExploreMatchStatusFilter.ALL -> true
                ExploreMatchStatusFilter.LIVE -> item.isLive
                ExploreMatchStatusFilter.UPCOMING -> item.isUpcoming
                ExploreMatchStatusFilter.COMPLETED -> item.isCompleted
            }
            val qOk = q.isBlank() ||
                item.card.matchTitle.contains(q, ignoreCase = true) ||
                item.card.topTeam.name.contains(q, ignoreCase = true) ||
                item.card.bottomTeam.name.contains(q, ignoreCase = true) ||
                item.venue.contains(q, ignoreCase = true) ||
                (item.tournamentName?.contains(q, ignoreCase = true) == true)
            val locOk = locQ.isBlank() || item.venue.contains(locQ, ignoreCase = true)
            val pfOk = matchFilterState.filterPlayingFormat == null ||
                item.card.playingConditions.format == matchFilterState.filterPlayingFormat
            val ballOk = matchFilterState.filterBallType == null ||
                item.card.ballType == matchFilterState.filterBallType
            val tourOk = matchFilterState.filterTournamentId == null ||
                item.tournamentId == matchFilterState.filterTournamentId
            statusOk && qOk && locOk && pfOk && ballOk && tourOk
        }
    }

    val savedTournaments = remember(allPublicTournaments, savedTournamentIds) {
        allPublicTournaments.filter { it.id in savedTournamentIds }
    }
    val savedMatches = remember(allPublicMatches, savedMatchIds) {
        allPublicMatches.filter { it.card.matchId in savedMatchIds }
    }
    val totalSavedCount = savedTournaments.size + savedMatches.size

    val shareTournament: (HomeBoundaryTournamentCardModel) -> Unit = { model ->
        val formatLabel = playingFormatDisplayName(context, model.playingConditions)
        val text = buildString {
            append("${model.name} (${model.category.label} · $formatLabel)\n")
            append("${model.ballType.displayName} · ${model.oversPerMatch} overs · ${model.format.label}\n")
            append("Venue: ${model.venue.ifBlank { model.locality }}\n")
            append("Dates: ${model.startDateLabel.ifBlank { "Upcoming" }}\n")
            append("Entry: ${if (model.entryFeeInr > 0) "₹${formatInr(model.entryFeeInr)}" else "Free"} · Winner: ${model.winnerPrizeText}")
        }
        CardShareManager.launchTextShare(context, text)
    }

    val openMatchItem: (ExplorePublicMatchItem) -> Unit = { item ->
        val id = item.card.matchId
        when {
            item.isCompleted -> onOpenResult(id)
            item.card.canScore && (item.isLive || item.isInactive) -> onResumeScoring(id)
            else -> onOpenSpectator(id)
        }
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

            // Header + Saved Pill + Segmented Control (pinned cleanly above feed)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                            text = stringResource(R.string.explore_title),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = stringResource(R.string.explore_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = { showSavedSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = if (totalSavedCount > 0) semantic.mintTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .height(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("explore_saved_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (totalSavedCount > 0) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                contentDescription = null,
                                tint = if (totalSavedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.explore_saved_label, totalSavedCount),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Segmented Control: Tournaments | Matches
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ExploreSection.entries.forEach { section ->
                            val selected = selectedSection == section
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else semantic.subtleSurface,
                                label = "exploreSegBg",
                            )
                            val fgColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "exploreSegFg",
                            )
                            Surface(
                                onClick = { onSelectSection(section) },
                                shape = RoundedCornerShape(10.dp),
                                color = bgColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("explore_tab_${section.name.lowercase(Locale.US)}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(section.labelRes),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = fgColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isGuest) {
                Surface(
                    onClick = onOpenAuthUpgrade,
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.mintTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("explore_guest_signin_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.explore_sign_in_notice),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            when (selectedSection) {
                ExploreSection.TOURNAMENTS -> {
                    ExploreTournamentsFeed(
                        filterState = tournamentFilterState,
                        onFilterStateChange = onTournamentFilterStateChange,
                        listState = tournamentsListState,
                        items = filteredTournaments,
                        savedTournamentIds = savedTournamentIds,
                        isLoading = isPublicTournamentsLoading,
                        errorMessage = publicTournamentsError,
                        hasMore = hasMorePublicTournaments,
                        isOnline = isOnline,
                        onOpenFilterSheet = { showTournamentsFilterSheet = true },
                        onRetry = { scope.launch { onRefreshPublicTournaments() } },
                        onLoadMore = onLoadMorePublicTournaments,
                        onToggleBookmark = onToggleBookmarkTournament,
                        onShareTournament = shareTournament,
                        onOpenTournament = onOpenPublicTournament,
                    )
                }
                ExploreSection.MATCHES -> {
                    ExploreMatchesFeed(
                        filterState = matchFilterState,
                        onFilterStateChange = onMatchFilterStateChange,
                        listState = matchesListState,
                        items = filteredMatches,
                        savedMatchIds = savedMatchIds,
                        isOnline = isOnline,
                        onOpenFilterSheet = { showMatchesFilterSheet = true },
                        onToggleBookmarkMatch = onToggleBookmarkMatch,
                        onOpenMatch = openMatchItem,
                        onOpenTournament = onOpenPublicTournament,
                    )
                }
            }
        }
    }

    if (showTournamentsFilterSheet) {
        TournamentFilterBottomSheet(
            quickFilter = tournamentFilterState.quickFilter,
            filterStatusCompleted = tournamentFilterState.filterStatusCompleted,
            selectedRadiusKm = tournamentFilterState.selectedRadiusKm,
            sortOption = tournamentFilterState.sortOption,
            filterPlayingFormat = tournamentFilterState.filterPlayingFormat,
            filterBallType = tournamentFilterState.filterBallType,
            filterFormat = tournamentFilterState.filterFormat,
            filterCategory = tournamentFilterState.filterCategory,
            filterMaxFeeInput = tournamentFilterState.filterMaxFeeInput,
            onSelectQuickFilter = {
                onTournamentFilterStateChange(tournamentFilterState.copy(quickFilter = it))
            },
            onToggleCompleted = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterStatusCompleted = it))
            },
            onSelectRadiusKm = {
                onTournamentFilterStateChange(tournamentFilterState.copy(selectedRadiusKm = it))
            },
            onSelectSortOption = {
                onTournamentFilterStateChange(tournamentFilterState.copy(sortOption = it))
            },
            onSelectPlayingFormat = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterPlayingFormat = it))
            },
            onSelectBallType = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterBallType = it))
            },
            onSelectFormat = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterFormat = it))
            },
            onSelectCategory = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterCategory = it))
            },
            onMaxFeeInputChange = {
                onTournamentFilterStateChange(tournamentFilterState.copy(filterMaxFeeInput = it))
            },
            onResetAll = {
                onTournamentFilterStateChange(
                    ExploreTournamentsFilterState(searchQuery = tournamentFilterState.searchQuery)
                )
            },
            onDismiss = { showTournamentsFilterSheet = false },
        )
    }

    if (showMatchesFilterSheet) {
        ExploreMatchesFilterBottomSheet(
            state = matchFilterState,
            availableTournaments = availableMatchTournaments,
            onUpdateState = onMatchFilterStateChange,
            onDismiss = { showMatchesFilterSheet = false },
        )
    }

    if (showSavedSheet) {
        ExploreSavedBottomSheet(
            savedTournaments = savedTournaments,
            savedMatches = savedMatches,
            onToggleBookmarkTournament = onToggleBookmarkTournament,
            onToggleBookmarkMatch = onToggleBookmarkMatch,
            onShareTournament = shareTournament,
            onOpenTournament = onOpenPublicTournament,
            onOpenMatch = openMatchItem,
            onDismiss = { showSavedSheet = false },
        )
    }
}

@Composable
private fun ExploreTournamentsFeed(
    filterState: ExploreTournamentsFilterState,
    onFilterStateChange: (ExploreTournamentsFilterState) -> Unit,
    listState: LazyListState,
    items: List<HomeBoundaryTournamentCardModel>,
    savedTournamentIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    hasMore: Boolean,
    isOnline: Boolean,
    onOpenFilterSheet: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onShareTournament: (HomeBoundaryTournamentCardModel) -> Unit,
    onOpenTournament: (String) -> Unit,
) {
    val context = LocalContext.current
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "explore_t_search_row") {
            ExploreSearchAndFilterRow(
                query = filterState.searchQuery,
                placeholder = stringResource(R.string.explore_search_tournaments_hint),
                activeFilterCount = filterState.activeFilterCount,
                onQueryChange = { onFilterStateChange(filterState.copy(searchQuery = it)) },
                onOpenFilterSheet = onOpenFilterSheet,
                searchTestTag = "explore_tournaments_search_input",
                filterTestTag = "explore_tournaments_filter_button",
            )
        }

        // Playing Format filter chips
        item(key = "explore_t_format_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filterState.filterPlayingFormat == null,
                    onClick = { onFilterStateChange(filterState.copy(filterPlayingFormat = null)) },
                    label = { Text(stringResource(R.string.playing_format_all)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("explore_format_all"),
                )
                SelectablePlayingFormats.forEach { pf ->
                    FilterChip(
                        selected = filterState.filterPlayingFormat == pf,
                        onClick = {
                            val next = if (filterState.filterPlayingFormat == pf) null else pf
                            onFilterStateChange(filterState.copy(filterPlayingFormat = next))
                        },
                        label = { Text(playingFormatDisplayName(context, pf)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("explore_format_${pf.name.lowercase(Locale.US)}"),
                    )
                }
            }
        }

        if (!isOnline && items.isEmpty() && !isLoading) {
            item(key = "explore_t_offline") {
                EmptyStateCard(
                    title = "You are offline",
                    description = "Connect to the internet to browse live public tournaments.",
                    icon = CricHubIcons.Explore,
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                )
            }
        } else if (errorMessage != null && items.isEmpty() && !isLoading) {
            item(key = "explore_t_error") {
                CricHubCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Could not load public tournaments",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        } else if (isLoading && items.isEmpty()) {
            items(3, key = { "explore_skeleton_$it" }) {
                TournamentCardSkeleton()
            }
        } else if (items.isEmpty()) {
            item(key = "explore_t_empty") {
                EmptyStateCard(
                    title = stringResource(R.string.explore_tournaments_empty_title),
                    description = stringResource(R.string.explore_tournaments_empty_desc),
                    icon = CricHubIcons.Trophy,
                    actionLabel = if (filterState.activeFilterCount > 0 || filterState.searchQuery.isNotBlank()) {
                        "Clear filters"
                    } else null,
                    onAction = { onFilterStateChange(ExploreTournamentsFilterState()) },
                )
            }
        } else {
            items(items, key = { it.id }) { model ->
                PublicTournamentCard(
                    model = model,
                    isBookmarked = model.id in savedTournamentIds,
                    onToggleBookmark = { onToggleBookmark(model.id) },
                    onShareTournament = { onShareTournament(model) },
                    onClick = { onOpenTournament(model.id) },
                    testTagPrefix = "explore_tournament_card",
                )
            }
            if (hasMore) {
                item(key = "explore_t_load_more") {
                    TextButton(
                        onClick = onLoadMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("explore_tournaments_load_more"),
                    ) {
                        Text("Load more tournaments")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreMatchesFeed(
    filterState: ExploreMatchesFilterState,
    onFilterStateChange: (ExploreMatchesFilterState) -> Unit,
    listState: LazyListState,
    items: List<ExplorePublicMatchItem>,
    savedMatchIds: Set<String>,
    isOnline: Boolean,
    onOpenFilterSheet: () -> Unit,
    onToggleBookmarkMatch: (String) -> Unit,
    onOpenMatch: (ExplorePublicMatchItem) -> Unit,
    onOpenTournament: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val otherLabel = stringResource(R.string.matches_group_independent)
    val groupedSections = remember(items, otherLabel) {
        groupMatchesByTournament(
            items = items,
            tournamentIdSelector = { it.tournamentId },
            tournamentNameSelector = { it.tournamentName },
            fallbackGroupLabel = otherLabel,
        )
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "explore_m_search_row") {
            ExploreSearchAndFilterRow(
                query = filterState.searchQuery,
                placeholder = stringResource(R.string.explore_search_matches_hint),
                activeFilterCount = filterState.activeFilterCount,
                onQueryChange = { onFilterStateChange(filterState.copy(searchQuery = it)) },
                onOpenFilterSheet = onOpenFilterSheet,
                searchTestTag = "explore_matches_search_input",
                filterTestTag = "explore_matches_filter_button",
            )
        }

        // Status chips: All | Live | Upcoming | Completed
        item(key = "explore_m_status_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExploreMatchStatusFilter.entries.forEach { sf ->
                    FilterChip(
                        selected = filterState.statusFilter == sf,
                        onClick = { onFilterStateChange(filterState.copy(statusFilter = sf)) },
                        label = { Text(stringResource(sf.labelRes)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("explore_matches_status_${sf.name.lowercase(Locale.US)}"),
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item(key = "explore_m_empty") {
                EmptyStateCard(
                    title = if (!isOnline) "You are offline" else stringResource(R.string.explore_matches_empty_title),
                    description = stringResource(R.string.explore_matches_empty_desc),
                    icon = CricHubIcons.Matches,
                    actionLabel = if (filterState.activeFilterCount > 0 ||
                        filterState.searchQuery.isNotBlank() ||
                        filterState.statusFilter != ExploreMatchStatusFilter.ALL
                    ) {
                        "Clear filters"
                    } else null,
                    onAction = { onFilterStateChange(ExploreMatchesFilterState()) },
                )
            }
        } else {
            val hasTournamentGroup = groupedSections.any { it.isTournamentGroup }
            items(groupedSections, key = { "explore_m_group_${it.groupKey}" }) { section ->
                CricHubCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (hasTournamentGroup || section.isTournamentGroup) {
                            val tid = section.tournamentId
                            TournamentMatchGroupHeader(
                                title = section.headerTitle,
                                matchCount = section.items.size,
                                onClick = tid?.let { id -> { onOpenTournament(id) } },
                                testTag = "explore_matches_group_header_${section.groupKey}",
                            )
                            androidx.compose.material3.HorizontalDivider(color = semantic.cardBorder)
                        }
                        section.items.forEachIndexed { idx, item ->
                            ExploreMatchScoreCard(
                                item = item,
                                isBookmarked = item.card.matchId in savedMatchIds,
                                onToggleBookmark = { onToggleBookmarkMatch(item.card.matchId) },
                                onActionClick = { onOpenMatch(item) },
                                flatInGroup = true,
                            )
                            if (idx < section.items.lastIndex) {
                                androidx.compose.material3.HorizontalDivider(color = semantic.cardBorder)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreSearchAndFilterRow(
    query: String,
    placeholder: String,
    activeFilterCount: Int,
    onQueryChange: (String) -> Unit,
    onOpenFilterSheet: () -> Unit,
    searchTestTag: String,
    filterTestTag: String,
) {
    val semantic = CricHubThemeTokens.colors
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .trackTextInputFocus()
                .clearFocusOnKeyboardDismiss()
                .testTag(searchTestTag),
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
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onQueryChange("") },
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

        val hasFilters = activeFilterCount > 0
        Surface(
            onClick = onOpenFilterSheet,
            shape = RoundedCornerShape(12.dp),
            color = if (hasFilters) semantic.mintTint else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (hasFilters) 1.4.dp else 1.dp,
                color = if (hasFilters) MaterialTheme.colorScheme.primary else semantic.cardBorder,
            ),
            modifier = Modifier
                .height(42.dp)
                .minimumInteractiveComponentSize()
                .testTag(filterTestTag),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = CricHubIcons.Sliders,
                    contentDescription = stringResource(R.string.explore_filter_button_cd),
                    tint = if (hasFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                if (activeFilterCount > 0) {
                    Text(
                        text = "$activeFilterCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
