package com.crichub.app.feature.spectator

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.ScorecardAspect
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.BallDisplayItem
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

enum class SpectatorTab(val key: String) {
    INFO("info"),
    LIVE("live"),
    SCORECARD("scorecard"),
    SQUADS("squads"),
    OVERS("overs"),
    HIGHLIGHTS("highlights"),
}

data class SpectatorSquadPlayer(
    val name: String,
    val roleLabel: String,
    val isCaptain: Boolean = false,
    val isWicketKeeper: Boolean = false,
    val photoUrl: String? = null,
    val matchPlayerId: String? = null,
    val permanentPlayerId: String? = null,
    val squadIndex: Int = 0,
) {
    val tagSuffix: String
        get() = when {
            isCaptain && isWicketKeeper -> " (c & wk)"
            isCaptain -> " (c)"
            isWicketKeeper -> " (wk)"
            else -> ""
        }
}

data class SpectatorSquadData(
    val teamASquad: List<SpectatorSquadPlayer>,
    val teamBSquad: List<SpectatorSquadPlayer>,
    val tagByMatchPlayerId: Map<String, String>,
    val tagByNormalizedName: Map<String, String>,
) {
    fun formatPlayerName(name: String, matchPlayerId: String? = null): String {
        val tag = matchPlayerId?.let { tagByMatchPlayerId[it] }
            ?: tagByNormalizedName[name.trim().lowercase()]
            ?: ""
        return if (tag.isNotBlank() && !name.contains(tag)) "$name$tag" else name
    }
}

@Composable
fun SpectatorMatchScreen(
    overview: MatchOverview,
    onBack: () -> Unit,
    matchPlayers: List<MatchPlayerEntity> = emptyList(),
    teams: List<TeamEntity> = emptyList(),
    playerProfiles: List<PlayerProfile> = emptyList(),
    tournamentName: String? = null,
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    val state = overview.scoreState
    val inn = state.activeInnings

    var selectedTab by remember(overview.entity.id) {
        mutableStateOf(
            if (state.status == MatchStatus.SCHEDULED) SpectatorTab.INFO else SpectatorTab.LIVE
        )
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDarkTheme) semantic.scoreboardBg else PitchEmerald
    val headerFg = if (isDarkTheme) semantic.scoreboardText else Color.White
    val headerIndicator = if (isDarkTheme) semantic.limeAccent else Color.White

    val shortA = remember(state.setup.teamAName, state.setup.teamBName) {
        getSmartShortTeamName(state.setup.teamAName, state.setup.teamBName)
    }
    val shortB = remember(state.setup.teamAName, state.setup.teamBName) {
        getSmartShortTeamName(state.setup.teamBName, state.setup.teamAName)
    }
    val headerMatchTitle = remember(shortA, shortB, state.setup.title) {
        if (shortA.isNotBlank() && shortB.isNotBlank()) "$shortA v $shortB" else state.setup.title
    }

    val squadData = remember(overview, matchPlayers, teams, playerProfiles) {
        resolveSpectatorSquadData(
            overview = overview,
            matchPlayers = matchPlayers,
            teams = teams,
            playerProfiles = playerProfiles,
        )
    }

    val lastUpdatedText = remember(overview.entity.updatedAtMillis, overview.lastDeliveryAtMillis) {
        val ts = maxOf(overview.entity.updatedAtMillis, overview.lastDeliveryAtMillis)
        DateUtils.getRelativeTimeSpanString(
            ts,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = headerBg,
            contentColor = headerFg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("spectator_back_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.ChevronLeft,
                            contentDescription = stringResource(R.string.location_sheet_back_cd),
                            tint = headerFg,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Text(
                        text = headerMatchTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        ),
                        color = headerFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )

                    if (onNotificationsClick != null) {
                        IconButton(
                            onClick = onNotificationsClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("spectator_notifications_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.Bell,
                                    contentDescription = if (unreadNotificationsCount > 0) {
                                        stringResource(R.string.notifications_bell_unread_cd, unreadNotificationsCount)
                                    } else {
                                        stringResource(R.string.notifications_bell_cd)
                                    },
                                    tint = headerFg,
                                    modifier = Modifier.size(20.dp),
                                )
                                if (unreadNotificationsCount > 0) {
                                    val badgeText = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString()
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 5.dp, y = (-4).dp)
                                            .clip(CircleShape)
                                            .background(semantic.liveDot)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                val uri = CardShareManager.renderAndShareMatchScorecard(
                                    context,
                                    state,
                                    ScorecardAspect.SQUARE,
                                )
                                CardShareManager.launchImageShare(
                                    context,
                                    uri,
                                    "${state.setup.title}: ${inn.battingTeamName} ${inn.totalRuns}/${inn.wickets} (${inn.oversFormatted} ov)",
                                )
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("spectator_share_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Share,
                            contentDescription = stringResource(R.string.share_whatsapp_card),
                            tint = headerFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Sticky horizontally scrollable 6 tabs
                val tabScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(tabScrollState)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpectatorTab.entries.forEach { tab ->
                        val label = when (tab) {
                            SpectatorTab.INFO -> stringResource(R.string.tab_info)
                            SpectatorTab.LIVE -> stringResource(R.string.tab_live)
                            SpectatorTab.SCORECARD -> stringResource(R.string.tab_scorecard)
                            SpectatorTab.SQUADS -> stringResource(R.string.tab_squads)
                            SpectatorTab.OVERS -> stringResource(R.string.tab_overs)
                            SpectatorTab.HIGHLIGHTS -> stringResource(R.string.tab_highlights)
                        }.uppercase()
                        val selected = selectedTab == tab
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .clickable { selectedTab = tab }
                                .minimumInteractiveComponentSize()
                                .widthIn(min = 68.dp)
                                .testTag("spectator_tab_${tab.key}")
                                .padding(horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.5.sp,
                                ),
                                color = if (selected) headerFg else headerFg.copy(alpha = 0.78f),
                                maxLines = 1,
                                modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(if (selected) headerIndicator else Color.Transparent),
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            when (selectedTab) {
                SpectatorTab.INFO -> SpectatorInfoTab(
                    overview = overview,
                    tournamentName = tournamentName,
                    lastUpdatedText = lastUpdatedText,
                    onViewSquads = { selectedTab = SpectatorTab.SQUADS },
                )
                SpectatorTab.LIVE -> SpectatorLiveTab(
                    state = state,
                    squadData = squadData,
                    onViewAllOvers = { selectedTab = SpectatorTab.OVERS },
                )
                SpectatorTab.SCORECARD -> SpectatorScorecardTab(
                    state = state,
                    squadData = squadData,
                )
                SpectatorTab.SQUADS -> SpectatorSquadsTab(
                    overview = overview,
                    teams = teams,
                    squadData = squadData,
                )
                SpectatorTab.OVERS -> SpectatorOversTab(
                    state = state,
                )
                SpectatorTab.HIGHLIGHTS -> SpectatorHighlightsTab(
                    state = state,
                )
            }
        }
    }
}

@Composable
fun SpectatorSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
    }
}

@Composable
fun SpectatorBallChip(
    ball: BallDisplayItem,
    size: Dp = 26.dp,
    circular: Boolean = false,
) {
    val semantic = CricHubThemeTokens.colors
    val isDot = !ball.isWicket && !ball.isExtra && ball.totalBallRuns == 0
    val badgeLabel = when {
        ball.isWicket -> "W"
        isDot -> "·"
        else -> ball.shortBadge
    }
    val shape = if (circular) CircleShape else RoundedCornerShape(5.dp)

    val (bg, fg, border) = when {
        ball.isWicket -> Triple(semantic.wicket, Color.White, semantic.wicket)
        ball.isFour -> Triple(semantic.four, Color.White, semantic.four)
        ball.isSix -> Triple(semantic.six, Color.White, semantic.six)
        ball.isExtra -> Triple(semantic.amberTint, semantic.amberInk, semantic.amberInk.copy(alpha = 0.35f))
        else -> Triple(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, semantic.cardBorder)
    }

    Surface(
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (badgeLabel.length > 2) 9.sp else 11.sp,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

fun resolveMatchSituationText(state: MatchScoreState): Pair<String, Boolean> {
    val inn = state.activeInnings
    return when {
        state.status == MatchStatus.ABANDONED -> "Match abandoned" to true
        state.resultSummary != null -> state.resultSummary.resultText to false
        state.status == MatchStatus.INTERRUPTED -> "Match paused" to true
        state.status == MatchStatus.INNINGS_BREAK -> "Innings break · Target ${state.targetRuns}" to true
        state.currentInningsNumber == 2 && state.targetRuns > 0 && state.runsNeeded > 0 ->
            "${inn.battingTeamName} need ${state.runsNeeded} runs in ${state.ballsRemaining} balls" to true
        state.currentInningsNumber == 2 && state.targetRuns > 0 ->
            "Target achieved" to false
        state.status == MatchStatus.SCHEDULED -> {
            val time = state.setup.scheduledTimeLabel.takeIf { it.isNotBlank() }
            if (time != null) "Scheduled · $time" to false else "Match scheduled" to false
        }
        state.setup.tossWinner.isNotBlank() ->
            "${state.setup.tossWinner} won the toss and opted to ${state.setup.tossDecision.lowercase()}" to false
        else -> "${inn.battingTeamName} are batting" to false
    }
}

fun resolveSpectatorSquadData(
    overview: MatchOverview,
    matchPlayers: List<MatchPlayerEntity>,
    teams: List<TeamEntity>,
    playerProfiles: List<PlayerProfile>,
): SpectatorSquadData {
    val state = overview.scoreState
    val setup = state.setup
    val profileById = playerProfiles.associateBy { it.id }

    fun formatRole(rawRole: String?): String {
        val clean = rawRole?.trim().orEmpty()
        return PlayerRole.entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.label
            ?: clean.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }.ifBlank { PlayerRole.ALL_ROUNDER.label }
    }

    fun buildForTeam(
        teamName: String,
        teamId: String?,
        setupPlayers: List<com.crichub.app.domain.scoring.TeamPlayerOption>,
        setupNames: List<String>,
        battingInnings: com.crichub.app.domain.scoring.InningsScoreState?,
        bowlingInnings: com.crichub.app.domain.scoring.InningsScoreState?,
    ): List<SpectatorSquadPlayer> {
        val teamEntity = teams.firstOrNull {
            (!teamId.isNullOrBlank() && it.id == teamId) || it.name.equals(teamName, ignoreCase = true)
        }
        val teamEntityPlayers = teamEntity?.let { CricHubJson.decodePlayers(it.playersJson) }.orEmpty()
        val teamPlayerLookup = teamEntityPlayers.associateBy { it.id }
        val teamNameLookup = teamEntityPlayers.associateBy { it.name.trim().lowercase() }
        val captainName = teamEntity?.captainName?.trim().orEmpty()

        val teamMp = matchPlayers
            .filter {
                (!teamId.isNullOrBlank() && it.teamId == teamId) ||
                    it.teamName.equals(teamName, ignoreCase = true)
            }
            .sortedBy { it.squadIndex }

        if (teamMp.isNotEmpty()) {
            return teamMp.map { mp ->
                val profile = mp.permanentPlayerId?.let { profileById[it] }
                val rawRole = profile?.playingRole?.name ?: mp.playingRole
                val inferredCap = mp.isCaptain || (captainName.isNotBlank() && mp.displayName.equals(captainName, ignoreCase = true))
                val inferredWk = mp.isWicketKeeper || rawRole.equals("WICKETKEEPER", ignoreCase = true)
                SpectatorSquadPlayer(
                    name = mp.displayName,
                    roleLabel = formatRole(rawRole),
                    isCaptain = inferredCap,
                    isWicketKeeper = inferredWk,
                    photoUrl = profile?.photoUrl,
                    matchPlayerId = mp.id,
                    permanentPlayerId = mp.permanentPlayerId,
                    squadIndex = mp.squadIndex,
                )
            }
        }

        val resolvedFromSetup = if (setupPlayers.isNotEmpty()) {
            setupPlayers.mapIndexed { idx, opt ->
                val profile = opt.permanentPlayerId?.let { profileById[it] }
                val teamItem = teamPlayerLookup[opt.id] ?: teamNameLookup[opt.name.trim().lowercase()]
                val roleCode = profile?.playingRole?.name ?: opt.role.ifBlank { teamItem?.role ?: "ALL_ROUNDER" }
                SpectatorSquadPlayer(
                    name = opt.name,
                    roleLabel = formatRole(roleCode),
                    isCaptain = captainName.isNotBlank() && opt.name.equals(captainName, ignoreCase = true),
                    isWicketKeeper = roleCode.equals("WICKETKEEPER", ignoreCase = true),
                    photoUrl = profile?.photoUrl,
                    permanentPlayerId = opt.permanentPlayerId ?: teamItem?.permanentPlayerId,
                    squadIndex = idx,
                )
            }
        } else if (setupNames.isNotEmpty()) {
            setupNames.mapIndexed { idx, name ->
                val teamItem = teamNameLookup[name.trim().lowercase()]
                val profile = teamItem?.permanentPlayerId?.let { profileById[it] }
                val roleCode = profile?.playingRole?.name ?: teamItem?.role ?: "ALL_ROUNDER"
                SpectatorSquadPlayer(
                    name = name,
                    roleLabel = formatRole(roleCode),
                    isCaptain = captainName.isNotBlank() && name.equals(captainName, ignoreCase = true),
                    isWicketKeeper = roleCode.equals("WICKETKEEPER", ignoreCase = true),
                    photoUrl = profile?.photoUrl,
                    permanentPlayerId = teamItem?.permanentPlayerId,
                    squadIndex = idx,
                )
            }
        } else {
            emptyList()
        }

        if (resolvedFromSetup.isNotEmpty()) return resolvedFromSetup

        // Remote match fallback: reconstruct participating players from batters & bowlers
        val seenNames = linkedMapOf<String, SpectatorSquadPlayer>()
        battingInnings?.batters?.forEachIndexed { idx, b ->
            seenNames.putIfAbsent(
                b.name.trim().lowercase(),
                SpectatorSquadPlayer(
                    name = b.name,
                    roleLabel = PlayerRole.BATTER.label,
                    isCaptain = captainName.isNotBlank() && b.name.equals(captainName, ignoreCase = true),
                    matchPlayerId = b.matchPlayerId,
                    permanentPlayerId = b.permanentPlayerId,
                    photoUrl = b.permanentPlayerId?.let { profileById[it]?.photoUrl },
                    squadIndex = idx,
                )
            )
        }
        bowlingInnings?.bowlers?.forEach { bw ->
            val key = bw.name.trim().lowercase()
            val existing = seenNames[key]
            if (existing == null) {
                seenNames[key] = SpectatorSquadPlayer(
                    name = bw.name,
                    roleLabel = PlayerRole.BOWLER.label,
                    isCaptain = captainName.isNotBlank() && bw.name.equals(captainName, ignoreCase = true),
                    matchPlayerId = bw.matchPlayerId,
                    permanentPlayerId = bw.permanentPlayerId,
                    photoUrl = bw.permanentPlayerId?.let { profileById[it]?.photoUrl },
                    squadIndex = seenNames.size,
                )
            } else if (existing.roleLabel == PlayerRole.BATTER.label) {
                seenNames[key] = existing.copy(roleLabel = PlayerRole.ALL_ROUNDER.label)
            }
        }
        return seenNames.values.toList()
    }

    val teamABattingInn = listOfNotNull(state.innings1, state.innings2)
        .firstOrNull { it.battingTeamName.equals(setup.teamAName, ignoreCase = true) }
    val teamABowlingInn = listOfNotNull(state.innings1, state.innings2)
        .firstOrNull { it.bowlingTeamName.equals(setup.teamAName, ignoreCase = true) }

    val teamBBattingInn = listOfNotNull(state.innings1, state.innings2)
        .firstOrNull { it.battingTeamName.equals(setup.teamBName, ignoreCase = true) }
    val teamBBowlingInn = listOfNotNull(state.innings1, state.innings2)
        .firstOrNull { it.bowlingTeamName.equals(setup.teamBName, ignoreCase = true) }

    val squadA = buildForTeam(
        teamName = setup.teamAName,
        teamId = overview.entity.teamAId,
        setupPlayers = setup.teamAPlayers,
        setupNames = setup.teamASquad,
        battingInnings = teamABattingInn,
        bowlingInnings = teamABowlingInn,
    )
    val squadB = buildForTeam(
        teamName = setup.teamBName,
        teamId = overview.entity.teamBId,
        setupPlayers = setup.teamBPlayers,
        setupNames = setup.teamBSquad,
        battingInnings = teamBBattingInn,
        bowlingInnings = teamBBowlingInn,
    )

    val allPlayers = squadA + squadB
    val tagById = buildMap {
        allPlayers.forEach { p ->
            val id = p.matchPlayerId
            val tag = p.tagSuffix
            if (!id.isNullOrBlank() && tag.isNotBlank()) put(id, tag)
        }
    }
    val tagByName = buildMap {
        allPlayers.forEach { p ->
            val tag = p.tagSuffix
            if (tag.isNotBlank()) put(p.name.trim().lowercase(), tag)
        }
    }

    return SpectatorSquadData(
        teamASquad = squadA,
        teamBSquad = squadB,
        tagByMatchPlayerId = tagById,
        tagByNormalizedName = tagByName,
    )
}
