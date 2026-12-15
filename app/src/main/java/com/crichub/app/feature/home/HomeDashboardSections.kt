package com.crichub.app.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.SectionHeader
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.PlayerCareerStats
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.feature.tournaments.PublicTournamentCard
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
internal fun HomeConditionalSyncStrip(
    isOnline: Boolean,
    isGuest: Boolean,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    onSyncNow: () -> Unit,
    onOpenAuthUpgrade: () -> Unit,
) {
    val shouldShow = !isOnline ||
        syncVisualState == SyncVisualState.WAITING_SYNC ||
        syncVisualState == SyncVisualState.SYNCING ||
        syncVisualState == SyncVisualState.FAILED
    if (!shouldShow) return

    val semantic = CricHubThemeTokens.colors
    val (icon, tint, message) = when {
        !isOnline -> Triple(
            CricHubIcons.CloudOff,
            MaterialTheme.colorScheme.onSurfaceVariant,
            stringResource(R.string.home_offline_status_strip),
        )
        syncVisualState == SyncVisualState.FAILED -> Triple(
            CricHubIcons.Warning,
            semantic.wicket,
            stringResource(R.string.home_sync_failed_strip),
        )
        syncVisualState == SyncVisualState.SYNCING -> Triple(
            CricHubIcons.CloudSync,
            MaterialTheme.colorScheme.primary,
            stringResource(R.string.scoring_syncing),
        )
        else -> {
            val count = pendingSyncCount.coerceAtLeast(1)
            val text = if (count == 1) {
                stringResource(R.string.home_pending_sync_strip, count)
            } else {
                stringResource(R.string.home_pending_sync_strip_plural, count)
            }
            Triple(CricHubIcons.CloudSync, semantic.gold, text)
        }
    }

    val showAction = isOnline && syncVisualState != SyncVisualState.SYNCING

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_sync_status_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = message,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (showAction) {
                TextButton(
                    onClick = { if (isGuest) onOpenAuthUpgrade() else onSyncNow() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_sync_strip_action"),
                ) {
                    Text(
                        text = if (syncVisualState == SyncVisualState.FAILED) {
                            stringResource(R.string.action_retry)
                        } else {
                            stringResource(R.string.home_sync_now)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeLiveMatchesSection(
    liveMatches: List<HomeLiveMatchCardModel>,
    onViewAll: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onViewLiveScore: (String) -> Unit,
) {
    if (liveMatches.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_live_matches),
            actionLabel = stringResource(R.string.home_view_all),
            onActionClick = onViewAll,
            actionTestTag = "home_live_view_all",
        )

        if (liveMatches.size == 1) {
            val item = liveMatches.first()
            LiveMatchCard(
                model = item,
                onClick = {
                    val terminal = item.status == com.crichub.app.domain.scoring.MatchStatus.COMPLETED ||
                        item.status == com.crichub.app.domain.scoring.MatchStatus.ABANDONED
                    if (!terminal && item.canScore) onResumeScoring(item.matchId) else onViewLiveScore(item.matchId)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(liveMatches, key = { it.matchId }) { item ->
                    LiveMatchCard(
                        model = item,
                        onClick = {
                            val terminal = item.status == com.crichub.app.domain.scoring.MatchStatus.COMPLETED ||
                                item.status == com.crichub.app.domain.scoring.MatchStatus.ABANDONED
                            if (!terminal && item.canScore) onResumeScoring(item.matchId) else onViewLiveScore(item.matchId)
                        },
                        modifier = Modifier.width(LIVE_MATCH_CARD_CAROUSEL_WIDTH),
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeAroundBoundarySection(
    tournaments: List<HomeBoundaryTournamentCardModel>,
    onExploreAll: () -> Unit,
    onOpenTournament: (String) -> Unit,
    userRegion: String = "",
    savedTournamentIds: Set<String> = emptySet(),
    onToggleBookmark: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sectionTitle = remember(userRegion) {
        val clean = userRegion.trim()
        val isGenericOrEmpty = clean.isBlank() ||
            clean.equals("India", ignoreCase = true) ||
            clean.equals("Around India", ignoreCase = true) ||
            clean.equals("Unknown", ignoreCase = true) ||
            clean.equals("Location TBD", ignoreCase = true)
        if (isGenericOrEmpty) {
            "Discover Tournaments"
        } else {
            context.getString(R.string.home_around_boundary)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = sectionTitle,
            actionLabel = stringResource(R.string.home_explore),
            onActionClick = onExploreAll,
            actionTestTag = "home_boundary_explore",
        )

        if (tournaments.isEmpty()) {
            CricHubCard(
                onClick = onExploreAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_boundary_empty_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Trophy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_boundary_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.home_boundary_empty_action),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tournaments.forEach { model ->
                    PublicTournamentCard(
                        model = model,
                        isBookmarked = model.id in savedTournamentIds,
                        onToggleBookmark = onToggleBookmark?.let { fn -> { fn(model.id) } },
                        onShareTournament = {
                            val formatLabel = playingFormatDisplayName(context, model.playingConditions)
                            val text = buildString {
                                append("${model.name} (${model.category.label} · $formatLabel)\n")
                                append("${model.ballType.displayName} · ${model.oversPerMatch} overs · ${model.format.label}\n")
                                append("Venue: ${model.venue.ifBlank { model.locality }}\n")
                                append("Dates: ${model.startDateLabel.ifBlank { "Upcoming" }}\n")
                                append("Entry: ${if (model.entryFeeInr > 0) "₹${formatInr(model.entryFeeInr)}" else "Free"} · Winner: ${model.winnerPrizeText}")
                            }
                            CardShareManager.launchTextShare(context, text)
                        },
                        onClick = { onOpenTournament(model.id) },
                        testTagPrefix = "home_boundary_card",
                    )
                }
            }
        }
    }
}

internal data class ParsedPrizeInfo(
    val primaryText: String,
    val extraText: String? = null,
)

internal fun parsePrizeText(rawText: String, trophyLocalized: String): ParsedPrizeInfo {
    val clean = rawText.replace("Trophy", trophyLocalized).trim()
    if (clean.isBlank()) return ParsedPrizeInfo(primaryText = trophyLocalized)
    if (clean.contains('+')) {
        val parts = clean.split('+').map { it.trim() }.filter { it.isNotBlank() }
        val primary = parts.firstOrNull().orEmpty()
        val extra = if (parts.size > 1) "+ " + parts.drop(1).joinToString(", ") else null
        return ParsedPrizeInfo(primaryText = primary, extraText = extra)
    }
    return ParsedPrizeInfo(primaryText = clean, extraText = null)
}

@Composable
internal fun HomeMyCricketSection(
    playerProfile: PlayerProfile?,
    playerCareerStats: PlayerCareerStats?,
    onOpenPlayerProfile: (String) -> Unit,
    onViewAccountProfile: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = stringResource(R.string.home_my_cricket))

        if (playerProfile != null) {
            val stats = playerCareerStats
            val initial = playerProfile.fullName
                .trim()
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                ?: "P"

            CricHubCard(
                onClick = { onOpenPlayerProfile(playerProfile.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_my_cricket_stats_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(semantic.mintTint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playerProfile.fullName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = playerProfile.playingRole.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        TextButton(
                            onClick = { onViewAccountProfile?.invoke() ?: onOpenPlayerProfile(playerProfile.id) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_my_cricket_view_profile"),
                        ) {
                            Text(
                                text = stringResource(R.string.my_cricket_view_profile),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = CricHubIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MyCricketStatCell(
                            value = (stats?.matchesPlayed ?: 0).toString(),
                            label = stringResource(R.string.my_cricket_matches),
                            modifier = Modifier.weight(1f),
                        )
                        MyCricketStatCell(
                            value = (stats?.totalRuns ?: 0).toString(),
                            label = stringResource(R.string.my_cricket_runs),
                            modifier = Modifier.weight(1f),
                        )
                        MyCricketStatCell(
                            value = (stats?.wicketsTaken ?: 0).toString(),
                            label = stringResource(R.string.my_cricket_wickets),
                            modifier = Modifier.weight(1f),
                        )
                        MyCricketStatCell(
                            value = (stats?.playerOfMatchCount ?: 0).toString(),
                            label = stringResource(R.string.my_cricket_pom),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            CricHubCard(
                onClick = { onOpenPlayerProfile("self") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_my_cricket_claim_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(semantic.mintTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Teams,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.my_cricket_claim_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.my_cricket_claim_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = stringResource(R.string.my_cricket_create_profile_cta),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MyCricketStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
