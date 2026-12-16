package com.crichub.app.feature.teams

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubGreenTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import kotlinx.coroutines.launch

private enum class TeamsListTab {
    MANAGED,
    SAVED,
}

@Composable
fun TeamsScreen(
    defaultRegion: String,
    teams: List<TeamEntity>,
    onBack: (() -> Unit)? = null,
    onSaveTeam: suspend (
        teamId: String?,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String?,
        players: List<TeamPlayerItem>,
    ) -> String,
    onOpenTeamDetail: (String) -> Unit,
    currentAuthUid: String? = null,
    savedTeamIds: Set<String> = emptySet(),
    teamDescriptions: Map<String, String> = emptyMap(),
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onSearchPlayers: (suspend (String) -> List<PlayerProfile>)? = null,
    onOpenTeamSquad: ((String) -> Unit)? = null,
    onStartMatchWithTeam: (String) -> Unit = {},
    onToggleSavedTeam: (String) -> Unit = {},
    onDeleteTeam: (suspend (String) -> Result<Unit>)? = null,
    onSaveTeamDescription: suspend (teamId: String, description: String) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(TeamsListTab.MANAGED) }
    var showCreateEditSheet by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<TeamEntity?>(null) }
    var pendingDeleteTeam by remember { mutableStateOf<TeamEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var isDeleting by remember { mutableStateOf(false) }

    val managedTeams = remember(teams, currentAuthUid) {
        teams.filter { team ->
            currentAuthUid.isNullOrBlank() ||
                team.ownerUid.isNullOrBlank() ||
                team.ownerUid == currentAuthUid
        }
    }
    val savedTeams = remember(teams, savedTeamIds) {
        teams.filter { it.id in savedTeamIds }
    }

    val activeSource = if (selectedTab == TeamsListTab.MANAGED) managedTeams else savedTeams
    val filtered = remember(activeSource, searchQuery) {
        val cleanQuery = searchQuery.trim()
        if (cleanQuery.isBlank()) {
            activeSource
        } else {
            activeSource.filter {
                it.name.contains(cleanQuery, ignoreCase = true) ||
                    it.shortName.contains(cleanQuery, ignoreCase = true) ||
                    it.city.contains(cleanQuery, ignoreCase = true)
            }
        }
    }

    val shareTeamInfo: (TeamEntity) -> Unit = { team ->
        val players = CricHubJson.decodePlayers(team.playersJson)
        val shareText = buildString {
            append("${team.name} (${team.shortName})")
            if (team.city.isNotBlank()) append(" · ${team.city}")
            if (team.captainName.isNotBlank()) append("\nCaptain: ${team.captainName}")
            if (players.isNotEmpty()) {
                append("\nSquad (${players.size}): ${players.joinToString(", ") { it.name }}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share ${team.name}"))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        CricHubGreenTopBar(
            title = "My teams",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        editingTeam = null
                        showCreateEditSheet = true
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("create_team_top_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New team",
                        tint = if (isDarkTheme) semantic.scoreboardText else Color.White,
                    )
                }
            },
        )

        // Search + Compact + New Team Pill Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CricHubOutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search teams") },
                leadingIcon = { Icon(CricHubIcons.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("teams_search_input"),
            )
            OutlinedButton(
                onClick = {
                    editingTeam = null
                    showCreateEditSheet = true
                },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("create_team_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "New team",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Cricbuzz-style Managed Teams (N) | Saved Teams (N) Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            TeamsSubTabItem(
                label = "Managed teams (${managedTeams.size})",
                selected = selectedTab == TeamsListTab.MANAGED,
                onClick = { selectedTab = TeamsListTab.MANAGED },
                modifier = Modifier
                    .weight(1f)
                    .testTag("teams_tab_managed"),
            )
            TeamsSubTabItem(
                label = "Saved teams (${savedTeams.size})",
                selected = selectedTab == TeamsListTab.SAVED,
                onClick = { selectedTab = TeamsListTab.SAVED },
                modifier = Modifier
                    .weight(1f)
                    .testTag("teams_tab_saved"),
            )
        }
        HorizontalDivider(color = semantic.cardBorder)

        if (!deleteError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = deleteError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { deleteError = null },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) { Text("Dismiss") }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (searchQuery.isNotBlank()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "No matching teams",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "No teams match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = { searchQuery = "" },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Clear search")
                        }
                    }
                } else if (selectedTab == TeamsListTab.MANAGED) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.mintTint,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.Teams,
                                    contentDescription = null,
                                    tint = PitchEmerald,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Text(
                            text = "Create your first team",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Save your team once and use it in future matches and tournaments.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = {
                                editingTeam = null
                                showCreateEditSheet = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface,
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("teams_empty_create_btn"),
                        ) {
                            Text("Create team", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.mintTint,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Bookmark,
                                    contentDescription = null,
                                    tint = PitchEmerald,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Text(
                            text = "No saved teams yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Save teams from your club list for fast access on match day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(filtered, key = { it.id }) { team ->
                    val players = remember(team.playersJson) { CricHubJson.decodePlayers(team.playersJson) }
                    val isAuthorized = currentAuthUid.isNullOrBlank() ||
                        team.ownerUid.isNullOrBlank() ||
                        team.ownerUid == currentAuthUid
                    val isSaved = team.id in savedTeamIds
                    val description = teamDescriptions[team.id].orEmpty()
                    var menuExpanded by remember(team.id) { mutableStateOf(false) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTeamDetail(team.id) }
                            .minimumInteractiveComponentSize()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                            .testTag("team_row_${team.id}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TeamCrest(
                            name = team.name,
                            shortName = team.shortName,
                            logoUrl = team.logoUrl,
                            size = 44.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (team.shortName.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = semantic.mintTint,
                                    ) {
                                        Text(
                                            text = team.shortName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = buildString {
                                    if (team.city.isNotBlank()) append("${team.city} · ")
                                    append("${players.size} players")
                                    if (team.captainName.isNotBlank()) append(" · Capt: ${team.captainName}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (description.isNotBlank()) {
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("team_row_menu_${team.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Team actions",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("View team") },
                                    leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTeamDetail(team.id)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Manage squad") },
                                    leadingIcon = { Icon(Icons.Outlined.Groups, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        if (onOpenTeamSquad != null) onOpenTeamSquad(team.id) else onOpenTeamDetail(team.id)
                                    },
                                )
                                if (isAuthorized) {
                                    DropdownMenuItem(
                                        text = { Text("Edit team") },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            editingTeam = team
                                            showCreateEditSheet = true
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Start match") },
                                    leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onStartMatchWithTeam(team.id)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share team") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        shareTeamInfo(team)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isSaved) "Remove from saved" else "Save team") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkAdd,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleSavedTeam(team.id)
                                    },
                                )
                                if (isAuthorized && onDeleteTeam != null) {
                                    DropdownMenuItem(
                                        text = { Text("Delete team", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            pendingDeleteTeam = team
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

    if (showCreateEditSheet) {
        CreateEditTeamSheet(
            editingTeam = editingTeam,
            initialDescription = editingTeam?.let { teamDescriptions[it.id].orEmpty() }.orEmpty(),
            defaultRegion = defaultRegion,
            existingTeams = teams,
            cloudinaryMedia = cloudinaryMedia,
            onSearchPlayers = onSearchPlayers,
            onDismiss = {
                showCreateEditSheet = false
                editingTeam = null
            },
            onSaveTeam = onSaveTeam,
            onSaveDescription = onSaveTeamDescription,
        )
    }

    pendingDeleteTeam?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isDeleting) pendingDeleteTeam = null },
            title = { Text("Delete ${target.name}?") },
            text = {
                Text("This removes the team from your managed list. Historical completed match records will keep their player names.")
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteTeam = null },
                    enabled = !isDeleting,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        scope.launch {
                            val res = onDeleteTeam?.invoke(target.id) ?: Result.success(Unit)
                            isDeleting = false
                            pendingDeleteTeam = null
                            res.onFailure { err ->
                                deleteError = err.localizedMessage ?: "You are not authorized to delete this team."
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(if (isDeleting) "Deleting..." else "Delete")
                }
            },
        )
    }
}

@Composable
private fun TeamsSubTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}
