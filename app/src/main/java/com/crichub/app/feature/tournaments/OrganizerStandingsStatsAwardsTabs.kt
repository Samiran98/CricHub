package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun OrganizerStatisticsTab(
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    tournamentName: String? = null,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
) {
    PublicStatisticsSection(
        linkedMatches = linkedMatches,
        deliveriesByMatch = deliveriesByMatch,
        tournamentName = tournamentName,
        showShareAction = true,
        matchPlayersByMatch = matchPlayersByMatch,
    )
}

@Composable
fun OrganizerAwardsTab(
    overview: TournamentOverview,
    linkedMatches: List<MatchOverview>,
    deliveriesByMatch: Map<String, List<DeliveryEvent>>,
    onSaveAwardsAndComplete: suspend (
        awards: TournamentAwardsConfig,
        prizesDistributed: Boolean,
        markCompleted: Boolean,
    ) -> Unit,
    onOpenWinnerPoster: () -> Unit,
    onOpenFinance: (() -> Unit)? = null,
    matchPlayersByMatch: Map<String, List<MatchPlayerAttribution>> = emptyMap(),
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stats = remember(linkedMatches, deliveriesByMatch, matchPlayersByMatch) {
        TournamentEngine.computeTournamentStatistics(
            matchStates = linkedMatches.map { it.scoreState },
            allDeliveriesByMatch = deliveriesByMatch,
            matchPlayersByMatch = matchPlayersByMatch,
        )
    }

    val teamOptions = remember(overview.registrations, overview.teams) {
        (overview.registrations.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName } + overview.teams)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val finalFixture = remember(overview.fixtures) {
        overview.fixtures.lastOrNull { it.roundName.equals("Final", ignoreCase = true) && it.isCompleted }
    }
    val suggestedChampion = remember(finalFixture) {
        finalFixture?.winnerName?.trim()?.takeIf { it.isNotBlank() }
    }
    val suggestedRunnerUp = remember(finalFixture, suggestedChampion) {
        if (finalFixture == null || suggestedChampion == null) {
            null
        } else {
            when {
                finalFixture.winnerName.equals(finalFixture.teamAName, ignoreCase = true) -> finalFixture.teamBName
                finalFixture.winnerName.equals(finalFixture.teamBName, ignoreCase = true) -> finalFixture.teamAName
                else -> null
            }
        }
    }

    val initialAwards = overview.config.awards
    var championTeam by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.championTeam.orEmpty()) }
    var runnerUpTeam by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.runnerUpTeam.orEmpty()) }
    var mvpName by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.mvpPlayerName.orEmpty()) }
    var bestBatter by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.bestBatterName.orEmpty()) }
    var bestBowler by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.bestBowlerName.orEmpty()) }
    var mvpPlayerId by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.mvpPlayerId) }
    var bestBatterPlayerId by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.bestBatterPlayerId) }
    var bestBowlerPlayerId by remember(overview.entity.id, initialAwards) { mutableStateOf(initialAwards.bestBowlerPlayerId) }
    var prizesDistributed by remember(overview.entity.id, overview.config.prizes.prizesDistributed) {
        mutableStateOf(overview.config.prizes.prizesDistributed)
    }
    val customWinners = remember(overview.entity.id, initialAwards.customWinners) {
        mutableStateMapOf<String, String>().apply { putAll(initialAwards.customWinners) }
    }

    val prizes = overview.config.prizes
    val summary = overview.financialSummary

    val coreSlots = remember(
        championTeam,
        runnerUpTeam,
        mvpName,
        bestBatter,
        bestBowler,
        prizes,
    ) {
        buildList {
            add(championTeam.isNotBlank())
            add(runnerUpTeam.isNotBlank())
            if (prizes.enableMvpAward) add(mvpName.isNotBlank())
            if (prizes.enableBestBatterAward) add(bestBatter.isNotBlank())
            if (prizes.enableBestBowlerAward) add(bestBowler.isNotBlank())
        }
    }
    val assignedCount = coreSlots.count { it }
    val hasSuggestions = suggestedChampion != null ||
        stats.recommendedMvp != null ||
        stats.recommendedBestBatter != null ||
        stats.recommendedBestBowler != null

    fun applySuggestions() {
        var applied = 0
        if (championTeam.isBlank() && suggestedChampion != null) {
            championTeam = suggestedChampion
            applied++
        }
        if (runnerUpTeam.isBlank() && suggestedRunnerUp != null) {
            runnerUpTeam = suggestedRunnerUp
            applied++
        }
        if (prizes.enableMvpAward && mvpName.isBlank() && stats.recommendedMvp != null) {
            mvpName = stats.recommendedMvp.playerName
            mvpPlayerId = stats.recommendedMvp.playerId
            applied++
        }
        if (prizes.enableBestBatterAward && bestBatter.isBlank() && stats.recommendedBestBatter != null) {
            bestBatter = stats.recommendedBestBatter.playerName
            bestBatterPlayerId = stats.recommendedBestBatter.playerId
            applied++
        }
        if (prizes.enableBestBowlerAward && bestBowler.isBlank() && stats.recommendedBestBowler != null) {
            bestBowler = stats.recommendedBestBowler.playerName
            bestBowlerPlayerId = stats.recommendedBestBowler.playerId
            applied++
        }
        Toast.makeText(
            context,
            if (applied > 0) "Auto-filled $applied award${if (applied == 1) "" else "s"}" else "All suggested awards already filled",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun buildAwards(finalized: Boolean) = TournamentAwardsConfig(
        championTeam = championTeam.trim().takeIf { it.isNotBlank() },
        runnerUpTeam = runnerUpTeam.trim().takeIf { it.isNotBlank() },
        mvpPlayerName = mvpName.trim().takeIf { it.isNotBlank() },
        bestBatterName = bestBatter.trim().takeIf { it.isNotBlank() },
        bestBowlerName = bestBowler.trim().takeIf { it.isNotBlank() },
        customWinners = customWinners.filterValues { it.isNotBlank() }.mapValues { it.value.trim() },
        awardsFinalized = finalized,
        mvpPlayerId = mvpPlayerId,
        bestBatterPlayerId = bestBatterPlayerId,
        bestBowlerPlayerId = bestBowlerPlayerId,
    )

    fun shareResults() {
        val text = buildString {
            appendLine("🏆 *${overview.entity.name} — Tournament Results*")
            if (championTeam.isNotBlank()) appendLine("🥇 Champion: $championTeam (${prizes.winnerDisplayText})")
            if (runnerUpTeam.isNotBlank()) appendLine("🥈 Runner-up: $runnerUpTeam (${prizes.runnerUpDisplayText})")
            if (mvpName.isNotBlank()) appendLine("⭐ MVP: $mvpName")
            if (bestBatter.isNotBlank()) appendLine("🏏 Best Batter: $bestBatter")
            if (bestBowler.isNotBlank()) appendLine("🎯 Best Bowler: $bestBowler")
            customWinners.forEach { (award, winner) ->
                if (winner.isNotBlank()) appendLine("🎖 $award: $winner")
            }
            append("Powered by CricHub")
        }
        CardShareManager.launchTextShare(context, text, preferWhatsApp = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Honours Summary & Auto-Fill Card
        CricHubCard(modifier = Modifier.testTag("awards_summary_card")) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "AWARDS & COMPLETION",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "$assignedCount / ${coreSlots.size} honours assigned",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "1st: ${prizes.winnerDisplayText} · 2nd: ${prizes.runnerUpDisplayText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TournamentStatusPill(status = overview.status, compact = true)
                }

                if (hasSuggestions) {
                    OutlinedButton(
                        onClick = { applySuggestions() },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("awards_autofill_button"),
                    ) {
                        Icon(CricHubIcons.Award, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Auto-fill from stats & final", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 2. Team Honours Card
        CricHubCard(modifier = Modifier.testTag("awards_team_honours_card")) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "CHAMPION & RUNNER-UP",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )

                CricHubOutlinedTextField(
                    value = championTeam,
                    onValueChange = { championTeam = it },
                    label = { Text("Champion team (${prizes.winnerDisplayText})") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("awards_champion_input"),
                )
                if (suggestedChampion != null || teamOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (suggestedChampion != null) {
                            FilterChip(
                                selected = championTeam.equals(suggestedChampion, ignoreCase = true),
                                onClick = { championTeam = suggestedChampion },
                                label = { Text("Final winner: $suggestedChampion") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("awards_suggested_champion_chip"),
                            )
                        }
                        teamOptions
                            .filter { !it.equals(suggestedChampion, ignoreCase = true) }
                            .forEach { team ->
                                FilterChip(
                                    selected = championTeam.equals(team, ignoreCase = true),
                                    onClick = { championTeam = team },
                                    label = { Text(team, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                    }
                }

                CricHubOutlinedTextField(
                    value = runnerUpTeam,
                    onValueChange = { runnerUpTeam = it },
                    label = { Text("Runner-up team (${prizes.runnerUpDisplayText})") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("awards_runner_up_input"),
                )
                if (suggestedRunnerUp != null || teamOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (suggestedRunnerUp != null) {
                            FilterChip(
                                selected = runnerUpTeam.equals(suggestedRunnerUp, ignoreCase = true),
                                onClick = { runnerUpTeam = suggestedRunnerUp },
                                label = { Text("Final runner-up: $suggestedRunnerUp") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("awards_suggested_runner_up_chip"),
                            )
                        }
                        teamOptions
                            .filter {
                                !it.equals(championTeam, ignoreCase = true) &&
                                    !it.equals(suggestedRunnerUp, ignoreCase = true)
                            }
                            .forEach { team ->
                                FilterChip(
                                    selected = runnerUpTeam.equals(team, ignoreCase = true),
                                    onClick = { runnerUpTeam = team },
                                    label = { Text(team, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                )
                            }
                    }
                }
            }
        }

        // 3. Individual Player Awards Card
        CricHubCard(modifier = Modifier.testTag("awards_player_honours_card")) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "INDIVIDUAL PLAYER HONOURS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )

                if (prizes.enableMvpAward) {
                    CricHubOutlinedTextField(
                        value = mvpName,
                        onValueChange = {
                            mvpName = it
                            if (!it.equals(stats.recommendedMvp?.playerName, ignoreCase = true)) {
                                mvpPlayerId = null
                            }
                        },
                        label = { Text("Player of the Tournament (MVP)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("awards_mvp_input"),
                    )
                    stats.recommendedMvp?.let { rec ->
                        FilterChip(
                            selected = (mvpPlayerId != null && mvpPlayerId == rec.playerId) ||
                                (mvpPlayerId == null && mvpName.equals(rec.playerName, ignoreCase = true)),
                            onClick = {
                                mvpName = rec.playerName
                                mvpPlayerId = rec.playerId
                            },
                            label = { Text("Suggested: ${rec.playerName} (${"%.0f".format(rec.mvpPoints)} pts)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("awards_suggested_mvp_chip"),
                        )
                    }
                }

                if (prizes.enableBestBatterAward) {
                    CricHubOutlinedTextField(
                        value = bestBatter,
                        onValueChange = {
                            bestBatter = it
                            if (!it.equals(stats.recommendedBestBatter?.playerName, ignoreCase = true)) {
                                bestBatterPlayerId = null
                            }
                        },
                        label = { Text("Best Batter") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("awards_batter_input"),
                    )
                    stats.recommendedBestBatter?.let { rec ->
                        FilterChip(
                            selected = (bestBatterPlayerId != null && bestBatterPlayerId == rec.playerId) ||
                                (bestBatterPlayerId == null && bestBatter.equals(rec.playerName, ignoreCase = true)),
                            onClick = {
                                bestBatter = rec.playerName
                                bestBatterPlayerId = rec.playerId
                            },
                            label = { Text("Suggested: ${rec.playerName} (${rec.runs} runs)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("awards_suggested_batter_chip"),
                        )
                    }
                }

                if (prizes.enableBestBowlerAward) {
                    CricHubOutlinedTextField(
                        value = bestBowler,
                        onValueChange = {
                            bestBowler = it
                            if (!it.equals(stats.recommendedBestBowler?.playerName, ignoreCase = true)) {
                                bestBowlerPlayerId = null
                            }
                        },
                        label = { Text("Best Bowler") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("awards_bowler_input"),
                    )
                    stats.recommendedBestBowler?.let { rec ->
                        FilterChip(
                            selected = (bestBowlerPlayerId != null && bestBowlerPlayerId == rec.playerId) ||
                                (bestBowlerPlayerId == null && bestBowler.equals(rec.playerName, ignoreCase = true)),
                            onClick = {
                                bestBowler = rec.playerName
                                bestBowlerPlayerId = rec.playerId
                            },
                            label = { Text("Suggested: ${rec.playerName} (${rec.wickets} wkts)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("awards_suggested_bowler_chip"),
                        )
                    }
                }

                prizes.customAwardLabels.forEach { label ->
                    CricHubOutlinedTextField(
                        value = customWinners[label].orEmpty(),
                        onValueChange = { customWinners[label] = it },
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 4. Private Prize Settlement & Finance Link Card
        CricHubCard(modifier = Modifier.testTag("awards_settlement_card")) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PRIZE SETTLEMENT (ORGANIZER ONLY)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                AwardSettlementRow("Available cash balance", "₹${formatInr(summary.availableCashBalanceInr)}")
                if (summary.configuredPrizePoolInr > 0) {
                    AwardSettlementRow("Configured cash pool", "₹${formatInr(summary.configuredPrizePoolInr)}")
                    AwardSettlementRow("Prize payouts recorded", "₹${formatInr(summary.prizePayoutsInr)}")
                    if (summary.outstandingPrizeObligationsInr > 0) {
                        AwardSettlementRow(
                            label = "Outstanding prize obligations",
                            value = "₹${formatInr(summary.outstandingPrizeObligationsInr)}",
                            highlightWicket = true,
                        )
                    }
                }
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Prizes distributed", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = if (prizesDistributed) "Marked settled by organizer" else "Toggle on once trophies/cash are handed over",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prizesDistributed,
                        onCheckedChange = { prizesDistributed = it },
                        modifier = Modifier.testTag("switch_prizes_distributed"),
                    )
                }
                if (onOpenFinance != null && summary.outstandingPrizeObligationsInr > 0) {
                    TextButton(
                        onClick = onOpenFinance,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("awards_open_finance_button"),
                    ) {
                        Text("Record prize payout in Finance ›", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // 5. Lifecycle-Aware Primary & Sharing Actions
        if (overview.status == TournamentStatus.COMPLETED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenWinnerPoster,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("winner_poster_button"),
                ) {
                    Text("Winner Poster", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { shareResults() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("share_results_button"),
                ) {
                    Text("Share results", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        onSaveAwardsAndComplete(buildAwards(finalized = true), prizesDistributed, false)
                        Toast.makeText(context, "Awards updated", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_awards_button"),
            ) {
                Text("Save award updates", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            onSaveAwardsAndComplete(buildAwards(finalized = false), prizesDistributed, false)
                            Toast.makeText(context, "Awards saved", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_awards_button"),
                ) {
                    Text("Save awards", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        scope.launch {
                            onSaveAwardsAndComplete(buildAwards(finalized = true), prizesDistributed, true)
                            Toast.makeText(context, "Tournament marked completed", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("complete_tournament_button"),
                ) {
                    Text("Mark completed", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenWinnerPoster,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("winner_poster_button"),
                ) {
                    Text("Winner Poster", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { shareResults() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("share_results_button"),
                ) {
                    Text("Share results", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AwardSettlementRow(
    label: String,
    value: String,
    highlightWicket: Boolean = false,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlightWicket) semantic.wicket else MaterialTheme.colorScheme.onSurface,
        )
    }
}
