package com.crichub.app.core.notifications

import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationNavigationResult
import com.crichub.app.domain.scoring.MatchStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

class NotificationNavigationValidator(
    private val localDb: CricHubDatabase,
    private val firestoreRepo: CricHubFirestoreRepository,
    private val deletedTournamentIdsProvider: () -> Set<String> = { emptySet() },
    private val currentUidProvider: () -> String? = {
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    },
) {
    suspend fun resolveDestination(item: NotificationItem): NotificationNavigationResult {
        val activeUid = currentUidProvider()
        val destId = item.destinationId.ifBlank { item.entityId }

        return when (item.destinationType) {
            NotificationDestinationType.SYNC_RECOVERY -> {
                NotificationNavigationResult.TriggerSyncRecovery
            }

            NotificationDestinationType.PUBLIC_TOURNAMENT -> {
                if (destId.isBlank() || destId in deletedTournamentIdsProvider()) {
                    return blockedDeleted()
                }
                val localTournament = localDb.tournamentDao().getTournamentById(destId)
                if (localTournament != null) {
                    val ext = CricHubJson.decodeTournamentExtendedConfig(localTournament.extendedConfigJson)
                    if (ext.cancelled && item.eventType != NotificationEventType.TOURNAMENT_CANCELLED) {
                        return blockedCancelled()
                    }
                    if (ext.archived) return blockedDeleted()
                    NotificationNavigationResult.OpenPublicTournament(
                        tournamentId = destId,
                        initialSection = item.destinationTab ?: "OVERVIEW",
                    )
                } else {
                    val remote = withTimeoutOrNull(1800L) {
                        firestoreRepo.observeRemoteTournament(destId).firstOrNull()
                    }
                    if (remote == null) {
                        blockedDeleted()
                    } else {
                        NotificationNavigationResult.OpenPublicTournament(
                            tournamentId = destId,
                            initialSection = item.destinationTab ?: "OVERVIEW",
                        )
                    }
                }
            }

            NotificationDestinationType.ORGANIZER_INVITATIONS -> {
                NotificationNavigationResult.OpenOrganizerInvitations(destId)
            }

            NotificationDestinationType.ORGANIZER_TOURNAMENT,
            NotificationDestinationType.ORGANIZER_TEAMS,
            NotificationDestinationType.ORGANIZER_FIXTURES,
            NotificationDestinationType.ORGANIZER_FINANCE -> {
                if (destId.isBlank() || destId in deletedTournamentIdsProvider()) {
                    return blockedDeleted()
                }
                val allowScorer = item.destinationType == NotificationDestinationType.ORGANIZER_TOURNAMENT ||
                    item.destinationType == NotificationDestinationType.ORGANIZER_FIXTURES
                val localTournament = localDb.tournamentDao().getTournamentById(destId)
                if (localTournament != null) {
                    val ext = CricHubJson.decodeTournamentExtendedConfig(localTournament.extendedConfigJson)
                    if (ext.archived) return blockedDeleted()
                    val isAuthorized = if (allowScorer) {
                        NotificationTargetingEngine.isUserScorerOrOrganizerOfTournament(
                            activeUid = activeUid,
                            tournamentUserId = localTournament.ownerUid,
                            extConfig = ext,
                        )
                    } else {
                        NotificationTargetingEngine.isUserOrganizerOfTournament(
                            activeUid = activeUid,
                            tournamentUserId = localTournament.ownerUid,
                            extConfig = ext,
                        )
                    }
                    if (!isAuthorized) {
                        return blockedUnauthorized()
                    }
                    if (ext.cancelled &&
                        item.eventType != NotificationEventType.TOURNAMENT_CANCELLED &&
                        item.destinationType != NotificationDestinationType.ORGANIZER_FINANCE
                    ) {
                        return blockedCancelled()
                    }
                    val tab = when (item.destinationType) {
                        NotificationDestinationType.ORGANIZER_TEAMS -> "TEAMS"
                        NotificationDestinationType.ORGANIZER_FIXTURES -> "FIXTURES"
                        NotificationDestinationType.ORGANIZER_FINANCE -> "FINANCE"
                        else -> item.destinationTab ?: "OVERVIEW"
                    }
                    NotificationNavigationResult.OpenOrganizerTournament(
                        tournamentId = destId,
                        initialTab = tab,
                    )
                } else {
                    val remote = withTimeoutOrNull(1800L) {
                        firestoreRepo.observeRemoteTournament(destId).firstOrNull()
                    } ?: return blockedDeleted()
                    val isAuthorized = activeUid != null && (
                        remote.userId == activeUid ||
                            activeUid in remote.coOrganizerUids ||
                            (allowScorer && activeUid in remote.scorerUids)
                        )
                    if (!isAuthorized) {
                        return blockedUnauthorized()
                    }
                    val tab = when (item.destinationType) {
                        NotificationDestinationType.ORGANIZER_TEAMS -> "TEAMS"
                        NotificationDestinationType.ORGANIZER_FIXTURES -> "FIXTURES"
                        NotificationDestinationType.ORGANIZER_FINANCE -> "FINANCE"
                        else -> item.destinationTab ?: "OVERVIEW"
                    }
                    NotificationNavigationResult.OpenOrganizerTournament(
                        tournamentId = destId,
                        initialTab = tab,
                    )
                }
            }

            NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
            NotificationDestinationType.MATCH_SPECTATOR,
            NotificationDestinationType.MATCH_RESULT -> {
                if (destId.isBlank()) return blockedDeleted()
                val localMatch = localDb.matchDao().getMatchById(destId)
                if (localMatch != null) {
                    val status = MatchStatus.entries.firstOrNull { it.name == localMatch.status } ?: MatchStatus.LIVE
                    if (status == MatchStatus.ABANDONED && item.eventType != NotificationEventType.MATCH_RESULT_AVAILABLE) {
                        return blockedCancelled()
                    }
                    if (status == MatchStatus.COMPLETED || item.destinationType == NotificationDestinationType.MATCH_RESULT) {
                        return NotificationNavigationResult.OpenMatchResult(destId)
                    }
                    val tournamentAuth = if (!localMatch.tournamentId.isNullOrBlank()) {
                        val t = localDb.tournamentDao().getTournamentById(localMatch.tournamentId)
                        t != null && NotificationTargetingEngine.isUserScorerOrOrganizerOfTournament(
                            activeUid = activeUid,
                            tournamentUserId = t.ownerUid,
                            extConfig = CricHubJson.decodeTournamentExtendedConfig(t.extendedConfigJson),
                        )
                    } else {
                        false
                    }
                    val canScore = localMatch.ownerUid == null ||
                        localMatch.ownerUid == activeUid ||
                        activeUid == null ||
                        tournamentAuth
                    return when {
                        item.destinationType == NotificationDestinationType.MATCH_SPECTATOR && localMatch.visibility == "PUBLIC" ->
                            NotificationNavigationResult.OpenMatchSpectator(destId)
                        canScore ->
                            NotificationNavigationResult.OpenMatchLiveOrDetail(destId)
                        localMatch.visibility == "PUBLIC" ->
                            NotificationNavigationResult.OpenMatchSpectator(destId)
                        else ->
                            blockedUnauthorized()
                    }
                } else {
                    val remoteMatch = withTimeoutOrNull(1800L) {
                        firestoreRepo.observePublicMatches().firstOrNull()?.firstOrNull { it.id == destId }
                    }
                    if (remoteMatch != null) {
                        if (remoteMatch.status == MatchStatus.COMPLETED.name) {
                            NotificationNavigationResult.OpenMatchResult(destId)
                        } else {
                            NotificationNavigationResult.OpenMatchSpectator(destId)
                        }
                    } else {
                        blockedDeleted()
                    }
                }
            }

            NotificationDestinationType.PLAYER_PROFILE -> {
                if (destId.isBlank()) return blockedDeleted()
                val profile = localDb.playerDao().getPlayerById(destId)
                if (profile == null || profile.ownershipStatus == "MERGED") {
                    blockedDeleted()
                } else {
                    NotificationNavigationResult.OpenPlayerProfile(destId)
                }
            }

            NotificationDestinationType.TEAM_DETAIL -> {
                if (destId.isBlank()) return blockedDeleted()
                val team = localDb.teamDao().getTeamById(destId)
                if (team == null) {
                    blockedDeleted()
                } else {
                    NotificationNavigationResult.OpenTeamDetail(destId)
                }
            }
        }
    }

    private fun blockedDeleted() = NotificationNavigationResult.Blocked(
        messageKey = "notifications_blocked_deleted",
        fallbackMessage = "This match or tournament is no longer available.",
    )

    private fun blockedCancelled() = NotificationNavigationResult.Blocked(
        messageKey = "notifications_blocked_cancelled",
        fallbackMessage = "This event has been cancelled.",
    )

    private fun blockedUnauthorized() = NotificationNavigationResult.Blocked(
        messageKey = "notifications_blocked_unauthorized",
        fallbackMessage = "Private organizer access is required to open this item.",
    )
}
