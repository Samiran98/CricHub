package com.crichub.app.feature.home

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.STALE_LIVE_MATCH_DEFAULT_HOURS
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.MatchStatusBadge
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerCareerStats
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    displayName: String,
    isGuest: Boolean,
    region: String,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    matches: List<MatchOverview>,
    tournaments: List<TournamentOverview>,
    publicLiveMatches: List<FirestoreMatch>,
    publicTournaments: List<FirestoreTournament>,
    onChangeRegion: (String) -> Unit,
    onUpdateLocation: (Double, Double, String) -> Unit,
    onRequestLocationPermission: (onGranted: () -> Unit) -> Unit,
    onSyncNow: () -> Unit,
    onStartMatchFlow: () -> Unit,
    onQuickMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onOpenTeams: () -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onResumeMatch: (String) -> Unit,
    onOpenMatchSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    currentAuthUid: String? = null,
    userLatitude: Double? = null,
    userLongitude: Double? = null,
    teams: List<TeamEntity> = emptyList(),
    savedTournamentIds: Set<String> = emptySet(),
    isOnline: Boolean = true,
    playerProfile: PlayerProfile? = null,
    playerCareerStats: PlayerCareerStats? = null,
    onOpenPlayerProfile: (String) -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    userPhotoUrl: String? = null,
    onToggleBookmarkTournament: ((String) -> Unit)? = null,
    onOpenExploreTab: () -> Unit = onOpenTournamentsTab,
    onViewLiveMatchesExplore: (() -> Unit)? = null,
    onOpenProfilePage: (() -> Unit)? = null,
    staleLiveMatchHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
) {
    val semantic = CricHubThemeTokens.colors

    val currentLocale = Locale.getDefault()
    val dateString = remember(currentLocale) {
        SimpleDateFormat("EEEE, d MMMM", currentLocale).format(Date())
    }
    val greetingRes = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> R.string.greeting_morning
            hour < 17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }
    val timeGreeting = stringResource(greetingRes)
    val defaultCricketer = stringResource(R.string.greeting_cricketer)
    val greetingFirstName = remember(displayName, isGuest, defaultCricketer) {
        if (isGuest || displayName.equals("Guest Scorer", ignoreCase = true)) {
            defaultCricketer
        } else {
            displayName.trim().substringBefore(' ').ifBlank { defaultCricketer }
        }
    }

    val liveMatchCards = remember(
        matches,
        publicLiveMatches,
        teams,
        tournaments,
        publicTournaments,
        savedTournamentIds,
        currentAuthUid,
        userLatitude,
        userLongitude,
        region,
        staleLiveMatchHours,
    ) {
        HomeDashboardMapper.buildPrioritizedLiveMatches(
            localMatches = matches,
            remoteLiveMatches = publicLiveMatches,
            teams = teams,
            localTournaments = tournaments,
            publicTournaments = publicTournaments,
            savedTournamentIds = savedTournamentIds,
            currentAuthUid = currentAuthUid,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            userRegion = region,
            maxCount = 3,
            staleThresholdHours = staleLiveMatchHours,
        )
    }

    val boundaryTournamentCards = remember(
        tournaments,
        publicTournaments,
        userLatitude,
        userLongitude,
        region,
    ) {
        HomeDashboardMapper.buildPrioritizedBoundaryTournaments(
            localTournaments = tournaments,
            publicTournaments = publicTournaments,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            userRegion = region,
            maxCount = 3,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 1. Existing application header
        CricHubHomeTopBar(
            region = region,
            syncState = syncVisualState,
            pendingCount = pendingSyncCount,
            onRegionClick = { onChangeRegion(region) },
            onSyncClick = { if (isGuest) onOpenAuthUpgrade() else onSyncNow() },
            displayName = displayName,
            photoUrl = userPhotoUrl,
            unreadNotificationsCount = unreadNotificationsCount,
            onNotificationsClick = onNotificationsClick,
            onProfileClick = onOpenProfilePage,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 2. Existing personalized welcome message, greeting & date
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = dateString,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CricHubPeriodTitle(
                        text = "$timeGreeting, $greetingFirstName.",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.home_ready_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 3. Existing "Every ground. Every game." hero card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(semantic.scoreboardBg)
                        .padding(20.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(width = 148.dp, height = 154.dp),
                    ) {
                        val cx = size.width * 0.72f
                        val cy = size.height * 0.62f

                        rotate(degrees = -16f, pivot = Offset(cx, cy)) {
                            drawOval(
                                color = Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(cx - 72.dp.toPx(), cy - 52.dp.toPx()),
                                size = Size(144.dp.toPx(), 104.dp.toPx()),
                                style = Stroke(
                                    width = 1.1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                                ),
                            )
                            drawOval(
                                color = Color.White.copy(alpha = 0.14f),
                                topLeft = Offset(cx - 54.dp.toPx(), cy - 38.dp.toPx()),
                                size = Size(108.dp.toPx(), 76.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }

                        rotate(degrees = -26f, pivot = Offset(cx - 4.dp.toPx(), cy + 2.dp.toPx())) {
                            drawRoundRect(
                                color = Color(0xFF284D3B),
                                topLeft = Offset(cx - 17.dp.toPx(), cy - 46.dp.toPx()),
                                size = Size(26.dp.toPx(), 88.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.28f),
                                start = Offset(cx - 17.dp.toPx(), cy - 32.dp.toPx()),
                                end = Offset(cx + 9.dp.toPx(), cy - 32.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }

                        val stumpBaseY = cy - 42.dp.toPx()
                        val stumpTopY = cy - 58.dp.toPx()
                        val stumpStartX = cx - 10.dp.toPx()
                        for (i in 0..2) {
                            val sx = stumpStartX + (i * 5.dp.toPx())
                            drawLine(
                                color = Color.White.copy(alpha = 0.85f),
                                start = Offset(sx, stumpTopY),
                                end = Offset(sx, stumpBaseY),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                        drawLine(
                            color = Color.White.copy(alpha = 0.85f),
                            start = Offset(stumpStartX - 1.dp.toPx(), stumpTopY),
                            end = Offset(stumpStartX + 11.dp.toPx(), stumpTopY),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        val batPivot = Offset(cx + 22.dp.toPx(), cy + 20.dp.toPx())
                        rotate(degrees = 36f, pivot = batPivot) {
                            drawRoundRect(
                                color = CoinGold.copy(alpha = 0.85f),
                                topLeft = Offset(batPivot.x - 8.dp.toPx(), batPivot.y - 26.dp.toPx()),
                                size = Size(16.dp.toPx(), 48.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx()),
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.8f),
                                start = Offset(batPivot.x, batPivot.y + 22.dp.toPx()),
                                end = Offset(batPivot.x, batPivot.y + 38.dp.toPx()),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        val ballCenter = Offset(cx - 32.dp.toPx(), cy + 12.dp.toPx())
                        drawCircle(
                            color = Color(0xFF7FA94C),
                            radius = 8.5.dp.toPx(),
                            center = ballCenter,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.45f),
                            radius = 6.dp.toPx(),
                            center = ballCenter,
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
                            ),
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(0.74f),
                    ) {
                        Text(
                            text = stringResource(R.string.home_hero_eyebrow),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                            ),
                            color = semantic.scoreboardMuted,
                        )
                        Text(
                            text = stringResource(R.string.home_hero_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = semantic.scoreboardText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onStartMatchFlow,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.limeAccent,
                                contentColor = semantic.limeInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_start_match_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Plus,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.home_start_match),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = CricHubIcons.ArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // 4. Existing 3 Quick-Action Icons
            item {
                CricHubCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HomeShortcutTile(
                            title = stringResource(R.string.home_action_create_tournament),
                            icon = CricHubIcons.Trophy,
                            iconBg = semantic.amberTint,
                            iconTint = semantic.amberInk,
                            onClick = onCreateTournament,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tournament_button"),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(64.dp)
                                .background(semantic.cardBorder),
                        )
                        HomeShortcutTile(
                            title = stringResource(R.string.home_action_my_teams),
                            icon = CricHubIcons.Teams,
                            iconBg = semantic.indigoTint,
                            iconTint = semantic.indigoInk,
                            onClick = onOpenTeams,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_teams_button"),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(64.dp)
                                .background(semantic.cardBorder),
                        )
                        HomeShortcutTile(
                            title = stringResource(R.string.home_action_find_tournaments),
                            icon = CricHubIcons.Explore,
                            iconBg = semantic.mintTint,
                            iconTint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenExploreTab,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_find_tournaments_button"),
                        )
                    }
                }
            }

            // Conditional compact offline / sync indicator (only when relevant)
            val showSyncStrip = !isOnline ||
                syncVisualState == SyncVisualState.WAITING_SYNC ||
                syncVisualState == SyncVisualState.SYNCING ||
                syncVisualState == SyncVisualState.FAILED
            if (showSyncStrip) {
                item(key = "home_sync_strip") {
                    HomeConditionalSyncStrip(
                        isOnline = isOnline,
                        isGuest = isGuest,
                        syncVisualState = syncVisualState,
                        pendingSyncCount = pendingSyncCount,
                        onSyncNow = onSyncNow,
                        onOpenAuthUpgrade = onOpenAuthUpgrade,
                    )
                }
            }

            // 5. Live Matches — conditional (hidden completely when empty)
            if (liveMatchCards.isNotEmpty()) {
                item(key = "home_live_matches") {
                    HomeLiveMatchesSection(
                        liveMatches = liveMatchCards,
                        onViewAll = {
                            if (liveMatchCards.any { !it.canScore } && onViewLiveMatchesExplore != null) {
                                onViewLiveMatchesExplore()
                            } else {
                                onOpenMatchesTab()
                            }
                        },
                        onResumeScoring = onResumeMatch,
                        onViewLiveScore = onOpenMatchSpectator,
                    )
                }
            }

            // 6. Around Your Boundary
            item(key = "home_around_boundary") {
                HomeAroundBoundarySection(
                    tournaments = boundaryTournamentCards,
                    onExploreAll = onOpenExploreTab,
                    onOpenTournament = onOpenTournament,
                    userRegion = region,
                    savedTournamentIds = savedTournamentIds,
                    onToggleBookmark = onToggleBookmarkTournament,
                )
            }

            // 7. My Cricket — compact
            item(key = "home_my_cricket") {
                HomeMyCricketSection(
                    playerProfile = playerProfile,
                    playerCareerStats = playerCareerStats,
                    onOpenPlayerProfile = onOpenPlayerProfile,
                    onViewAccountProfile = onOpenProfilePage,
                )
            }
        }
    }
}

@Composable
private fun HomeShortcutTile(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun TeamScoreMiniRow(
    teamName: String,
    runs: Int?,
    wickets: Int?,
    overs: String?,
    isBatting: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            TeamCrest(name = teamName, size = 22.dp)
            Text(
                text = teamName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isBatting) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isBatting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isBatting) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        if (runs != null && wickets != null && overs != null) {
            Text(
                text = "$runs-$wickets ($overs)",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = if (isBatting) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (isBatting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = stringResource(R.string.match_yet_to_bat),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun HomeMatchCard(
    overview: MatchOverview,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    onCardClick: () -> Unit,
    currentAuthUid: String? = null,
    localTournaments: List<TournamentOverview> = emptyList(),
) {
    val st = overview.scoreState
    val inn1 = st.innings1
    val inn2 = st.innings2
    val semantic = CricHubThemeTokens.colors
    val canScore = com.crichub.app.feature.shared.CricHubParticipationResolver.canUserScoreMatch(
        match = overview.entity,
        localTournaments = localTournaments,
        currentAuthUid = currentAuthUid,
    )
    val status = st.status
    val isTerminal = status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED

    val actualLabel = when {
        isTerminal -> stringResource(R.string.match_action_view_scorecard)
        canScore -> primaryActionLabel
        else -> stringResource(R.string.explore_matches_watch_live)
    }
    val actualAction = {
        if (isTerminal) onCardClick()
        else if (canScore) onPrimaryAction()
        else onCardClick()
    }

    CricHubCard(onClick = actualAction) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MatchStatusBadge(status = st.status)
                    Text(
                        text = "${st.setup.overs} ov · ${st.setup.ballType.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (st.setup.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                    PlayingFormatBadge(
                        conditions = st.setup.playingConditions,
                        compact = true,
                    )
                }
            }

            TeamScoreMiniRow(
                teamName = inn1.battingTeamName,
                runs = inn1.totalRuns,
                wickets = inn1.wickets,
                overs = inn1.oversFormatted,
                isBatting = st.currentInningsNumber == 1 && st.status == MatchStatus.LIVE,
            )

            val t2Name = inn2?.battingTeamName
                ?: if (inn1.battingTeamName == st.setup.teamAName) st.setup.teamBName else st.setup.teamAName
            TeamScoreMiniRow(
                teamName = t2Name,
                runs = if (inn2 != null && (inn2.legalBalls > 0 || inn2.totalRuns > 0)) inn2.totalRuns else null,
                wickets = if (inn2 != null && (inn2.legalBalls > 0 || inn2.totalRuns > 0)) inn2.wickets else null,
                overs = if (inn2 != null && (inn2.legalBalls > 0 || inn2.totalRuns > 0)) inn2.oversFormatted else null,
                isBatting = st.currentInningsNumber == 2 && st.status == MatchStatus.LIVE,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = st.resultSummary?.resultText
                        ?: st.setup.venue.ifBlank { "${st.setup.overs} ov" },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = if (st.resultSummary != null) MaterialTheme.colorScheme.primary else semantic.liveDot,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = actualAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(
                        text = actualLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
