package com.crichub.app.feature.explore

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.SelectablePlayingFormats
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.feature.home.HomeBoundaryTournamentCardModel
import com.crichub.app.feature.matches.ExploreMatchScoreCard
import com.crichub.app.feature.shared.ExplorePublicMatchItem
import com.crichub.app.feature.tournaments.PublicTournamentCard
import com.crichub.app.feature.tournaments.TournamentQuickFilter
import com.crichub.app.feature.tournaments.TournamentSortOption

enum class ExploreSection(val labelRes: Int) {
    TOURNAMENTS(R.string.explore_tab_tournaments),
    MATCHES(R.string.explore_tab_matches),
}

enum class ExploreMatchStatusFilter(val labelRes: Int) {
    ALL(R.string.matches_filter_all),
    LIVE(R.string.matches_filter_live),
    UPCOMING(R.string.matches_filter_upcoming),
    COMPLETED(R.string.matches_filter_completed),
}

data class ExploreTournamentsFilterState(
    val searchQuery: String = "",
    val quickFilter: TournamentQuickFilter = TournamentQuickFilter.ALL,
    val filterStatusCompleted: Boolean = false,
    val selectedRadiusKm: Int? = null,
    val sortOption: TournamentSortOption = TournamentSortOption.RECOMMENDED,
    val filterPlayingFormat: PlayingFormat? = null,
    val filterBallType: BallType? = null,
    val filterFormat: TournamentFormat? = null,
    val filterCategory: TournamentCategory? = null,
    val filterMaxFeeInput: String = "",
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            quickFilter.takeIf { it != TournamentQuickFilter.ALL },
            true.takeIf { filterStatusCompleted },
            selectedRadiusKm,
            filterPlayingFormat,
            filterBallType,
            filterFormat,
            filterCategory,
            filterMaxFeeInput.takeIf { it.isNotBlank() },
        ).size
}

data class ExploreMatchesFilterState(
    val searchQuery: String = "",
    val statusFilter: ExploreMatchStatusFilter = ExploreMatchStatusFilter.ALL,
    val filterPlayingFormat: PlayingFormat? = null,
    val filterBallType: BallType? = null,
    val filterLocalityQuery: String = "",
    val filterTournamentId: String? = null,
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            filterPlayingFormat,
            filterBallType,
            filterLocalityQuery.takeIf { it.isNotBlank() },
            filterTournamentId,
        ).size
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreMatchesFilterBottomSheet(
    state: ExploreMatchesFilterState,
    availableTournaments: List<Pair<String, String>>,
    onUpdateState: (ExploreMatchesFilterState) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    title = "Filter public matches",
                    onDismiss = onDismiss,
                )

                CricHubOutlinedTextField(
                    value = state.filterLocalityQuery,
                    onValueChange = { onUpdateState(state.copy(filterLocalityQuery = it)) },
                    label = { Text("Ground or locality") },
                    placeholder = { Text("Any locality") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.playing_format_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.filterPlayingFormat == null,
                        onClick = { onUpdateState(state.copy(filterPlayingFormat = null)) },
                        label = { Text(stringResource(R.string.playing_format_all)) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                    SelectablePlayingFormats.forEach { pf ->
                        FilterChip(
                            selected = state.filterPlayingFormat == pf,
                            onClick = {
                                onUpdateState(
                                    state.copy(filterPlayingFormat = if (state.filterPlayingFormat == pf) null else pf)
                                )
                            },
                            label = { Text(playingFormatDisplayName(context, pf)) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("Ball type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BallType.entries.forEach { ball ->
                        FilterChip(
                            selected = state.filterBallType == ball,
                            onClick = {
                                onUpdateState(
                                    state.copy(filterBallType = if (state.filterBallType == ball) null else ball)
                                )
                            },
                            label = { Text(ball.displayName) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                if (availableTournaments.isNotEmpty()) {
                    Text("Tournament", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.filterTournamentId == null,
                            onClick = { onUpdateState(state.copy(filterTournamentId = null)) },
                            label = { Text("All") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        availableTournaments.forEach { (id, name) ->
                            FilterChip(
                                selected = state.filterTournamentId == id,
                                onClick = {
                                    onUpdateState(
                                        state.copy(filterTournamentId = if (state.filterTournamentId == id) null else id)
                                    )
                                },
                                label = { Text(name) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onUpdateState(
                                ExploreMatchesFilterState(searchQuery = state.searchQuery)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Reset all")
                    }
                    Button(
                        onClick = onDismiss,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreSavedBottomSheet(
    savedTournaments: List<HomeBoundaryTournamentCardModel>,
    savedMatches: List<ExplorePublicMatchItem>,
    onToggleBookmarkTournament: (String) -> Unit,
    onToggleBookmarkMatch: (String) -> Unit,
    onShareTournament: (HomeBoundaryTournamentCardModel) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenMatch: (ExplorePublicMatchItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            CricHubBottomSheetHeader(
                title = stringResource(R.string.explore_saved_title),
                onDismiss = onDismiss,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            if (savedTournaments.isEmpty() && savedMatches.isEmpty()) {
                EmptyStateCard(
                    title = stringResource(R.string.explore_saved_empty_title),
                    description = stringResource(R.string.explore_saved_empty_desc),
                    icon = CricHubIcons.Bookmark,
                )
                Spacer(modifier = Modifier.height(24.dp))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (savedTournaments.isNotEmpty()) {
                        item(key = "saved_tournaments_hdr") {
                            Text(
                                text = stringResource(R.string.explore_tab_tournaments),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        items(savedTournaments, key = { "saved_t_${it.id}" }) { model ->
                            PublicTournamentCard(
                                model = model,
                                isBookmarked = true,
                                onToggleBookmark = { onToggleBookmarkTournament(model.id) },
                                onShareTournament = { onShareTournament(model) },
                                onClick = {
                                    onDismiss()
                                    onOpenTournament(model.id)
                                },
                            )
                        }
                    }
                    if (savedMatches.isNotEmpty()) {
                        item(key = "saved_matches_hdr") {
                            Text(
                                text = stringResource(R.string.explore_tab_matches),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        items(savedMatches, key = { "saved_m_${it.card.matchId}" }) { item ->
                            ExploreMatchScoreCard(
                                item = item,
                                isBookmarked = true,
                                onToggleBookmark = { onToggleBookmarkMatch(item.card.matchId) },
                                onActionClick = {
                                    onDismiss()
                                    onOpenMatch(item)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
