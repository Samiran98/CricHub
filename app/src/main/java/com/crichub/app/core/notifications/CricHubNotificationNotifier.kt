package com.crichub.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.crichub.app.MainActivity
import com.crichub.app.R
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationPriority

object CricHubNotificationNotifier {

    const val EXTRA_NOTIFICATION_ID = "extra_notif_id"
    const val EXTRA_DESTINATION_TYPE = "extra_notif_dest_type"
    const val EXTRA_DESTINATION_ID = "extra_notif_dest_id"
    const val EXTRA_DESTINATION_TAB = "extra_notif_dest_tab"
    const val EXTRA_ENTITY_TYPE = "extra_notif_entity_type"
    const val EXTRA_ENTITY_ID = "extra_notif_entity_id"
    const val EXTRA_SECONDARY_ENTITY_ID = "extra_notif_secondary_entity_id"
    const val EXTRA_REQUIRES_ORGANIZER_ACCESS = "extra_notif_requires_org"

    fun hasPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun postSystemNotification(context: Context, item: NotificationItem) {
        if (!hasPostNotificationPermission(context)) return
        NotificationChannelManager.ensureChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ID, item.id)
            putExtra(EXTRA_DESTINATION_TYPE, item.destinationType.name)
            putExtra(EXTRA_DESTINATION_ID, item.destinationId)
            putExtra(EXTRA_DESTINATION_TAB, item.destinationTab)
            putExtra(EXTRA_ENTITY_TYPE, item.entityType.name)
            putExtra(EXTRA_ENTITY_ID, item.entityId)
            putExtra(EXTRA_SECONDARY_ENTITY_ID, item.secondaryEntityId)
            putExtra(EXTRA_REQUIRES_ORGANIZER_ACCESS, item.requiresOrganizerAccess)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val priority = when (item.priority) {
            NotificationPriority.URGENT,
            NotificationPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
            NotificationPriority.NORMAL -> NotificationCompat.PRIORITY_DEFAULT
            NotificationPriority.LOW -> NotificationCompat.PRIORITY_LOW
        }

        val notification = NotificationCompat.Builder(
            context,
            NotificationChannelManager.channelIdForCategory(item.category),
        )
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(item.resolvedTitle)
            .setContentText(item.resolvedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.resolvedBody))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(item.id.hashCode(), notification)
        }
    }
}
