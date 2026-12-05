package com.crichub.app.feature.teams

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubTopBar
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayerSearchDialog
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.PlayerIdentityUpdateReport
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.ui.theme.ChampionshipGold
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch
import java.util.UUID

private data class PlayerCareerStat(
    val matches: Int = 0,
    val runs: Int = 0,
    val wickets: Int = 0,
)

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
) {
    val scope = rememberCoroutineScope()
    val players = remember(team.playersJson) { CricHubJson.decodePlayers(team.playersJson) }

    var showAddPlayerDialog by remember { mutableStateOf(false) }
    var showDirectoryPicker by remember { mutableStateOf(false) }
    var linkingRosterPlayerId by remember { mutableStateOf<String?>(null) }
    var renamingPlayer by remember { mutableStateOf<TeamPlayerItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    var isRenaming by remember { mutableStateOf(false) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }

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
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                uploadMessage = "Uploading team logo..."
                val finalUrl = when (val res = cloudinaryMedia.uploadImageOrFallback(uri, folder = "crichub/teams")) {
                    is MediaUploadResult.CloudUploaded -> {
                        uploadMessage = "Logo uploaded to cloud."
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

    Scaffold(
        topBar = {
            CricHubTopBar(
                title = team.name,
                subtitle = "${team.city.ifBlank { "Local Club" }} • ${players.size} Players",
                onBack = onBack,
            )
        },
        modifier = Modifier.systemBarsPadding(),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TeamCrest(
                                name = team.name,
                                shortName = team.shortName,
                                logoUrl = team.logoUrl,
                                size = 56.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(team.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "Captain: ${team.captainName.ifBlank { "Not assigned" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Logo")
                            }
                        }
                        if (uploadMessage != null) {
                            Text(
                                text = uploadMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Squad Roster", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { showAddPlayerDialog = true },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Player")
                    }
                }
            }

            items(players, key = { it.id }) { player ->
                val career = careerMap[player.id] ?: PlayerCareerStat()
                val isCaptain = team.captainName.equals(player.name, ignoreCase = true)
                CricHubCard(
                    onClick = if (player.permanentPlayerId != null && onOpenPlayerProfile != null) {
                        { onOpenPlayerProfile(player.permanentPlayerId) }
                    } else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(player.name, style = MaterialTheme.typography.titleSmall)
                                if (isCaptain) {
                                    Text("(C)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                when {
                                    player.permanentPlayerId != null -> Text(
                                        "Linked ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PitchEmerald,
                                    )
                                    player.isGuest -> Text("Guest", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                                }
                            }
                            val roleLabel = PlayerRole.entries.firstOrNull { it.name == player.role }?.label ?: player.role
                            Text(
                                text = "$roleLabel • ${career.matches}M • ${career.runs}R • ${career.wickets}W",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (player.permanentPlayerId == null && onSearchPlayers != null) {
                            TextButton(
                                onClick = { linkingRosterPlayerId = player.id },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Link ID")
                            }
                        }
                        IconButton(
                            onClick = {
                                renamingPlayer = player
                                renameInput = player.name
                                renameError = null
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_player_rename_${player.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Rename ${player.name}",
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    onSaveTeam(team.id, team.name, team.shortName, team.city, player.name, team.logoUrl, players)
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Make captain",
                                tint = if (isCaptain) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val updated = players.filterNot { it.id == player.id }
                                    onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, updated)
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove player")
                        }
                    }
                }
            }
        }
    }

    renamingPlayer?.let { target ->
        AlertDialog(
            onDismissRequest = {
                if (!isRenaming) renamingPlayer = null
            },
            title = { Text("Edit player name") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            value = renameInput,
                            onValueChange = {
                                renameInput = it
                                renameError = null
                            },
                            label = { Text("Player name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("team_player_rename_input"),
                        )
                        if (!renameError.isNullOrBlank()) {
                            Text(
                                text = renameError!!,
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
                    enabled = renameInput.trim().isNotBlank() && !isRenaming,
                    onClick = {
                        val clean = renameInput.trim()
                        if (clean.isBlank()) return@TextButton
                        isRenaming = true
                        renameError = null
                        scope.launch {
                            val result = if (onRenameTeamPlayer != null) {
                                onRenameTeamPlayer(team.id, target.id, clean)
                            } else {
                                runCatching {
                                    val updated = players.map { p -> if (p.id == target.id) p.copy(name = clean) else p }
                                    val nextCaptain = if (team.captainName.equals(target.name, ignoreCase = true)) clean else team.captainName
                                    onSaveTeam(team.id, team.name, team.shortName, team.city, nextCaptain, team.logoUrl, updated)
                                    PlayerIdentityUpdateReport(newDisplayName = clean)
                                }
                            }
                            isRenaming = false
                            if (result.isSuccess) {
                                renamingPlayer = null
                            } else {
                                renameError = result.exceptionOrNull()?.message ?: "Could not rename player."
                            }
                        }
                    },
                    modifier = Modifier.testTag("team_player_rename_confirm"),
                ) {
                    Text(if (isRenaming) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isRenaming,
                    onClick = { renamingPlayer = null },
                ) { Text("Cancel") }
            },
        )
    }

    if (showAddPlayerDialog) {
        var playerName by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
        var isGuest by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddPlayerDialog = false },
            title = { Text("Add Squad Player") },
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
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                            ) {
                                Text("Pick from CricHub Players")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = playerName.trim()
                    if (clean.isNotBlank()) {
                        val added = TeamPlayerItem(
                            id = UUID.randomUUID().toString(),
                            name = clean,
                            role = role.name,
                            isGuest = isGuest,
                        )
                        showAddPlayerDialog = false
                        scope.launch {
                            onSaveTeam(team.id, team.name, team.shortName, team.city, team.captainName, team.logoUrl, players + added)
                        }
                    }
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlayerDialog = false }) { Text("Cancel") }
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

