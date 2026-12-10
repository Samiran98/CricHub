package com.crichub.app.core.notifications

import com.crichub.app.CricHubApplication
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationPriority
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CricHubMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? CricHubApplication ?: return
        serviceScope.launch {
            app.container.fcmTokenManager.onNewToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        if (data.isEmpty()) return

        // Disallow non-domain / ball-by-ball spam payloads
        val rawEventType = data["eventType"].orEmpty()
        val eventType = NotificationEventType.entries.firstOrNull { it.name == rawEventType } ?: return

        val app = applicationContext as? CricHubApplication ?: return
        val category = NotificationCategory.entries.firstOrNull { it.name == data["category"] }
            ?: eventType.defaultCategory
        val entityType = NotificationEntityType.entries.firstOrNull { it.name == data["entityType"] }
            ?: NotificationEntityType.TOURNAMENT
        val destinationType = NotificationDestinationType.entries.firstOrNull { it.name == data["destinationType"] }
            ?: NotificationDestinationType.PUBLIC_TOURNAMENT
        val priority = NotificationPriority.entries.firstOrNull { it.name == data["priority"] }
            ?: eventType.defaultPriority

        val recipientUid = data["recipientUid"]?.takeIf { it.isNotBlank() }
        val entityId = data["entityId"].orEmpty()
        val destinationId = data["destinationId"].orEmpty().ifBlank { entityId }
        if (destinationId.isBlank() && destinationType != NotificationDestinationType.SYNC_RECOVERY) return

        val titleKey = data["titleKey"].orEmpty()
        val bodyKey = data["bodyKey"].orEmpty()
        val titleArgs = NotificationLocalizationResolver.decodeArgs(data["titleArgsJson"].orEmpty())
        val bodyArgs = NotificationLocalizationResolver.decodeArgs(data["bodyArgsJson"].orEmpty())
        val fallbackTitle = data["fallbackTitle"]
            ?: message.notification?.title
            ?: getString(com.crichub.app.R.string.app_name)
        val fallbackBody = data["fallbackBody"]
            ?: message.notification?.body
            ?: ""
        val dedupKey = data["dedupKey"]?.takeIf { it.isNotBlank() }
            ?: "${eventType.name}:$entityId:${destinationId}"
        val requiresOrganizerAccess = data["requiresOrganizerAccess"]?.toBooleanStrictOrNull()
            ?: eventType.requiresOrganizerAccess

        serviceScope.launch {
            app.container.notificationService.handleIncomingPushPayload(
                expectedRecipientUid = recipientUid,
                category = category,
                eventType = eventType,
                titleKey = titleKey,
                titleArgs = titleArgs,
                fallbackTitle = fallbackTitle,
                bodyKey = bodyKey,
                bodyArgs = bodyArgs,
                fallbackBody = fallbackBody,
                entityType = entityType,
                entityId = entityId,
                secondaryEntityId = data["secondaryEntityId"]?.takeIf { it.isNotBlank() },
                destinationType = destinationType,
                destinationId = destinationId,
                destinationTab = data["destinationTab"]?.takeIf { it.isNotBlank() },
                priority = priority,
                dedupKey = dedupKey,
                requiresOrganizerAccess = requiresOrganizerAccess,
            )
        }
    }
}
