package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import androidx.compose.material3.OutlinedButton
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.PointsTableRow
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
fun PublicFixturesSection(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview>,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    var roundFilter by remember { mutableStateOf("All") }
    var viewMode by remember(overview.entity.id) { mutableStateOf("Schedule") }

    val supportsBracket = remember(overview.fixtures, overview.config.fixtureConfig) {
        overview.fixtures.any {
            !it.teamASourceFixtureId.isNullOrBlank() || !it.teamBSourceFixtureId.isNullOrBlank()
        } || overview.config.fixtureConfig.template != FixtureTemplate.LEAGUE
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Match schedule & scores",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (overview.config.fixturesPublished && overview.fixtures.isNotEmpty() && supportsBracket) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Schedule", "Bracket").forEach { mode ->
                        val selected = viewMode == mode
                        Surface(
                            onClick = { viewMode = mode },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("public_fixtures_mode_${mode.lowercase()}"),
                        ) {
                            Text(
                                text = mode,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        if (!overview.config.fixturesPublished) {
            EmptyStateCard(
                title = "Fixtures not published yet.",
                description = "The organizer is still finalizing teams and match timings. Check back soon.",
                icon = CricHubIcons.Calendar,
            )
            return@Column
        }

        if (overview.fixtures.isEmpty()) {
            EmptyStateCard(
                title = "No fixtures scheduled yet.",
                description = "Matches will appear here as soon as the organizer sets the schedule.",
                icon = CricHubIcons.Calendar,
            )
            return@Column
        }

        val matchById = remember(linkedMatches) { linkedMatches.associateBy { it.entity.id } }

        if (viewMode == "Bracket" && supportsBracket) {
            TournamentBracketView(
                fixtures = overview.fixtures,
                matchById = matchById,
                canEditSlots = false,
                onTapMatch = { fx ->
                    val mId = fx.linkedMatchId
                    val linked = mId?.let { matchById[it] }
                    val hasRealScorecard = !mId.isNullOrBlank() && !fx.isManualResult
                    val setupDone = linked?.entity?.setupCompleted != false && fx.status != FixtureStatus.SETUP_IN_PROGRESS
                    if (hasRealScorecard && (fx.isCompleted || setupDone)) {
                        if (fx.isCompleted) onOpenMatchResult(mId!!) else onOpenSpectator(mId!!)
                    }
                },
                onTapSlot = { _, _ -> },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp),
            )
        } else {
            val rounds = remember(overview.fixtures) {
                listOf("All") + overview.fixtures.map { it.roundName }.distinct()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rounds.forEach { label ->
                    FilterChip(
                        selected = roundFilter == label,
                        onClick = { roundFilter = label },
                        label = { Text(label) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }

            val shown = remember(overview.fixtures, roundFilter) {
                if (roundFilter == "All") overview.fixtures else overview.fixtures.filter { it.roundName == roundFilter }
            }
            val dayNumbers = shown.map { it.dayNumber.coerceAtLeast(1) }.distinct()
            if (dayNumbers.size > 1) {
                shown.groupBy { it.dayNumber.coerceAtLeast(1) }.toSortedMap().forEach { (dayNo, dayList) ->
                    val dateChip = dayList.firstOrNull {
                        it.dateLabel.isNotBlank() && !it.dateLabel.equals("Day $dayNo", ignoreCase = true)
                    }?.dateLabel
                    val headerText = if (!dateChip.isNullOrBlank()) "Day $dayNo · $dateChip" else "Day $dayNo"
                    Surface(
                        color = semantic.mintTint,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    dayList.forEach { fx ->
                        val liveMatch = fx.linkedMatchId?.let { matchById[it] }
                        PublicFixtureCard(
                            fixture = fx,
                            liveMatch = liveMatch,
                            onClick = {
                                val mId = fx.linkedMatchId
                                if (!mId.isNullOrBlank()) {
                                    if (fx.isCompleted) onOpenMatchResult(mId) else onOpenSpectator(mId)
                                }
                            },
                        )
                    }
                }
            } else {
                shown.forEach { fx ->
                    val liveMatch = fx.linkedMatchId?.let { matchById[it] }
                    PublicFixtureCard(
                        fixture = fx,
                        liveMatch = liveMatch,
                        onClick = {
                            val mId = fx.linkedMatchId
                            if (!mId.isNullOrBlank()) {
                                if (fx.isCompleted) onOpenMatchResult(mId) else onOpenSpectator(mId)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicFixtureCard(
    fixture: TournamentFixture,
    liveMatch: MatchOverview?,
    onClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val hasMatch = !fixture.linkedMatchId.isNullOrBlank()
    val hasRealScorecard = hasMatch && !fixture.isManualResult
    val isSetupPending = hasMatch && !fixture.isCompleted &&
        (liveMatch?.entity?.setupCompleted == false || fixture.status == FixtureStatus.SETUP_IN_PROGRESS)
    val isLive = hasMatch && !fixture.isCompleted && !isSetupPending &&
        fixture.status != FixtureStatus.BYE && !fixture.isTerminalStatus
    val canWatchOrScorecard = (fixture.isCompleted && hasRealScorecard) || isLive
    val statusBadge = when {
        fixture.isCompleted -> Triple("COMPLETED", semantic.live, semantic.mintTint)
        fixture.status == FixtureStatus.WALKOVER -> Triple("WALKOVER", MaterialTheme.colorScheme.primary, semantic.mintTint)
        fixture.status == FixtureStatus.ABANDONED -> Triple("ABANDONED", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        fixture.status == FixtureStatus.BYE -> Triple("BYE", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        isLive -> Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        isSetupPending -> Triple("SETUP", semantic.gold, semantic.subtleSurface)
        else -> Triple("SCHEDULED", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
    }

    val activeBatting = liveMatch?.scoreState?.activeInnings?.battingTeamName
    val isTeamABatting = isLive && activeBatting.equals(fixture.teamAName, ignoreCase = true)
    val isTeamBBatting = isLive && activeBatting.equals(fixture.teamBName, ignoreCase = true)
    val liveTeamAScore = fixture.teamAScore ?: liveMatch?.scoreState?.let { st ->
        if (st.innings1.battingTeamName.equals(fixture.teamAName, ignoreCase = true)) {
            "${st.innings1.totalRuns}-${st.innings1.wickets} (${st.innings1.oversFormatted})"
        } else {
            st.innings2?.takeIf { it.battingTeamName.equals(fixture.teamAName, ignoreCase = true) }
                ?.let { "${it.totalRuns}-${it.wickets} (${it.oversFormatted})" }
        }
    }
    val liveTeamBScore = fixture.teamBScore ?: liveMatch?.scoreState?.let { st ->
        if (st.innings1.battingTeamName.equals(fixture.teamBName, ignoreCase = true)) {
            "${st.innings1.totalRuns}-${st.innings1.wickets} (${st.innings1.oversFormatted})"
        } else {
            st.innings2?.takeIf { it.battingTeamName.equals(fixture.teamBName, ignoreCase = true) }
                ?.let { "${it.totalRuns}-${it.wickets} (${it.oversFormatted})" }
        }
    }

    CricHubCard(
        onClick = if (canWatchOrScorecard) onClick else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("public_fixture_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metaHeader = buildString {
                    append("M${fixture.matchNumber} · ${fixture.roundName}")
                    if (fixture.venue.isNotBlank()) append(" · ${fixture.venue}")
                }
                Text(
                    text = metaHeader,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (fixture.isManualResult) {
                    Text(
                        text = "MANUAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                        color = semantic.gold,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = statusBadge.first,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusBadge.second,
                    maxLines = 1,
                )
            }

            CompactFixtureTeamRow(
                teamName = fixture.teamAName,
                scoreText = liveTeamAScore,
                isBatting = isTeamABatting,
            )
            CompactFixtureTeamRow(
                teamName = fixture.teamBName,
                scoreText = liveTeamBScore,
                isBatting = isTeamBBatting,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cleanDate = fixture.dateLabel.takeIf {
                    it.isNotBlank() && !it.equals("Day ${fixture.dayNumber}", ignoreCase = true)
                }
                val meta = listOfNotNull(
                    if (fixture.dayNumber > 0) "Day ${fixture.dayNumber}" else null,
                    cleanDate,
                    fixture.timeSlotLabel.takeIf { it.isNotBlank() },
                    "${fixture.effectiveOversQuota} ov",
                ).joinToString(" · ")
                val bottomLeftText = when {
                    !fixture.resultSummary.isNullOrBlank() -> fixture.resultSummary
                    isLive && liveMatch != null -> {
                        val active = liveMatch.scoreState.activeInnings
                        "${active.battingTeamName} ${active.totalRuns}-${active.wickets} (${active.oversFormatted})"
                    }
                    isSetupPending -> "Match setup in progress"
                    else -> meta
                }
                val bottomLeftColor = when {
                    !fixture.resultSummary.isNullOrBlank() -> MaterialTheme.colorScheme.primary
                    isLive && liveMatch != null -> semantic.liveDot
                    isSetupPending -> semantic.gold
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = bottomLeftText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (!fixture.resultSummary.isNullOrBlank() || isLive) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = bottomLeftColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (canWatchOrScorecard) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (fixture.isCompleted) R.string.match_action_view_scorecard else R.string.explore_matches_watch_live
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactFixtureTeamRow(
    teamName: String,
    scoreText: String?,
    isBatting: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            TeamCrest(name = teamName, size = 20.dp)
            Text(
                text = teamName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isBatting || !scoreText.isNullOrBlank()) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isBatting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isBatting) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        if (!scoreText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = scoreText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isBatting) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private enum class StandingsSubMode(val label: String) {
    LEAGUE("League"),
    GROUPS("Group stage"),
    KNOCKOUT("Knockout"),
}

@Composable
fun PublicStandingsSection(overview: TournamentOverview) {
    val semantic = CricHubThemeTokens.colors
    var mode by remember { mutableStateOf(StandingsSubMode.LEAGUE) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Points, pride & progress",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StandingsSubMode.entries.forEach { entry ->
                val selected = mode == entry
                Surface(
                    onClick = { mode = entry },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) semantic.scoreboardBg else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) semantic.scoreboardBg else semantic.cardBorder),
                    modifier = Modifier.minimumInteractiveComponentSize(),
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

        if (!overview.config.fixturesPublished) {
            CricHubCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Standings pending publish",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Standings and bracket updates appear once the organizer publishes fixtures.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@Column
        }

        when (mode) {
            StandingsSubMode.LEAGUE -> {
                val rows = remember(overview.teams, overview.fixtures) {
                    TournamentEngine.computePointsTable(overview.teams, overview.fixtures)
                }
                TournamentPointsTableCard(title = "Tournament points table", rows = rows)
            }
            StandingsSubMode.GROUPS -> {
                val groups = remember(overview.fixtures) {
                    overview.fixtures.mapNotNull { it.groupName?.takeIf { g -> g.isNotBlank() } }.distinct()
                }
                if (groups.isEmpty()) {
                    EmptyStateCard(
                        title = "No group pools configured.",
                        description = "This tournament uses ${overview.format.label}.",
                        icon = CricHubIcons.Trophy,
                    )
                } else {
                    groups.forEach { g ->
                        val gFixtures = overview.fixtures.filter { it.groupName == g }
                        val gTeams = gFixtures.flatMap { listOf(it.teamAName, it.teamBName) }.distinct()
                        val rows = TournamentEngine.computePointsTable(gTeams, gFixtures)
                        TournamentPointsTableCard(title = g, rows = rows)
                    }
                }
            }
            StandingsSubMode.KNOCKOUT -> {
                val koFixtures = remember(overview.fixtures) {
                    overview.fixtures.filter {
                        it.groupName.isNullOrBlank() &&
                            (it.teamASourceFixtureId != null || it.teamBSourceFixtureId != null ||
                                it.roundName.contains("Final", ignoreCase = true) ||
                                it.roundName.contains("Knockout", ignoreCase = true) ||
                                it.roundName.contains("Quarter", ignoreCase = true) ||
                                it.roundName.contains("Round", ignoreCase = true) ||
                                it.roundName.contains("Day", ignoreCase = true))
                    }
                }
                if (koFixtures.isEmpty()) {
                    EmptyStateCard(
                        title = "Knockout progression",
                        description = "The bracket appears after knockout fixtures are generated.",
                        icon = CricHubIcons.Trophy,
                    )
                } else {
                    TournamentBracketView(
                        fixtures = koFixtures,
                        matchById = emptyMap(),
                        canEditSlots = false,
                        onTapMatch = {},
                        onTapSlot = { _, _ -> },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(430.dp),
                    )
                    koFixtures.groupBy { it.roundName }.forEach { (roundName, list) ->
                        CricHubCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = roundName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                list.forEach { fx ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "M${fx.matchNumber}: ${fx.teamAName} vs ${fx.teamBName}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!fx.winnerName.isNullOrBlank()) {
                                            Text(
                                                text = "Winner: ${fx.winnerName}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TournamentPointsTableCard(
    title: String,
    rows: List<PointsTableRow>,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (rows.isEmpty()) {
                Text(
                    text = "Standings will populate once teams and completed matches are recorded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(semantic.subtleSurface, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("#", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(22.dp))
                    Text("TEAM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    Text("P", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                    Text("W", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                    Text("L", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                    Text("NRR", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                    Text("PTS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                }
                rows.forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${r.position}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = if (r.position <= 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(22.dp),
                        )
                        Text(
                            text = r.teamName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text("${r.played}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                        Text("${r.won}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                        Text("${r.lost}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily), textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                        val nrrText = "%+.2f".format(r.nrr)
                        Text(
                            text = nrrText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                            color = if (r.nrr >= 0) MaterialTheme.colorScheme.primary else semantic.wicket,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(50.dp),
                        )
                        Text(
                            text = "${r.points}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }
        }
    }
}

private enum class StatLeaderboardCategory(val label: String) {
    MOST_RUNS("Most Runs"),
    MOST_WICKETS("Most Wickets"),
    MVP("MVP Race"),
    HIGHEST_SCORES("Highest Scores"),
    BEST_STRIKE_RATE("Strike Rate"),
    MOST_SIXES("Most Sixes"),
    MOST_FOURS("Most Fours"),
    BEST_BOWLING("Best Figures"),
    BEST_ECONOMY("Best Economy"),
    MOST_CATCHES("Fielding"),
}

private data class StatDisplayRow(
    val playerName: String,
    val teamName: String,
    val subtitle: String,
    val metric: String,
)

@Composable
fun PublicStatisticsSection(
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    tournamentName: String? = null,
    showShareAction: Boolean = false,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    var category by remember { mutableStateOf(StatLeaderboardCategory.MOST_RUNS) }
    var selectedTeam by remember { mutableStateOf("All Teams") }

    val stats = remember(linkedMatches, deliveriesByMatch, matchPlayersByMatch) {
        TournamentEngine.computeTournamentStatistics(
            matchStates = linkedMatches.map { it.scoreState },
            allDeliveriesByMatch = deliveriesByMatch,
            matchPlayersByMatch = matchPlayersByMatch,
        )
    }

    val availableTeams = remember(stats) {
        (stats.mostRuns.map { it.teamName } +
            stats.mostWickets.map { it.teamName } +
            stats.mostCatches.map { it.teamName })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val allCategoryRows: List<StatDisplayRow> = remember(stats, category) {
        when (category) {
            StatLeaderboardCategory.MOST_RUNS -> stats.mostRuns.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.innings} inn · SR ${"%.1f".format(it.strikeRate)}",
                    metric = "${it.runs} runs",
                )
            }
            StatLeaderboardCategory.HIGHEST_SCORES -> stats.highestScores.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.fours}×4 · ${it.sixes}×6",
                    metric = "${it.highestScore}",
                )
            }
            StatLeaderboardCategory.BEST_STRIKE_RATE -> stats.bestStrikeRates.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.runs} (${it.balls}b)",
                    metric = "${"%.1f".format(it.strikeRate)} SR",
                )
            }
            StatLeaderboardCategory.MOST_SIXES -> stats.mostSixes.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.runs} runs · ${it.innings} inn",
                    metric = "${it.sixes} sixes",
                )
            }
            StatLeaderboardCategory.MOST_FOURS -> stats.mostFours.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.runs} runs · ${it.innings} inn",
                    metric = "${it.fours} fours",
                )
            }
            StatLeaderboardCategory.MOST_WICKETS -> stats.mostWickets.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.oversFormatted} ov · Econ ${"%.2f".format(it.economy)}",
                    metric = "${it.wickets} wkts",
                )
            }
            StatLeaderboardCategory.BEST_BOWLING -> stats.bestBowlingFigures.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.matches} mat · ${it.wickets} total wkts",
                    metric = it.bestBowlingFormatted,
                )
            }
            StatLeaderboardCategory.BEST_ECONOMY -> stats.bestEconomies.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.oversFormatted} ov · ${it.wickets} wkts",
                    metric = "${"%.2f".format(it.economy)} eco",
                )
            }
            StatLeaderboardCategory.MOST_CATCHES -> stats.mostCatches.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.catches}c ${it.runOuts}ro ${it.stumpings}st",
                    metric = "${it.totalDismissals}",
                )
            }
            StatLeaderboardCategory.MVP -> stats.mvpStandings.map {
                StatDisplayRow(
                    playerName = it.playerName,
                    teamName = it.teamName,
                    subtitle = "${it.teamName} · ${it.runs}r · ${it.wickets}w · ${it.catches} dis",
                    metric = "${"%.0f".format(it.mvpPoints)} pts",
                )
            }
        }
    }

    val filteredRows = remember(allCategoryRows, selectedTeam) {
        if (selectedTeam == "All Teams") {
            allCategoryRows
        } else {
            allCategoryRows.filter { it.teamName.equals(selectedTeam, ignoreCase = true) }
        }
    }

    fun shareLeaderboard() {
        val heading = buildString {
            if (!tournamentName.isNullOrBlank()) append("$tournamentName — ")
            append(category.label)
            if (selectedTeam != "All Teams") append(" ($selectedTeam)")
        }
        val body = buildString {
            appendLine("📊 $heading")
            filteredRows.take(10).forEachIndexed { idx, row ->
                appendLine("${idx + 1}. ${row.playerName} (${row.teamName}) — ${row.metric}")
            }
        }.trim()
        CardShareManager.launchTextShare(context, body, preferWhatsApp = true)
    }

    val hasAnyStats = stats.mostRuns.isNotEmpty() || stats.mostWickets.isNotEmpty() || stats.mvpStandings.isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tournament leaderboards",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (hasAnyStats) {
                    Text(
                        text = "${linkedMatches.size} match${if (linkedMatches.size == 1) "" else "es"} analysed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (showShareAction && filteredRows.isNotEmpty()) {
                OutlinedButton(
                    onClick = { shareLeaderboard() },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("stats_share_button"),
                ) {
                    Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (hasAnyStats) {
            StatsLeadersSpotlightCard(
                bestBatter = stats.recommendedBestBatter,
                bestBowler = stats.recommendedBestBowler,
                mvpLeader = stats.recommendedMvp,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatLeaderboardCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("stats_category_${cat.name.lowercase()}"),
                )
            }
        }

        if (availableTeams.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (listOf("All Teams") + availableTeams).forEach { team ->
                    FilterChip(
                        selected = selectedTeam == team,
                        onClick = { selectedTeam = team },
                        label = { Text(team, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stats_team_filter_${team.lowercase().replace(" ", "_")}"),
                    )
                }
            }
        }

        if (!hasAnyStats) {
            EmptyStateCard(
                title = "No player stats yet.",
                description = "Leaderboards update automatically as tournament matches are scored.",
                icon = CricHubIcons.Bolt,
                modifier = Modifier.testTag("stats_empty_card"),
            )
        } else if (filteredRows.isEmpty()) {
            EmptyStateCard(
                title = "No ${category.label.lowercase()} entries",
                description = if (selectedTeam != "All Teams") {
                    "No qualified players recorded for $selectedTeam in this category yet."
                } else {
                    "Play more overs or score deliveries to unlock this leaderboard."
                },
                icon = CricHubIcons.Bolt,
                actionLabel = if (selectedTeam != "All Teams") "Show all teams" else null,
                onAction = if (selectedTeam != "All Teams") {
                    { selectedTeam = "All Teams" }
                } else null,
            )
        } else {
            CricHubCard(modifier = Modifier.testTag("stats_leaderboard_card")) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val topRows = filteredRows.take(15)
                    topRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stats_row_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (idx) {
                                            0 -> semantic.gold.copy(alpha = 0.22f)
                                            1, 2 -> semantic.mintTint
                                            else -> semantic.subtleSurface
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = ScoreMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.playerName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = row.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = row.metric,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (idx < topRows.lastIndex) {
                            HorizontalDivider(color = semantic.cardBorder)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsLeadersSpotlightCard(
    bestBatter: com.crichub.app.domain.scoring.TournamentBatterStat?,
    bestBowler: com.crichub.app.domain.scoring.TournamentBowlerStat?,
    mvpLeader: com.crichub.app.domain.scoring.TournamentMvpEntry?,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(
        containerColor = semantic.scoreboardBg,
        borderColor = semantic.scoreboardDeep,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_leaders_spotlight"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "TOURNAMENT LEADERS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = semantic.limeAccent,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpotlightLeaderTile(
                    roleLabel = "MOST RUNS",
                    playerName = bestBatter?.playerName ?: "—",
                    metric = bestBatter?.let { "${it.runs} runs" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
                SpotlightLeaderTile(
                    roleLabel = "WICKETS",
                    playerName = bestBowler?.playerName ?: "—",
                    metric = bestBowler?.let { "${it.wickets} wkts" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
                SpotlightLeaderTile(
                    roleLabel = "MVP",
                    playerName = mvpLeader?.playerName ?: "—",
                    metric = mvpLeader?.let { "${"%.0f".format(it.mvpPoints)} pts" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpotlightLeaderTile(
    roleLabel: String,
    playerName: String,
    metric: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = semantic.scoreboardDeep,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                color = semantic.scoreboardMuted,
                maxLines = 1,
            )
            Text(
                text = playerName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = semantic.scoreboardText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metric,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.limeAccent,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun PublicAwardsSection(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview> = emptyList(),
    deliveriesByMatch: Map<String, List<DeliveryEvent>> = emptyMap(),
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
) {
    val semantic = CricHubThemeTokens.colors
    val awards = overview.config.awards
    val prizes = overview.config.prizes

    val stats = remember(linkedMatches, deliveriesByMatch, matchPlayersByMatch) {
        if (linkedMatches.isEmpty()) {
            null
        } else {
            TournamentEngine.computeTournamentStatistics(
                matchStates = linkedMatches.map { it.scoreState },
                allDeliveriesByMatch = deliveriesByMatch,
                matchPlayersByMatch = matchPlayersByMatch,
            )
        }
    }

    fun resolveAwardName(savedName: String?, playerId: String?): String? {
        if (playerId.isNullOrBlank()) return savedName
        val fromMp = matchPlayersByMatch.values.asSequence().flatten()
            .firstOrNull {
                it.permanentPlayerId == playerId ||
                    it.matchPlayerId == playerId ||
                    it.teamPlayerId == playerId
            }?.displayName
        if (!fromMp.isNullOrBlank()) return fromMp
        val fromStats = stats?.let { st ->
            st.mvpStandings.firstOrNull { it.playerId == playerId }?.playerName
                ?: st.mostRuns.firstOrNull { it.playerId == playerId }?.playerName
                ?: st.mostWickets.firstOrNull { it.playerId == playerId }?.playerName
        }
        if (!fromStats.isNullOrBlank()) return fromStats
        val fromSquad = overview.registrations.asSequence()
            .flatMap { it.resolvedSquadPlayers().asSequence() }
            .firstOrNull { it.permanentPlayerId == playerId || it.id == playerId }
            ?.name
        return fromSquad?.takeIf { it.isNotBlank() } ?: savedName
    }

    val mvpDisplay = resolveAwardName(awards.mvpPlayerName, awards.mvpPlayerId)
    val bestBatterDisplay = resolveAwardName(awards.bestBatterName, awards.bestBatterPlayerId)
    val bestBowlerDisplay = resolveAwardName(awards.bestBowlerName, awards.bestBowlerPlayerId)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Results & awards",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )

        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "TOURNAMENT HONOURS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )

                AwardSummaryRow(
                    label = "Champion",
                    value = awards.championTeam ?: "To be decided",
                    prizeTag = prizes.winnerDisplayText,
                    highlight = !awards.championTeam.isNullOrBlank(),
                )
                HorizontalDivider(color = semantic.cardBorder)
                AwardSummaryRow(
                    label = "Runner-up",
                    value = awards.runnerUpTeam ?: "To be decided",
                    prizeTag = prizes.runnerUpDisplayText,
                )

                if (prizes.enableMvpAward) {
                    HorizontalDivider(color = semantic.cardBorder)
                    AwardSummaryRow(label = "Player of the Tournament", value = mvpDisplay ?: "Pending finalization")
                }
                if (prizes.enableBestBatterAward) {
                    HorizontalDivider(color = semantic.cardBorder)
                    AwardSummaryRow(label = "Best Batter", value = bestBatterDisplay ?: "Pending finalization")
                }
                if (prizes.enableBestBowlerAward) {
                    HorizontalDivider(color = semantic.cardBorder)
                    AwardSummaryRow(label = "Best Bowler", value = bestBowlerDisplay ?: "Pending finalization")
                }
                prizes.customAwardLabels.forEach { customLabel ->
                    HorizontalDivider(color = semantic.cardBorder)
                    val customWinnerId = awards.customWinnerPlayerIds[customLabel]
                    AwardSummaryRow(
                        label = customLabel,
                        value = resolveAwardName(awards.customWinners[customLabel], customWinnerId) ?: "Pending finalization",
                    )
                }
            }
        }
    }
}

@Composable
private fun AwardSummaryRow(
    label: String,
    value: String,
    prizeTag: String? = null,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (!prizeTag.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CricHubThemeTokens.colors.mintTint,
            ) {
                Text(
                    text = prizeTag,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
