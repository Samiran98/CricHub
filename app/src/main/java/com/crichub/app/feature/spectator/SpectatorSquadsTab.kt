package com.crichub.app.feature.spectator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.ProfileAvatar
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.getSmartShortTeamName
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
fun SpectatorSquadsTab(
    overview: MatchOverview,
    teams: List<TeamEntity>,
    squadData: SpectatorSquadData,
) {
    val semantic = CricHubThemeTokens.colors
    val setup = overview.scoreState.setup

    val teamAEntity = remember(teams, overview.entity.teamAId, setup.teamAName) {
        teams.firstOrNull {
            (!overview.entity.teamAId.isNullOrBlank() && it.id == overview.entity.teamAId) ||
                it.name.equals(setup.teamAName, ignoreCase = true)
        }
    }
    val teamBEntity = remember(teams, overview.entity.teamBId, setup.teamBName) {
        teams.firstOrNull {
            (!overview.entity.teamBId.isNullOrBlank() && it.id == overview.entity.teamBId) ||
                it.name.equals(setup.teamBName, ignoreCase = true)
        }
    }

    val playingLimit = setup.playersPerTeam.coerceAtLeast(1)
    val playingA = squadData.teamASquad.take(playingLimit)
    val playingB = squadData.teamBSquad.take(playingLimit)
    val playingRowCount = maxOf(playingA.size, playingB.size)

    val benchA = squadData.teamASquad.drop(playingLimit)
    val benchB = squadData.teamBSquad.drop(playingLimit)
    val benchRowCount = maxOf(benchA.size, benchB.size)

    val playingHeader = if (playingLimit == 11) {
        stringResource(R.string.spectator_playing_xi)
    } else {
        stringResource(R.string.spectator_playing_n, playingLimit)
    }

    val shortA = getSmartShortTeamName(setup.teamAName, setup.teamBName)
    val shortB = getSmartShortTeamName(setup.teamBName, setup.teamAName)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Team header banner strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.mintTint)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    TeamCrest(
                        name = setup.teamAName,
                        shortName = teamAEntity?.shortName ?: shortA,
                        logoUrl = teamAEntity?.logoUrl,
                        size = 28.dp,
                    )
                    Text(
                        text = setup.teamAName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = setup.teamBName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TeamCrest(
                        name = setup.teamBName,
                        shortName = teamBEntity?.shortName ?: shortB,
                        logoUrl = teamBEntity?.logoUrl,
                        size = 28.dp,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        // Playing XI / Playing N section
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = playingHeader,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        if (playingRowCount == 0) {
            item {
                Text(
                    text = "Squad details unavailable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
        } else {
            items(playingRowCount) { idx ->
                val left = playingA.getOrNull(idx)
                val right = playingB.getOrNull(idx)
                SquadComparisonRow(left = left, right = right)
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
            }
        }

        // Bench section (only if bench players exist)
        if (benchRowCount > 0) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.spectator_bench),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
            items(benchRowCount) { idx ->
                val left = benchA.getOrNull(idx)
                val right = benchB.getOrNull(idx)
                SquadComparisonRow(left = left, right = right)
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
private fun SquadComparisonRow(
    left: SpectatorSquadPlayer?,
    right: SpectatorSquadPlayer?,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Team A player (left-aligned avatar)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (left != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ProfileAvatar(
                        name = left.name,
                        photoUrl = left.photoUrl,
                        size = 36.dp,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = semantic.mintTint,
                        contentDescription = left.name,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${left.name}${left.tagSuffix}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = left.roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        VerticalDivider(
            thickness = 1.dp,
            color = semantic.cardBorder.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxHeight(),
        )

        // Team B player (right-aligned avatar)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (right != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = "${right.name}${right.tagSuffix}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = right.roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ProfileAvatar(
                        name = right.name,
                        photoUrl = right.photoUrl,
                        size = 36.dp,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = semantic.mintTint,
                        contentDescription = right.name,
                    )
                }
            }
        }
    }
}
