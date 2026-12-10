package com.crichub.app.feature.tournaments

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.TournamentBannerMedia
import com.crichub.app.core.designsystem.resolveTournamentFallbackDrawable
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@DrawableRes
fun categoryFallbackBannerRes(category: TournamentCategory): Int =
    resolveTournamentFallbackDrawable(category = category)

@Composable
fun TournamentBannerImage(
    title: String,
    category: TournamentCategory,
    bannerUrl: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ballType: BallType? = null,
    posterConfig: TournamentPosterConfig? = null,
    widthHintPx: Int = 900,
    enableFullScreenPreview: Boolean = false,
    preserveAspectRatio: Boolean = false,
) {
    TournamentBannerMedia(
        title = title,
        bannerUrl = bannerUrl,
        category = category,
        playingFormat = playingFormat,
        ballType = ballType,
        posterConfig = posterConfig,
        modifier = modifier,
        contentScale = contentScale,
        widthHintPx = widthHintPx,
        enableFullScreenPreview = enableFullScreenPreview,
        preserveAspectRatio = preserveAspectRatio,
    )
}

@Composable
fun TournamentStatusPill(
    status: TournamentStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val semantic = CricHubThemeTokens.colors
    val (dotColor, bgColor, textColor) = when (status) {
        TournamentStatus.REGISTRATION_OPEN -> Triple(semantic.live, semantic.mintTint, MaterialTheme.colorScheme.primary)
        TournamentStatus.ONGOING -> Triple(semantic.liveDot, semantic.wicketBg, semantic.liveDot)
        TournamentStatus.COMPLETED -> Triple(semantic.gold, semantic.warningBg, semantic.warningInk)
        TournamentStatus.DRAFT -> Triple(semantic.extra, semantic.subtleSurface, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val statusText = when (status) {
        TournamentStatus.REGISTRATION_OPEN -> stringResource(R.string.tournament_status_open)
        TournamentStatus.ONGOING -> stringResource(R.string.tournament_status_live)
        TournamentStatus.COMPLETED -> stringResource(R.string.tournament_status_completed)
        TournamentStatus.DRAFT -> stringResource(R.string.tournament_status_draft)
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 6.dp else 7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 10.sp else 11.sp,
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TournamentBannerCanvasHeader(
    title: String,
    monogram: String,
    categoryLabel: String,
    metaLine: String,
    bannerUrl: String?,
    status: TournamentStatus,
    height: Dp = 148.dp,
    category: TournamentCategory? = null,
    playingConditions: PlayingConditions = PlayingConditions(),
    ballType: BallType? = null,
    posterConfig: TournamentPosterConfig? = null,
    isBookmarked: Boolean? = null,
    onToggleBookmark: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val resolvedCategory = category ?: TournamentCategory.entries.firstOrNull {
        it.label.equals(categoryLabel, ignoreCase = true)
    } ?: TournamentCategory.VILLAGE
    val hasRenderableCustomBanner = androidx.compose.runtime.remember(bannerUrl, context) {
        MediaUrlResolver.resolveBannerDisplayUrl(bannerUrl, context = context) != null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        TournamentBannerImage(
            title = title,
            category = resolvedCategory,
            bannerUrl = bannerUrl,
            playingFormat = playingConditions.format,
            ballType = ballType,
            posterConfig = posterConfig,
            enableFullScreenPreview = hasRenderableCustomBanner,
            modifier = Modifier.fillMaxSize(),
        )

        if (!hasRenderableCustomBanner) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color(0xCC0A261B),
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${monogram.ifBlank { "CH" }.uppercase()} · ${categoryLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = semantic.scoreboardMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TournamentStatusPill(status = status)
                        if (isBookmarked != null && onToggleBookmark != null) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.35f),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                IconButton(
                                    onClick = onToggleBookmark,
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                        contentDescription = if (isBookmarked) "Remove saved bookmark" else "Save tournament",
                                        tint = if (isBookmarked) CoinGold else Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = semantic.scoreboardText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PlayingFormatBadge(
                        conditions = playingConditions,
                        onDarkSurface = true,
                        compact = true,
                    )
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = semantic.scoreboardMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            // Keep organizer's custom uploaded banner clear and unobstructed; show lightweight edge pills only
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)
                        )
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TournamentStatusPill(status = status)
                if (isBookmarked != null && onToggleBookmark != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.4f),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                contentDescription = if (isBookmarked) "Remove saved bookmark" else "Save tournament",
                                tint = if (isBookmarked) CoinGold else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Image,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "View poster",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun TournamentFeaturedCard(
    id: String,
    name: String,
    category: TournamentCategory,
    format: TournamentFormat,
    ballType: BallType,
    oversPerMatch: Int,
    maxTeams: Int,
    confirmedTeamsCount: Int,
    venue: String,
    cityRegion: String,
    startDateLabel: String,
    endDateLabel: String,
    registrationDeadlineLabel: String,
    entryFeeInr: Int,
    winnerCashInr: Int,
    winnerTrophy: Boolean,
    runnerUpCashInr: Int,
    runnerUpTrophy: Boolean,
    bannerUrl: String?,
    status: TournamentStatus,
    distanceKm: Double?,
    isBookmarked: Boolean,
    playingConditions: PlayingConditions = PlayingConditions(),
    posterConfig: TournamentPosterConfig? = null,
    creatorName: String = "",
    isOwner: Boolean = false,
    onToggleBookmark: () -> Unit,
    onShareTournament: () -> Unit,
    onCardClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val slotsLeft = (maxTeams - confirmedTeamsCount).coerceAtLeast(0)
    val progress = if (maxTeams > 0) (confirmedTeamsCount.toFloat() / maxTeams).coerceIn(0f, 1f) else 0f
    val dateRange = buildDateRangeLabel(startDateLabel, endDateLabel)
    val urgencyText = buildRealUrgencyLabel(status, slotsLeft, registrationDeadlineLabel)

    CricHubCard(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_$id"),
    ) {
        Column {
            // Pure imagery strip without duplicated title/stats
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
            ) {
                TournamentBannerImage(
                    title = name,
                    category = category,
                    bannerUrl = bannerUrl,
                    playingFormat = playingConditions.format,
                    ballType = ballType,
                    posterConfig = posterConfig,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.55f),
                                )
                            )
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC0D3324),
                    ) {
                        Text(
                            text = "${category.label} · ${format.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    TournamentStatusPill(status = status, compact = true)
                }

                if (distanceKm != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "${TournamentDistanceHelper.formatDistanceKm(distanceKm)} away",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            PlayingFormatBadge(
                                conditions = playingConditions,
                                compact = true,
                            )
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${ballType.displayName} · $oversPerMatch Overs · ${format.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val creatorLabel = when {
                            isOwner -> stringResource(R.string.tournament_created_by_you)
                            creatorName.isNotBlank() -> stringResource(R.string.tournament_created_by, creatorName)
                            else -> null
                        }
                        if (creatorLabel != null) {
                            Text(
                                text = creatorLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                contentDescription = if (isBookmarked) "Saved tournament" else "Save tournament",
                                tint = if (isBookmarked) CoinGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onShareTournament,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Share,
                                contentDescription = "Share tournament",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Pin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = listOf(venue, cityRegion).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Calendar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = dateRange,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                PrizeAndFeeStrip(
                    entryFeeInr = entryFeeInr,
                    winnerCashInr = winnerCashInr,
                    winnerTrophy = winnerTrophy,
                    runnerUpCashInr = runnerUpCashInr,
                    runnerUpTrophy = runnerUpTrophy,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "$confirmedTeamsCount/$maxTeams teams",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = ScoreMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (urgencyText != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (slotsLeft in 0..3) semantic.warningBg else semantic.mintTint,
                                ) {
                                    Text(
                                        text = urgencyText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                        ),
                                        color = if (slotsLeft in 0..3) semantic.warningInk else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (slotsLeft > 0) "$slotsLeft left" else "Full",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (slotsLeft > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = semantic.subtleSurface,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TournamentCompactCard(
    id: String,
    name: String,
    category: TournamentCategory,
    format: TournamentFormat,
    ballType: BallType,
    oversPerMatch: Int,
    maxTeams: Int,
    confirmedTeamsCount: Int,
    venue: String,
    cityRegion: String,
    startDateLabel: String,
    endDateLabel: String,
    registrationDeadlineLabel: String,
    entryFeeInr: Int,
    winnerCashInr: Int,
    winnerTrophy: Boolean,
    runnerUpCashInr: Int,
    runnerUpTrophy: Boolean,
    bannerUrl: String?,
    status: TournamentStatus,
    distanceKm: Double?,
    isBookmarked: Boolean,
    playingConditions: PlayingConditions = PlayingConditions(),
    posterConfig: TournamentPosterConfig? = null,
    creatorName: String = "",
    isOwner: Boolean = false,
    onToggleBookmark: () -> Unit,
    onShareTournament: () -> Unit,
    onCardClick: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val slotsLeft = (maxTeams - confirmedTeamsCount).coerceAtLeast(0)
    val dateRange = buildDateRangeLabel(startDateLabel, endDateLabel)
    val urgencyText = buildRealUrgencyLabel(status, slotsLeft, registrationDeadlineLabel)
    val locationLabel = buildString {
        append(listOf(venue, cityRegion).filter { it.isNotBlank() }.distinct().joinToString(" · "))
        if (distanceKm != null) {
            if (isNotEmpty()) append(" · ")
            append(TournamentDistanceHelper.formatDistanceKm(distanceKm))
        }
    }

    CricHubCard(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_$id"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 82.dp, height = 88.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    TournamentBannerImage(
                        title = name,
                        category = category,
                        bannerUrl = bannerUrl,
                        playingFormat = playingConditions.format,
                        ballType = ballType,
                        posterConfig = posterConfig,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TournamentStatusPill(status = status, compact = true)
                            Text(
                                text = "${ballType.displayName} · ${oversPerMatch}ov · ${format.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                    contentDescription = if (isBookmarked) "Remove bookmark" else "Save tournament",
                                    tint = if (isBookmarked) CoinGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = onShareTournament,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Share,
                                    contentDescription = "Share tournament",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        PlayingFormatBadge(
                            conditions = playingConditions,
                            compact = true,
                        )
                    }

                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        minLines = 1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Pin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = locationLabel.ifBlank { "Ground TBD" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val creatorLabel = when {
                        isOwner -> stringResource(R.string.tournament_created_by_you)
                        creatorName.isNotBlank() -> stringResource(R.string.tournament_created_by, creatorName)
                        else -> null
                    }
                    if (creatorLabel != null) {
                        Text(
                            text = creatorLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Calendar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = dateRange,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (urgencyText != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (slotsLeft in 0..3) semantic.warningBg else semantic.mintTint,
                            ) {
                                Text(
                                    text = urgencyText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                    color = if (slotsLeft in 0..3) semantic.warningInk else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Compact Single-Line Metrics Bar (Fee | Winner | Runner-up | Slots)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactMetricCell(
                        label = "ENTRY",
                        value = if (entryFeeInr > 0) "₹${formatInr(entryFeeInr)}" else "Free",
                        modifier = Modifier.weight(0.95f),
                    )
                    VerticalMetricDivider()
                    CompactMetricCell(
                        label = "WINNER",
                        value = buildPrizeShortText(winnerCashInr, winnerTrophy),
                        modifier = Modifier.weight(1.05f),
                    )
                    VerticalMetricDivider()
                    CompactMetricCell(
                        label = "RUNNER-UP",
                        value = buildRunnerUpShortText(runnerUpCashInr, runnerUpTrophy),
                        modifier = Modifier.weight(1.05f),
                    )
                    VerticalMetricDivider()
                    CompactMetricCell(
                        label = "SLOTS",
                        value = if (slotsLeft > 0) "$slotsLeft/$maxTeams left" else "Full",
                        valueColor = if (slotsLeft > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(0.95f),
                    )
                }
            }
        }
    }
}

@Composable
fun OrganizerTournamentSummaryCard(
    id: String,
    name: String,
    category: TournamentCategory,
    venue: String,
    cityRegion: String,
    startDateLabel: String,
    endDateLabel: String,
    maxTeams: Int,
    confirmedTeamsCount: Int,
    pendingRegistrationsCount: Int,
    collectedFeesInr: Int,
    outstandingFeesInr: Int,
    upcomingFixtureSummary: String?,
    bannerUrl: String?,
    status: TournamentStatus,
    isDraft: Boolean,
    playingConditions: PlayingConditions = PlayingConditions(),
    ballType: BallType? = null,
    posterConfig: TournamentPosterConfig? = null,
    creatorName: String = "",
    isOwner: Boolean = true,
    onCardClick: () -> Unit,
    onAddTeam: () -> Unit,
    onRecordPayment: () -> Unit,
    onManageFixtures: () -> Unit,
    onShareTournament: () -> Unit,
    onContinueDraft: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val dateRange = buildDateRangeLabel(startDateLabel, endDateLabel)

    CricHubCard(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_$id"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    TournamentBannerImage(
                        title = name,
                        category = category,
                        bannerUrl = bannerUrl,
                        playingFormat = playingConditions.format,
                        ballType = ballType,
                        posterConfig = posterConfig,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TournamentStatusPill(status = status, compact = true)
                        PlayingFormatBadge(
                            conditions = playingConditions,
                            compact = true,
                        )
                        if (pendingRegistrationsCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = semantic.warningBg,
                            ) {
                                Text(
                                    text = "$pendingRegistrationsCount pending",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                    color = semantic.warningInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            listOf(venue, cityRegion).filter { it.isNotBlank() }.distinct().joinToString(" · ").takeIf { it.isNotBlank() },
                            dateRange,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val creatorLabel = when {
                        isOwner -> stringResource(R.string.tournament_created_by_you)
                        creatorName.isNotBlank() -> stringResource(R.string.tournament_created_by, creatorName)
                        else -> null
                    }
                    if (creatorLabel != null) {
                        Text(
                            text = creatorLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = CricHubIcons.ChevronRight,
                    contentDescription = "Open organizer dashboard",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (isDraft && onContinueDraft != null) {
                Button(
                    onClick = onContinueDraft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("continue_draft_$id"),
                ) {
                    Text("Continue draft", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            } else {
                // Organizer-Only Financial & Operational Summary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompactMetricCell(
                                label = "CONFIRMED",
                                value = "$confirmedTeamsCount/$maxTeams",
                                modifier = Modifier.weight(1f),
                            )
                            VerticalMetricDivider()
                            CompactMetricCell(
                                label = "PENDING",
                                value = "$pendingRegistrationsCount req",
                                valueColor = if (pendingRegistrationsCount > 0) semantic.warningInk else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            VerticalMetricDivider()
                            CompactMetricCell(
                                label = "COLLECTED",
                                value = "₹${formatInr(collectedFeesInr)}",
                                valueColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            VerticalMetricDivider()
                            CompactMetricCell(
                                label = "DUE",
                                value = "₹${formatInr(outstandingFeesInr)}",
                                valueColor = if (outstandingFeesInr > 0) semantic.warningInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Clock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = upcomingFixtureSummary ?: "No upcoming fixtures scheduled",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = if (upcomingFixtureSummary != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Organizer 1-Tap Quick Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OrganizerQuickActionPill(
                        label = "Add team",
                        icon = CricHubIcons.Plus,
                        onClick = onAddTeam,
                        modifier = Modifier.testTag("org_quick_add_team_$id"),
                    )
                    OrganizerQuickActionPill(
                        label = "Payment",
                        icon = CricHubIcons.Wallet,
                        onClick = onRecordPayment,
                        modifier = Modifier.testTag("org_quick_payment_$id"),
                    )
                    OrganizerQuickActionPill(
                        label = "Fixtures",
                        icon = CricHubIcons.Calendar,
                        onClick = onManageFixtures,
                        modifier = Modifier.testTag("org_quick_fixtures_$id"),
                    )
                    OrganizerQuickActionPill(
                        label = "Share",
                        icon = CricHubIcons.Share,
                        onClick = onShareTournament,
                        modifier = Modifier.testTag("org_quick_share_$id"),
                    )
                }
            }
        }
    }
}

@Composable
private fun OrganizerQuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = semantic.mintTint,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier.height(38.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PrizeAndFeeStrip(
    entryFeeInr: Int,
    winnerCashInr: Int,
    winnerTrophy: Boolean,
    runnerUpCashInr: Int,
    runnerUpTrophy: Boolean,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = semantic.subtleSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactMetricCell(
                label = "ENTRY FEE",
                value = if (entryFeeInr > 0) "₹${formatInr(entryFeeInr)}" else "Free entry",
                modifier = Modifier.weight(1f),
            )
            VerticalMetricDivider()
            CompactMetricCell(
                label = "WINNER PRIZE",
                value = buildPrizeShortText(winnerCashInr, winnerTrophy),
                modifier = Modifier.weight(1.1f),
            )
            VerticalMetricDivider()
            CompactMetricCell(
                label = "RUNNER-UP",
                value = buildRunnerUpShortText(runnerUpCashInr, runnerUpTrophy),
                modifier = Modifier.weight(1.05f),
            )
        }
    }
}

@Composable
private fun CompactMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.4.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VerticalMetricDivider() {
    val semantic = CricHubThemeTokens.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(semantic.cardBorder),
    )
}

@Composable
fun TournamentCardSkeleton(modifier: Modifier = Modifier) {
    val semantic = CricHubThemeTokens.colors
    val transition = rememberInfiniteTransition(label = "tournamentSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val shimmer = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 82.dp, height = 84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(shimmer),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmer),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmer),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmer),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(shimmer),
            )
        }
    }
}

@Composable
fun TournamentDiscoveryCard(
    id: String,
    name: String,
    category: TournamentCategory,
    format: TournamentFormat,
    ballType: BallType,
    oversPerMatch: Int,
    maxTeams: Int,
    confirmedTeamsCount: Int,
    venue: String,
    cityRegion: String,
    startDateLabel: String,
    endDateLabel: String,
    entryFeeInr: Int,
    winnerCashInr: Int,
    winnerTrophy: Boolean,
    bannerUrl: String?,
    monogram: String,
    status: TournamentStatus,
    isDraft: Boolean,
    isOwner: Boolean,
    isBookmarked: Boolean,
    playingConditions: PlayingConditions = PlayingConditions(),
    posterConfig: TournamentPosterConfig? = null,
    onToggleBookmark: () -> Unit,
    onViewTournament: () -> Unit,
    onManageTournament: (() -> Unit)? = null,
    onContinueDraft: (() -> Unit)? = null,
) {
    val primaryCardClick = when {
        isDraft && onContinueDraft != null -> onContinueDraft
        isOwner && onManageTournament != null -> onManageTournament
        else -> onViewTournament
    }
    TournamentCompactCard(
        id = id,
        name = name,
        category = category,
        format = format,
        ballType = ballType,
        oversPerMatch = oversPerMatch,
        maxTeams = maxTeams,
        confirmedTeamsCount = confirmedTeamsCount,
        venue = venue,
        cityRegion = cityRegion,
        startDateLabel = startDateLabel,
        endDateLabel = endDateLabel,
        registrationDeadlineLabel = "",
        entryFeeInr = entryFeeInr,
        winnerCashInr = winnerCashInr,
        winnerTrophy = winnerTrophy,
        runnerUpCashInr = 0,
        runnerUpTrophy = true,
        bannerUrl = bannerUrl,
        status = status,
        distanceKm = null,
        isBookmarked = isBookmarked,
        playingConditions = playingConditions,
        posterConfig = posterConfig,
        onToggleBookmark = onToggleBookmark,
        onShareTournament = onViewTournament,
        onCardClick = primaryCardClick,
    )
}

private fun buildDateRangeLabel(startDateLabel: String, endDateLabel: String): String =
    buildString {
        append(startDateLabel.ifBlank { "Upcoming" })
        if (endDateLabel.isNotBlank() && endDateLabel != startDateLabel) {
            append(" – $endDateLabel")
        }
    }

private fun buildPrizeShortText(cashInr: Int, trophy: Boolean): String =
    when {
        cashInr > 0 -> "₹${formatInr(cashInr)}"
        trophy -> "Trophy"
        else -> "Trophy"
    }

private fun buildRunnerUpShortText(cashInr: Int, trophy: Boolean): String =
    when {
        cashInr > 0 -> "₹${formatInr(cashInr)}"
        trophy -> "Trophy"
        else -> "—"
    }

private fun buildRealUrgencyLabel(
    status: TournamentStatus,
    slotsLeft: Int,
    registrationDeadlineLabel: String,
): String? {
    if (status != TournamentStatus.REGISTRATION_OPEN) return null
    val cleanDeadline = registrationDeadlineLabel.trim()
    return when {
        slotsLeft == 0 -> "Slots full"
        slotsLeft in 1..3 -> "Only $slotsLeft left"
        cleanDeadline.isNotBlank() -> "Closes $cleanDeadline"
        else -> null
    }
}
