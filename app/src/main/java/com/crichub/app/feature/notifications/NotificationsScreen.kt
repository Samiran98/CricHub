package com.crichub.app.feature.notifications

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.notifications.NotificationLocalizationResolver
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDateGroup
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationFilterTab
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    unreadCount: Int,
    isLoading: Boolean,
    isOnline: Boolean,
    syncError: String?,
    onBack: () -> Unit,
    onRetrySync: () -> Unit,
    onMarkAllRead: () -> Unit,
    onMarkRead: (String) -> Unit,
    onNotificationClick: (NotificationItem) -> Unit,
    onOpenSettings: () -> Unit,
    nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf(NotificationFilterTab.ALL) }

    val filtered = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            NotificationFilterTab.ALL -> notifications
            NotificationFilterTab.UNREAD -> notifications.filter { it.isUnread }
            NotificationFilterTab.MATCHES -> notifications.filter { it.category == NotificationCategory.MATCHES }
            NotificationFilterTab.TOURNAMENTS -> notifications.filter {
                it.category == NotificationCategory.TOURNAMENTS ||
                    (it.category == NotificationCategory.ORGANIZER && it.entityType == NotificationEntityType.TOURNAMENT)
            }
            NotificationFilterTab.ACTIVITY -> notifications.filter {
                it.category == NotificationCategory.TEAM_ACTIVITY ||
                    it.category == NotificationCategory.ORGANIZER ||
                    it.category == NotificationCategory.SYSTEM
            }
        }
    }

    val grouped = remember(filtered) {
        val now = nowMillisProvider()
        val buckets = linkedMapOf<NotificationDateGroup, MutableList<NotificationItem>>(
            NotificationDateGroup.TODAY to mutableListOf(),
            NotificationDateGroup.YESTERDAY to mutableListOf(),
            NotificationDateGroup.EARLIER to mutableListOf(),
        )
        for (item in filtered) {
            val group = NotificationLocalizationResolver.dateGroupForTimestamp(item.createdAtMillis, now)
            buckets.getValue(group).add(item)
        }
        buckets.filterValues { it.isNotEmpty() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NotificationsTopBar(
                unreadCount = unreadCount,
                onBack = onBack,
                onMarkAllRead = onMarkAllRead,
                onOpenSettings = onOpenSettings,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
            ) {
                // Filter bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NotificationFilterTab.entries.forEach { tab ->
                        val baseLabel = when (tab) {
                            NotificationFilterTab.ALL -> stringResource(R.string.notifications_filter_all)
                            NotificationFilterTab.UNREAD -> stringResource(R.string.notifications_filter_unread)
                            NotificationFilterTab.MATCHES -> stringResource(R.string.notifications_filter_matches)
                            NotificationFilterTab.TOURNAMENTS -> stringResource(R.string.notifications_filter_tournaments)
                            NotificationFilterTab.ACTIVITY -> stringResource(R.string.notifications_filter_activity)
                        }
                        val label = if (tab == NotificationFilterTab.UNREAD && unreadCount > 0) {
                            "$baseLabel ($unreadCount)"
                        } else {
                            baseLabel
                        }
                        CricHubChipTab(
                            label = label,
                            selected = selectedFilter == tab,
                            onClick = { selectedFilter = tab },
                            showCheckmark = false,
                            modifier = Modifier.testTag("notifications_filter_${tab.name.lowercase()}"),
                        )
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                when {
                    isLoading && notifications.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("notifications_loading_indicator"),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("notifications_list"),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            if (!isOnline) {
                                item(key = "notifications_offline_banner") {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = semantic.gold.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .testTag("notifications_offline_banner"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = CricHubIcons.CloudOff,
                                                contentDescription = null,
                                                tint = semantic.gold,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.notifications_offline_banner),
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            if (!syncError.isNullOrBlank()) {
                                item(key = "notifications_error_banner") {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = semantic.wicketBg,
                                        border = BorderStroke(1.dp, semantic.wicketBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .testTag("notifications_error_banner"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.notifications_error_title),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = semantic.wicket,
                                                )
                                                Text(
                                                    text = stringResource(R.string.notifications_error_desc),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            TextButton(
                                                onClick = onRetrySync,
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.action_retry),
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (grouped.isEmpty()) {
                                item(key = "notifications_empty_state") {
                                    val (emptyTitle, emptyDesc) = when (selectedFilter) {
                                        NotificationFilterTab.UNREAD -> Pair(
                                            stringResource(R.string.notifications_empty_unread_title),
                                            stringResource(R.string.notifications_empty_unread_desc),
                                        )
                                        NotificationFilterTab.ALL -> Pair(
                                            stringResource(R.string.notifications_empty_title),
                                            stringResource(R.string.notifications_empty_desc),
                                        )
                                        else -> Pair(
                                            stringResource(R.string.notifications_empty_filtered_title),
                                            stringResource(R.string.notifications_empty_desc),
                                        )
                                    }
                                    EmptyStateCard(
                                        title = emptyTitle,
                                        description = emptyDesc,
                                        icon = CricHubIcons.Bell,
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp, vertical = 20.dp)
                                            .testTag("notifications_empty_state"),
                                    )
                                }
                            } else {
                                grouped.forEach { (group, groupItems) ->
                                    item(key = "group_header_${group.name}") {
                                        val groupLabel = when (group) {
                                            NotificationDateGroup.TODAY -> stringResource(R.string.notifications_group_today)
                                            NotificationDateGroup.YESTERDAY -> stringResource(R.string.notifications_group_yesterday)
                                            NotificationDateGroup.EARLIER -> stringResource(R.string.notifications_group_earlier)
                                        }
                                        Text(
                                            text = groupLabel.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.background)
                                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                                .testTag("notifications_group_${group.name.lowercase()}"),
                                        )
                                    }

                                    items(groupItems, key = { it.id }) { item ->
                                        val timeText = remember(item.createdAtMillis, context) {
                                            NotificationLocalizationResolver.formatRelativeTime(
                                                context = context,
                                                timestampMillis = item.createdAtMillis,
                                                nowMillis = nowMillisProvider(),
                                            )
                                        }
                                        NotificationListRow(
                                            item = item,
                                            relativeTime = timeText,
                                            onClick = {
                                                if (item.isUnread) {
                                                    onMarkRead(item.id)
                                                }
                                                onNotificationClick(item)
                                            },
                                            onMarkRead = { onMarkRead(item.id) },
                                        )
                                        HorizontalDivider(
                                            color = semantic.cardBorder,
                                            modifier = Modifier.padding(start = 66.dp),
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

@Composable
private fun NotificationsTopBar(
    unreadCount: Int,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notifications_top_bar"),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_back_btn"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    CricHubPeriodTitle(
                        text = stringResource(R.string.notifications_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        ),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TextButton(
                        onClick = onMarkAllRead,
                        enabled = unreadCount > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_mark_all_read_btn"),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_mark_all_read),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (unreadCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_settings_btn"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Settings,
                            contentDescription = stringResource(R.string.notifications_settings_cd),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = semantic.cardBorder)
        }
    }
}

@Composable
private fun NotificationListRow(
    item: NotificationItem,
    relativeTime: String,
    onClick: () -> Unit,
    onMarkRead: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val rowBg = if (item.isUnread) {
        semantic.mintTint.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val (icon, iconTint, iconBg) = iconVisualsForNotification(item)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            .testTag("notification_row_${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.isUnread) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("notification_unread_dot_${item.id}"),
                    )
                }
                Text(
                    text = item.resolvedTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = item.resolvedBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }

        if (item.isUnread) {
            IconButton(
                onClick = onMarkRead,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("notification_mark_read_${item.id}"),
            ) {
                Icon(
                    imageVector = CricHubIcons.Check,
                    contentDescription = stringResource(R.string.notifications_mark_read),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

@Composable
private fun iconVisualsForNotification(item: NotificationItem): Triple<ImageVector, Color, Color> {
    val semantic = CricHubThemeTokens.colors
    return when (item.eventType) {
        NotificationEventType.SYSTEM_SYNC_FAILURE -> Triple(
            CricHubIcons.Warning,
            semantic.wicket,
            semantic.wicketBg,
        )
        NotificationEventType.SYSTEM_SYNC_SUCCESS -> Triple(
            CricHubIcons.CloudSync,
            semantic.live,
            semantic.mintTint,
        )
        NotificationEventType.TOURNAMENT_CANCELLED -> Triple(
            CricHubIcons.Warning,
            semantic.wicket,
            semantic.wicketBg,
        )
        NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER -> Triple(
            CricHubIcons.Wallet,
            semantic.gold,
            semantic.gold.copy(alpha = 0.14f),
        )
        NotificationEventType.TOURNAMENT_PARTICIPATION_REQUEST_RECEIVED,
        NotificationEventType.ORGANIZER_NEW_PARTICIPATION_REQUEST,
        NotificationEventType.ORGANIZER_CAPACITY_REACHED,
        NotificationEventType.ORGANIZER_PENDING_TASKS -> Triple(
            CricHubIcons.Shield,
            MaterialTheme.colorScheme.primary,
            semantic.mintTint,
        )
        NotificationEventType.PLAYER_OF_THE_MATCH,
        NotificationEventType.TOURNAMENT_AWARD,
        NotificationEventType.CAREER_MILESTONE -> Triple(
            CricHubIcons.Award,
            semantic.gold,
            semantic.gold.copy(alpha = 0.14f),
        )
        NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
        NotificationEventType.PLAYER_PROFILE_LINKED,
        NotificationEventType.PLAYER_CLAIM_REQUEST -> Triple(
            CricHubIcons.UserPlus,
            MaterialTheme.colorScheme.primary,
            semantic.mintTint,
        )
        NotificationEventType.MATCH_UPCOMING_PARTICIPATION -> Triple(
            CricHubIcons.Teams,
            MaterialTheme.colorScheme.primary,
            semantic.mintTint,
        )
        NotificationEventType.MATCH_UPCOMING_REMINDER,
        NotificationEventType.MATCH_SCHEDULE_CHANGED -> Triple(
            CricHubIcons.Clock,
            semantic.four,
            semantic.mintTint,
        )
        NotificationEventType.MATCH_STARTED -> Triple(
            CricHubIcons.Matches,
            semantic.liveDot,
            semantic.wicketBg,
        )
        NotificationEventType.MATCH_FOLLOWED_COMPLETED,
        NotificationEventType.MATCH_RESULT_AVAILABLE -> Triple(
            CricHubIcons.Matches,
            MaterialTheme.colorScheme.primary,
            semantic.mintTint,
        )
        else -> when (item.category) {
            NotificationCategory.TOURNAMENTS -> Triple(
                CricHubIcons.Trophy,
                semantic.gold,
                semantic.gold.copy(alpha = 0.14f),
            )
            NotificationCategory.MATCHES -> Triple(
                CricHubIcons.Matches,
                MaterialTheme.colorScheme.primary,
                semantic.mintTint,
            )
            NotificationCategory.TEAM_ACTIVITY -> Triple(
                CricHubIcons.Teams,
                MaterialTheme.colorScheme.primary,
                semantic.mintTint,
            )
            NotificationCategory.ORGANIZER -> Triple(
                CricHubIcons.Shield,
                MaterialTheme.colorScheme.primary,
                semantic.mintTint,
            )
            NotificationCategory.SYSTEM -> Triple(
                CricHubIcons.CloudSync,
                MaterialTheme.colorScheme.onSurfaceVariant,
                semantic.subtleSurface,
            )
        }
    }
}
