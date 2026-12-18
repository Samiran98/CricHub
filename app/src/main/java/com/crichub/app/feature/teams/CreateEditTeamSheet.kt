package com.crichub.app.feature.teams

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayerSearchDialog
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import kotlinx.coroutines.launch
import java.util.UUID

internal fun suggestTeamShortCode(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return ""
    return if (words.size == 1) {
        words.first().take(3).uppercase()
    } else {
        words.take(4).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditTeamSheet(
    editingTeam: TeamEntity? = null,
    initialDescription: String = "",
    defaultRegion: String = "",
    existingTeams: List<TeamEntity> = emptyList(),
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onSearchPlayers: (suspend (String) -> List<PlayerProfile>)? = null,
    onDismiss: () -> Unit,
    onSaveTeam: suspend (
        teamId: String?,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String?,
        players: List<TeamPlayerItem>,
    ) -> String,
    onSaveDescription: suspend (teamId: String, description: String) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by rememberSaveable(editingTeam?.id) { mutableStateOf(editingTeam?.name.orEmpty()) }
    var shortName by rememberSaveable(editingTeam?.id) { mutableStateOf(editingTeam?.shortName.orEmpty()) }
    var shortNameEdited by rememberSaveable(editingTeam?.id) { mutableStateOf(editingTeam != null) }
    var city by rememberSaveable(editingTeam?.id) {
        mutableStateOf(editingTeam?.city?.ifBlank { defaultRegion } ?: defaultRegion)
    }
    var captainName by rememberSaveable(editingTeam?.id) { mutableStateOf(editingTeam?.captainName.orEmpty()) }
    var description by rememberSaveable(editingTeam?.id) { mutableStateOf(initialDescription) }
    var logoUrl by rememberSaveable(editingTeam?.id) { mutableStateOf(editingTeam?.logoUrl) }
    var uploadStatus by remember { mutableStateOf<String?>(null) }

    var stagedPlayers by remember(editingTeam?.id) {
        mutableStateOf(editingTeam?.let { CricHubJson.decodePlayers(it.playersJson) } ?: emptyList())
    }
    var showOptionalFields by rememberSaveable(editingTeam?.id) {
        mutableStateOf(
            editingTeam != null && (
                editingTeam.captainName.isNotBlank() ||
                    initialDescription.isNotBlank() ||
                    stagedPlayers.isNotEmpty()
                ),
        )
    }
    var addPlayersNow by rememberSaveable(editingTeam?.id) {
        mutableStateOf(editingTeam != null && stagedPlayers.isNotEmpty())
    }
    var quickPlayerName by remember { mutableStateOf("") }
    var quickPlayerRole by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
    var showPlayerSearchDialog by remember { mutableStateOf(false) }
    var editingStagedPlayer by remember { mutableStateOf<TeamPlayerItem?>(null) }
    var editPlayerName by remember { mutableStateOf("") }
    var editPlayerRole by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
    var editPlayerError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val similarTeams = remember(name, existingTeams, editingTeam?.id) {
        val clean = name.trim()
        if (clean.length < 3) {
            emptyList()
        } else {
            existingTeams.filter { candidate ->
                candidate.id != editingTeam?.id && (
                    candidate.name.equals(clean, ignoreCase = true) ||
                        candidate.name.contains(clean, ignoreCase = true) ||
                        clean.contains(candidate.name, ignoreCase = true)
                    )
            }
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val repo = cloudinaryMedia
                if (repo == null) {
                    logoUrl = uri.toString()
                    uploadStatus = "Logo selected."
                } else {
                    uploadStatus = "Uploading logo..."
                    when (val res = repo.uploadImageOrFallback(uri, folder = "crichub/teams")) {
                        is MediaUploadResult.CloudUploaded -> {
                            logoUrl = res.secureUrl
                            uploadStatus = "Logo uploaded."
                        }
                        is MediaUploadResult.LocalFallback -> {
                            logoUrl = res.localUriString
                            uploadStatus = res.reason
                        }
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("create_edit_team_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (editingTeam == null) "Create team" else "Edit team",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                // Crest + Logo Picker Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TeamCrest(
                        name = name.ifBlank { "New Team" },
                        shortName = shortName.ifBlank { suggestTeamShortCode(name) },
                        logoUrl = logoUrl,
                        size = 52.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Team logo (optional)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = uploadStatus ?: "Crest uses your short code if no logo is uploaded.",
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
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (logoUrl.isNullOrBlank()) "Logo" else "Change")
                    }
                }

                CricHubOutlinedTextField(
                    value = name,
                    onValueChange = { updated ->
                        name = updated
                        if (!shortNameEdited) {
                            shortName = suggestTeamShortCode(updated)
                        }
                        errorMessage = null
                    },
                    label = { Text("Team name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("team_sheet_name_input"),
                )

                if (similarTeams.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_sheet_duplicate_warning"),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Similar team already exists: ${similarTeams.first().name}. You can still save if this is a distinct club.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CricHubOutlinedTextField(
                        value = shortName,
                        onValueChange = {
                            shortName = it.take(4).uppercase()
                            shortNameEdited = true
                        },
                        label = { Text("Short code") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.38f)
                            .testTag("team_sheet_short_input"),
                    )
                    CricHubOutlinedTextField(
                        value = city,
                        onValueChange = {
                            city = it
                            errorMessage = null
                        },
                        label = { Text("City / ground *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.62f)
                            .testTag("team_sheet_city_input"),
                    )
                }

                HorizontalDivider(color = semantic.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { showOptionalFields = !showOptionalFields },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("team_sheet_optional_toggle"),
                    ) {
                        Text(
                            text = "Optional: Captain, description & players",
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showOptionalFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                        )
                    }
                }

                if (showOptionalFields) {
                    CricHubOutlinedTextField(
                        value = captainName,
                        onValueChange = { captainName = it },
                        label = { Text("Captain name (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_sheet_captain_input"),
                    )

                    CricHubOutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description / club note (optional)") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_sheet_description_input"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !addPlayersNow,
                            onClick = { addPlayersNow = false },
                            label = {
                                Text(if (editingTeam == null) "Default 11 players" else "Keep current (${stagedPlayers.size})")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_sheet_default_players_chip"),
                        )
                        FilterChip(
                            selected = addPlayersNow,
                            onClick = { addPlayersNow = true },
                            label = {
                                Text(
                                    if (editingTeam == null) {
                                        "Customize players (${stagedPlayers.size})"
                                    } else {
                                        "Manage players (${stagedPlayers.size})"
                                    },
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_sheet_add_players_now_chip"),
                        )
                    }

                    if (!addPlayersNow && editingTeam == null) {
                        val previewShort = shortName.trim().ifBlank { suggestTeamShortCode(name).ifBlank { "TEAM" } }
                        Text(
                            text = "11 default players (e.g., $previewShort Player 1..11) will be created automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("team_sheet_default_players_hint"),
                        )
                    }

                    if (addPlayersNow) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CricHubOutlinedTextField(
                                    value = quickPlayerName,
                                    onValueChange = { quickPlayerName = it },
                                    label = { Text("Player name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("team_sheet_quick_player_input"),
                                )
                                Button(
                                    onClick = {
                                        val cleanPlayer = quickPlayerName.trim()
                                        if (cleanPlayer.isNotBlank()) {
                                            stagedPlayers = stagedPlayers + TeamPlayerItem(
                                                id = UUID.randomUUID().toString(),
                                                name = cleanPlayer,
                                                role = quickPlayerRole.name,
                                                isGuest = true,
                                                isWicketKeeper = quickPlayerRole == PlayerRole.WICKETKEEPER,
                                            )
                                            quickPlayerName = ""
                                        }
                                    },
                                    enabled = quickPlayerName.trim().isNotBlank(),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("team_sheet_quick_player_add_btn"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add player")
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PlayerRole.entries.forEach { r ->
                                    FilterChip(
                                        selected = quickPlayerRole == r,
                                        onClick = { quickPlayerRole = r },
                                        label = { Text(r.label) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    )
                                }
                            }

                            if (onSearchPlayers != null) {
                                OutlinedButton(
                                    onClick = { showPlayerSearchDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize(),
                                ) {
                                    Text("Pick from CricHub Players")
                                }
                            }

                            if (stagedPlayers.size < 11) {
                                OutlinedButton(
                                    onClick = {
                                        val previewShort = shortName.trim().ifBlank {
                                            suggestTeamShortCode(name).ifBlank { "TEAM" }
                                        }
                                        val updated = stagedPlayers.toMutableList()
                                        val usedNames = updated.map { it.name.trim().lowercase() }.toMutableSet()
                                        val cleanCaptain = captainName.trim()
                                        if (cleanCaptain.isNotBlank() && usedNames.add(cleanCaptain.lowercase())) {
                                            updated += TeamPlayerItem(
                                                id = UUID.randomUUID().toString(),
                                                name = cleanCaptain,
                                                role = PlayerRole.ALL_ROUNDER.name,
                                                isGuest = false,
                                            )
                                        }
                                        var slot = updated.size + 1
                                        while (updated.size < 11) {
                                            var candidate = "$previewShort Player $slot"
                                            var counter = slot
                                            while (!usedNames.add(candidate.lowercase())) {
                                                counter++
                                                candidate = "$previewShort Player $counter"
                                            }
                                            updated += TeamPlayerItem(
                                                id = UUID.randomUUID().toString(),
                                                name = candidate,
                                                role = PlayerRole.ALL_ROUNDER.name,
                                                isGuest = true,
                                            )
                                            slot = counter + 1
                                        }
                                        stagedPlayers = updated
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("team_sheet_fill_defaults_btn"),
                                ) {
                                    Text("Fill 11 default players")
                                }
                            }

                            stagedPlayers.forEach { player ->
                                val isEditingThisPlayer = editingStagedPlayer?.id == player.id
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isEditingThisPlayer) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isEditingThisPlayer) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (isEditingThisPlayer) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                                .testTag("team_sheet_edit_player_card"),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CricHubOutlinedTextField(
                                                value = editPlayerName,
                                                onValueChange = {
                                                    editPlayerName = it
                                                    editPlayerError = null
                                                },
                                                label = { Text("Player name") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("team_sheet_edit_player_input"),
                                            )
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                PlayerRole.entries.forEach { role ->
                                                    FilterChip(
                                                        selected = editPlayerRole == role,
                                                        onClick = { editPlayerRole = role },
                                                        label = { Text(role.label) },
                                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                                    )
                                                }
                                            }
                                            if (!editPlayerError.isNullOrBlank()) {
                                                Text(
                                                    text = editPlayerError!!,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                TextButton(
                                                    onClick = { editingStagedPlayer = null },
                                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                                ) {
                                                    Text("Cancel")
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Button(
                                                    onClick = {
                                                        val clean = editPlayerName.trim()
                                                        if (clean.isBlank()) {
                                                            editPlayerError = "Player name cannot be blank."
                                                            return@Button
                                                        }
                                                        stagedPlayers = stagedPlayers.map { item ->
                                                            if (item.id == player.id) {
                                                                item.copy(
                                                                    name = clean,
                                                                    role = editPlayerRole.name,
                                                                    isWicketKeeper = editPlayerRole == PlayerRole.WICKETKEEPER,
                                                                )
                                                            } else {
                                                                item
                                                            }
                                                        }
                                                        if (captainName.trim().equals(player.name.trim(), ignoreCase = true)) {
                                                            captainName = clean
                                                        }
                                                        editingStagedPlayer = null
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("team_sheet_edit_player_save"),
                                                ) {
                                                    Text("Save")
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = PlayerRole.entries.firstOrNull { it.name == player.role }?.label ?: player.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            IconButton(
                                                onClick = {
                                                    editingStagedPlayer = player
                                                    editPlayerName = player.name
                                                    editPlayerRole = PlayerRole.entries.firstOrNull { it.name == player.role }
                                                        ?: PlayerRole.ALL_ROUNDER
                                                    editPlayerError = null
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("team_sheet_edit_player_${player.id}"),
                                            ) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Edit ${player.name}")
                                            }
                                            IconButton(
                                                onClick = { stagedPlayers = stagedPlayers.filterNot { it.id == player.id } },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove ${player.name}")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val cleanCity = city.trim()
                            if (cleanName.isBlank()) {
                                errorMessage = "Enter a team name."
                                return@Button
                            }
                            if (cleanCity.isBlank()) {
                                errorMessage = "Enter city or home ground."
                                return@Button
                            }
                            val cleanCaptain = captainName.trim()
                            val finalPlayers = if (
                                cleanCaptain.isNotBlank() &&
                                stagedPlayers.none { it.name.equals(cleanCaptain, ignoreCase = true) }
                            ) {
                                stagedPlayers + TeamPlayerItem(
                                    id = UUID.randomUUID().toString(),
                                    name = cleanCaptain,
                                    role = PlayerRole.ALL_ROUNDER.name,
                                    isGuest = false,
                                )
                            } else {
                                stagedPlayers
                            }
                            val finalShort = shortName.trim().ifBlank { suggestTeamShortCode(cleanName) }
                            isSaving = true
                            scope.launch {
                                runCatching {
                                    val savedId = onSaveTeam(
                                        editingTeam?.id,
                                        cleanName,
                                        finalShort,
                                        cleanCity,
                                        cleanCaptain,
                                        logoUrl,
                                        finalPlayers,
                                    )
                                    if (description.trim() != initialDescription.trim()) {
                                        onSaveDescription(savedId, description.trim())
                                    }
                                }.onSuccess {
                                    isSaving = false
                                    onDismiss()
                                }.onFailure { err ->
                                    isSaving = false
                                    errorMessage = err.localizedMessage ?: "Unable to save team."
                                }
                            }
                        },
                        enabled = !isSaving && name.trim().isNotBlank() && city.trim().isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PitchEmerald,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("team_sheet_save_btn"),
                    ) {
                        Text(
                            text = when {
                                isSaving -> "Saving..."
                                editingTeam == null -> "Create team"
                                else -> "Save changes"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showPlayerSearchDialog && onSearchPlayers != null) {
        PlayerSearchDialog(
            onDismiss = { showPlayerSearchDialog = false },
            onSearchQuery = onSearchPlayers,
            onSelectPlayer = { chosen ->
                showPlayerSearchDialog = false
                if (stagedPlayers.none { it.permanentPlayerId == chosen.id }) {
                    stagedPlayers = stagedPlayers + TeamPlayerItem(
                        id = UUID.randomUUID().toString(),
                        name = chosen.fullName,
                        role = chosen.playingRole.name,
                        isGuest = false,
                        permanentPlayerId = chosen.id,
                        isWicketKeeper = chosen.playingRole == PlayerRole.WICKETKEEPER,
                    )
                }
            },
        )
    }
}
