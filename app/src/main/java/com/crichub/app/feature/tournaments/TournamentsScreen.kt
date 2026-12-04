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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.clearFocusOnKeyboardDismiss
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.trackTextInputFocus
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.PosterAspect
import com.crichub.app.domain.scoring.PosterTemplateStyle
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class DiscoveryMainTab { EXPLORE, MY_TOURNAMENTS }

private enum class MyTournamentsSectionFilter(val label: String) {
    ALL("All"),
    ORGANIZING("Organizing"),
    PARTICIPATING("Participating"),
    SAVED("Saved"),
    DRAFTS("Drafts"),
}

private data class TournamentUnifiedItem(
    val id: String,
    val name: String,
    val category: TournamentCategory,
    val format: TournamentFormat,
    val playingConditions: PlayingConditions = PlayingConditions(),
    val ballType: BallType,
    val oversPerMatch: Int,
    val maxTeams: Int,
    val confirmedTeamsCount: Int,
    val venue: String,
    val cityRegion: String,
    val startDateLabel: String,
    val endDateLabel: String,
    val registrationDeadlineLabel: String,
    val entryFeeInr: Int,
    val winnerCashInr: Int,
    val winnerTrophy: Boolean,
    val runnerUpCashInr: Int,
    val runnerUpTrophy: Boolean,
    val bannerUrl: String?,
    val monogram: String,
    val brandColorHex: String,
    val posterAspect: PosterAspect,
    val posterTemplate: PosterTemplateStyle,
    val showFee: Boolean,
    val showRules: Boolean,
    val showGroundArt: Boolean,
    val rulesSummary: String,
    val championTeam: String?,
    val runnerUpTeam: String?,
    val mvpPlayerName: String?,
    val status: TournamentStatus,
    val isDraft: Boolean,
    val isArchived: Boolean,
    val isOwner: Boolean,
    val isParticipating: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double?,
    // Strict owner-only operational/financial metrics (always null/0 for non-owners)
    val pendingRegistrationsCount: Int = 0,
    val collectedFeesInr: Int? = null,
    val outstandingFeesInr: Int? = null,
    val upcomingFixtureSummary: String? = null,
    val updatedAtMillis: Long = 0L,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentsScreen(
    region: String,
    userLatitude: Double? = null,
    userLongitude: Double? = null,
    isOnline: Boolean = true,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    isGuest: Boolean,
    currentAuthUid: String?,
    savedTournamentIds: Set<String>,
    hasSavedDraft: Boolean,
    localTournaments: List<TournamentOverview>,
    publicTournaments: List<FirestoreTournament>,
    isPublicLoading: Boolean = false,
    publicErrorMessage: String? = null,
    hasMorePublic: Boolean = false,
    onChangeRegion: () -> Unit,
    onUpdateLocation: (region: String, lat: Double?, lon: Double?) -> Unit = { _, _, _ -> },
    onSyncClick: () -> Unit,
    onRefreshTournaments: suspend () -> Unit = {},
    onLoadMorePublic: () -> Unit = {},
    onCreateTournament: () -> Unit,
    onContinueDraft: () -> Unit,
    onContinueSavedDraft: (String) -> Unit,
    onDiscardLocalDraft: () -> Unit,
    onOpenPublicTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (tournamentId: String, initialTab: String) -> Unit = { id, _ ->
        onOpenOrganizerDashboard(id)
    },
    onToggleBookmark: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var activeTab by remember { mutableStateOf(DiscoveryMainTab.EXPLORE) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }

    // Debounce search input (300ms) while clearing immediately
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(300L)
            debouncedQuery = searchQuery.trim()
        }
    }

    var quickFilter by remember { mutableStateOf(TournamentQuickFilter.ALL) }
    var filterStatusCompleted by remember { mutableStateOf(false) }
    var mySectionFilter by remember { mutableStateOf(MyTournamentsSectionFilter.ALL) }

    var selectedRadiusKm by remember { mutableStateOf<Int?>(null) }
    var sortOption by remember { mutableStateOf(TournamentSortOption.RECOMMENDED) }
    var filterPlayingFormat by remember { mutableStateOf<PlayingFormat?>(null) }
    var filterBallType by remember { mutableStateOf<BallType?>(null) }
    var filterFormat by remember { mutableStateOf<TournamentFormat?>(null) }
    var filterCategory by remember { mutableStateOf<TournamentCategory?>(null) }
    var filterMaxFeeInput by remember { mutableStateOf("") }

    var showAdvancedFilterSheet by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }

    var visibleExploreLimit by remember { mutableIntStateOf(10) }

    val effectiveUserCoords = remember(userLatitude, userLongitude, region) {
        if (userLatitude != null && userLongitude != null) {
            userLatitude to userLongitude
        } else {
            TournamentDistanceHelper.knownCoordinatesForPlace(region)
        }
    }

    val allItems = remember(localTournaments, publicTournaments, currentAuthUid, effectiveUserCoords) {
        val localItems = localTournaments.map { t ->
            val owner = currentAuthUid == null ||
                t.entity.ownerUid == null ||
                t.entity.ownerUid == currentAuthUid ||
                currentAuthUid in t.config.organizer.coOrganizerUids

            val tLat = t.config.location.latitude
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(
                    listOf(t.config.location.city, t.entity.cityRegion, t.entity.venue).firstOrNull { it.isNotBlank() }
                )?.first
            val tLon = t.config.location.longitude
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(
                    listOf(t.config.location.city, t.entity.cityRegion, t.entity.venue).firstOrNull { it.isNotBlank() }
                )?.second

            val distKm = if (effectiveUserCoords != null && tLat != null && tLon != null) {
                TournamentDistanceHelper.distanceKm(effectiveUserCoords.first, effectiveUserCoords.second, tLat, tLon)
            } else null

            // Req #19: Compute private organizer summaries ONLY when authorized owner
            val pendingCount = if (owner) {
                t.registrations.count {
                    it.status == RegistrationStatus.REQUESTED || it.status == RegistrationStatus.PENDING_CONFIRMATION
                }
            } else 0
            val nextFixture = if (owner) {
                t.fixtures.firstOrNull {
                    !it.isCompleted &&
                        !it.isBye &&
                        it.teamAName.isNotBlank() &&
                        it.teamBName.isNotBlank()
                }?.let { fx ->
                    buildString {
                        append("Next: ${fx.teamAName} vs ${fx.teamBName}")
                        if (fx.dateLabel.isNotBlank()) append(" · ${fx.dateLabel}")
                        if (fx.timeSlotLabel.isNotBlank()) append(" ${fx.timeSlotLabel}")
                    }
                }
            } else null

            TournamentUnifiedItem(
                id = t.entity.id,
                name = t.entity.name,
                category = t.category,
                format = t.format,
                playingConditions = t.config.playingConditions.let { cond ->
                    if (cond.format == PlayingFormat.NOT_SPECIFIED && t.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                        cond.copy(format = t.playingFormat)
                    } else cond
                },
                ballType = t.ballType,
                oversPerMatch = t.entity.oversPerMatch,
                maxTeams = t.config.maxTeams,
                confirmedTeamsCount = t.teams.size,
                venue = t.entity.venue,
                cityRegion = t.entity.cityRegion,
                startDateLabel = t.entity.startDateLabel,
                endDateLabel = t.config.endDateLabel,
                registrationDeadlineLabel = t.config.registrationDeadlineLabel,
                entryFeeInr = t.entity.entryFeeInr,
                winnerCashInr = t.config.prizes.winnerCashInr,
                winnerTrophy = t.config.prizes.winnerTrophy,
                runnerUpCashInr = t.config.prizes.runnerUpCashInr,
                runnerUpTrophy = t.config.prizes.runnerUpTrophy,
                bannerUrl = t.entity.bannerUrl,
                monogram = t.config.posterConfig.monogram,
                brandColorHex = t.config.posterConfig.brandColorHex,
                posterAspect = t.config.posterConfig.aspect,
                posterTemplate = t.config.posterConfig.template,
                showFee = t.config.posterConfig.showFee,
                showRules = t.config.posterConfig.showRules,
                showGroundArt = t.config.posterConfig.showGroundArt,
                rulesSummary = t.entity.rulesSummary,
                championTeam = t.config.awards.championTeam,
                runnerUpTeam = t.config.awards.runnerUpTeam,
                mvpPlayerName = t.config.awards.mvpPlayerName,
                status = t.status,
                isDraft = t.status == TournamentStatus.DRAFT || t.entity.isDraft,
                isArchived = t.config.archived,
                isOwner = owner,
                isParticipating = currentAuthUid != null && t.registrations.any { it.captainUid == currentAuthUid },
                latitude = tLat,
                longitude = tLon,
                distanceKm = distKm,
                pendingRegistrationsCount = pendingCount,
                collectedFeesInr = if (owner) t.financialSummary.totalCollectedInr else null,
                outstandingFeesInr = if (owner) t.financialSummary.outstandingEntryFeesInr else null,
                upcomingFixtureSummary = nextFixture,
                updatedAtMillis = t.entity.updatedAtMillis,
            )
        }

        val localIds = localItems.map { it.id }.toSet()
        val remoteItems = publicTournaments.filter { it.id !in localIds }.map { pt ->
            val snap = CricHubJson.decodeTournamentPublicSnapshot(pt.publicConfigJson.orEmpty())
            val tLat = snap?.location?.latitude
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(
                    listOf(snap?.location?.city, pt.cityRegion, pt.venue).firstOrNull { !it.isNullOrBlank() }
                )?.first
            val tLon = snap?.location?.longitude
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(
                    listOf(snap?.location?.city, pt.cityRegion, pt.venue).firstOrNull { !it.isNullOrBlank() }
                )?.second
            val distKm = if (effectiveUserCoords != null && tLat != null && tLon != null) {
                TournamentDistanceHelper.distanceKm(effectiveUserCoords.first, effectiveUserCoords.second, tLat, tLon)
            } else null

            val decodedCond = pt.playingConditionsJson?.takeIf { it.isNotBlank() }?.let {
                CricHubJson.decodePlayingConditions(it)
            }
            val resolvedPlayingCond = when {
                snap?.playingConditions != null && snap.playingConditions.format != PlayingFormat.NOT_SPECIFIED -> snap.playingConditions
                decodedCond != null && decodedCond.format != PlayingFormat.NOT_SPECIFIED -> decodedCond
                else -> PlayingConditions(format = PlayingFormat.fromCode(pt.playingFormat))
            }

            TournamentUnifiedItem(
                id = pt.id,
                name = pt.name,
                category = snap?.category ?: TournamentCategory.entries.firstOrNull { it.name == pt.category } ?: TournamentCategory.VILLAGE,
                format = TournamentFormat.entries.firstOrNull { it.name == pt.format } ?: TournamentFormat.LEAGUE,
                playingConditions = resolvedPlayingCond,
                ballType = BallType.entries.firstOrNull { it.name == pt.ballType } ?: BallType.TENNIS_HARD,
                oversPerMatch = pt.oversPerMatch.toInt().coerceIn(1, 50),
                maxTeams = snap?.maxTeams ?: pt.maxTeams.toInt().coerceIn(2, 128),
                confirmedTeamsCount = pt.teamCount.toInt(),
                venue = pt.venue.orEmpty(),
                cityRegion = pt.cityRegion,
                startDateLabel = pt.startDateLabel,
                endDateLabel = pt.endDateLabel.ifBlank { snap?.endDateLabel.orEmpty() },
                registrationDeadlineLabel = snap?.registrationDeadlineLabel.orEmpty(),
                entryFeeInr = pt.entryFeeInr.toInt(),
                winnerCashInr = snap?.prizes?.winnerCashInr ?: pt.prizePoolInr.toInt(),
                winnerTrophy = snap?.prizes?.winnerTrophy ?: true,
                runnerUpCashInr = snap?.prizes?.runnerUpCashInr ?: 0,
                runnerUpTrophy = snap?.prizes?.runnerUpTrophy ?: false,
                bannerUrl = pt.bannerUrl,
                monogram = snap?.posterConfig?.monogram ?: "CH",
                brandColorHex = snap?.posterConfig?.brandColorHex ?: "#103325",
                posterAspect = snap?.posterConfig?.aspect ?: PosterAspect.PORTRAIT,
                posterTemplate = snap?.posterConfig?.template ?: PosterTemplateStyle.HERITAGE,
                showFee = snap?.posterConfig?.showFee ?: true,
                showRules = snap?.posterConfig?.showRules ?: true,
                showGroundArt = snap?.posterConfig?.showGroundArt ?: true,
                rulesSummary = pt.rulesSummary,
                championTeam = snap?.awards?.championTeam,
                runnerUpTeam = snap?.awards?.runnerUpTeam,
                mvpPlayerName = snap?.awards?.mvpPlayerName,
                status = TournamentStatus.entries.firstOrNull { it.name == pt.status } ?: TournamentStatus.REGISTRATION_OPEN,
                isDraft = pt.status == "DRAFT",
                isArchived = false,
                isOwner = currentAuthUid != null && pt.userId == currentAuthUid,
                isParticipating = false,
                latitude = tLat,
                longitude = tLon,
                distanceKm = distKm,
                pendingRegistrationsCount = 0,
                collectedFeesInr = null,
                outstandingFeesInr = null,
                upcomingFixtureSummary = null,
                updatedAtMillis = (pt.updatedAt?.seconds ?: 0L) * 1000L,
            )
        }

        localItems + remoteItems
    }

    val maxFeeLimit = filterMaxFeeInput.toIntOrNull()
    val homeCityToken = remember(region) { region.substringBefore(',').trim() }

    val baseSearchAndFacetMatched = remember(
        allItems,
        debouncedQuery,
        filterPlayingFormat,
        filterBallType,
        filterFormat,
        filterCategory,
        maxFeeLimit,
        selectedRadiusKm,
        homeCityToken,
    ) {
        allItems.filter { item ->
            val playingFormatLabel = playingFormatDisplayName(context, item.playingConditions)
            val matchesQuery = debouncedQuery.isBlank() ||
                item.name.contains(debouncedQuery, ignoreCase = true) ||
                item.venue.contains(debouncedQuery, ignoreCase = true) ||
                item.cityRegion.contains(debouncedQuery, ignoreCase = true) ||
                item.ballType.displayName.contains(debouncedQuery, ignoreCase = true) ||
                item.category.label.contains(debouncedQuery, ignoreCase = true) ||
                playingFormatLabel.contains(debouncedQuery, ignoreCase = true)
            val matchesPlayingFormat = filterPlayingFormat == null || item.playingConditions.format == filterPlayingFormat
            val matchesBall = filterBallType == null || item.ballType == filterBallType
            val matchesFormat = filterFormat == null || item.format == filterFormat
            val matchesCat = filterCategory == null || item.category == filterCategory
            val matchesFee = maxFeeLimit == null || item.entryFeeInr <= maxFeeLimit
            val matchesRadius = selectedRadiusKm == null ||
                (item.distanceKm != null && item.distanceKm <= selectedRadiusKm!!) ||
                (homeCityToken.isNotBlank() && item.cityRegion.contains(homeCityToken, ignoreCase = true))
            matchesQuery && matchesPlayingFormat && matchesBall && matchesFormat && matchesCat && matchesFee && matchesRadius
        }
    }

    LaunchedEffect(
        debouncedQuery,
        quickFilter,
        filterStatusCompleted,
        filterPlayingFormat,
        filterBallType,
        filterFormat,
        filterCategory,
        maxFeeLimit,
        selectedRadiusKm,
    ) {
        visibleExploreLimit = 10
    }

    val exploreItems = remember(
        baseSearchAndFacetMatched,
        quickFilter,
        filterStatusCompleted,
        sortOption,
        homeCityToken,
        selectedRadiusKm,
    ) {
        val filtered = baseSearchAndFacetMatched.filter { item ->
            if (item.isDraft || item.isArchived) return@filter false
            if (filterStatusCompleted) {
                return@filter item.status == TournamentStatus.COMPLETED
            }
            when (quickFilter) {
                TournamentQuickFilter.ALL -> true
                TournamentQuickFilter.NEARBY -> {
                    val radiusCap = (selectedRadiusKm ?: 50).toDouble()
                    (item.distanceKm != null && item.distanceKm <= radiusCap) ||
                        (homeCityToken.isNotBlank() && item.cityRegion.contains(homeCityToken, ignoreCase = true))
                }
                TournamentQuickFilter.REGISTRATION_OPEN -> item.status == TournamentStatus.REGISTRATION_OPEN
                TournamentQuickFilter.LIVE -> item.status == TournamentStatus.ONGOING
                TournamentQuickFilter.UPCOMING -> item.status == TournamentStatus.REGISTRATION_OPEN
            }
        }
        when (sortOption) {
            TournamentSortOption.NEAREST -> filtered.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            TournamentSortOption.HIGHEST_PRIZE -> filtered.sortedByDescending { it.winnerCashInr }
            TournamentSortOption.LOWEST_FEE -> filtered.sortedBy { it.entryFeeInr }
            TournamentSortOption.RECOMMENDED -> {
                if (quickFilter == TournamentQuickFilter.NEARBY) {
                    filtered.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
                } else {
                    filtered.sortedWith(
                        compareBy<TournamentUnifiedItem>(
                            {
                                when (it.status) {
                                    TournamentStatus.ONGOING -> 0
                                    TournamentStatus.REGISTRATION_OPEN -> 1
                                    TournamentStatus.COMPLETED -> 2
                                    TournamentStatus.DRAFT -> 3
                                }
                            },
                            { it.distanceKm ?: Double.MAX_VALUE },
                            { -it.updatedAtMillis },
                        )
                    )
                }
            }
        }
    }

    val paginatedExploreItems = remember(exploreItems, visibleExploreLimit) {
        exploreItems.take(visibleExploreLimit)
    }

    // My Tournaments divided cleanly into Drafts, Organizing, Participating, Saved
    val myDraftItems = remember(baseSearchAndFacetMatched) {
        baseSearchAndFacetMatched.filter { it.isDraft && it.isOwner }
    }
    val myOrganizingItems = remember(baseSearchAndFacetMatched) {
        baseSearchAndFacetMatched.filter { it.isOwner && !it.isDraft && !it.isArchived }
    }
    val myParticipatingItems = remember(baseSearchAndFacetMatched) {
        baseSearchAndFacetMatched.filter { it.isParticipating && !it.isDraft && !it.isArchived }
    }
    val mySavedItems = remember(baseSearchAndFacetMatched, savedTournamentIds) {
        baseSearchAndFacetMatched.filter { it.id in savedTournamentIds && !it.isDraft }
    }

    val hasActiveAdvancedFilters = filterStatusCompleted ||
        selectedRadiusKm != null ||
        sortOption != TournamentSortOption.RECOMMENDED ||
        filterPlayingFormat != null ||
        filterBallType != null ||
        filterFormat != null ||
        filterCategory != null ||
        maxFeeLimit != null

    val listState = rememberLazyListState()
    val shouldLoadMore by remember(exploreItems.size, visibleExploreLimit, hasMorePublic, isPublicLoading, activeTab) {
        derivedStateOf {
            if (activeTab != DiscoveryMainTab.EXPLORE || isPublicLoading) return@derivedStateOf false
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = layoutInfo.totalItemsCount
            total > 4 && lastVisible >= total - 2 && (visibleExploreLimit < exploreItems.size || hasMorePublic)
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            if (visibleExploreLimit < exploreItems.size) {
                visibleExploreLimit += 10
            } else if (hasMorePublic) {
                visibleExploreLimit += 10
                onLoadMorePublic()
            }
        }
    }

    val shareTournamentInfo: (TournamentUnifiedItem) -> Unit = { item ->
        val formatLabel = playingFormatDisplayName(context, item.playingConditions)
        val shareText = buildString {
            appendLine("${item.name} (${item.category.label} · $formatLabel)")
            appendLine("${item.ballType.displayName} · ${item.oversPerMatch} overs · ${item.format.label}")
            appendLine("Venue: ${item.venue.ifBlank { item.cityRegion }}")
            appendLine("Dates: ${item.startDateLabel}")
            val feeText = if (item.entryFeeInr > 0) "₹${item.entryFeeInr}" else "Free"
            val prizeText = if (item.winnerCashInr > 0) "₹${item.winnerCashInr}" else "Trophy"
            append("Entry: $feeText · Winner Prize: $prizeText")
        }
        CardShareManager.launchTextShare(context, shareText)
    }

    val openTournamentCard: (TournamentUnifiedItem) -> Unit = { item ->
        when {
            item.isDraft && item.isOwner -> onContinueSavedDraft(item.id)
            item.isOwner -> onOpenOrganizerDashboard(item.id)
            else -> onOpenPublicTournament(item.id)
        }
    }

    val resetExploreFilters: () -> Unit = {
        searchQuery = ""
        debouncedQuery = ""
        quickFilter = TournamentQuickFilter.ALL
        filterStatusCompleted = false
        selectedRadiusKm = null
        sortOption = TournamentSortOption.RECOMMENDED
        filterPlayingFormat = null
        filterBallType = null
        filterFormat = null
        filterCategory = null
        filterMaxFeeInput = ""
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
            )

            // Compact Header + Primary Create & Secondary Join with Code actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    CricHubPeriodTitle(
                        text = "Tournaments.",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                        ),
                    )
                    Text(
                        text = "Local cups, prizes & fixtures",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onCreateTournament,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("create_tournament_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Create",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            // Full-width Primary Tabs: Explore | My Tournaments
            TabRow(
                selectedTabIndex = if (activeTab == DiscoveryMainTab.EXPLORE) 0 else 1,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = { HorizontalDivider(color = semantic.cardBorder) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tab(
                    selected = activeTab == DiscoveryMainTab.EXPLORE,
                    onClick = { activeTab = DiscoveryMainTab.EXPLORE },
                    text = {
                        Text(
                            text = "Explore",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (activeTab == DiscoveryMainTab.EXPLORE) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (activeTab == DiscoveryMainTab.EXPLORE) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("tab_explore_tournaments"),
                )
                Tab(
                    selected = activeTab == DiscoveryMainTab.MY_TOURNAMENTS,
                    onClick = { activeTab = DiscoveryMainTab.MY_TOURNAMENTS },
                    text = {
                        Text(
                            text = "My Tournaments",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (activeTab == DiscoveryMainTab.MY_TOURNAMENTS) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (activeTab == DiscoveryMainTab.MY_TOURNAMENTS) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("tab_my_tournaments"),
                )
            }

            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tournaments_lazy_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Offline Banner (Req #20)
                    if (!isOnline) {
                        item(key = "offline_banner") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.gold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.CloudOff,
                                            contentDescription = null,
                                            tint = Color(0xFF92400E),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Offline mode · Showing saved & local cups",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = Color(0xFF78350F),
                                        )
                                    }
                                    TextButton(
                                        onClick = onSyncClick,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text("Retry", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }

                    // Error Banner with Retry (Req #20)
                    if (!publicErrorMessage.isNullOrBlank() && activeTab == DiscoveryMainTab.EXPLORE) {
                        item(key = "public_error_banner") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Couldn't refresh public tournaments",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Text(
                                            text = publicErrorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                onRefreshTournaments()
                                            }
                                        },
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }

                    // Compact Search + Location/Distance Pill + Advanced Filter Trigger
                    item(key = "tournaments_search_row") {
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
                                    .height(40.dp)
                                    .trackTextInputFocus()
                                    .clearFocusOnKeyboardDismiss()
                                    .testTag("tournament_search_input"),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        debouncedQuery = searchQuery.trim()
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
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                                                        text = "Search cups, grounds...",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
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
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                        .clickable { searchQuery = "" },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = CricHubIcons.Close,
                                                        contentDescription = "Clear search",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                            )

                            // Compact Location & Radius Selector Pill
                            Surface(
                                onClick = { showLocationDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedRadiusKm != null) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selectedRadiusKm != null) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                ),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("tournament_location_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Pin,
                                        contentDescription = "Select location and distance",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = buildString {
                                            append(homeCityToken.ifBlank { "Location" }.take(10))
                                            if (selectedRadiusKm != null) append(" · ${selectedRadiusKm}km")
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }

                            // Advanced Filter Bottom Sheet Trigger
                            Surface(
                                onClick = { showAdvancedFilterSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (hasActiveAdvancedFilters) semantic.mintTint else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (hasActiveAdvancedFilters) 1.4.dp else 1.dp,
                                    color = if (hasActiveAdvancedFilters) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                ),
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("tournament_advanced_filters_button"),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Sliders,
                                        contentDescription = "Filter tournaments",
                                        tint = if (hasActiveAdvancedFilters) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    if (hasActiveAdvancedFilters) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Horizontally Scrollable Quick Filters + Playing Format Quick Filters
                    if (activeTab == DiscoveryMainTab.EXPLORE) {
                        item(key = "explore_playing_format_quick_filters") {
                            val quickFormats: List<PlayingFormat?> = buildList {
                                add(null)
                                add(PlayingFormat.SHORT_TO_LONG)
                                add(PlayingFormat.FULL_FAIR_ACTION)
                                add(PlayingFormat.BOX_CRICKET)
                                if (filterPlayingFormat == PlayingFormat.CUSTOM) {
                                    add(PlayingFormat.CUSTOM)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                quickFormats.forEach { pf ->
                                    val selected = filterPlayingFormat == pf
                                    val label = if (pf == null) {
                                        stringResource(R.string.playing_format_all)
                                    } else {
                                        playingFormatDisplayName(context, pf)
                                    }
                                    val tagSuffix = pf?.name?.lowercase() ?: "all"
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            filterPlayingFormat = if (pf != null && selected) null else pf
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            )
                                        },
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("quick_playing_format_$tagSuffix"),
                                    )
                                }
                            }
                        }

                        item(key = "explore_quick_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TournamentQuickFilter.entries.forEach { chip ->
                                    val selected = !filterStatusCompleted && quickFilter == chip
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            filterStatusCompleted = false
                                            quickFilter = chip
                                        },
                                        leadingIcon = if (chip == TournamentQuickFilter.LIVE) {
                                            {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(semantic.liveDot),
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Text(
                                                text = chip.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            )
                                        },
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("quick_filter_${chip.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "my_tournaments_section_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MyTournamentsSectionFilter.entries.forEach { section ->
                                    if (section == MyTournamentsSectionFilter.DRAFTS && !hasSavedDraft && myDraftItems.isEmpty()) {
                                        return@forEach
                                    }
                                    val selected = mySectionFilter == section
                                    FilterChip(
                                        selected = selected,
                                        onClick = { mySectionFilter = section },
                                        label = {
                                            Text(
                                                text = section.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            )
                                        },
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("my_filter_${section.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Active Tab Content
                    if (activeTab == DiscoveryMainTab.EXPLORE) {
                        when {
                            isPublicLoading && exploreItems.isEmpty() -> {
                                items(3, key = { idx -> "skeleton_$idx" }) {
                                    TournamentCardSkeleton()
                                }
                            }
                            exploreItems.isEmpty() -> {
                                item(key = "explore_empty") {
                                    when {
                                        hasActiveAdvancedFilters || quickFilter != TournamentQuickFilter.ALL || debouncedQuery.isNotBlank() -> {
                                            EmptyStateCard(
                                                title = "No matching tournaments.",
                                                description = "No cups matched your current filters in $region.",
                                                icon = CricHubIcons.Search,
                                                actionLabel = "Clear filters",
                                                onAction = resetExploreFilters,
                                            )
                                        }
                                        isGuest && publicTournaments.isEmpty() && localTournaments.isEmpty() -> {
                                            EmptyStateCard(
                                                title = "Discover nearby tournaments.",
                                                description = "Create a local cup offline, or sign in with Google to browse public tournaments around $region.",
                                                icon = CricHubIcons.Globe,
                                                actionLabel = "Continue with Google",
                                                onAction = onOpenAuthUpgrade,
                                            )
                                        }
                                        else -> {
                                            EmptyStateCard(
                                                title = "No tournaments yet.",
                                                description = "Launch the first tournament in $region and invite local teams.",
                                                icon = CricHubIcons.Trophy,
                                                actionLabel = "Create tournament",
                                                onAction = onCreateTournament,
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                // Show featured card for the top highlight when multiple or open/live cup
                                val featured = paginatedExploreItems.first()
                                item(key = "featured_${featured.id}") {
                                    TournamentFeaturedCard(
                                        id = featured.id,
                                        name = featured.name,
                                        category = featured.category,
                                        format = featured.format,
                                        ballType = featured.ballType,
                                        oversPerMatch = featured.oversPerMatch,
                                        maxTeams = featured.maxTeams,
                                        confirmedTeamsCount = featured.confirmedTeamsCount,
                                        venue = featured.venue,
                                        cityRegion = featured.cityRegion,
                                        startDateLabel = featured.startDateLabel,
                                        endDateLabel = featured.endDateLabel,
                                        registrationDeadlineLabel = featured.registrationDeadlineLabel,
                                        entryFeeInr = featured.entryFeeInr,
                                        winnerCashInr = featured.winnerCashInr,
                                        winnerTrophy = featured.winnerTrophy,
                                        runnerUpCashInr = featured.runnerUpCashInr,
                                        runnerUpTrophy = featured.runnerUpTrophy,
                                        bannerUrl = featured.bannerUrl,
                                        status = featured.status,
                                        distanceKm = featured.distanceKm,
                                        isBookmarked = featured.id in savedTournamentIds,
                                        playingConditions = featured.playingConditions,
                                        onToggleBookmark = { onToggleBookmark(featured.id) },
                                        onShareTournament = { shareTournamentInfo(featured) },
                                        onCardClick = { openTournamentCard(featured) },
                                    )
                                }

                                val restItems = paginatedExploreItems.drop(1)
                                items(restItems, key = { it.id }) { item ->
                                    TournamentCompactCard(
                                        id = item.id,
                                        name = item.name,
                                        category = item.category,
                                        format = item.format,
                                        ballType = item.ballType,
                                        oversPerMatch = item.oversPerMatch,
                                        maxTeams = item.maxTeams,
                                        confirmedTeamsCount = item.confirmedTeamsCount,
                                        venue = item.venue,
                                        cityRegion = item.cityRegion,
                                        startDateLabel = item.startDateLabel,
                                        endDateLabel = item.endDateLabel,
                                        registrationDeadlineLabel = item.registrationDeadlineLabel,
                                        entryFeeInr = item.entryFeeInr,
                                        winnerCashInr = item.winnerCashInr,
                                        winnerTrophy = item.winnerTrophy,
                                        runnerUpCashInr = item.runnerUpCashInr,
                                        runnerUpTrophy = item.runnerUpTrophy,
                                        bannerUrl = item.bannerUrl,
                                        status = item.status,
                                        distanceKm = item.distanceKm,
                                        isBookmarked = item.id in savedTournamentIds,
                                        playingConditions = item.playingConditions,
                                        onToggleBookmark = { onToggleBookmark(item.id) },
                                        onShareTournament = { shareTournamentInfo(item) },
                                        onCardClick = { openTournamentCard(item) },
                                    )
                                }

                                if (visibleExploreLimit < exploreItems.size || hasMorePublic) {
                                    item(key = "explore_load_more") {
                                        OutlinedButton(
                                            onClick = {
                                                visibleExploreLimit += 10
                                                if (visibleExploreLimit > exploreItems.size && hasMorePublic) {
                                                    onLoadMorePublic()
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("load_more_tournaments_button"),
                                        ) {
                                            Text("Load more tournaments")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // MY TOURNAMENTS TAB: Drafts, Organizing, Participating, Saved
                        val showDrafts = hasSavedDraft || myDraftItems.isNotEmpty()
                        val wantsDrafts = mySectionFilter == MyTournamentsSectionFilter.ALL || mySectionFilter == MyTournamentsSectionFilter.DRAFTS
                        val wantsOrganizing = mySectionFilter == MyTournamentsSectionFilter.ALL || mySectionFilter == MyTournamentsSectionFilter.ORGANIZING
                        val wantsParticipating = mySectionFilter == MyTournamentsSectionFilter.ALL || mySectionFilter == MyTournamentsSectionFilter.PARTICIPATING
                        val wantsSaved = mySectionFilter == MyTournamentsSectionFilter.ALL || mySectionFilter == MyTournamentsSectionFilter.SAVED

                        if (showDrafts && wantsDrafts) {
                            item(key = "section_drafts_header") {
                                SectionHeadingRow(title = "Drafts", count = (if (hasSavedDraft) 1 else 0) + myDraftItems.size)
                            }
                            if (hasSavedDraft) {
                                item(key = "wizard_draft_banner") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semantic.mintTint,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "UNFINISHED WIZARD DRAFT",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = "Resume setup or discard draft.",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                TextButton(
                                                    onClick = onDiscardLocalDraft,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("discard_local_draft_button"),
                                                ) {
                                                    Text("Discard")
                                                }
                                                Button(
                                                    onClick = onContinueDraft,
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("resume_local_draft_button"),
                                                ) {
                                                    Text("Resume")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            items(myDraftItems, key = { "draft_${it.id}" }) { draftItem ->
                                OrganizerTournamentSummaryCard(
                                    id = draftItem.id,
                                    name = draftItem.name,
                                    category = draftItem.category,
                                    venue = draftItem.venue,
                                    cityRegion = draftItem.cityRegion,
                                    startDateLabel = draftItem.startDateLabel,
                                    endDateLabel = draftItem.endDateLabel,
                                    maxTeams = draftItem.maxTeams,
                                    confirmedTeamsCount = draftItem.confirmedTeamsCount,
                                    pendingRegistrationsCount = 0,
                                    collectedFeesInr = 0,
                                    outstandingFeesInr = 0,
                                    upcomingFixtureSummary = null,
                                    bannerUrl = draftItem.bannerUrl,
                                    status = draftItem.status,
                                    isDraft = true,
                                    playingConditions = draftItem.playingConditions,
                                    onCardClick = { onContinueSavedDraft(draftItem.id) },
                                    onAddTeam = {},
                                    onRecordPayment = {},
                                    onManageFixtures = {},
                                    onShareTournament = {},
                                    onContinueDraft = { onContinueSavedDraft(draftItem.id) },
                                )
                            }
                        }

                        if (wantsOrganizing && myOrganizingItems.isNotEmpty()) {
                            item(key = "section_organizing_header") {
                                SectionHeadingRow(title = "Organizing", count = myOrganizingItems.size)
                            }
                            items(myOrganizingItems, key = { "org_${it.id}" }) { item ->
                                OrganizerTournamentSummaryCard(
                                    id = item.id,
                                    name = item.name,
                                    category = item.category,
                                    venue = item.venue,
                                    cityRegion = item.cityRegion,
                                    startDateLabel = item.startDateLabel,
                                    endDateLabel = item.endDateLabel,
                                    maxTeams = item.maxTeams,
                                    confirmedTeamsCount = item.confirmedTeamsCount,
                                    pendingRegistrationsCount = item.pendingRegistrationsCount,
                                    collectedFeesInr = item.collectedFeesInr ?: 0,
                                    outstandingFeesInr = item.outstandingFeesInr ?: 0,
                                    upcomingFixtureSummary = item.upcomingFixtureSummary,
                                    bannerUrl = item.bannerUrl,
                                    status = item.status,
                                    isDraft = false,
                                    playingConditions = item.playingConditions,
                                    onCardClick = { onOpenOrganizerDashboard(item.id) },
                                    onAddTeam = { onOpenOrganizerSection(item.id, "TEAMS") },
                                    onRecordPayment = { onOpenOrganizerSection(item.id, "FINANCE") },
                                    onManageFixtures = { onOpenOrganizerSection(item.id, "FIXTURES") },
                                    onShareTournament = { shareTournamentInfo(item) },
                                )
                            }
                        }

                        if (wantsParticipating && myParticipatingItems.isNotEmpty()) {
                            item(key = "section_participating_header") {
                                SectionHeadingRow(title = "Participating", count = myParticipatingItems.size)
                            }
                            items(myParticipatingItems, key = { "part_${it.id}" }) { item ->
                                TournamentCompactCard(
                                    id = item.id,
                                    name = item.name,
                                    category = item.category,
                                    format = item.format,
                                    ballType = item.ballType,
                                    oversPerMatch = item.oversPerMatch,
                                    maxTeams = item.maxTeams,
                                    confirmedTeamsCount = item.confirmedTeamsCount,
                                    venue = item.venue,
                                    cityRegion = item.cityRegion,
                                    startDateLabel = item.startDateLabel,
                                    endDateLabel = item.endDateLabel,
                                    registrationDeadlineLabel = item.registrationDeadlineLabel,
                                    entryFeeInr = item.entryFeeInr,
                                    winnerCashInr = item.winnerCashInr,
                                    winnerTrophy = item.winnerTrophy,
                                    runnerUpCashInr = item.runnerUpCashInr,
                                    runnerUpTrophy = item.runnerUpTrophy,
                                    bannerUrl = item.bannerUrl,
                                    status = item.status,
                                    distanceKm = item.distanceKm,
                                    isBookmarked = item.id in savedTournamentIds,
                                    playingConditions = item.playingConditions,
                                    onToggleBookmark = { onToggleBookmark(item.id) },
                                    onShareTournament = { shareTournamentInfo(item) },
                                    onCardClick = { openTournamentCard(item) },
                                )
                            }
                        }

                        if (wantsSaved && mySavedItems.isNotEmpty()) {
                            item(key = "section_saved_header") {
                                SectionHeadingRow(title = "Saved", count = mySavedItems.size)
                            }
                            items(mySavedItems, key = { "saved_${it.id}" }) { item ->
                                TournamentCompactCard(
                                    id = item.id,
                                    name = item.name,
                                    category = item.category,
                                    format = item.format,
                                    ballType = item.ballType,
                                    oversPerMatch = item.oversPerMatch,
                                    maxTeams = item.maxTeams,
                                    confirmedTeamsCount = item.confirmedTeamsCount,
                                    venue = item.venue,
                                    cityRegion = item.cityRegion,
                                    startDateLabel = item.startDateLabel,
                                    endDateLabel = item.endDateLabel,
                                    registrationDeadlineLabel = item.registrationDeadlineLabel,
                                    entryFeeInr = item.entryFeeInr,
                                    winnerCashInr = item.winnerCashInr,
                                    winnerTrophy = item.winnerTrophy,
                                    runnerUpCashInr = item.runnerUpCashInr,
                                    runnerUpTrophy = item.runnerUpTrophy,
                                    bannerUrl = item.bannerUrl,
                                    status = item.status,
                                    distanceKm = item.distanceKm,
                                    isBookmarked = true,
                                    playingConditions = item.playingConditions,
                                    onToggleBookmark = { onToggleBookmark(item.id) },
                                    onShareTournament = { shareTournamentInfo(item) },
                                    onCardClick = { openTournamentCard(item) },
                                )
                            }
                        }

                        val visibleMyCount = (if (wantsDrafts && showDrafts) 1 else 0) +
                            (if (wantsOrganizing) myOrganizingItems.size else 0) +
                            (if (wantsParticipating) myParticipatingItems.size else 0) +
                            (if (wantsSaved) mySavedItems.size else 0)

                        if (visibleMyCount == 0) {
                            item(key = "my_tournaments_empty") {
                                val (title, desc, actionLabel) = when (mySectionFilter) {
                                    MyTournamentsSectionFilter.ORGANIZING -> Triple(
                                        "No organized tournaments",
                                        "Create a tournament to manage teams, entry fees, and match fixtures.",
                                        "Create tournament",
                                    )
                                    MyTournamentsSectionFilter.PARTICIPATING -> Triple(
                                        "Not registered in any cup",
                                        "Explore open tournaments and request a team slot.",
                                        "Explore tournaments",
                                    )
                                    MyTournamentsSectionFilter.SAVED -> Triple(
                                        "No saved tournaments",
                                        "Bookmark tournaments in Explore to keep track of deadlines and prizes.",
                                        "Explore tournaments",
                                    )
                                    else -> Triple(
                                        "No tournaments here yet",
                                        "Create a tournament or bookmark cups from Explore.",
                                        "Create tournament",
                                    )
                                }
                                EmptyStateCard(
                                    title = title,
                                    description = desc,
                                    icon = CricHubIcons.Trophy,
                                    actionLabel = actionLabel,
                                    onAction = {
                                        if (mySectionFilter == MyTournamentsSectionFilter.PARTICIPATING ||
                                            mySectionFilter == MyTournamentsSectionFilter.SAVED
                                        ) {
                                            activeTab = DiscoveryMainTab.EXPLORE
                                        } else {
                                            onCreateTournament()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdvancedFilterSheet) {
        TournamentFilterBottomSheet(
            quickFilter = quickFilter,
            filterStatusCompleted = filterStatusCompleted,
            selectedRadiusKm = selectedRadiusKm,
            sortOption = sortOption,
            filterPlayingFormat = filterPlayingFormat,
            filterBallType = filterBallType,
            filterFormat = filterFormat,
            filterCategory = filterCategory,
            filterMaxFeeInput = filterMaxFeeInput,
            onSelectQuickFilter = { quickFilter = it },
            onToggleCompleted = { filterStatusCompleted = it },
            onSelectRadiusKm = { selectedRadiusKm = it },
            onSelectSortOption = { sortOption = it },
            onSelectPlayingFormat = { filterPlayingFormat = it },
            onSelectBallType = { filterBallType = it },
            onSelectFormat = { filterFormat = it },
            onSelectCategory = { filterCategory = it },
            onMaxFeeInputChange = { filterMaxFeeInput = it },
            onResetAll = resetExploreFilters,
            onDismiss = { showAdvancedFilterSheet = false },
        )
    }

    if (showLocationDialog) {
        TournamentLocationDistanceDialog(
            currentRegion = region,
            selectedRadiusKm = selectedRadiusKm,
            onSelectLocation = onUpdateLocation,
            onSelectRadiusKm = { selectedRadiusKm = it },
            onDismiss = { showLocationDialog = false },
        )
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
