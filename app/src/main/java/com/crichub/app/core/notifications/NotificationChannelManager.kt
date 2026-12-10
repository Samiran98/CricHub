package com.crichub.app.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.crichub.app.R
import com.crichub.app.domain.notifications.NotificationCategory

object NotificationChannelManager {
    const val CHANNEL_MATCHES = "crichub_matches"
    const val CHANNEL_TOURNAMENTS = "crichub_tournaments"
    const val CHANNEL_TEAM_ACTIVITY = "crichub_team_activity"
    const val CHANNEL_SYSTEM = "crichub_system"

    fun channelIdForCategory(category: NotificationCategory): String = when (category) {
        NotificationCategory.MATCHES -> CHANNEL_MATCHES
        NotificationCategory.TOURNAMENTS,
        NotificationCategory.ORGANIZER -> CHANNEL_TOURNAMENTS
        NotificationCategory.TEAM_ACTIVITY -> CHANNEL_TEAM_ACTIVITY
        NotificationCategory.SYSTEM -> CHANNEL_SYSTEM
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_MATCHES,
                context.getString(R.string.notif_channel_matches_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notif_channel_matches_desc)
            },
            NotificationChannel(
                CHANNEL_TOURNAMENTS,
                context.getString(R.string.notif_channel_tournaments_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_tournaments_desc)
            },
            NotificationChannel(
                CHANNEL_TEAM_ACTIVITY,
                context.getString(R.string.notif_channel_team_activity_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_team_activity_desc)
            },
            NotificationChannel(
                CHANNEL_SYSTEM,
                context.getString(R.string.notif_channel_system_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_system_desc)
            },
        )
        manager.createNotificationChannels(channels)
    }
}
