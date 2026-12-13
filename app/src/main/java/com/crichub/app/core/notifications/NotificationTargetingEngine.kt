package com.crichub.app.core.notifications

import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.scoring.TournamentExtendedConfig

object NotificationTargetingEngine {

    const val GUEST_RECIPIENT_UID = "guest"

    fun activeRecipientUid(firebaseUid: String?): String =
        firebaseUid?.takeIf { it.isNotBlank() } ?: GUEST_RECIPIENT_UID

    fun isUserOrganizerOfTournament(
        activeUid: String?,
        tournamentUserId: String?,
        extConfig: TournamentExtendedConfig,
    ): Boolean {
        val normalizedUid = activeUid?.takeIf { it.isNotBlank() }
        // In guest/local mode, entries created locally without a cloud owner belong to local device user.
        if (tournamentUserId.isNullOrBlank()) {
            return normalizedUid == null || normalizedUid == GUEST_RECIPIENT_UID || extConfig.organizer.coOrganizerUids.isEmpty()
        }
        if (normalizedUid == null) return false
        return tournamentUserId == normalizedUid || extConfig.organizer.coOrganizerUids.contains(normalizedUid)
    }

    fun isUserScorerOrOrganizerOfTournament(
        activeUid: String?,
        tournamentUserId: String?,
        extConfig: TournamentExtendedConfig,
    ): Boolean {
        if (isUserOrganizerOfTournament(activeUid, tournamentUserId, extConfig)) return true
        val normalizedUid = activeUid?.takeIf { it.isNotBlank() } ?: return false
        return extConfig.organizer.scorerUids.contains(normalizedUid)
    }

    fun isOrganizerAuthorizedForEvent(
        eventType: NotificationEventType,
        activeUid: String?,
        tournamentUserId: String?,
        extConfig: TournamentExtendedConfig,
    ): Boolean {
        if (!eventType.requiresOrganizerAccess) return true
        return isUserOrganizerOfTournament(activeUid, tournamentUserId, extConfig)
    }
}

