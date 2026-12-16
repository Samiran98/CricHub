package com.crichub.app.feature.teams

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsBaseball
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubGreenTopBar
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayerSearchDialog
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.PlayerIdentityUpdateReport
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.ui.theme.ChampionshipGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun TeamDetailScreen(
    team: TeamEntity,
    allMatches: List<MatchOverview>,
    cloudinaryMedia: CloudinaryMediaRepository,
    onBack: () -> Unit,
    onSaveTeam: suspend (
        teamId: String?,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String?,
        players: List<TeamPlayerItem>,
    ) -> String,
    onSearchPlayers: (suspend (String) -> List<PlayerProfile>)? = null,
    onOpenPlayerProfile: ((String) -> Unit)? = null,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
    onRenameTeamPlayer: (suspend (teamId: String, teamPlayerId: String, newName: String) -> Result<PlayerIdentityUpdateReport>)? = null,
    initialTab: String = "OVERVIEW",
    currentAuthUid: String? = null,
    teamDescription: String = "",
    allTeams: List<TeamEntity> = emptyList(),
    isSaved: Boolean = false,
    onToggleSaved: () -> Unit = {},
    onOpenMatch: (String) -> Unit = {},
    onSaveTeamDescription: suspend (teamId: String, description: String) -> Unit = { _, _ -> },
    onStartMatchWithTeam: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val players = remember(team.playersJson) { CricHubJson.decodePlayers(team.playersJson) }
    val isAuthorizedManager = remember(team.ownerUid, currentAuthUid) {
        currentAuthUid.isNullOrBlank() ||
            team.ownerUid.isNullOrBlank() ||
            team.ownerUid == currentAuthUid
    }

    var selectedTab by rememberSaveable(team.id, initialTab) {
        mutableStateOf(
            TeamDetailTab.entries.firstOrNull { it.name.equals(initialTab, ignoreCase = true) }
                ?: TeamDetailTab.OVERVIEW,
        )
    }

    val overviewListState = rememberLazyListState()
    val squadListState = rememberLazyListState()
    val matchesListState = rememberLazyListState()
    val statsListState = rememberLazyListState()

    var showEditTeamSheet by remember { mutableStateOf(false) }
    var showAddPlayerDialog by remember { mutableStateOf(false) }
    var showDirectoryPicker by remember { mutableStateOf(false) }
    var linkingRosterPlayerId by remember { mutableStateOf<String?>(null) }
    var editingPlayer by remember { mutableStateOf<TeamPlayerItem?>(null) }
    var editNameInput by remember { mutableStateOf("") }
    var editRoleInput by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
    var editError by remember { mutableStateOf<String?>(null) }
    var isSavingPlayerEdit by remember { mutableStateOf(false) }
    var pendingRemovePlayer by remember { mutableStateOf<TeamPlayerItem?>(null) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }

    val teamMatches = remember(allMatches, team.id, team.name) {
        allMatches.filter { m ->
            m.entity.teamAId == team.id ||
                m.entity.teamBId == team.id ||
                m.entity.teamAName.equals(team.name, ignoreCase = true) ||
                m.entity.teamBName.equals(team.name, ignoreCase = true)
        }
    }
    val teamWinsCount = remember(teamMatches, team) {
        teamMatches.count { m ->
            m.scoreState.status == MatchStatus.COMPLETED &&
                m.scoreState.resultSummary?.resultText.orEmpty().contains("${team.name} won", ignoreCase = true)
        }
    }

    val careerMap = remember(allMatches, players, matchPlayersByMatch, team.id) {
        val acc = mutableMapOf<String, PlayerCareerStat>()
        allMatches.forEach { m ->
            val st = m.scoreState
            val attrs = matchPlayersByMatch[m.entity.id].orEmpty()
            val attrByMpId = attrs.associateBy { it.matchPlayerId }
            val teamMatchUsesThisTeam = m.entity.teamAId == team.id || m.entity.teamBId == team.id

            fun resolveTeamPlayerId(mpId: String?, fallbackName: String): String? {
                val attr = mpId?.let { attrByMpId[it] }
                if (attr != null) {
                    players.firstOrNull { !attr.teamPlayerId.isNullOrBlank() && it.id == attr.teamPlayerId }?.let { return it.id }
                    players.firstOrNull { !attr.permanentPlayerId.isNullOrBlank() && it.permanentPlayerId == attr.permanentPlayerId }?.let { return it.id }
                    return null
                }
                if (teamMatchUsesThisTeam) {
                    val nameMatches = players.filter { it.name.equals(fallbackName, ignoreCase = true) }
                    if (nameMatches.size == 1) return nameMatches.first().id
                }
                return null
            }

            val seenInMatch = mutableSetOf<String>()
            listOfNotNull(st.innings1, st.innings2).forEach { inn ->
                inn.batters.forEach { b ->
                    val tpId = resolveTeamPlayerId(b.matchPlayerId, b.name) ?: return@forEach
                    val prev = acc[tpId] ?: PlayerCareerStat()
                    val matchInc = if (seenInMatch.add(tpId)) 1 else 0
                    acc[tpId] = prev.copy(matches = prev.matches + matchInc, runs = prev.runs + b.runs)
                }
                inn.bowlers.forEach { bw ->
                    val tpId = resolveTeamPlayerId(bw.matchPlayerId, bw.name) ?: return@forEach
                    val prev = acc[tpId] ?: PlayerCareerStat()
                    val matchInc = if (seenInMatch.add(tpId)) 1 else 0
                    acc[tpId] = prev.copy(matches = prev.matches + matchInc, wickets = prev.wickets + bw.wickets)
                }
            }
        }
        acc
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploadMessage = "Uploading team logo..."
                val finalUrl = when (val res = cloudinaryMedia.uploadImageOrFallback(uri, folder = "crichub/teams")) {
                    is MediaUploadResult.CloudUploaded -> {
                        uploadMessage = "Logo uploaded."
                        res.secureUrl
                    }
                    is MediaUploadResult.LocalFallback -> {
                        uploadMessage = res.reason
                        res.localUriString
                    }
                }
                onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, finalUrl, players)
            }
        }
    }

    val shareTeam: () -> Unit = {
        val text = buildString {
            append("${team.name} (${team.shortName})")
            if (team.city.isNotBlank()) append(" · ${team.city}")
            if (team.captainName.isNotBlank()) append("\nCaptain: ${team.captainName}")
            if (players.isNotEmpty()) append("\nSquad: ${players.joinToString(", ") { it.name }}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share ${team.name}")) }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val fg = if (isDarkTheme) semantic.scoreboardText else Color.White
                CricHubGreenTopBar(
                    title = team.name,
                    subtitle = "${team.city.ifBlank { "Local Club" }} · ${players.size} players",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = onToggleSaved,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_detail_save_btn"),
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkAdd,
                                contentDescription = if (isSaved) "Remove from saved" else "Save team",
                                tint = fg,
                            )
                        }
                        if (isAuthorizedManager) {
                            IconButton(
                                onClick = { showEditTeamSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("team_detail_edit_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit team",
                                    tint = fg,
                                )
                            }
                        }
                        IconButton(
                            onClick = shareTeam,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share team",
                                tint = fg,
                            )
                        }
                    },
                )
                TeamDetailTabBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                )
                if (!uploadMessage.isNullOrBlank()) {
                    Surface(color = semantic.mintTint, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = uploadMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        },
        modifier = Modifier.navigationBarsPadding(),
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            when (selectedTab) {
                TeamDetailTab.OVERVIEW -> {
                    TeamOverviewTabContent(
                        listState = overviewListState,
                        team = team,
                        players = players,
                        teamDescription = teamDescription,
                        teamMatchesCount = teamMatches.size,
                        teamWinsCount = teamWinsCount,
                        isAuthorizedManager = isAuthorizedManager,
                        onEditTeam = { showEditTeamSheet = true },
                        onEditLogo = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onOpenSquadTab = { selectedTab = TeamDetailTab.SQUAD },
                        onStartMatchWithTeam = onStartMatchWithTeam,
                    )
                }

                TeamDetailTab.SQUAD -> {
                    LazyColumn(
                        state = squadListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(semantic.mintTint)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Squad roster (${players.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isAuthorizedManager) {
                                    TextButton(
                                        onClick = { showAddPlayerDialog = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("team_squad_add_player_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add player", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            HorizontalDivider(color = semantic.cardBorder)
                        }

                        if (players.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "No players in squad yet",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "Add players from the CricHub directory or create quick squad entries.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (isAuthorizedManager) {
                                        Button(
                                            onClick = { showAddPlayerDialog = true },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add player")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(players, key = { it.id }) { player ->
                                val career = careerMap[player.id] ?: PlayerCareerStat()
                                val isCaptain = team.captainName.equals(player.name, ignoreCase = true)
                                val isWicketKeeper = player.isWicketKeeper || player.role == PlayerRole.WICKETKEEPER.name
                                val roleEnum = PlayerRole.entries.firstOrNull { it.name == player.role } ?: PlayerRole.ALL_ROUNDER
                                var playerMenuExpanded by remember(player.id) { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            enabled = player.permanentPlayerId != null && onOpenPlayerProfile != null,
                                            onClick = { player.permanentPlayerId?.let { onOpenPlayerProfile?.invoke(it) } },
                                        )
                                        .minimumInteractiveComponentSize()
                                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                                        .testTag("team_player_row_${player.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isCaptain) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = semantic.mintTint,
                                                ) {
                                                    Text(
                                                        text = "(C)",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            if (isWicketKeeper) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = "(WK)",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            when {
                                                player.permanentPlayerId != null -> Text(
                                                    "ID",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = PitchEmerald,
                                                )
                                                player.isGuest -> Text(
                                                    "Guest",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ChampionshipGold,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${roleEnum.label} · ${career.matches}M · ${career.runs}R · ${career.wickets}W",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    if (isAuthorizedManager) {
                                        Box {
                                            IconButton(
                                                onClick = { playerMenuExpanded = true },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("team_player_menu_${player.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "Manage ${player.name}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = playerMenuExpanded,
                                                onDismissRequest = { playerMenuExpanded = false },
                                            ) {
                                                if (player.permanentPlayerId != null && onOpenPlayerProfile != null) {
                                                    DropdownMenuItem(
                                                        text = { Text("View player profile") },
                                                        leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                                                        onClick = {
                                                            playerMenuExpanded = false
                                                            onOpenPlayerProfile(player.permanentPlayerId)
                                                        },
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("Edit name & role") },
                                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                                    onClick = {
                                                        playerMenuExpanded = false
                                                        editingPlayer = player
                                                        editNameInput = player.name
                                                        editRoleInput = roleEnum
                                                        editError = null
                                                    },
                                                    modifier = Modifier.testTag("team_player_rename_${player.id}"),
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (isCaptain) "Remove captain (C)" else "Assign captain (C)") },
                                                    leadingIcon = { Icon(Icons.Outlined.StarOutline, contentDescription = null) },
                                                    onClick = {
                                                        playerMenuExpanded = false
                                                        val nextCap = if (isCaptain) "" else player.name
                                                        scope.launch {
                                                            onSaveTeam(team.id, team.name, team.shortName, team.city, nextCap, team.logoUrl, players)
                                                        }
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (isWicketKeeper) "Remove wicketkeeper (WK)" else "Assign wicketkeeper (WK)") },
                                                    leadingIcon = { Icon(Icons.Outlined.SportsBaseball, contentDescription = null) },
                                                    onClick = {
                                                        playerMenuExpanded = false
                                                        val updated = players.map { candidate ->
                                                            if (candidate.id == player.id) {
                                                                val nextWk = !isWicketKeeper
                                                                val nextRole = if (!nextWk && candidate.role == PlayerRole.WICKETKEEPER.name) {
                                                                    PlayerRole.BATTER.name
                                                                } else candidate.role
                                                                candidate.copy(isWicketKeeper = nextWk, role = nextRole)
                                                            } else if (!isWicketKeeper) {
                                                                candidate.copy(isWicketKeeper = false)
                                                            } else candidate
                                                        }
                                                        scope.launch {
                                                            onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, updated)
                                                        }
                                                    },
                                                )
                                                if (player.permanentPlayerId == null && onSearchPlayers != null) {
                                                    DropdownMenuItem(
                                                        text = { Text("Link CricHub ID") },
                                                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                                                        onClick = {
                                                            playerMenuExpanded = false
                                                            linkingRosterPlayerId = player.id
                                                        },
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text("Remove from squad", color = MaterialTheme.colorScheme.error) },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Outlined.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error,
                                                        )
                                                    },
                                                    onClick = {
                                                        playerMenuExpanded = false
                                                        pendingRemovePlayer = player
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = semantic.cardBorder)
                            }
                        }
                    }
                }

                TeamDetailTab.MATCHES -> {
                    TeamMatchesTabContent(
                        listState = matchesListState,
                        team = team,
                        teamMatches = teamMatches,
                        onOpenMatch = onOpenMatch,
                    )
                }

                TeamDetailTab.STATS -> {
                    TeamStatsTabContent(
                        listState = statsListState,
                        team = team,
                        players = players,
                        teamMatches = teamMatches,
                        careerMap = careerMap,
                    )
                }
            }
        }
    }

    if (showEditTeamSheet && isAuthorizedManager) {
        CreateEditTeamSheet(
            editingTeam = team,
            initialDescription = teamDescription,
            defaultRegion = team.city,
            existingTeams = allTeams,
            cloudinaryMedia = cloudinaryMedia,
            onSearchPlayers = onSearchPlayers,
            onDismiss = { showEditTeamSheet = false },
            onSaveTeam = onSaveTeam,
            onSaveDescription = onSaveTeamDescription,
        )
    }

    editingPlayer?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isSavingPlayerEdit) editingPlayer = null },
            title = { Text("Edit squad player") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (!target.permanentPlayerId.isNullOrBlank()) {
                                "Updates ${target.name} in ${team.name}, linked CricHub ID, matches, and tournaments."
                            } else {
                                "Updates ${target.name} in ${team.name} and linked matches & tournaments."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CricHubOutlinedTextField(
                            value = editNameInput,
                            onValueChange = {
                                editNameInput = it
                                editError = null
                            },
                            label = { Text("Player name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("team_player_rename_input"),
                        )
                        Text(
                            text = "Playing role",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlayerRole.entries.forEach { roleOption ->
                                FilterChip(
                                    selected = editRoleInput == roleOption,
                                    onClick = { editRoleInput = roleOption },
                                    label = { Text(roleOption.label) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                        }
                        if (!editError.isNullOrBlank()) {
                            Text(
                                text = editError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("team_player_rename_error"),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editNameInput.trim().isNotBlank() && !isSavingPlayerEdit,
                    onClick = {
                        val clean = editNameInput.trim()
                        if (clean.isBlank()) return@TextButton
                        isSavingPlayerEdit = true
                        editError = null
                        scope.launch {
                            val nameChanged = !clean.equals(target.name, ignoreCase = false)
                            val roleChanged = editRoleInput.name != target.role
                            val renameResult: Result<PlayerIdentityUpdateReport> = if (nameChanged && onRenameTeamPlayer != null) {
                                onRenameTeamPlayer(team.id, target.id, clean)
                            } else {
                                Result.success(PlayerIdentityUpdateReport(newDisplayName = clean))
                            }
                            if (renameResult.isSuccess) {
                                if (!nameChanged || onRenameTeamPlayer == null || roleChanged) {
                                    val updated = players.map { p ->
                                        if (p.id == target.id) {
                                            p.copy(
                                                name = clean,
                                                role = editRoleInput.name,
                                                isWicketKeeper = p.isWicketKeeper || editRoleInput == PlayerRole.WICKETKEEPER,
                                            )
                                        } else p
                                    }
                                    val nextCaptain = if (team.captainName.equals(target.name, ignoreCase = true)) clean else team.captainName
                                    onSaveTeam(team.id, team.name, team.shortName, team.city, nextCaptain, team.logoUrl, updated)
                                }
                                isSavingPlayerEdit = false
                                editingPlayer = null
                            } else {
                                isSavingPlayerEdit = false
                                editError = renameResult.exceptionOrNull()?.message ?: "Could not update player."
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("team_player_rename_confirm"),
                ) {
                    Text(if (isSavingPlayerEdit) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingPlayerEdit,
                    onClick = { editingPlayer = null },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Cancel") }
            },
        )
    }

    pendingRemovePlayer?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemovePlayer = null },
            title = { Text("Remove ${target.name} from squad?") },
            text = {
                Text("This removes ${target.name} from ${team.name}'s current roster. Historical match scorecards and career stats remain intact.")
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemovePlayer = null },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRemovePlayer = null
                        val updated = players.filterNot { it.id == target.id }
                        val nextCaptain = if (team.captainName.equals(target.name, ignoreCase = true)) "" else team.captainName
                        scope.launch {
                            onSaveTeam(team.id, team.name, team.shortName, team.city, nextCaptain, team.logoUrl, updated)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("team_player_remove_confirm"),
                ) { Text("Remove") }
            },
        )
    }

    if (showAddPlayerDialog) {
        var playerName by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
        var isGuest by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddPlayerDialog = false },
            title = { Text("Add squad player") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CricHubOutlinedTextField(
                            value = playerName,
                            onValueChange = { playerName = it },
                            label = { Text("Player Name") },
                            singleLine = true,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlayerRole.entries.forEach { r ->
                                FilterChip(
                                    selected = role == r,
                                    onClick = { role = r },
                                    label = { Text(r.label) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isGuest, onCheckedChange = { isGuest = it })
                            Text("Guest / Temporary Player", style = MaterialTheme.typography.bodySmall)
                        }
                        if (onSearchPlayers != null) {
                            OutlinedButton(
                                onClick = {
                                    showAddPlayerDialog = false
                                    showDirectoryPicker = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Text("Pick from CricHub Players")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = playerName.trim()
                        if (clean.isNotBlank()) {
                            val added = TeamPlayerItem(
                                id = UUID.randomUUID().toString(),
                                name = clean,
                                role = role.name,
                                isGuest = isGuest,
                                isWicketKeeper = role == PlayerRole.WICKETKEEPER,
                            )
                            showAddPlayerDialog = false
                            scope.launch {
                                onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, players + added)
                            }
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddPlayerDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Cancel") }
            },
        )
    }

    if (showDirectoryPicker && onSearchPlayers != null) {
        PlayerSearchDialog(
            onDismiss = { showDirectoryPicker = false },
            onSearchQuery = onSearchPlayers,
            onSelectPlayer = { chosen ->
                showDirectoryPicker = false
                if (players.none { it.permanentPlayerId == chosen.id }) {
                    val added = TeamPlayerItem(
                        id = UUID.randomUUID().toString(),
                        name = chosen.fullName,
                        role = chosen.playingRole.name,
                        isGuest = false,
                        permanentPlayerId = chosen.id,
                        isWicketKeeper = chosen.playingRole == PlayerRole.WICKETKEEPER,
                    )
                    scope.launch {
                        onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, players + added)
                    }
                }
            },
        )
    }

    if (linkingRosterPlayerId != null && onSearchPlayers != null) {
        val targetId = linkingRosterPlayerId!!
        PlayerSearchDialog(
            onDismiss = { linkingRosterPlayerId = null },
            onSearchQuery = onSearchPlayers,
            onSelectPlayer = { chosen ->
                linkingRosterPlayerId = null
                val updated = players.map { p ->
                    if (p.id == targetId) {
                        p.copy(
                            name = chosen.fullName,
                            role = chosen.playingRole.name,
                            isGuest = false,
                            permanentPlayerId = chosen.id,
                            isWicketKeeper = chosen.playingRole == PlayerRole.WICKETKEEPER,
                        )
                    } else p
                }
                scope.launch {
                    onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, updated)
                }
            },
        )
    }
}
