package com.crichub.app.feature.matches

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
import com.crichub.app.R
import com.crichub.app.core.common.STALE_LIVE_MATCH_DEFAULT_HOURS
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.DiscoveryEntryBanner
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.SelectablePlayingFormats
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.clearFocusOnKeyboardDismiss
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.trackTextInputFocus
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.feature.shared.PersonalMatchItem
import com.crichub.app.ui.theme.CricHubThemeTokens

private enum class PersonalMatchFilter(val labelRes: Int) {
    ALL(R.string.matches_filter_all),
    LIVE(R.string.matches_filter_live),
    UPCOMING(R.string.matches_filter_upcoming),
    COMPLETED(R.string.matches_filter_completed),
    DRAFT(R.string.matches_filter_draft),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesListScreen(
    region: String,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    matches: List<MatchOverview>,
    localTournaments: List<TournamentOverview> = emptyList(),
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    selfPlayerProfile: PlayerProfile? = null,
    onChangeRegion: () -> Unit,
    onSyncClick: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    onExploreMatches: () -> Unit = {},
    currentAuthUid: String? = null,
    userDisplayName: String = "",
    userPhotoUrl: String? = null,
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    onProfileClick: (() -> Unit)? = null,
    staleLiveMatchHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
    onAbandonMatch: (String) -> Unit = {},
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedStatusFilter by remember { mutableStateOf(PersonalMatchFilter.ALL) }
    var filterBallType by remember { mutableStateOf<BallType?>(null) }
    var filterPlayingFormat by remember { mutableStateOf<PlayingFormat?>(null) }

    val personalMatches = remember(matches, localTournaments, matchPlayers, currentAuthUid, selfPlayerProfile, staleLiveMatchHours) {
        CricHubParticipationResolver.resolvePersonalMatches(
            localMatches = matches,
            localTournaments = localTournaments,
            matchPlayers = matchPlayers,
            currentAuthUid = currentAuthUid,
            selfPlayerProfile = selfPlayerProfile,
            staleThresholdHours = staleLiveMatchHours,
        )
    }

    val hasDrafts = remember(personalMatches) { personalMatches.any { it.isDraft } }

    val availableTabs = remember(hasDrafts) {
        buildList {
            add(PersonalMatchFilter.ALL)
            add(PersonalMatchFilter.LIVE)
            add(PersonalMatchFilter.UPCOMING)
            add(PersonalMatchFilter.COMPLETED)
            if (hasDrafts) add(PersonalMatchFilter.DRAFT)
        }
    }

    val filtered = remember(personalMatches, selectedStatusFilter, searchQuery, filterBallType, filterPlayingFormat) {
        personalMatches.filter { item ->
            val st = item.overview.scoreState.status
            val matchesStatus = when (selectedStatusFilter) {
                PersonalMatchFilter.ALL -> true
                PersonalMatchFilter.LIVE -> !item.isInactive && (
                    st == MatchStatus.LIVE ||
                        st == MatchStatus.INNINGS_BREAK ||
                        st == MatchStatus.INTERRUPTED
                    )
                PersonalMatchFilter.UPCOMING -> st == MatchStatus.SCHEDULED && !item.isDraft
                PersonalMatchFilter.COMPLETED -> st == MatchStatus.COMPLETED || st == MatchStatus.ABANDONED
                PersonalMatchFilter.DRAFT -> item.isDraft
            }
            val entity = item.overview.entity
            val matchesBall = filterBallType == null ||
                entity.ballType.equals(filterBallType?.name, ignoreCase = true) ||
                entity.ballType.equals(filterBallType?.displayName, ignoreCase = true)
            val matchesFormat = filterPlayingFormat == null ||
                item.overview.scoreState.setup.playingFormat == filterPlayingFormat
            val matchesQuery = searchQuery.isBlank() ||
                entity.title.contains(searchQuery, ignoreCase = true) ||
                entity.teamAName.contains(searchQuery, ignoreCase = true) ||
                entity.teamBName.contains(searchQuery, ignoreCase = true) ||
                entity.venue.contains(searchQuery, ignoreCase = true) ||
                (item.tournamentName?.contains(searchQuery, ignoreCase = true) == true)

            matchesStatus && matchesBall && matchesFormat && matchesQuery
        }
    }

    val otherGroupLabel = stringResource(R.string.matches_group_independent)
    val groupedSections = remember(filtered, otherGroupLabel) {
        groupMatchesByTournament(
            items = filtered,
            tournamentIdSelector = { it.overview.entity.tournamentId },
            tournamentNameSelector = { it.tournamentName },
            fallbackGroupLabel = otherGroupLabel,
        )
    }

    fun openMatch(item: PersonalMatchItem) {
        val id = item.overview.entity.id
        val status = item.overview.scoreState.status
        when {
            status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED -> onOpenResult(id)
            item.canScore -> onResumeScoring(id)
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CricHubPeriodTitle(
                            text = stringResource(R.string.matches_personal_title),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = stringResource(R.string.matches_personal_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onQuickMatch,
                            shape = RoundedCornerShape(999.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = semantic.scoreboardBg,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("matches_quick_match_btn"),
                        ) {
                            Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.home_quick_match),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        OutlinedButton(
                            onClick = onStandardMatch,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("matches_standard_match_btn"),
                        ) {
                            Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.home_standard_match),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Search + Filter Sheet trigger
                item {
                    val hasFilters = filterBallType != null || filterPlayingFormat != null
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
                                .testTag("matches_search_input"),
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
                                                    text = stringResource(R.string.matches_search_hint),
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
                                                    .testTag("matches_clear_search_button"),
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
                            onClick = { showFilterSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            color = if (hasFilters) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (hasFilters) 1.4.dp else 1.dp,
                                color = if (hasFilters) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .size(42.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("matches_filter_button"),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Sliders,
                                    contentDescription = stringResource(R.string.explore_filter_button_cd),
                                    tint = if (hasFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Primary Filter Row: All | Live | Upcoming | Completed (+ Draft when available) (Figma segmented pill style)
                item {
                    com.crichub.app.core.designsystem.CricHubFilterChipRow(
                        options = availableTabs,
                        selectedOption = selectedStatusFilter,
                        onOptionSelected = { selectedStatusFilter = it },
                        labelProvider = { stringResource(it.labelRes) },
                        isLiveOption = { it == PersonalMatchFilter.LIVE },
                        testTagProvider = { "matches_filter_${it.name.lowercase()}" },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        val isUnfilteredEmpty = selectedStatusFilter == PersonalMatchFilter.ALL &&
                            searchQuery.isBlank() &&
                            filterBallType == null &&
                            filterPlayingFormat == null
                        EmptyStateCard(
                            title = stringResource(
                                if (isUnfilteredEmpty) R.string.matches_empty_personal_title else R.string.matches_empty_filtered_title
                            ),
                            description = stringResource(R.string.matches_empty_personal_desc),
                            icon = CricHubIcons.Matches,
                            actionLabel = stringResource(R.string.home_quick_match),
                            onAction = onQuickMatch,
                            secondaryActionLabel = stringResource(R.string.matches_explore_cta),
                            onSecondaryAction = onExploreMatches,
                            primaryActionTestTag = "matches_empty_quick_match",
                            secondaryActionTestTag = "matches_empty_explore_cta",
                        )
                    }
                } else {
                    val hasTournamentGroup = groupedSections.any { it.isTournamentGroup }
                    items(groupedSections, key = { "personal_group_${it.groupKey}" }) { section ->
                        com.crichub.app.core.designsystem.CricHubCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (hasTournamentGroup || section.isTournamentGroup) {
                                    TournamentMatchGroupHeader(
                                        title = section.headerTitle,
                                        matchCount = section.items.size,
                                        testTag = "matches_group_header_${section.groupKey}",
                                    )
                                    androidx.compose.material3.HorizontalDivider(color = semantic.cardBorder)
                                }
                                section.items.forEachIndexed { idx, item ->
                                    PersonalMatchScoreCard(
                                        item = item,
                                        onActionClick = { openMatch(item) },
                                        onMarkAbandoned = { onAbandonMatch(item.overview.entity.id) },
                                        flatInGroup = true,
                                    )
                                    if (idx < section.items.lastIndex) {
                                        androidx.compose.material3.HorizontalDivider(color = semantic.cardBorder)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "matches_explore_entry") {
                        DiscoveryEntryBanner(
                            title = stringResource(R.string.tournaments_discovery_title),
                            subtitle = stringResource(R.string.matches_empty_personal_desc),
                            actionLabel = stringResource(R.string.matches_explore_cta),
                            onClick = onExploreMatches,
                            actionTestTag = "explore_other_matches_cta",
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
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
                        title = "Filter matches",
                        onDismiss = { showFilterSheet = false },
                    )

                    Text("Status", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableTabs.forEach { tab ->
                            FilterChip(
                                selected = selectedStatusFilter == tab,
                                onClick = { selectedStatusFilter = tab },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    Text("Ball type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BallType.entries.forEach { b ->
                            FilterChip(
                                selected = filterBallType == b,
                                onClick = { filterBallType = if (filterBallType == b) null else b },
                                label = { Text(b.displayName) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    Text(stringResource(R.string.playing_format_label), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectablePlayingFormats.forEach { pf ->
                            FilterChip(
                                selected = filterPlayingFormat == pf,
                                onClick = { filterPlayingFormat = if (filterPlayingFormat == pf) null else pf },
                                label = { Text(playingFormatDisplayName(context, pf)) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedStatusFilter = PersonalMatchFilter.ALL
                                filterBallType = null
                                filterPlayingFormat = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Reset all")
                        }
                        Button(
                            onClick = { showFilterSheet = false },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Apply filters")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
