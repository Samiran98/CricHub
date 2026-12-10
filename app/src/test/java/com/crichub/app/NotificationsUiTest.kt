package com.crichub.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.feature.notifications.NotificationSettingsScreen
import com.crichub.app.feature.notifications.NotificationsScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class NotificationsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `top bar bell badge shows only when unread count is positive and opens notifications`() {
        var unreadState by mutableStateOf(0)
        var bellClicks = 0

        composeRule.setContent {
            CricHubTheme {
                CricHubHomeTopBar(
                    region = "Kolkata, WB",
                    syncState = SyncVisualState.SYNCED,
                    pendingCount = 0,
                    onRegionClick = {},
                    onSyncClick = {},
                    unreadNotificationsCount = unreadState,
                    onNotificationsClick = { bellClicks++ },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_notifications_bell").assertIsDisplayed()
        composeRule.onAllNodesWithTag("home_notifications_unread_badge").assertCountEquals(0)

        unreadState = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_notifications_unread_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()

        unreadState = 120
        composeRule.waitForIdle()
        composeRule.onNodeWithText("99+").assertIsDisplayed()

        composeRule.onNodeWithTag("home_notifications_bell").performClick()
        assertEquals(1, bellClicks)

        unreadState = 0
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("home_notifications_unread_badge").assertCountEquals(0)
    }

    @Test
    fun `notifications screen groups by Today Yesterday Earlier, filters, marks read, and handles dark theme`() {
        val now = 1_770_000_000_000L
        val items = listOf(
            sampleItem(
                id = "n_today_match",
                category = NotificationCategory.MATCHES,
                eventType = NotificationEventType.MATCH_STARTED,
                title = "Match started: Tigers vs Royals",
                body = "Eden Ground live scoring is underway.",
                createdAtMillis = now - 600_000L,
                isRead = false,
            ),
            sampleItem(
                id = "n_yesterday_trn",
                category = NotificationCategory.TOURNAMENTS,
                eventType = NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED,
                title = "Nearby tournament: Howrah Cup",
                body = "Published in Howrah, WB. Registration is open.",
                createdAtMillis = now - 24L * 3600_000L,
                isRead = false,
            ),
            sampleItem(
                id = "n_earlier_team",
                category = NotificationCategory.TEAM_ACTIVITY,
                eventType = NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
                title = "Squad update: Tigers",
                body = "Arjun Roy was added to Tigers.",
                createdAtMillis = now - 72L * 3600_000L,
                isRead = true,
            ),
        )

        var markedReadId: String? = null
        var markedAll = false
        var clickedItem: NotificationItem? = null

        composeRule.setContent {
            CricHubTheme(darkTheme = true) {
                NotificationsScreen(
                    notifications = items,
                    unreadCount = 2,
                    isLoading = false,
                    isOnline = true,
                    syncError = null,
                    onBack = {},
                    onRetrySync = {},
                    onMarkAllRead = { markedAll = true },
                    onMarkRead = { markedReadId = it },
                    onNotificationClick = { clickedItem = it },
                    onOpenSettings = {},
                    nowMillisProvider = { now },
                )
            }
        }
        composeRule.waitForIdle()

        // Group headers and rows
        composeRule.onNodeWithTag("notifications_group_today").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_group_yesterday").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_group_earlier").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_unread_dot_n_today_match", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithTag("notification_unread_dot_n_earlier_team", useUnmergedTree = true).assertCountEquals(0)

        // Filter: Matches hides tournament & team items
        composeRule.onNodeWithTag("notifications_filter_matches").performClick()
        composeRule.onNodeWithTag("notification_row_n_today_match").assertIsDisplayed()
        composeRule.onAllNodesWithTag("notification_row_n_yesterday_trn").assertCountEquals(0)
        composeRule.onAllNodesWithTag("notification_row_n_earlier_team").assertCountEquals(0)

        // Filter: Tournaments
        composeRule.onNodeWithTag("notifications_filter_tournaments").performClick()
        composeRule.onNodeWithTag("notification_row_n_yesterday_trn").assertIsDisplayed()
        composeRule.onAllNodesWithTag("notification_row_n_today_match").assertCountEquals(0)

        // Filter: Unread -> mark single item read and mark all read
        composeRule.onNodeWithTag("notifications_filter_unread").performClick()
        composeRule.onNodeWithTag("notification_mark_read_n_today_match").performClick()
        assertEquals("n_today_match", markedReadId)

        composeRule.onNodeWithTag("notifications_mark_all_read_btn").performClick()
        assertTrue(markedAll)

        // Row click triggers navigation callback
        composeRule.onNodeWithTag("notification_row_n_yesterday_trn").performClick()
        assertEquals("n_yesterday_trn", clickedItem?.id)
    }

    @Test
    fun `notifications screen shows offline, error retry, loading and empty states`() {
        var retried = false
        var loadingState by mutableStateOf(true)
        var onlineState by mutableStateOf(false)
        var errorState by mutableStateOf<String?>("Timeout")

        composeRule.setContent {
            CricHubTheme {
                NotificationsScreen(
                    notifications = emptyList(),
                    unreadCount = 0,
                    isLoading = loadingState,
                    isOnline = onlineState,
                    syncError = errorState,
                    onBack = {},
                    onRetrySync = { retried = true },
                    onMarkAllRead = {},
                    onMarkRead = {},
                    onNotificationClick = {},
                    onOpenSettings = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notifications_loading_indicator").assertIsDisplayed()

        loadingState = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notifications_offline_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_empty_state").assertIsDisplayed()

        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun `notification settings updates nearby distance, format, ball type, categories, push toggles, and location banner`() {
        var prefs by mutableStateOf(NotificationPreferences())
        var locationLat by mutableStateOf<Double?>(null)
        var locationLon by mutableStateOf<Double?>(null)

        composeRule.setContent {
            CricHubTheme {
                NotificationSettingsScreen(
                    preferences = prefs,
                    locationLabel = "Kolkata, WB",
                    userLatitude = locationLat,
                    userLongitude = locationLon,
                    onUpdatePreferences = { transform -> prefs = transform(prefs) },
                    onOpenLocationPicker = {},
                    onBack = {},
                    hasNotificationPermissionOverride = false,
                )
            }
        }
        composeRule.waitForIdle()

        // Permission banner & missing location banner appear when denied / unavailable
        composeRule.onNodeWithTag("notif_settings_permission_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_settings_location_unavailable_banner").assertIsDisplayed()

        // Supply location and verify active banner
        locationLat = 22.5726
        locationLon = 88.3639
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notif_settings_location_active_banner").assertIsDisplayed()

        // Change distance, format, and ball type
        composeRule.onNodeWithTag("notif_settings_distance_50").performScrollTo().performClick()
        assertEquals(50, prefs.nearbyDistanceKm)

        composeRule.onNodeWithTag("notif_settings_format_short_to_long").performScrollTo().performClick()
        assertEquals(PlayingFormat.SHORT_TO_LONG, prefs.preferredFormat)

        composeRule.onNodeWithTag("notif_settings_ball_leather").performScrollTo().performClick()
        assertEquals(BallType.LEATHER, prefs.preferredBallType)

        // Toggle push chip and in-app switch for Match reminders
        composeRule.onNodeWithTag("cat_match_reminders_push_chip").performScrollTo().performClick()
        assertEquals(false, prefs.pushMatchReminders)

        composeRule.onNodeWithTag("cat_match_reminders_inapp_switch").performScrollTo().performClick()
        assertEquals(false, prefs.matchRemindersEnabled)
    }

    private fun sampleItem(
        id: String,
        category: NotificationCategory,
        eventType: NotificationEventType,
        title: String,
        body: String,
        createdAtMillis: Long,
        isRead: Boolean,
    ): NotificationItem = NotificationItem(
        id = id,
        recipientUid = "user_ui",
        category = category,
        eventType = eventType,
        titleKey = "notif_title_sync_success",
        titleArgs = emptyList(),
        fallbackTitle = title,
        bodyKey = "notif_body_sync_success",
        bodyArgs = emptyList(),
        fallbackBody = body,
        resolvedTitle = title,
        resolvedBody = body,
        entityType = NotificationEntityType.TOURNAMENT,
        entityId = "ent_$id",
        secondaryEntityId = null,
        destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
        destinationId = "ent_$id",
        destinationTab = null,
        priority = NotificationPriority.NORMAL,
        dedupKey = "dedup_$id",
        requiresOrganizerAccess = false,
        createdAtMillis = createdAtMillis,
        readAtMillis = if (isRead) createdAtMillis + 5000L else null,
    )
}
