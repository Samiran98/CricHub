package com.crichub.app.feature.teams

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.MatchStatusBadge
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily

internal enum class TeamDetailTab(
    val label: String,
    val tag: String,
) {
    OVERVIEW("OVERVIEW", "team_detail_tab_overview"),
    SQUAD("SQUAD", "team_detail_tab_squad"),
    MATCHES("MATCHES", "team_detail_tab_matches"),
    STATS("STATS", "team_detail_tab_stats"),
}

internal data class PlayerCareerStat(
    val matches: Int = 0,
    val runs: Int = 0,
    val wickets: Int = 0,
)

@Composable
internal fun TeamDetailTabBar(
    selectedTab: TeamDetailTab,
    onSelectTab: (TeamDetailTab) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            TeamDetailTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable { onSelectTab(tab) }
                        .minimumInteractiveComponentSize()
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = semantic.cardBorder)
    }
}

@Composable
internal fun TeamOverviewTabContent(
    listState: LazyListState,
    team: TeamEntity,
    players: List<TeamPlayerItem>,
    teamDescription: String,
    teamMatchesCount: Int,
    teamWinsCount: Int,
    isAuthorizedManager: Boolean,
    onEditTeam: () -> Unit,
    onEditLogo: () -> Unit,
    onOpenSquadTab: () -> Unit,
    onStartMatchWithTeam: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val wkPlayer = players.firstOrNull { it.isWicketKeeper || it.role == PlayerRole.WICKETKEEPER.name }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeamCrest(
                    name = team.name,
                    shortName = team.shortName,
                    logoUrl = team.logoUrl,
                    size = 56.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = team.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = buildString {
                            append(team.city.ifBlank { "Local Club" })
                            if (team.shortName.isNotBlank()) append(" · ${team.shortName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isAuthorizedManager) {
                    OutlinedButton(
                        onClick = onEditLogo,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Logo")
                    }
                }
            }
            HorizontalDivider(color = semantic.cardBorder)
        }

        // Key Summary Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TeamSummaryStat(label = "Players", value = players.size.toString(), modifier = Modifier.weight(1f))
                TeamSummaryStat(label = "Matches", value = teamMatchesCount.toString(), modifier = Modifier.weight(1f))
                TeamSummaryStat(label = "Wins", value = teamWinsCount.toString(), modifier = Modifier.weight(1f))
            }
            HorizontalDivider(color = semantic.cardBorder)
        }

        // Club Info & Roles
        item {
            TeamSectionBand(title = "Team info")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TeamInfoRow(
                    label = "Captain",
                    value = team.captainName.ifBlank { "Not assigned" },
                )
                TeamInfoRow(
                    label = "Wicketkeeper",
                    value = wkPlayer?.name ?: "Not assigned",
                )
                TeamInfoRow(
                    label = "Club note",
                    value = teamDescription.ifBlank { "No description added yet" },
                )
                if (isAuthorizedManager) {
                    TextButton(
                        onClick = onEditTeam,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit team details")
                    }
                }
            }
            HorizontalDivider(color = semantic.cardBorder)
        }

        // Primary Actions
        item {
            TeamSectionBand(title = "Quick actions")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onStartMatchWithTeam,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PitchEmerald,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("team_overview_start_match_btn"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start match with ${team.shortName.ifBlank { team.name }}", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenSquadTab,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("team_overview_manage_squad_btn"),
                ) {
                    Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View & manage squad (${players.size})", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun TeamMatchesTabContent(
    listState: LazyListState,
    team: TeamEntity,
    teamMatches: List<MatchOverview>,
    onOpenMatch: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    if (teamMatches.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SportsCricket,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "No matches played yet",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Matches featuring ${team.name} will appear here once scheduled or scored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        items(teamMatches, key = { it.entity.id }) { m ->
            val st = m.scoreState
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMatch(m.entity.id) }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("team_match_row_${m.entity.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MatchStatusBadge(status = st.status)
                        if (m.entity.venue.isNotBlank()) {
                            Text(
                                text = m.entity.venue,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val inn1Text = if (st.innings1.legalBalls > 0 || st.innings1.totalRuns > 0) {
                        "${st.innings1.battingTeamName} ${st.innings1.totalRuns}/${st.innings1.wickets} (${st.innings1.oversFormatted})"
                    } else {
                        m.entity.teamAName
                    }
                    val inn2Text = st.innings2?.let { inn2 ->
                        if (inn2.legalBalls > 0 || inn2.totalRuns > 0) {
                            "${inn2.battingTeamName} ${inn2.totalRuns}/${inn2.wickets} (${inn2.oversFormatted})"
                        } else {
                            m.entity.teamBName
                        }
                    } ?: m.entity.teamBName
                    Text(
                        text = inn1Text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ScoreMonoFontFamily,
                        ),
                    )
                    Text(
                        text = inn2Text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ScoreMonoFontFamily,
                        ),
                    )
                    val summaryLine = st.resultSummary?.resultText
                    if (!summaryLine.isNullOrBlank()) {
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Icon(
                    imageVector = CricHubIcons.ChevronRight,
                    contentDescription = "Open match",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = semantic.cardBorder)
        }
    }
}

@Composable
internal fun TeamStatsTabContent(
    listState: LazyListState,
    team: TeamEntity,
    players: List<TeamPlayerItem>,
    teamMatches: List<MatchOverview>,
    careerMap: Map<String, PlayerCareerStat>,
) {
    val semantic = CricHubThemeTokens.colors
    val summary = remember(teamMatches, team) {
        val completed = teamMatches.filter { it.scoreState.status == MatchStatus.COMPLETED }
        var wins = 0
        var losses = 0
        var other = 0
        completed.forEach { m ->
            val st = m.scoreState
            val res = st.resultSummary?.resultText.orEmpty()
            val teamIsA = m.entity.teamAId == team.id || m.entity.teamAName.equals(team.name, ignoreCase = true)
            val targetName = if (teamIsA) m.entity.teamAName else m.entity.teamBName
            val otherName = if (teamIsA) m.entity.teamBName else m.entity.teamAName
            when {
                res.contains("$targetName won", ignoreCase = true) -> wins++
                res.contains("$otherName won", ignoreCase = true) -> losses++
                else -> other++
            }
        }
        Triple(completed.size, wins, losses to other)
    }
    val completedCount = summary.first
    val wins = summary.second
    val losses = summary.third.first
    val winRate = if (completedCount > 0) "${(wins * 100) / completedCount}%" else "0%"

    val topBatters = remember(players, careerMap) {
        players
            .map { it to (careerMap[it.id] ?: PlayerCareerStat()) }
            .filter { it.second.runs > 0 }
            .sortedByDescending { it.second.runs }
            .take(5)
    }
    val topBowlers = remember(players, careerMap) {
        players
            .map { it to (careerMap[it.id] ?: PlayerCareerStat()) }
            .filter { it.second.wickets > 0 }
            .sortedByDescending { it.second.wickets }
            .take(5)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("team_stats_tab_content"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            TeamSectionBand(title = "Match record")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TeamSummaryStat("Played", completedCount.toString(), Modifier.weight(1f))
                TeamSummaryStat("Won", wins.toString(), Modifier.weight(1f))
                TeamSummaryStat("Lost", losses.toString(), Modifier.weight(1f))
                TeamSummaryStat("Win %", winRate, Modifier.weight(1f))
            }
            HorizontalDivider(color = semantic.cardBorder)
        }

        item {
            TeamSectionBand(title = "Top run-scorers")
            if (topBatters.isEmpty()) {
                Text(
                    text = "No batting stats recorded for this squad yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                topBatters.forEach { (player, stat) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "${stat.runs} runs (${stat.matches}M)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }
        }

        item {
            TeamSectionBand(title = "Top wicket-takers")
            if (topBowlers.isEmpty()) {
                Text(
                    text = "No bowling stats recorded for this squad yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                topBowlers.forEach { (player, stat) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "${stat.wickets} wkts (${stat.matches}M)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }
        }

        if (completedCount == 0 && topBatters.isEmpty() && topBowlers.isEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Complete matches with ${team.name} to populate team form and player leaders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TeamSectionBand(title: String) {
    val semantic = CricHubThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(semantic.mintTint)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TeamSummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TeamInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(108.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
