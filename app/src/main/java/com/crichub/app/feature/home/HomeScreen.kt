package com.crichub.app.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.crichub.app.core.common.LocationHelper
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.MatchStatusBadge
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.SectionHeader
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
) {
    var showRegionDialog by remember { mutableStateOf(false) }
    var showOfflineInfoDialog by remember { mutableStateOf(false) }
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDetectingLocation by remember { mutableStateOf(false) }
    var showGpsDisabledDialog by remember { mutableStateOf(false) }
    var locationErrorMessage by remember { mutableStateOf<String?>(null) }
    var draftRegion by remember(region, showRegionDialog) { mutableStateOf(region) }

    val performGpsDetection: () -> Unit = {
        if (!LocationHelper.isLocationEnabled(context)) {
            showGpsDisabledDialog = true
        } else {
            scope.launch {
                isDetectingLocation = true
                locationErrorMessage = null
                val result = LocationHelper.fetchCurrentLocation(context)
                isDetectingLocation = false
                result.fold(
                    onSuccess = { info ->
                        draftRegion = info.regionName
                        onUpdateLocation(info.latitude, info.longitude, info.regionName)
                        showRegionDialog = false
                        Toast.makeText(context, "Location stored in Firebase: ${info.regionName}", Toast.LENGTH_SHORT).show()
                    },
                    onFailure = { err ->
                        locationErrorMessage = err.localizedMessage ?: "Failed to get location"
                    }
                )
            }
        }
    }

    val dateString = remember {
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
    }
    val timeGreeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val greetingFirstName = remember(displayName, isGuest) {
        if (isGuest || displayName.equals("Guest Scorer", ignoreCase = true)) {
            "cricketer"
        } else {
            displayName.trim().substringBefore(' ').ifBlank { "cricketer" }
        }
    }

    val liveLocalMatches = remember(matches) {
        matches.filter {
            it.scoreState.status == MatchStatus.LIVE ||
                it.scoreState.status == MatchStatus.INNINGS_BREAK ||
                it.scoreState.status == MatchStatus.INTERRUPTED
        }
    }
    val unfinishedMatch = remember(liveLocalMatches) { liveLocalMatches.firstOrNull() }
    val upcomingMatches = remember(matches) {
        matches.filter { it.scoreState.status == MatchStatus.SCHEDULED }.take(4)
    }
    val recentResults = remember(matches) {
        matches.filter { it.scoreState.status == MatchStatus.COMPLETED }.take(3)
    }
    val remoteLiveFiltered = remember(publicLiveMatches, liveLocalMatches) {
        val localIds = liveLocalMatches.map { it.entity.id }.toSet()
        publicLiveMatches.filter { it.id !in localIds }
    }
    val remoteTournamentsFiltered = remember(publicTournaments, tournaments) {
        val localIds = tournaments.map { it.entity.id }.toSet()
        publicTournaments.filter { it.id !in localIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        CricHubHomeTopBar(
            region = region,
            syncState = syncVisualState,
            pendingCount = pendingSyncCount,
            onRegionClick = { showRegionDialog = true },
            onSyncClick = { if (isGuest) onOpenAuthUpgrade() else onSyncNow() },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Editorial Date & Greeting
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
                        text = "Ready for your next game?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Dark Forest Hero Banner ("Every ground. Every game.")
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(semantic.scoreboardBg)
                        .padding(20.dp),
                ) {
                    // Decorative cricket oval, pitch, stumps, bat & ball on the right
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(width = 148.dp, height = 154.dp),
                    ) {
                        val cx = size.width * 0.72f
                        val cy = size.height * 0.62f

                        // Outer dashed boundary oval & inner ring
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

                        // Angled cricket pitch strip
                        rotate(degrees = -26f, pivot = Offset(cx - 4.dp.toPx(), cy + 2.dp.toPx())) {
                            drawRoundRect(
                                color = Color(0xFF284D3B),
                                topLeft = Offset(cx - 17.dp.toPx(), cy - 46.dp.toPx()),
                                size = Size(26.dp.toPx(), 88.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                            )
                            // Crease markings
                            drawLine(
                                color = Color.White.copy(alpha = 0.28f),
                                start = Offset(cx - 17.dp.toPx(), cy - 32.dp.toPx()),
                                end = Offset(cx + 9.dp.toPx(), cy - 32.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }

                        // Three white stumps + bails at top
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

                        // Cricket bat on lower-right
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

                        // Lime cricket ball with stitched seam on left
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
                            text = "THE GAME STARTS WITH YOU",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                            ),
                            color = semantic.scoreboardMuted,
                        )
                        Text(
                            text = "Every ground.\nEvery game.",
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
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.limeAccent,
                                contentColor = semantic.limeInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
                                text = "Start a match",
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

            // 3 Quick Shortcut Cards (Create Tournament, My Teams, Find Tournaments)
            item {
                CricHubCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HomeShortcutTile(
                            title = "Create Tournament",
                            icon = CricHubIcons.Trophy,
                            iconBg = Color(0xFFFEF6E7),
                            iconTint = Color(0xFFB47B2B),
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
                            title = "My Teams",
                            icon = CricHubIcons.Teams,
                            iconBg = Color(0xFFEEF2FF),
                            iconTint = Color(0xFF4F6BED),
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
                            title = "Find Tournaments",
                            icon = CricHubIcons.Pin,
                            iconBg = semantic.mintTint,
                            iconTint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenTournamentsTab,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_find_tournaments_button"),
                        )
                    }
                }
            }

            // Live matches horizontal carousel (local live + public live)
            if (liveLocalMatches.isNotEmpty() || remoteLiveFiltered.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Live matches",
                        actionLabel = "View all",
                        onActionClick = onOpenMatchesTab,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(liveLocalMatches, key = { "loc_${it.entity.id}" }) { m ->
                            HomeLiveMatchCarouselCard(
                                overview = m,
                                onClick = { onOpenMatchSpectator(m.entity.id) },
                            )
                        }
                        items(remoteLiveFiltered, key = { "pub_${it.id}" }) { fm ->
                            HomeRemoteLiveCard(
                                match = fm,
                                onClick = { onOpenMatchSpectator(fm.id) },
                            )
                        }
                    }
                }
            }

            // Around your boundary (Tournaments)
            val discoverableLocalTournaments = tournaments.filter { t ->
                t.status != TournamentStatus.DRAFT && !t.entity.isDraft && !t.config.archived
            }
            if (discoverableLocalTournaments.isNotEmpty() || remoteTournamentsFiltered.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Around your boundary",
                        actionLabel = "Explore",
                        onActionClick = onOpenTournamentsTab,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        discoverableLocalTournaments.take(3).forEach { t ->
                            HomeTournamentCard(
                                name = t.entity.name,
                                badgeLabel = t.status.label.uppercase(),
                                ballLabel = t.ballType.displayName.uppercase(),
                                playingConditions = t.config.playingConditions.let { cond ->
                                    if (cond.format == PlayingFormat.NOT_SPECIFIED && t.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                                        cond.copy(format = t.playingFormat)
                                    } else cond
                                },
                                meta = "${t.entity.cityRegion} · ${t.teams.size} teams · ${t.entity.oversPerMatch} overs",
                                dateLabel = t.entity.startDateLabel.ifBlank { "Open registration" },
                                bannerUrl = t.entity.bannerUrl,
                                onClick = { onOpenTournament(t.entity.id) },
                            )
                        }
                        remoteTournamentsFiltered.take(3).forEach { pt ->
                            val remoteCond = pt.playingConditionsJson?.takeIf { it.isNotBlank() }?.let {
                                CricHubJson.decodePlayingConditions(it)
                            }?.takeIf { it.format != PlayingFormat.NOT_SPECIFIED }
                                ?: PlayingConditions(format = PlayingFormat.fromCode(pt.playingFormat))
                            HomeTournamentCard(
                                name = pt.name,
                                badgeLabel = pt.status.replace('_', ' ').uppercase(),
                                ballLabel = pt.ballType.replace('_', ' ').uppercase(),
                                playingConditions = remoteCond,
                                meta = "${pt.cityRegion} · ${pt.teamCount} teams · ${pt.oversPerMatch} overs",
                                dateLabel = pt.startDateLabel.ifBlank { "Upcoming" },
                                bannerUrl = pt.bannerUrl,
                                onClick = { onOpenTournament(pt.id) },
                            )
                        }
                    }
                }
            }

            // Fresh from the field (Completed matches)
            if (recentResults.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Fresh from the field",
                        actionLabel = "All results",
                        onActionClick = onOpenMatchesTab,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        recentResults.forEach { m ->
                            FreshFromFieldCard(
                                overview = m,
                                onClick = { onOpenMatchResult(m.entity.id) },
                            )
                        }
                    }
                }
            }

            // My cricket (Unfinished Scoring + Coming Up Next OR Empty state)
            item {
                SectionHeader(
                    title = "My cricket",
                    actionLabel = if (matches.isNotEmpty()) "View all" else null,
                    onActionClick = if (matches.isNotEmpty()) onOpenMatchesTab else null,
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (unfinishedMatch == null && upcomingMatches.isEmpty() && matches.isEmpty()) {
                    CricHubCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(semantic.mintTint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Matches,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Text(
                                text = "Your first game starts here.",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Grab your team. Pick your ground. We'll keep the score.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onQuickMatch,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("home_empty_start_match_btn"),
                            ) {
                                Text(
                                    text = "Start your first match",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (unfinishedMatch != null) {
                            val st = unfinishedMatch.scoreState
                            val inn = st.activeInnings
                            CricHubCard(
                                containerColor = semantic.mintTint.copy(alpha = 0.55f),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(semantic.gold),
                                        )
                                        Text(
                                            text = "UNFINISHED SCORING",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                            ),
                                            color = semantic.gold,
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = st.setup.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${st.setup.teamAName} vs ${st.setup.teamBName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "${inn.totalRuns}/${inn.wickets}",
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFamily = ScoreMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "(${inn.oversFormatted} overs)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 3.dp),
                                            )
                                        }
                                        Text(
                                            text = "${inn.inningsNumber}${if (inn.inningsNumber == 1) "st" else "nd"} innings",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    val isUnfinishedOrganizer = unfinishedMatch.entity.ownerUid == null || unfinishedMatch.entity.ownerUid == currentAuthUid
                                    OutlinedButton(
                                        onClick = {
                                            if (isUnfinishedOrganizer) onResumeMatch(unfinishedMatch.entity.id)
                                            else onOpenMatchSpectator(unfinishedMatch.entity.id)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("home_resume_scoring_button"),
                                    ) {
                                        Text(
                                            text = if (isUnfinishedOrganizer) "Resume scoring" else "View scorecard",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                        }

                        upcomingMatches.firstOrNull()?.let { upcoming ->
                            val st = upcoming.scoreState
                            val scheduled = st.setup.scheduledTimeLabel.ifBlank { "Scheduled match" }
                            val isUpcomingOrganizer = upcoming.entity.ownerUid == null || upcoming.entity.ownerUid == currentAuthUid
                            CricHubCard(
                                onClick = {
                                    if (isUpcomingOrganizer) onResumeMatch(upcoming.entity.id)
                                    else onOpenMatchSpectator(upcoming.entity.id)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "COMING UP NEXT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = semantic.subtleSurface,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Text(
                                                    text = "${st.setup.overs}",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = ScoreMonoFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                )
                                                Text(
                                                    text = "OV",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = st.setup.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            )
                                            Text(
                                                text = "${st.setup.teamAName} vs ${st.setup.teamBName} · $scheduled",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (st.setup.venue.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = CricHubIcons.Pin,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = st.setup.venue,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = semantic.cardBorder)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Start scoring",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Icon(
                                            imageVector = CricHubIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Offline-first banner card ("No network? Still game on.")
            item {
                val arcColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                CricHubCard(
                    containerColor = semantic.mintTint.copy(alpha = 0.42f),
                    onClick = { showOfflineInfoDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val center = Offset(size.width * 0.92f, size.height * 0.95f)
                            drawCircle(
                                color = arcColor,
                                radius = size.height * 0.55f,
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                            drawCircle(
                                color = arcColor,
                                radius = size.height * 0.85f,
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CricHubIcons.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = "No network? Still game on.",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Your ground doesn't need Wi-Fi. Every ball saves locally and syncs when signal returns.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Meet offline scoring",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Icon(
                                    imageVector = CricHubIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Subtle Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "A little local. A lot of cricket.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "#EveryGroundEveryGame",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showRegionDialog) {
        val isGpsEnabled = remember(showRegionDialog) { LocationHelper.isLocationEnabled(context) }
        val hasPermission = remember(showRegionDialog) { LocationHelper.hasLocationPermission(context) }

        LaunchedEffect(showRegionDialog) {
            if (hasPermission && isGpsEnabled && !isDetectingLocation) {
                performGpsDetection()
            }
        }

        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cricket Location",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isGpsEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = if (isGpsEnabled) "GPS: ON" else "GPS: OFF",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isGpsEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isDetectingLocation) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = CricHubIcons.Pin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDetectingLocation) "Detecting Location..." else draftRegion.ifBlank { "Location Not Set" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isDetectingLocation) "Fetching GPS coordinates" else "Stored in Firebase for nearby discovery",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (locationErrorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = locationErrorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (!isGpsEnabled) {
                        Button(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Pin,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enable GPS in Settings")
                        }
                    } else if (!hasPermission) {
                        Button(
                            onClick = {
                                onRequestLocationPermission {
                                    performGpsDetection()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Pin,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Grant Location Permission")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { performGpsDetection() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isDetectingLocation,
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Pin,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Refresh GPS Location")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showRegionDialog = false },
                ) { Text("Done") }
            },
        )
    }

    if (showOfflineInfoDialog) {
        AlertDialog(
            onDismissRequest = { showOfflineInfoDialog = false },
            title = { Text("Offline-First Scoring") },
            text = {
                Text(
                    "CricHub writes every match, ball delivery, squad change, and tournament fixture directly to your device's Room database first. When you sign in with Google and network connectivity returns, WorkManager automatically syncs queued updates to Firebase Firestore.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showOfflineInfoDialog = false }) {
                    Text("Got it")
                }
            },
        )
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
private fun HomeLiveMatchCarouselCard(
    overview: MatchOverview,
    onClick: () -> Unit,
) {
    val st = overview.scoreState
    val inn1 = st.innings1
    val inn2 = st.innings2
    val semantic = CricHubThemeTokens.colors

    CricHubCard(
        onClick = onClick,
        modifier = Modifier.width(292.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MatchStatusBadge(status = st.status)
                Text(
                    text = "${st.setup.title} · ${st.setup.overs} ov",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            // Batting team row
            TeamScoreMiniRow(
                teamName = st.activeInnings.battingTeamName,
                runs = st.activeInnings.totalRuns,
                wickets = st.activeInnings.wickets,
                overs = st.activeInnings.oversFormatted,
                isBatting = true,
            )
            // Other team row
            val otherTeam = if (st.activeInnings.battingTeamName == st.setup.teamAName) st.setup.teamBName else st.setup.teamAName
            val otherInnings = if (st.currentInningsNumber == 2) inn1 else inn2
            TeamScoreMiniRow(
                teamName = otherTeam,
                runs = otherInnings?.totalRuns,
                wickets = otherInnings?.wickets,
                overs = otherInnings?.oversFormatted,
                isBatting = false,
            )

            HorizontalDivider(color = semantic.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${st.currentInningsNumber}${if (st.currentInningsNumber == 1) "st" else "nd"} innings",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "CRR ${CricketScoringEngine.formatRate(st.activeInnings.currentRunRate)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (st.currentInningsNumber == 2 && st.targetRuns > 0) {
                Text(
                    text = "${st.activeInnings.battingTeamName} need ${st.runsNeeded} runs from ${st.ballsRemaining} balls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }

            HorizontalDivider(color = semantic.cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "View scorecard",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = CricHubIcons.ArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeRemoteLiveCard(
    match: FirestoreMatch,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(
        onClick = onClick,
        modifier = Modifier.width(292.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MatchStatusBadge(
                    status = MatchStatus.entries.firstOrNull { it.name == match.status } ?: MatchStatus.LIVE,
                )
                Text(
                    text = "${match.title} · ${match.overs} ov",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${match.teamAName} vs ${match.teamBName}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${match.battingTeamName}: ${match.inningsSummary}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = semantic.cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "View scorecard",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = CricHubIcons.ArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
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
            TeamCrest(name = teamName, size = 30.dp)
            Text(
                text = teamName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isBatting) FontWeight.Bold else FontWeight.Medium,
                ),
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
                text = "$runs/$wickets ($overs)",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
            )
        } else {
            Text(
                text = "Yet to bat",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeTournamentCard(
    name: String,
    badgeLabel: String,
    ballLabel: String,
    playingConditions: PlayingConditions = PlayingConditions(),
    meta: String,
    dateLabel: String,
    bannerUrl: String?,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp),
            ) {
                if (!bannerUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = bannerUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_tournament_trophy),
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    color = Color(0xFF121C18).copy(alpha = 0.88f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                ) {
                    Text(
                        text = ballLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayingFormatBadge(
                    conditions = playingConditions,
                    compact = true,
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "View tournament",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = CricHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FreshFromFieldCard(
    overview: MatchOverview,
    onClick: () -> Unit,
) {
    val st = overview.scoreState
    val inn1 = st.innings1
    val inn2 = st.innings2
    val semantic = CricHubThemeTokens.colors

    CricHubCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${st.setup.matchType.displayName.uppercase()} · COMPLETED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = st.setup.scheduledTimeLabel.ifBlank { "${st.setup.overs} ov" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val secondTeam = inn2?.battingTeamName
                ?: if (inn1.battingTeamName == st.setup.teamAName) st.setup.teamBName else st.setup.teamAName
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = inn1.battingTeamName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${inn1.totalRuns}/${inn1.wickets} (${inn1.oversFormatted})",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = secondTeam,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (inn2 != null) "${inn2.totalRuns}/${inn2.wickets} (${inn2.oversFormatted})" else "—",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CricHubIcons.Trophy,
                            contentDescription = null,
                            tint = semantic.gold,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = st.resultSummary?.resultText ?: "Match completed",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                st.activePlayerOfMatch?.let { pom ->
                    Text(
                        text = "Player of the match: $pom",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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
) {
    val st = overview.scoreState
    val inn1 = st.innings1
    val inn2 = st.innings2
    val semantic = CricHubThemeTokens.colors
    val isOrganizer = overview.entity.ownerUid == null || overview.entity.ownerUid == currentAuthUid
    val status = st.status
    val isTerminal = status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED

    val actualLabel = when {
        isTerminal -> "Result"
        isOrganizer -> primaryActionLabel
        else -> "View scorecard"
    }
    val actualAction = {
        if (isTerminal) onCardClick()
        else if (isOrganizer) onPrimaryAction()
        else onCardClick()
    }

    CricHubCard(onClick = actualAction) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MatchStatusBadge(status = st.status)
                    if (st.setup.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                        PlayingFormatBadge(
                            conditions = st.setup.playingConditions,
                            compact = true,
                        )
                    }
                }
                Text(
                    text = st.setup.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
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

            HorizontalDivider(color = semantic.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = st.resultSummary?.resultText
                        ?: "${st.setup.overs} ov · ${st.setup.ballType.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = actualAction,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(
                        text = actualLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

