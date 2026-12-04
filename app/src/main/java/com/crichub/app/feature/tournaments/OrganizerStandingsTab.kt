package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PointsTableRow
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

private enum class OrganizerStandingsMode(val label: String) {
    LEAGUE("Points Table"),
    GROUPS("Group Tables"),
    KNOCKOUT("Knockout"),
}

@Composable
fun OrganizerStandingsTab(overview: TournamentOverview) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current

    val groups = remember(overview.fixtures) {
        overview.fixtures.mapNotNull { it.groupName?.takeIf { g -> g.isNotBlank() } }.distinct()
    }
    val koFixtures = remember(overview.fixtures) {
        overview.fixtures
            .filter {
                it.groupName.isNullOrBlank() &&
                    (it.teamASourceFixtureId != null ||
                        it.teamBSourceFixtureId != null ||
                        it.roundName.contains("Final", ignoreCase = true) ||
                        it.roundName.contains("Knockout", ignoreCase = true) ||
                        it.roundName.contains("Quarter", ignoreCase = true) ||
                        it.roundName.contains("Round", ignoreCase = true))
            }
            .sortedWith(compareBy<TournamentFixture> { it.roundIndex }.thenBy { it.matchNumber })
    }

    val defaultMode = remember(overview.entity.id, overview.format, groups.isNotEmpty(), koFixtures.isNotEmpty()) {
        when (overview.format) {
            TournamentFormat.KNOCKOUT -> OrganizerStandingsMode.KNOCKOUT
            TournamentFormat.GROUP_KNOCKOUT -> if (groups.isNotEmpty()) OrganizerStandingsMode.GROUPS else OrganizerStandingsMode.KNOCKOUT
            TournamentFormat.LEAGUE, TournamentFormat.CUSTOM -> OrganizerStandingsMode.LEAGUE
        }
    }
    var mode by remember(overview.entity.id, defaultMode) { mutableStateOf(defaultMode) }

    val availableModes = remember(overview.format, groups.isNotEmpty(), koFixtures.isNotEmpty()) {
        when (overview.format) {
            TournamentFormat.LEAGUE, TournamentFormat.CUSTOM -> buildList {
                add(OrganizerStandingsMode.LEAGUE)
                if (groups.isNotEmpty()) add(OrganizerStandingsMode.GROUPS)
                if (koFixtures.isNotEmpty()) add(OrganizerStandingsMode.KNOCKOUT)
            }
            TournamentFormat.KNOCKOUT -> buildList {
                add(OrganizerStandingsMode.KNOCKOUT)
                add(OrganizerStandingsMode.LEAGUE)
            }
            TournamentFormat.GROUP_KNOCKOUT -> buildList {
                add(OrganizerStandingsMode.GROUPS)
                add(OrganizerStandingsMode.KNOCKOUT)
                add(OrganizerStandingsMode.LEAGUE)
            }
        }
    }

    val confirmedTeamNames = remember(overview.registrations, overview.teams, overview.fixtures) {
        val fromRegs = overview.registrations
            .filter { it.status == RegistrationStatus.CONFIRMED }
            .map { it.teamName }
        val fromFixtures = overview.fixtures
            .filter { it.isTeamsResolved }
            .flatMap { listOf(it.teamAName, it.teamBName) }
        (fromRegs + overview.teams + fromFixtures)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val finalFixture = remember(overview.fixtures) {
        overview.fixtures.lastOrNull { it.roundName.equals("Final", ignoreCase = true) && it.isCompleted }
    }
    val championName = overview.config.awards.championTeam?.takeIf { it.isNotBlank() }
        ?: finalFixture?.winnerName?.takeIf { it.isNotBlank() }

    val completedCount = remember(overview.fixtures) { overview.fixtures.count { it.isCompleted } }

    fun shareStandingsSummary() {
        val msg = buildString {
            appendLine("🏆 ${overview.entity.name} — ${mode.label}")
            if (!championName.isNullOrBlank()) {
                appendLine("🥇 Champion: $championName")
            }
            when (mode) {
                OrganizerStandingsMode.LEAGUE -> {
                    val rows = TournamentEngine.computePointsTable(confirmedTeamNames, overview.fixtures)
                    rows.take(8).forEach { r ->
                        appendLine("${r.position}. ${r.teamName} — ${r.points} pts (P:${r.played} W:${r.won} NRR:${"%+.2f".format(r.nrr)})")
                    }
                }
                OrganizerStandingsMode.GROUPS -> {
                    groups.forEach { g ->
                        appendLine("\n[$g]")
                        val gFixtures = overview.fixtures.filter { it.groupName == g }
                        val gTeams = gFixtures.filter { it.isTeamsResolved }.flatMap { listOf(it.teamAName, it.teamBName) }.distinct()
                        TournamentEngine.computePointsTable(gTeams, gFixtures).forEach { r ->
                            appendLine("${r.position}. ${r.teamName} — ${r.points} pts (P:${r.played} W:${r.won})")
                        }
                    }
                }
                OrganizerStandingsMode.KNOCKOUT -> {
                    koFixtures.forEach { fx ->
                        val res = fx.winnerName?.let { " → Winner: $it" }.orEmpty()
                        appendLine("M${fx.matchNumber} (${fx.roundName}): ${fx.teamAName} vs ${fx.teamBName}$res")
                    }
                }
            }
        }.trim()
        CardShareManager.launchTextShare(context, msg, preferWhatsApp = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Format-Aware Standings Header Card
        CricHubCard(modifier = Modifier.testTag("standings_header_card")) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = overview.format.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Standings & bracket",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (overview.fixtures.isEmpty()) {
                            "${confirmedTeamNames.size} teams confirmed"
                        } else {
                            "$completedCount / ${overview.fixtures.size} matches completed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (overview.fixtures.isNotEmpty() || confirmedTeamNames.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { shareStandingsSummary() },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("standings_share_button"),
                    ) {
                        Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 2. Champion Banner (if crowned)
        if (!championName.isNullOrBlank()) {
            CricHubCard(
                containerColor = semantic.scoreboardBg,
                borderColor = semantic.scoreboardDeep,
                modifier = Modifier.testTag("standings_champion_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "TOURNAMENT CHAMPION",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = semantic.gold,
                        )
                        Text(
                            text = championName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = semantic.scoreboardText,
                        )
                    }
                    Icon(
                        imageVector = CricHubIcons.Trophy,
                        contentDescription = "Champion trophy",
                        tint = semantic.gold,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }

        if (!overview.config.fixturesPublished) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Organizer preview: publish fixtures in the Matches tab so teams and spectators can see live standings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // 3. Mode Switcher (Format-Relevant Pills)
        if (availableModes.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableModes.forEach { entry ->
                    val selected = mode == entry
                    Surface(
                        onClick = { mode = entry },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) semantic.scoreboardBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) semantic.scoreboardBg else semantic.cardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("standings_mode_${entry.name.lowercase()}"),
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) semantic.scoreboardText else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // 4. Mode Content
        when (mode) {
            OrganizerStandingsMode.LEAGUE -> {
                if (confirmedTeamNames.isEmpty() && overview.fixtures.isEmpty()) {
                    EmptyStateCard(
                        title = "No teams in standings yet.",
                        description = "Confirm participating teams and complete matches to populate the league table.",
                        icon = CricHubIcons.Trophy,
                    )
                } else {
                    val rows = remember(confirmedTeamNames, overview.fixtures) {
                        TournamentEngine.computePointsTable(confirmedTeamNames, overview.fixtures)
                    }
                    BoxWrapper(tag = "standings_league_table") {
                        TournamentPointsTableCard(title = "League Points Table", rows = rows)
                    }
                    TieBreakerLegend()
                }
            }

            OrganizerStandingsMode.GROUPS -> {
                if (groups.isEmpty()) {
                    EmptyStateCard(
                        title = "No group pools configured.",
                        description = "Generate Groups + Knockout fixtures in the Matches tab to see group points tables.",
                        icon = CricHubIcons.Trophy,
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("standings_groups_container"),
                    ) {
                        groups.forEach { g ->
                            val gFixtures = overview.fixtures.filter { it.groupName == g }
                            val gTeams = gFixtures
                                .filter { it.isTeamsResolved }
                                .flatMap { listOf(it.teamAName, it.teamBName) }
                                .distinct()
                            val rows = TournamentEngine.computePointsTable(gTeams, gFixtures)
                            TournamentPointsTableCard(title = "$g Standings", rows = rows)
                        }
                        if (koFixtures.isNotEmpty()) {
                            KnockoutBracketSection(fixtures = koFixtures)
                        }
                        TieBreakerLegend()
                    }
                }
            }

            OrganizerStandingsMode.KNOCKOUT -> {
                if (koFixtures.isEmpty()) {
                    EmptyStateCard(
                        title = "Knockout bracket empty.",
                        description = "Generate Knockout or Groups + Knockout fixtures in the Matches tab to track bracket progression.",
                        icon = CricHubIcons.Trophy,
                    )
                } else {
                    KnockoutBracketSection(fixtures = koFixtures)
                }
            }
        }
    }
}

@Composable
private fun BoxWrapper(
    tag: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        content()
    }
}

@Composable
private fun TieBreakerLegend() {
    Text(
        text = "Ranked by Points (Win = 2, Tie = 1) · Net Run Rate (NRR) · Total Wins. Top 2 highlighted in green.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun KnockoutBracketSection(fixtures: List<TournamentFixture>) {
    val semantic = CricHubThemeTokens.colors
    val grouped = remember(fixtures) {
        fixtures.groupBy { it.roundName }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("standings_knockout_bracket"),
    ) {
        grouped.forEach { (roundName, roundList) ->
            CricHubCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = roundName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${roundList.count { it.isCompleted }} / ${roundList.size} decided",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    roundList.forEachIndexed { idx, fx ->
                        BracketMatchRowCard(fixture = fx)
                        if (idx < roundList.lastIndex) {
                            Spacer(modifier = Modifier.size(2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BracketMatchRowCard(fixture: TournamentFixture) {
    val semantic = CricHubThemeTokens.colors
    val isLive = !fixture.isCompleted && !fixture.linkedMatchId.isNullOrBlank()
    val aWon = fixture.isCompleted && fixture.winnerName.equals(fixture.teamAName, ignoreCase = true)
    val bWon = fixture.isCompleted && fixture.winnerName.equals(fixture.teamBName, ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = semantic.subtleSurface,
        border = BorderStroke(1.dp, if (isLive) semantic.liveDot else semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("standings_bracket_match_${fixture.matchNumber}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Match ${fixture.matchNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val badgeText = when {
                    fixture.isCompleted -> "COMPLETED"
                    isLive -> "LIVE"
                    !fixture.isTeamsResolved -> "TBD"
                    else -> "UPCOMING"
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = when {
                        isLive -> semantic.liveDot
                        fixture.isCompleted -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            BracketTeamLine(
                teamName = fixture.teamAName,
                score = fixture.teamAScore,
                isWinner = aWon,
            )
            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)
            BracketTeamLine(
                teamName = fixture.teamBName,
                score = fixture.teamBScore,
                isWinner = bWon,
            )

            if (!fixture.resultSummary.isNullOrBlank()) {
                Text(
                    text = fixture.resultSummary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BracketTeamLine(
    teamName: String,
    score: String?,
    isWinner: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isWinner) {
                    Modifier
                        .background(CricHubThemeTokens.colors.mintTint, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                } else {
                    Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                },
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isWinner) {
                Icon(
                    imageVector = CricHubIcons.Check,
                    contentDescription = "Winner",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = teamName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!score.isNullOrBlank()) {
            Text(
                text = score,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
