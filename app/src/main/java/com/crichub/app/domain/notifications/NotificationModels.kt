package com.crichub.app.domain.notifications

import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat
import kotlinx.serialization.Serializable

@Serializable
enum class NotificationCategory {
    TOURNAMENTS,
    MATCHES,
    TEAM_ACTIVITY,
    ORGANIZER,
    SYSTEM,
}

@Serializable
enum class NotificationEventType(
    val defaultCategory: NotificationCategory,
    val defaultPriority: NotificationPriority = NotificationPriority.NORMAL,
    val requiresOrganizerAccess: Boolean = false,
) {
    // Tournament notifications
    TOURNAMENT_NEARBY_PUBLISHED(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_REGISTRATION_OPENED(NotificationCategory.TOURNAMENTS, NotificationPriority.NORMAL),
    TOURNAMENT_REGISTRATION_CLOSED(NotificationCategory.TOURNAMENTS, NotificationPriority.NORMAL),
    TOURNAMENT_PARTICIPATION_REQUEST_RECEIVED(
        NotificationCategory.ORGANIZER,
        NotificationPriority.HIGH,
        requiresOrganizerAccess = true,
    ),
    TOURNAMENT_TEAM_CONFIRMED(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_TEAM_REJECTED(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_TEAM_WAITLISTED(NotificationCategory.TOURNAMENTS, NotificationPriority.NORMAL),
    TOURNAMENT_SLOTS_NEARLY_FULL(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_FIXTURES_PUBLISHED(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_FIXTURES_UPDATED(NotificationCategory.TOURNAMENTS, NotificationPriority.NORMAL),
    TOURNAMENT_RESCHEDULED(NotificationCategory.TOURNAMENTS, NotificationPriority.HIGH),
    TOURNAMENT_CANCELLED(NotificationCategory.TOURNAMENTS, NotificationPriority.URGENT),
    TOURNAMENT_COMPLETED(NotificationCategory.TOURNAMENTS, NotificationPriority.NORMAL),

    // Match notifications
    MATCH_UPCOMING_REMINDER(NotificationCategory.MATCHES, NotificationPriority.HIGH),
    MATCH_SCHEDULE_CHANGED(NotificationCategory.MATCHES, NotificationPriority.HIGH),
    MATCH_STARTED(NotificationCategory.MATCHES, NotificationPriority.HIGH),
    MATCH_FOLLOWED_COMPLETED(NotificationCategory.MATCHES, NotificationPriority.NORMAL),
    MATCH_RESULT_AVAILABLE(NotificationCategory.MATCHES, NotificationPriority.NORMAL),

    // Team and player notifications
    TEAM_INVITATION_OR_MEMBERSHIP(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.HIGH),
    PLAYER_PROFILE_LINKED(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.NORMAL),
    PLAYER_CLAIM_REQUEST(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.HIGH),
    MATCH_UPCOMING_PARTICIPATION(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.HIGH),
    PLAYER_OF_THE_MATCH(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.HIGH),
    TOURNAMENT_AWARD(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.HIGH),
    CAREER_MILESTONE(NotificationCategory.TEAM_ACTIVITY, NotificationPriority.NORMAL),

    // Organizer notifications
    ORGANIZER_NEW_PARTICIPATION_REQUEST(
        NotificationCategory.ORGANIZER,
        NotificationPriority.HIGH,
        requiresOrganizerAccess = true,
    ),
    ORGANIZER_CAPACITY_REACHED(
        NotificationCategory.ORGANIZER,
        NotificationPriority.HIGH,
        requiresOrganizerAccess = true,
    ),
    ORGANIZER_ENTRY_FEE_REMINDER(
        NotificationCategory.ORGANIZER,
        NotificationPriority.NORMAL,
        requiresOrganizerAccess = true,
    ),
    ORGANIZER_PENDING_TASKS(
        NotificationCategory.ORGANIZER,
        NotificationPriority.NORMAL,
        requiresOrganizerAccess = true,
    ),
    ORGANIZER_INVITATION_RECEIVED(NotificationCategory.ORGANIZER, NotificationPriority.HIGH),
    ORGANIZER_ROLE_UPDATED(NotificationCategory.ORGANIZER, NotificationPriority.HIGH),
    ORGANIZER_ACCESS_REVOKED(NotificationCategory.ORGANIZER, NotificationPriority.NORMAL),

    // System notifications
    SYSTEM_SYNC_SUCCESS(NotificationCategory.SYSTEM, NotificationPriority.LOW),
    SYSTEM_SYNC_FAILURE(NotificationCategory.SYSTEM, NotificationPriority.URGENT),
}

@Serializable
enum class NotificationPriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT,
}

@Serializable
enum class NotificationEntityType {
    TOURNAMENT,
    MATCH,
    TEAM,
    PLAYER,
    FINANCE,
    SYNC,
}

@Serializable
enum class NotificationDestinationType {
    PUBLIC_TOURNAMENT,
    ORGANIZER_TOURNAMENT,
    ORGANIZER_TEAMS,
    ORGANIZER_FIXTURES,
    ORGANIZER_FINANCE,
    ORGANIZER_INVITATIONS,
    MATCH_LIVE_OR_DETAIL,
    MATCH_SPECTATOR,
    MATCH_RESULT,
    PLAYER_PROFILE,
    TEAM_DETAIL,
    SYNC_RECOVERY,
}

enum class NotificationFilterTab {
    ALL,
    UNREAD,
    MATCHES,
    TOURNAMENTS,
    ACTIVITY,
}

enum class NotificationDateGroup {
    TODAY,
    YESTERDAY,
    EARLIER,
}

@Serializable
data class NotificationPreferences(
    // Nearby tournaments preferences
    val nearbyTournamentsEnabled: Boolean = true,
    val nearbyDistanceKm: Int = 25,
    val preferredFormat: PlayingFormat? = null,
    val preferredBallType: BallType? = null,

    // In-app category preferences
    val matchRemindersEnabled: Boolean = true,
    val liveMatchAndResultEnabled: Boolean = true,
    val teamActivityEnabled: Boolean = true,
    val tournamentManagementEnabled: Boolean = true,
    val personalAchievementsEnabled: Boolean = true,
    val systemUpdatesEnabled: Boolean = true,

    // Push notifications per category
    val pushNearbyTournaments: Boolean = true,
    val pushMatchReminders: Boolean = true,
    val pushLiveMatchAndResults: Boolean = true,
    val pushTeamActivity: Boolean = true,
    val pushTournamentManagement: Boolean = true,
    val pushPersonalAchievements: Boolean = true,
    val pushSystemUpdates: Boolean = true,
) {
    fun isInAppEnabledFor(eventType: NotificationEventType): Boolean = when (eventType) {
        NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED -> nearbyTournamentsEnabled
        NotificationEventType.TOURNAMENT_REGISTRATION_OPENED,
        NotificationEventType.TOURNAMENT_REGISTRATION_CLOSED,
        NotificationEventType.TOURNAMENT_SLOTS_NEARLY_FULL,
        NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED,
        NotificationEventType.TOURNAMENT_FIXTURES_UPDATED,
        NotificationEventType.TOURNAMENT_RESCHEDULED,
        NotificationEventType.TOURNAMENT_CANCELLED,
        NotificationEventType.TOURNAMENT_COMPLETED -> true
        NotificationEventType.TOURNAMENT_TEAM_CONFIRMED,
        NotificationEventType.TOURNAMENT_TEAM_REJECTED,
        NotificationEventType.TOURNAMENT_TEAM_WAITLISTED -> teamActivityEnabled || tournamentManagementEnabled
        NotificationEventType.TOURNAMENT_PARTICIPATION_REQUEST_RECEIVED,
        NotificationEventType.ORGANIZER_NEW_PARTICIPATION_REQUEST,
        NotificationEventType.ORGANIZER_CAPACITY_REACHED,
        NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
        NotificationEventType.ORGANIZER_PENDING_TASKS,
        NotificationEventType.ORGANIZER_INVITATION_RECEIVED,
        NotificationEventType.ORGANIZER_ROLE_UPDATED,
        NotificationEventType.ORGANIZER_ACCESS_REVOKED -> tournamentManagementEnabled
        NotificationEventType.MATCH_UPCOMING_REMINDER,
        NotificationEventType.MATCH_SCHEDULE_CHANGED,
        NotificationEventType.MATCH_UPCOMING_PARTICIPATION -> matchRemindersEnabled
        NotificationEventType.MATCH_STARTED,
        NotificationEventType.MATCH_FOLLOWED_COMPLETED,
        NotificationEventType.MATCH_RESULT_AVAILABLE -> liveMatchAndResultEnabled
        NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
        NotificationEventType.PLAYER_PROFILE_LINKED,
        NotificationEventType.PLAYER_CLAIM_REQUEST -> teamActivityEnabled
        NotificationEventType.PLAYER_OF_THE_MATCH,
        NotificationEventType.TOURNAMENT_AWARD,
        NotificationEventType.CAREER_MILESTONE -> personalAchievementsEnabled
        NotificationEventType.SYSTEM_SYNC_SUCCESS,
        NotificationEventType.SYSTEM_SYNC_FAILURE -> systemUpdatesEnabled
    }

    fun isPushEnabledFor(eventType: NotificationEventType): Boolean {
        if (!isInAppEnabledFor(eventType)) return false
        return when (eventType) {
            NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED -> pushNearbyTournaments
            NotificationEventType.TOURNAMENT_REGISTRATION_OPENED,
            NotificationEventType.TOURNAMENT_REGISTRATION_CLOSED,
            NotificationEventType.TOURNAMENT_SLOTS_NEARLY_FULL,
            NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED,
            NotificationEventType.TOURNAMENT_FIXTURES_UPDATED,
            NotificationEventType.TOURNAMENT_RESCHEDULED,
            NotificationEventType.TOURNAMENT_CANCELLED,
            NotificationEventType.TOURNAMENT_COMPLETED -> pushTournamentManagement || pushNearbyTournaments
            NotificationEventType.TOURNAMENT_TEAM_CONFIRMED,
            NotificationEventType.TOURNAMENT_TEAM_REJECTED,
            NotificationEventType.TOURNAMENT_TEAM_WAITLISTED -> pushTeamActivity || pushTournamentManagement
            NotificationEventType.TOURNAMENT_PARTICIPATION_REQUEST_RECEIVED,
            NotificationEventType.ORGANIZER_NEW_PARTICIPATION_REQUEST,
            NotificationEventType.ORGANIZER_CAPACITY_REACHED,
            NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
            NotificationEventType.ORGANIZER_PENDING_TASKS,
            NotificationEventType.ORGANIZER_INVITATION_RECEIVED,
            NotificationEventType.ORGANIZER_ROLE_UPDATED,
            NotificationEventType.ORGANIZER_ACCESS_REVOKED -> pushTournamentManagement
            NotificationEventType.MATCH_UPCOMING_REMINDER,
            NotificationEventType.MATCH_SCHEDULE_CHANGED,
            NotificationEventType.MATCH_UPCOMING_PARTICIPATION -> pushMatchReminders
            NotificationEventType.MATCH_STARTED,
            NotificationEventType.MATCH_FOLLOWED_COMPLETED,
            NotificationEventType.MATCH_RESULT_AVAILABLE -> pushLiveMatchAndResults
            NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
            NotificationEventType.PLAYER_PROFILE_LINKED,
            NotificationEventType.PLAYER_CLAIM_REQUEST -> pushTeamActivity
            NotificationEventType.PLAYER_OF_THE_MATCH,
            NotificationEventType.TOURNAMENT_AWARD,
            NotificationEventType.CAREER_MILESTONE -> pushPersonalAchievements
            NotificationEventType.SYSTEM_SYNC_SUCCESS,
            NotificationEventType.SYSTEM_SYNC_FAILURE -> pushSystemUpdates
        }
    }

    companion object {
        val SUPPORTED_DISTANCES_KM = listOf(10, 25, 50, 100)
    }
}

data class NotificationItem(
    val id: String,
    val recipientUid: String,
    val category: NotificationCategory,
    val eventType: NotificationEventType,
    val titleKey: String,
    val titleArgs: List<String>,
    val fallbackTitle: String,
    val bodyKey: String,
    val bodyArgs: List<String>,
    val fallbackBody: String,
    val resolvedTitle: String,
    val resolvedBody: String,
    val entityType: NotificationEntityType,
    val entityId: String,
    val secondaryEntityId: String?,
    val destinationType: NotificationDestinationType,
    val destinationId: String,
    val destinationTab: String?,
    val priority: NotificationPriority,
    val dedupKey: String,
    val requiresOrganizerAccess: Boolean,
    val createdAtMillis: Long,
    val readAtMillis: Long?,
) {
    val isUnread: Boolean get() = readAtMillis == null
}

sealed interface NotificationNavigationResult {
    data class OpenPublicTournament(val tournamentId: String, val initialSection: String = "OVERVIEW") : NotificationNavigationResult
    data class OpenOrganizerTournament(val tournamentId: String, val initialTab: String = "OVERVIEW") : NotificationNavigationResult
    data class OpenOrganizerInvitations(val tournamentId: String) : NotificationNavigationResult
    data class OpenMatchLiveOrDetail(val matchId: String) : NotificationNavigationResult
    data class OpenMatchSpectator(val matchId: String) : NotificationNavigationResult
    data class OpenMatchResult(val matchId: String) : NotificationNavigationResult
    data class OpenPlayerProfile(val playerId: String) : NotificationNavigationResult
    data class OpenTeamDetail(val teamId: String) : NotificationNavigationResult
    data object TriggerSyncRecovery : NotificationNavigationResult
    data class Blocked(val messageKey: String, val fallbackMessage: String) : NotificationNavigationResult
}
