package com.crichub.app.feature.teams

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.PlayerRole
import kotlinx.coroutines.launch
import java.util.UUID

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
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(teams, searchQuery) {
        teams.filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.city.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (onBack != null) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier),
    ) {
        if (onBack != null) {
            CricHubFlowTopBar(onBack = onBack, onClose = onBack)
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubEyebrowHeader(
                eyebrow = "YOUR PEOPLE. YOUR COLOURS.",
                title = "Teams & squads",
                subtitle = "Reusable rosters, captains & career stats.",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CricHubOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search team or city...") },
                    leadingIcon = { Icon(CricHubIcons.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("create_team_button"),
                ) {
                    Icon(CricHubIcons.Plus, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New team")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No saved teams yet",
                        description = "Save your club or village teams once so you can launch Quick Matches in seconds.",
                        icon = CricHubIcons.Teams,
                        actionLabel = "Create first team",
                        onAction = { showCreateDialog = true },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { team ->
                    val players = remember(team.playersJson) { CricHubJson.decodePlayers(team.playersJson) }
                    CricHubCard(onClick = { onOpenTeamDetail(team.id) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TeamCrest(
                                name = team.name,
                                shortName = team.shortName,
                                logoUrl = team.logoUrl,
                                size = 48.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = buildString {
                                        if (team.city.isNotBlank()) append("${team.city} · ")
                                        append("${players.size} players")
                                        if (team.captainName.isNotBlank()) append(" · Capt: ${team.captainName}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "Squad",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var shortName by remember { mutableStateOf("") }
        var city by remember { mutableStateOf(defaultRegion) }
        var captain by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create team") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CricHubOutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Team name") },
                            singleLine = true,
                        )
                        CricHubOutlinedTextField(
                            value = shortName,
                            onValueChange = { shortName = it.take(4).uppercase() },
                            label = { Text("Short code (e.g. BW)") },
                            singleLine = true,
                        )
                        CricHubOutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City / ground") },
                            singleLine = true,
                        )
                        CricHubOutlinedTextField(
                            value = captain,
                            onValueChange = { captain = it },
                            label = { Text("Captain name (optional)") },
                            singleLine = true,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            val initialPlayers = if (captain.isNotBlank()) {
                                listOf(
                                    TeamPlayerItem(
                                        id = UUID.randomUUID().toString(),
                                        name = captain.trim(),
                                        role = PlayerRole.ALL_ROUNDER.name,
                                        isGuest = false,
                                    )
                                )
                            } else emptyList()
                            showCreateDialog = false
                            scope.launch {
                                val id = onSaveTeam(null, name.trim(), shortName.trim(), city.trim(), captain.trim(), null, initialPlayers)
                                onOpenTeamDetail(id)
                            }
                        }
                    },
                ) { Text("Create & edit squad") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

