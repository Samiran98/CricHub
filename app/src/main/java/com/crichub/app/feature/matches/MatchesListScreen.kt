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
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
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
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.feature.home.HomeMatchCard
import com.crichub.app.ui.theme.CricHubThemeTokens

private enum class MatchFilterTab(val label: String) {
    ALL("All"),
    LIVE("Live"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesListScreen(
    region: String,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    matches: List<MatchOverview>,
    onChangeRegion: () -> Unit,
    onSyncClick: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    currentAuthUid: String? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedStatusFilter by remember { mutableStateOf(MatchFilterTab.ALL) }
    var filterBallType by remember { mutableStateOf<BallType?>(null) }
    var filterPlayingFormat by remember { mutableStateOf<PlayingFormat?>(null) }

    val filtered = remember(matches, selectedStatusFilter, searchQuery, filterBallType, filterPlayingFormat) {
        matches.filter { m ->
            val matchesStatus = when (selectedStatusFilter) {
                MatchFilterTab.ALL -> true
                MatchFilterTab.LIVE -> m.scoreState.status == MatchStatus.LIVE ||
                    m.scoreState.status == MatchStatus.INNINGS_BREAK ||
                    m.scoreState.status == MatchStatus.INTERRUPTED
                MatchFilterTab.UPCOMING -> m.scoreState.status == MatchStatus.SCHEDULED
                MatchFilterTab.COMPLETED -> m.scoreState.status == MatchStatus.COMPLETED ||
                    m.scoreState.status == MatchStatus.ABANDONED
            }
            val matchesBall = filterBallType == null ||
                m.entity.ballType.equals(filterBallType?.name, ignoreCase = true) ||
                m.entity.ballType.equals(filterBallType?.displayName, ignoreCase = true)
            val matchesFormat = filterPlayingFormat == null ||
                m.scoreState.setup.playingFormat == filterPlayingFormat
            val matchesQuery = searchQuery.isBlank() ||
                m.entity.title.contains(searchQuery, ignoreCase = true) ||
                m.entity.teamAName.contains(searchQuery, ignoreCase = true) ||
                m.entity.teamBName.contains(searchQuery, ignoreCase = true) ||
                m.entity.venue.contains(searchQuery, ignoreCase = true) ||
                m.entity.matchType.contains(searchQuery, ignoreCase = true)

            matchesStatus && matchesBall && matchesFormat && matchesQuery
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
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CricHubPeriodTitle(
                            text = "Your matches.",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Live scoreboards, upcoming fixtures, and finished games.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onQuickMatch,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("matches_quick_match_btn"),
                        ) {
                            Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Quick Match", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                        OutlinedButton(
                            onClick = onStandardMatch,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("matches_standard_match_btn"),
                        ) {
                            Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Standard", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                }

                // Single compact row: Search + Filter button (42.dp height)
                item {
                    val hasFilters = selectedStatusFilter != MatchFilterTab.ALL || filterBallType != null || filterPlayingFormat != null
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
                                                    text = "Search matches, teams, venues...",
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
                                    contentDescription = "Filter matches",
                                    tint = if (hasFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (selectedStatusFilter == MatchFilterTab.ALL && searchQuery.isBlank() && filterBallType == null && filterPlayingFormat == null) {
                                "No matches recorded yet."
                            } else {
                                "No matches matching filters."
                            },
                            description = "Create a 30-second Quick Match or schedule a full Standard Match.",
                            icon = CricHubIcons.Matches,
                            actionLabel = "Start Quick Match",
                            onAction = onQuickMatch,
                        )
                    }
                } else {
                    items(filtered, key = { it.entity.id }) { m ->
                        val status = m.scoreState.status
                        val isTerminal = status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED
                        HomeMatchCard(
                            overview = m,
                            primaryActionLabel = if (isTerminal) "Result" else "Score",
                            onPrimaryAction = {
                                if (isTerminal) onOpenResult(m.entity.id)
                                else onResumeScoring(m.entity.id)
                            },
                            onCardClick = {
                                if (isTerminal) onOpenResult(m.entity.id)
                                else onOpenSpectator(m.entity.id)
                            },
                            currentAuthUid = currentAuthUid,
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
                        MatchFilterTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedStatusFilter == tab,
                                onClick = { selectedStatusFilter = tab },
                                label = { Text(tab.label) },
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
                                selectedStatusFilter = MatchFilterTab.ALL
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
