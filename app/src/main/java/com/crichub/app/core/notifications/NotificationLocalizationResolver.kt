package com.crichub.app.core.notifications

import android.content.Context
import androidx.annotation.StringRes
import com.crichub.app.R
import com.crichub.app.core.database.NotificationEntity
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDateGroup
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationPriority
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationLocalizationResolver {

    private val json = Json { ignoreUnknownKeys = true }

    private val keyToStringRes: Map<String, Int> = mapOf(
        "notif_title_tournament_nearby" to R.string.notif_title_tournament_nearby,
        "notif_body_tournament_nearby" to R.string.notif_body_tournament_nearby,
        "notif_title_tournament_reg_opened" to R.string.notif_title_tournament_reg_opened,
        "notif_body_tournament_reg_opened" to R.string.notif_body_tournament_reg_opened,
        "notif_title_tournament_reg_closed" to R.string.notif_title_tournament_reg_closed,
        "notif_body_tournament_reg_closed" to R.string.notif_body_tournament_reg_closed,
        "notif_title_tournament_request_received" to R.string.notif_title_tournament_request_received,
        "notif_body_tournament_request_received" to R.string.notif_body_tournament_request_received,
        "notif_title_tournament_team_confirmed" to R.string.notif_title_tournament_team_confirmed,
        "notif_body_tournament_team_confirmed" to R.string.notif_body_tournament_team_confirmed,
        "notif_title_tournament_team_rejected" to R.string.notif_title_tournament_team_rejected,
        "notif_body_tournament_team_rejected" to R.string.notif_body_tournament_team_rejected,
        "notif_title_tournament_team_waitlisted" to R.string.notif_title_tournament_team_waitlisted,
        "notif_body_tournament_team_waitlisted" to R.string.notif_body_tournament_team_waitlisted,
        "notif_title_tournament_slots_low" to R.string.notif_title_tournament_slots_low,
        "notif_body_tournament_slots_low" to R.string.notif_body_tournament_slots_low,
        "notif_title_tournament_fixtures_published" to R.string.notif_title_tournament_fixtures_published,
        "notif_body_tournament_fixtures_published" to R.string.notif_body_tournament_fixtures_published,
        "notif_title_tournament_fixtures_updated" to R.string.notif_title_tournament_fixtures_updated,
        "notif_body_tournament_fixtures_updated" to R.string.notif_body_tournament_fixtures_updated,
        "notif_title_tournament_rescheduled" to R.string.notif_title_tournament_rescheduled,
        "notif_body_tournament_rescheduled" to R.string.notif_body_tournament_rescheduled,
        "notif_title_tournament_cancelled" to R.string.notif_title_tournament_cancelled,
        "notif_body_tournament_cancelled" to R.string.notif_body_tournament_cancelled,
        "notif_title_tournament_completed" to R.string.notif_title_tournament_completed,
        "notif_body_tournament_completed" to R.string.notif_body_tournament_completed,
        "notif_title_match_upcoming" to R.string.notif_title_match_upcoming,
        "notif_body_match_upcoming" to R.string.notif_body_match_upcoming,
        "notif_title_match_schedule_changed" to R.string.notif_title_match_schedule_changed,
        "notif_body_match_schedule_changed" to R.string.notif_body_match_schedule_changed,
        "notif_title_match_started" to R.string.notif_title_match_started,
        "notif_body_match_started" to R.string.notif_body_match_started,
        "notif_title_match_followed_completed" to R.string.notif_title_match_followed_completed,
        "notif_body_match_followed_completed" to R.string.notif_body_match_followed_completed,
        "notif_title_match_result_available" to R.string.notif_title_match_result_available,
        "notif_body_match_result_available" to R.string.notif_body_match_result_available,
        "notif_title_team_membership" to R.string.notif_title_team_membership,
        "notif_body_team_membership" to R.string.notif_body_team_membership,
        "notif_title_player_linked" to R.string.notif_title_player_linked,
        "notif_body_player_linked" to R.string.notif_body_player_linked,
        "notif_title_player_claim_request" to R.string.notif_title_player_claim_request,
        "notif_body_player_claim_request" to R.string.notif_body_player_claim_request,
        "notif_title_match_participation" to R.string.notif_title_match_participation,
        "notif_body_match_participation" to R.string.notif_body_match_participation,
        "notif_title_player_of_match" to R.string.notif_title_player_of_match,
        "notif_body_player_of_match" to R.string.notif_body_player_of_match,
        "notif_title_tournament_award" to R.string.notif_title_tournament_award,
        "notif_body_tournament_award" to R.string.notif_body_tournament_award,
        "notif_title_career_milestone" to R.string.notif_title_career_milestone,
        "notif_body_career_milestone" to R.string.notif_body_career_milestone,
        "notif_title_organizer_capacity_reached" to R.string.notif_title_organizer_capacity_reached,
        "notif_body_organizer_capacity_reached" to R.string.notif_body_organizer_capacity_reached,
        "notif_title_organizer_fee_reminder" to R.string.notif_title_organizer_fee_reminder,
        "notif_body_organizer_fee_reminder" to R.string.notif_body_organizer_fee_reminder,
        "notif_title_organizer_pending_tasks" to R.string.notif_title_organizer_pending_tasks,
        "notif_body_organizer_pending_tasks" to R.string.notif_body_organizer_pending_tasks,
        "notif_title_sync_success" to R.string.notif_title_sync_success,
        "notif_body_sync_success" to R.string.notif_body_sync_success,
        "notif_title_sync_failure" to R.string.notif_title_sync_failure,
        "notif_body_sync_failure" to R.string.notif_body_sync_failure,
        "notifications_blocked_deleted" to R.string.notifications_blocked_deleted,
        "notifications_blocked_cancelled" to R.string.notifications_blocked_cancelled,
        "notifications_blocked_unauthorized" to R.string.notifications_blocked_unauthorized,
    )

    fun decodeArgs(argsJson: String): List<String> =
        if (argsJson.isBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<String>>(argsJson) }.getOrDefault(emptyList())
        }

    fun encodeArgs(args: List<String>): String =
        runCatching { json.encodeToString(args) }.getOrDefault("[]")

    fun resolveString(
        context: Context,
        key: String,
        args: List<String>,
        fallback: String,
    ): String {
        @StringRes val resId = keyToStringRes[key] ?: return fallback
        return runCatching {
            if (args.isEmpty()) {
                context.getString(resId)
            } else {
                context.getString(resId, *args.toTypedArray())
            }
        }.getOrElse { fallback }
    }

    fun toDomain(context: Context, entity: NotificationEntity): NotificationItem {
        val category = NotificationCategory.entries.firstOrNull { it.name == entity.category }
            ?: NotificationCategory.SYSTEM
        val eventType = NotificationEventType.entries.firstOrNull { it.name == entity.eventType }
            ?: NotificationEventType.SYSTEM_SYNC_SUCCESS
        val entityType = NotificationEntityType.entries.firstOrNull { it.name == entity.entityType }
            ?: NotificationEntityType.SYNC
        val destinationType = NotificationDestinationType.entries.firstOrNull { it.name == entity.destinationType }
            ?: NotificationDestinationType.SYNC_RECOVERY
        val priority = NotificationPriority.entries.firstOrNull { it.name == entity.priority }
            ?: NotificationPriority.NORMAL

        val titleArgs = decodeArgs(entity.titleArgsJson)
        val bodyArgs = decodeArgs(entity.bodyArgsJson)
        val resolvedTitle = resolveString(context, entity.titleKey, titleArgs, entity.fallbackTitle)
        val resolvedBody = resolveString(context, entity.bodyKey, bodyArgs, entity.fallbackBody)

        return NotificationItem(
            id = entity.id,
            recipientUid = entity.recipientUid,
            category = category,
            eventType = eventType,
            titleKey = entity.titleKey,
            titleArgs = titleArgs,
            fallbackTitle = entity.fallbackTitle,
            bodyKey = entity.bodyKey,
            bodyArgs = bodyArgs,
            fallbackBody = entity.fallbackBody,
            resolvedTitle = resolvedTitle,
            resolvedBody = resolvedBody,
            entityType = entityType,
            entityId = entity.entityId,
            secondaryEntityId = entity.secondaryEntityId,
            destinationType = destinationType,
            destinationId = entity.destinationId,
            destinationTab = entity.destinationTab,
            priority = priority,
            dedupKey = entity.dedupKey,
            requiresOrganizerAccess = entity.requiresOrganizerAccess,
            createdAtMillis = entity.createdAtMillis,
            readAtMillis = entity.readAtMillis,
        )
    }

    fun dateGroupForTimestamp(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): NotificationDateGroup {
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfYesterday = startOfToday - TimeUnit.DAYS.toMillis(1)
        return when {
            timestampMillis >= startOfToday -> NotificationDateGroup.TODAY
            timestampMillis >= startOfYesterday -> NotificationDateGroup.YESTERDAY
            else -> NotificationDateGroup.EARLIER
        }
    }

    fun formatRelativeTime(
        context: Context,
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1 -> context.getString(R.string.time_just_now)
            minutes < 60 -> context.getString(R.string.time_minutes_ago, minutes.toInt())
            hours < 24 -> context.getString(R.string.time_hours_ago, hours.toInt())
            else -> context.getString(R.string.time_days_ago, days.toInt().coerceAtLeast(1))
        }
    }
}
