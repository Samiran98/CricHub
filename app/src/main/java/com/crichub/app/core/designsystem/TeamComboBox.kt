package com.crichub.app.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TeamCandidate
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.ui.theme.CricHubThemeTokens

fun TeamEntity.toCandidate(): TeamCandidate {
    val decoded = CricHubJson.decodePlayers(playersJson)
    return TeamCandidate(
        id = id,
        name = name,
        shortName = shortName,
        city = city,
        logoUrl = logoUrl,
        players = decoded.map {
            TeamPlayerOption(
                id = it.id,
                name = it.name,
                role = it.role,
                permanentPlayerId = it.permanentPlayerId,
            )
        },
        updatedAtMillis = updatedAtMillis,
    )
}

@Composable
fun TeamComboBox(
    label: String,
    selectedTeam: SelectedTeamSlot?,
    opposingTeam: SelectedTeamSlot?,
    availableTeams: List<TeamCandidate>,
    recentTeamIds: List<String>,
    isTeamA: Boolean,
    defaultSquadSize: Int,
    onSelectExisting: (TeamCandidate) -> Unit,
    onCreateInlineNewTeam: (normalizedName: String) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveNewTeamToLibrary: ((SelectedTeamSlot) -> Unit)? = null,
    showSaveToMyTeamsAction: Boolean = true,
    isSavingNewTeam: Boolean = false,
    isLoading: Boolean = false,
    isOffline: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    placeholder: String = "Search or create team",
    testTag: String = "",
) {
    val semantic = CricHubThemeTokens.colors
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var actionInFlight by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(expanded) {
        if (expanded) {
            actionInFlight = false
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
                // Ignore if not yet attached
            }
        }
    }

    val filterResult = remember(searchQuery, availableTeams, recentTeamIds, opposingTeam?.teamId) {
        TeamSelectionEngine.filterAndRankTeams(
            query = searchQuery,
            allTeams = availableTeams,
            recentTeamIds = recentTeamIds,
            excludedTeamId = opposingTeam?.teamId,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // Main combo anchor field
        Surface(
            onClick = {
                expanded = !expanded
                if (expanded && searchQuery.isBlank() && selectedTeam != null) {
                    searchQuery = ""
                }
            },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (expanded || selectedTeam != null) 1.5.dp else 1.dp,
                color = when {
                    expanded -> MaterialTheme.colorScheme.primary
                    selectedTeam != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else -> semantic.cardBorder
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (selectedTeam != null) {
                    TeamCrest(
                        name = selectedTeam.name,
                        shortName = selectedTeam.shortName,
                        logoUrl = selectedTeam.logoUrl,
                        size = 40.dp,
                        filledBackground = if (selectedTeam.isExisting) semantic.mintTint else semantic.gold.copy(alpha = 0.14f),
                        accentColor = if (selectedTeam.isExisting) MaterialTheme.colorScheme.primary else semantic.gold,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = selectedTeam.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            TeamTypeBadge(
                                isExisting = selectedTeam.isExisting,
                                testTag = if (testTag.isNotBlank()) "${testTag}_badge" else "",
                            )
                        }
                        val sub = if (selectedTeam.isExisting) {
                            val count = selectedTeam.players.size
                            val loc = selectedTeam.city.ifBlank { "My Teams" }
                            "$count player${if (count == 1) "" else "s"} · $loc"
                        } else {
                            "$defaultSquadSize default players · Temporary"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = {
                            onClearSelection()
                            searchQuery = ""
                            expanded = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .then(if (testTag.isNotBlank()) Modifier.testTag("${testTag}_clear") else Modifier),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Close,
                            contentDescription = "Clear $label selection",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(semantic.subtleSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Icon(
                    imageVector = CricHubIcons.ChevronDown,
                    contentDescription = if (expanded) "Collapse $label selector" else "Expand $label selector",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Optional inline "Save to My Teams" bar for New Teams
        if (selectedTeam != null && !selectedTeam.isExisting && showSaveToMyTeamsAction && onSaveNewTeamToLibrary != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Temporary match team",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            if (!isSavingNewTeam) {
                                onSaveNewTeamToLibrary(selectedTeam)
                            }
                        },
                        enabled = !isSavingNewTeam,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .then(if (testTag.isNotBlank()) Modifier.testTag("${testTag}_save_library") else Modifier),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSavingNewTeam) "Saving..." else "Save to My Teams",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }

        // Expandable searchable dropdown panel
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (testTag.isNotBlank()) Modifier.testTag("${testTag}_dropdown_panel") else Modifier),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CricHubOutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Type team name or city...") },
                        leadingIcon = {
                            Icon(
                                imageVector = CricHubIcons.Search,
                                contentDescription = "Search teams",
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val normalized = filterResult.normalizedQuery
                                val hasAnyExisting = filterResult.recentTeams.isNotEmpty() ||
                                    filterResult.otherMatchingTeams.isNotEmpty()
                                if (normalized.isNotBlank() && !hasAnyExisting && !actionInFlight) {
                                    actionInFlight = true
                                    onCreateInlineNewTeam(normalized)
                                    searchQuery = ""
                                    expanded = false
                                }
                            },
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .then(if (testTag.isNotBlank()) Modifier.testTag("${testTag}_search_input") else Modifier),
                    )

                    if (isOffline) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 2.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.CloudOff,
                                contentDescription = "Offline mode",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Offline · searching saved teams on device",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.wicketBg,
                            border = BorderStroke(1.dp, semantic.wicketBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.wicket,
                                    modifier = Modifier.weight(1f),
                                )
                                if (onRetry != null) {
                                    TextButton(
                                        onClick = onRetry,
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (filterResult.recentTeams.isNotEmpty()) {
                            Text(
                                text = "RECENTLY SELECTED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            filterResult.recentTeams.forEach { team ->
                                TeamCandidateRow(
                                    team = team,
                                    isSelected = selectedTeam?.teamId == team.id,
                                    isOpposing = opposingTeam?.teamId == team.id,
                                    onClick = {
                                        if (!actionInFlight) {
                                            actionInFlight = true
                                            onSelectExisting(team)
                                            searchQuery = ""
                                            expanded = false
                                        }
                                    },
                                )
                            }
                        }

                        if (filterResult.otherMatchingTeams.isNotEmpty()) {
                            Text(
                                text = if (filterResult.normalizedQuery.isNotBlank()) "EXISTING TEAMS" else "ALL SAVED TEAMS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            filterResult.otherMatchingTeams.forEach { team ->
                                TeamCandidateRow(
                                    team = team,
                                    isSelected = selectedTeam?.teamId == team.id,
                                    isOpposing = opposingTeam?.teamId == team.id,
                                    onClick = {
                                        if (!actionInFlight) {
                                            actionInFlight = true
                                            onSelectExisting(team)
                                            searchQuery = ""
                                            expanded = false
                                        }
                                    },
                                )
                            }
                        }

                        val noMatches = filterResult.recentTeams.isEmpty() && filterResult.otherMatchingTeams.isEmpty()
                        if (noMatches) {
                            Text(
                                text = if (filterResult.normalizedQuery.isBlank()) {
                                    "No saved teams yet. Type a team name above to create one."
                                } else {
                                    "No saved teams match \"${filterResult.normalizedQuery}\""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                        }

                        // Inline new team creation option (displayed AFTER any matching existing teams)
                        if (filterResult.canCreateInline) {
                            HorizontalDivider(color = semantic.cardBorder)
                            val createName = filterResult.normalizedQuery
                            val sameNameAsOpposing = opposingTeam != null &&
                                !opposingTeam.isExisting &&
                                opposingTeam.name.equals(createName, ignoreCase = true)

                            Surface(
                                onClick = {
                                    if (!actionInFlight) {
                                        actionInFlight = true
                                        onCreateInlineNewTeam(createName)
                                        searchQuery = ""
                                        expanded = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = semantic.gold.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .then(if (testTag.isNotBlank()) Modifier.testTag("${testTag}_create_inline") else Modifier),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(semantic.gold.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = CricHubIcons.Plus,
                                            contentDescription = null,
                                            tint = semantic.gold,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "+ Create \"$createName\"",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            TeamTypeBadge(isExisting = false)
                                        }
                                        Text(
                                            text = when {
                                                filterResult.hasExactNameMatch -> "Create separate new team · $defaultSquadSize default players"
                                                sameNameAsOpposing -> "Creates distinct new team (${if (isTeamA) "Team A" else "Team B"}) · $defaultSquadSize players"
                                                else -> "$defaultSquadSize default match players will be created"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = { expanded = false },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamCandidateRow(
    team: TeamCandidate,
    isSelected: Boolean,
    isOpposing: Boolean,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = { if (!isOpposing) onClick() },
        enabled = !isOpposing,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isSelected -> semantic.mintTint
            isOpposing -> semantic.subtleSurface.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("team_option_${team.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TeamCrest(
                name = team.name,
                shortName = team.shortName,
                logoUrl = team.logoUrl,
                size = 38.dp,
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isOpposing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TeamTypeBadge(isExisting = true)
                }
                Text(
                    text = if (isOpposing) {
                        "Selected as opposing team"
                    } else {
                        "${team.players.size} players · ${team.city.ifBlank { "Local cricket" }}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = CricHubIcons.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun TeamTypeBadge(
    isExisting: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    val semantic = CricHubThemeTokens.colors
    val bg = if (isExisting) semantic.mintTint else semantic.gold.copy(alpha = 0.14f)
    val fg = if (isExisting) MaterialTheme.colorScheme.primary else semantic.gold
    val icon: ImageVector = if (isExisting) CricHubIcons.Check else CricHubIcons.Plus
    val label = if (isExisting) "Existing" else "New Team"

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier
            .semantics { contentDescription = if (isExisting) "Existing saved team" else "New temporary team" }
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}
