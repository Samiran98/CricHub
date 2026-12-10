package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.OrganizerIdentityRow
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.TournamentBannerMedia
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.feature.home.HomeBoundaryTournamentCardModel
import com.crichub.app.feature.home.localizedBallTypeName
import com.crichub.app.feature.home.localizedTournamentFormatName
import com.crichub.app.feature.home.localizedTournamentStatusName
import com.crichub.app.feature.home.parsePrizeText
import com.crichub.app.feature.shared.PersonalTournamentItem
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
fun PublicTournamentCard(
    model: HomeBoundaryTournamentCardModel,
    isBookmarked: Boolean,
    onToggleBookmark: (() -> Unit)? = null,
    onShareTournament: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "public_tournament_card",
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val statusText = localizedTournamentStatusName(context, model.status)
    val ballTypeLabel = localizedBallTypeName(context, model.ballType)
    val oversLabel = stringResource(R.string.match_overs_short, model.oversPerMatch)
    val structureLabel = localizedTournamentFormatName(context, model.format)

    val dateRange = buildString {
        val start = model.startDateLabel.trim()
        val end = model.endDateLabel.trim()
        when {
            start.isNotBlank() && end.isNotBlank() && start != end -> append("$start – $end")
            start.isNotBlank() -> append(start)
            else -> append(stringResource(R.string.tournament_date_upcoming))
        }
    }
    val placeLabel = listOf(model.venue, model.locality)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" · ")
        .ifBlank { stringResource(R.string.match_venue_tbd) }

    val entryValue = if (model.entryFeeInr > 0) {
        "₹${formatInr(model.entryFeeInr)}"
    } else {
        stringResource(R.string.tournament_free_entry)
    }
    val trophyLocalized = stringResource(R.string.tournament_trophy_label)
    val winnerPrize = remember(model.winnerPrizeText, trophyLocalized) {
        parsePrizeText(model.winnerPrizeText, trophyLocalized)
    }
    val runnerUpPrize = remember(model.runnerUpPrizeText, trophyLocalized) {
        parsePrizeText(model.runnerUpPrizeText, trophyLocalized)
    }

    val teamsFraction = if (model.maxTeams > 0) {
        (model.confirmedTeamsCount.toFloat() / model.maxTeams).coerceIn(0f, 1f)
    } else {
        0f
    }

    val statusDotColor = when (model.status) {
        TournamentStatus.REGISTRATION_OPEN -> semantic.live
        TournamentStatus.ONGOING -> semantic.liveDot
        TournamentStatus.COMPLETED -> semantic.gold
        TournamentStatus.DRAFT -> semantic.extra
    }
    val statusTextColor = when (model.status) {
        TournamentStatus.ONGOING -> semantic.liveDot
        TournamentStatus.REGISTRATION_OPEN -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    CricHubCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_${model.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Clean landscape tournament banner (no obstructive dark overlay)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
            ) {
                TournamentBannerMedia(
                    title = model.name,
                    bannerUrl = model.bannerUrl,
                    category = model.category,
                    playingFormat = model.playingConditions.format,
                    ballType = model.ballType,
                    posterConfig = model.posterConfig,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    enableFullScreenPreview = true,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 2. Status indicator & available slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(statusDotColor),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusTextColor,
                            maxLines = 1,
                        )
                    }

                    val slotsLabel = if (model.remainingSlots > 0) {
                        stringResource(R.string.tournament_slots_left, model.remainingSlots)
                    } else {
                        stringResource(R.string.tournament_slots_full)
                    }
                    Text(
                        text = slotsLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (model.remainingSlots > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }

                // 3. Title & Save/Share actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (onToggleBookmark != null) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bookmark_tournament_${model.id}"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                contentDescription = stringResource(
                                    if (isBookmarked) R.string.explore_bookmarked_cd else R.string.explore_bookmark_cd
                                ),
                                tint = if (isBookmarked) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (onShareTournament != null) {
                        IconButton(
                            onClick = onShareTournament,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("share_tournament_${model.id}"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Share,
                                contentDescription = stringResource(R.string.tournaments_menu_share),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                // 4. Playing format, ball type & overs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (model.playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                        PlayingFormatBadge(
                            conditions = model.playingConditions,
                            uppercase = false,
                            compact = true,
                        )
                    }
                    Text(
                        text = "$ballTypeLabel · $oversLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 5. Venue, distance pill & schedule
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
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
                            text = placeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (model.distanceKm != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = semantic.mintTint,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.tournament_distance_km,
                                    TournamentDistanceHelper.formatDistanceKm(model.distanceKm),
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        text = "$dateRange · $structureLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 6. Entry / Winner / Runner-up strip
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
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        PublicFinanceCell(
                            label = stringResource(R.string.tournament_entry_per_team),
                            primaryText = entryValue,
                            primaryColor = MaterialTheme.colorScheme.onSurface,
                            extraText = null,
                            modifier = Modifier.weight(1f),
                        )
                        VerticalDivider(
                            color = semantic.cardBorder,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 6.dp),
                        )
                        PublicFinanceCell(
                            label = stringResource(R.string.tournament_winner_label),
                            primaryText = winnerPrize.primaryText,
                            primaryColor = semantic.gold,
                            extraText = winnerPrize.extraText,
                            hasTrophyIcon = true,
                            modifier = Modifier.weight(1f),
                        )
                        VerticalDivider(
                            color = semantic.cardBorder,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 6.dp),
                        )
                        PublicFinanceCell(
                            label = stringResource(R.string.tournament_runner_up_label),
                            primaryText = runnerUpPrize.primaryText,
                            primaryColor = MaterialTheme.colorScheme.onSurface,
                            extraText = runnerUpPrize.extraText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 7. Team confirmation progress (hidden bar when 0 confirmed teams)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.tournament_teams_confirmed,
                                model.confirmedTeamsCount,
                                model.maxTeams,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.tournament_available_count, model.remainingSlots),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                    if (model.confirmedTeamsCount > 0) {
                        LinearProgressIndicator(
                            progress = { teamsFraction },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = semantic.cardBorder,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }

                // 8. Authentic Organizer Identity
                val orgDisplay = model.organizationName.ifBlank { model.creatorName }
                if (orgDisplay.isNotBlank()) {
                    val identityText = if (model.organizationName.isNotBlank()) {
                        stringResource(R.string.explore_organizer_club_prefix, model.organizationName)
                    } else {
                        stringResource(R.string.explore_organizer_prefix, model.creatorName)
                    }
                    OrganizerIdentityRow(
                        avatarName = orgDisplay,
                        identityText = identityText,
                    )
                }

                HorizontalDivider(color = semantic.cardBorder)

                // 9. View tournament footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tournament_view_cta),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PersonalOrganizingTournamentCard(
    item: PersonalTournamentItem,
    onManageClick: () -> Unit,
    onContinueDraft: (() -> Unit)? = null,
    onAddTeam: () -> Unit,
    onRecordPayment: () -> Unit,
    onManageFixtures: () -> Unit,
    onShareTournament: () -> Unit,
    onGeneratePoster: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    var showOverflowMenu by remember { mutableStateOf(false) }

    val dateRange = buildString {
        val start = item.startDateLabel.trim()
        val end = item.endDateLabel.trim()
        when {
            start.isNotBlank() && end.isNotBlank() && start != end -> append("$start – $end")
            start.isNotBlank() -> append(start)
            else -> append(stringResource(R.string.tournament_date_upcoming))
        }
    }
    val locationShort = listOf(item.venue, item.cityRegion)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" · ")
        .ifBlank { stringResource(R.string.match_venue_tbd) }

    val pendingCount = item.pendingRegistrationsCount ?: 0
    val collectedInr = item.collectedFeesInr

    CricHubCard(
        onClick = {
            if (item.isDraft && onContinueDraft != null) onContinueDraft() else onManageClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Section: Saved thumbnail + name + status + format + date/location
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    TournamentBannerImage(
                        title = item.name,
                        category = item.category,
                        bannerUrl = item.bannerUrl,
                        playingFormat = item.playingConditions.format,
                        ballType = item.ballType,
                        posterConfig = item.posterConfig,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TournamentStatusPill(status = item.status, compact = true)
                        if (item.playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                            PlayingFormatBadge(
                                conditions = item.playingConditions,
                                compact = true,
                            )
                        }
                    }

                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "$dateRange · $locationShort",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Management Summary (strictly for Organizing roles; hidden on drafts)
            if (!item.isDraft) {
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
                            ManagementMetricCell(
                                label = stringResource(R.string.tournament_confirmed_label).uppercase(),
                                value = "${item.confirmedTeamsCount}/${item.maxTeams}",
                                modifier = Modifier.weight(1f),
                            )
                            VerticalDivider(
                                color = semantic.cardBorder,
                                modifier = Modifier.fillMaxHeight(),
                            )
                            ManagementMetricCell(
                                label = stringResource(R.string.tournament_pending_label).uppercase(),
                                value = stringResource(R.string.tournament_pending_count, pendingCount),
                                valueColor = if (pendingCount > 0) semantic.gold else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (collectedInr != null) {
                                VerticalDivider(
                                    color = semantic.cardBorder,
                                    modifier = Modifier.fillMaxHeight(),
                                )
                                ManagementMetricCell(
                                    label = stringResource(R.string.tournament_collected_label).uppercase(),
                                    value = "₹${formatInr(collectedInr)}",
                                    valueColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        val fixture = item.upcomingFixtureSummary
                        if (!fixture.isNullOrBlank()) {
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
                                    text = stringResource(R.string.tournament_next_fixture_prefix, fixture),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.65f))

            // Bottom Section: Profile icon + Relationship label + Compact CTA + 3-dot overflow menu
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
                    Surface(
                        shape = CircleShape,
                        color = semantic.mintTint,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CricHubIcons.User,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = if (item.isCreator) {
                            stringResource(R.string.tournament_created_by_you)
                        } else {
                            stringResource(R.string.tournaments_managed_by_you)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (item.isDraft && onContinueDraft != null) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onContinueDraft)
                                .testTag("continue_draft_${item.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.height(34.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Continue draft",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = CricHubIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onManageClick)
                                .testTag("manage_tournament_${item.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.mintTint,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.tournament_manage_cta),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = CricHubIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("tournament_overflow_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.MoreVert,
                                    contentDescription = stringResource(R.string.tournaments_more_options_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tournaments_menu_add_team)) },
                                    leadingIcon = { Icon(CricHubIcons.Plus, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onAddTeam()
                                    },
                                    modifier = Modifier.testTag("overflow_add_team_${item.id}"),
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tournaments_menu_payments)) },
                                    leadingIcon = { Icon(CricHubIcons.Wallet, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onRecordPayment()
                                    },
                                    modifier = Modifier.testTag("overflow_payments_${item.id}"),
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tournaments_menu_fixtures)) },
                                    leadingIcon = { Icon(CricHubIcons.Calendar, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onManageFixtures()
                                    },
                                    modifier = Modifier.testTag("overflow_fixtures_${item.id}"),
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tournaments_menu_share)) },
                                    leadingIcon = { Icon(CricHubIcons.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShareTournament()
                                    },
                                    modifier = Modifier.testTag("overflow_share_${item.id}"),
                                )
                                if (onGeneratePoster != null && !item.isDraft) {
                                    DropdownMenuItem(
                                        text = { Text("Generate AI Poster") },
                                        leadingIcon = { Icon(CricHubIcons.Bolt, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onGeneratePoster()
                                        },
                                        modifier = Modifier.testTag("overflow_poster_${item.id}"),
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

@Composable
fun PersonalParticipatingTournamentCard(
    item: PersonalTournamentItem,
    onViewTournament: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val dateRange = buildString {
        val start = item.startDateLabel.trim()
        val end = item.endDateLabel.trim()
        when {
            start.isNotBlank() && end.isNotBlank() && start != end -> append("$start – $end")
            start.isNotBlank() -> append(start)
            else -> append(stringResource(R.string.tournament_date_upcoming))
        }
    }
    val locationShort = listOf(item.venue, item.cityRegion)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" · ")
        .ifBlank { stringResource(R.string.match_venue_tbd) }

    val regStatusText = when (item.participationStatus) {
        RegistrationStatus.REQUESTED,
        RegistrationStatus.PENDING_CONFIRMATION,
        -> stringResource(R.string.tournaments_role_pending)
        RegistrationStatus.WAITLISTED -> stringResource(R.string.tournaments_role_waitlisted)
        else -> stringResource(R.string.tournaments_role_confirmed)
    }
    val regStatusColor = when (item.participationStatus) {
        RegistrationStatus.REQUESTED,
        RegistrationStatus.PENDING_CONFIRMATION,
        RegistrationStatus.WAITLISTED,
        -> semantic.gold
        else -> semantic.live
    }

    CricHubCard(
        onClick = onViewTournament,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_participating_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Section: Compact thumbnail + Title + Status + Format + Date/Ground
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    TournamentBannerImage(
                        title = item.name,
                        category = item.category,
                        bannerUrl = item.bannerUrl,
                        playingFormat = item.playingConditions.format,
                        ballType = item.ballType,
                        posterConfig = item.posterConfig,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TournamentStatusPill(status = item.status, compact = true)
                        if (item.playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
                            PlayingFormatBadge(
                                conditions = item.playingConditions,
                                compact = true,
                            )
                        }
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$dateRange · $locationShort",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Participant Summary (ZERO private organizer financial info)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.participatingTeamName?.takeIf { it.isNotBlank() }?.let {
                                stringResource(R.string.tournaments_participating_team, it)
                            } ?: stringResource(R.string.tournaments_filter_participating),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = regStatusColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = regStatusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = regStatusColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    val fixture = item.upcomingFixtureSummary
                    if (!fixture.isNullOrBlank()) {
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
                                text = stringResource(R.string.tournament_next_fixture_prefix, fixture),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.65f))

            // Bottom Section: Profile icon + Participating label + Compact CTA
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
                    Surface(
                        shape = CircleShape,
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CricHubIcons.User,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.tournaments_filter_participating),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onViewTournament)
                        .testTag("view_tournament_${item.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tournament_view_cta),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = CricHubIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementMetricCell(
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
private fun PublicFinanceCell(
    label: String,
    primaryText: String,
    primaryColor: Color,
    extraText: String?,
    modifier: Modifier = Modifier,
    hasTrophyIcon: Boolean = false,
) {
    val semantic = CricHubThemeTokens.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (hasTrophyIcon) {
                Icon(
                    imageVector = CricHubIcons.Trophy,
                    contentDescription = null,
                    tint = semantic.gold,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = primaryText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            ),
            color = primaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!extraText.isNullOrBlank()) {
            Text(
                text = extraText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (hasTrophyIcon) semantic.gold.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
