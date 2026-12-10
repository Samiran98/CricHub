package com.crichub.app.core.notifications

import android.content.Context
import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.NotificationEntity
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreNotification
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.network.FirestoreTournamentRequest
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.util.UUID

class NotificationService(
    context: Context,
    private val localDb: CricHubDatabase,
    private val preferences: AppPreferencesRepository,
    private val firestoreRepo: CricHubFirestoreRepository,
    private val currentUidProvider: () -> String? = {
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    },
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val appContext = context.applicationContext
    private val notificationDao = localDb.notificationDao()

    private val activeUidFlow = MutableStateFlow(currentUidProvider())
    private val isRefreshingState = MutableStateFlow(false)
    private val lastErrorState = MutableStateFlow<String?>(null)

    // In-session memory of previously seen public live matches so we notify when a live match finishes.
    private val observedLivePublicMatchIds = mutableSetOf<String>()

    val isRefreshing: StateFlow<Boolean> = isRefreshingState.asStateFlow()
    val lastSyncError: StateFlow<String?> = lastErrorState.asStateFlow()

    val notificationPreferencesFlow: Flow<NotificationPreferences> =
        preferences.preferencesFlow.map { it.notificationPreferences }

    fun refreshActiveUid() {
        val uid = currentUidProvider()
        if (activeUidFlow.value != uid) {
            activeUidFlow.value = uid
        }
    }

    fun activeRecipientUid(): String {
        val uid = currentUidProvider()
        if (activeUidFlow.value != uid) {
            activeUidFlow.value = uid
        }
        return NotificationTargetingEngine.activeRecipientUid(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeNotificationsForActiveUser(): Flow<List<NotificationItem>> =
        activeUidFlow.flatMapLatest { uid ->
            val recipient = NotificationTargetingEngine.activeRecipientUid(uid)
            notificationDao.observeNotificationsForRecipient(recipient)
                .map { entities ->
                    entities.map { entity ->
                        NotificationLocalizationResolver.toDomain(appContext, entity)
                    }
                }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeUnreadCountForActiveUser(): Flow<Int> =
        activeUidFlow.flatMapLatest { uid ->
            val recipient = NotificationTargetingEngine.activeRecipientUid(uid)
            notificationDao.observeUnreadCount(recipient)
        }

    suspend fun emitNotification(
        eventType: NotificationEventType,
        titleKey: String,
        titleArgs: List<String> = emptyList(),
        fallbackTitle: String,
        bodyKey: String,
        bodyArgs: List<String> = emptyList(),
        fallbackBody: String,
        entityType: NotificationEntityType,
        entityId: String,
        secondaryEntityId: String? = null,
        destinationType: NotificationDestinationType,
        destinationId: String = entityId,
        destinationTab: String? = null,
        dedupKey: String,
        recipientUid: String = activeRecipientUid(),
        category: NotificationCategory = eventType.defaultCategory,
        priority: NotificationPriority = eventType.defaultPriority,
        suppressSystemPush: Boolean = false,
        organizerAuthorizedCheck: Boolean = true,
    ): Boolean {
        if (eventType.requiresOrganizerAccess && !organizerAuthorizedCheck) {
            return false
        }
        val prefs = preferences.preferencesFlow.first().notificationPreferences
        if (!prefs.isInAppEnabledFor(eventType)) {
            return false
        }

        val createdAt = nowProvider()
        val id = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val titleArgsJson = NotificationLocalizationResolver.encodeArgs(titleArgs)
        val bodyArgsJson = NotificationLocalizationResolver.encodeArgs(bodyArgs)

        val entity = NotificationEntity(
            id = id,
            recipientUid = recipientUid,
            category = category.name,
            eventType = eventType.name,
            titleKey = titleKey,
            titleArgsJson = titleArgsJson,
            fallbackTitle = fallbackTitle,
            bodyKey = bodyKey,
            bodyArgsJson = bodyArgsJson,
            fallbackBody = fallbackBody,
            entityType = entityType.name,
            entityId = entityId,
            secondaryEntityId = secondaryEntityId,
            destinationType = destinationType.name,
            destinationId = destinationId,
            destinationTab = destinationTab,
            priority = priority.name,
            dedupKey = dedupKey.take(180),
            requiresOrganizerAccess = eventType.requiresOrganizerAccess,
            createdAtMillis = createdAt,
            readAtMillis = null,
            syncedToCloud = false,
        )

        val insertedRowId = notificationDao.insertIgnore(entity)
        if (insertedRowId == -1L) {
            return false
        }

        val currentUid = currentUidProvider()
        if (currentUid != null && recipientUid == currentUid) {
            val uploadRes = runCatching {
                firestoreRepo.upsertUserNotification(
                    notificationId = entity.id,
                    category = entity.category,
                    eventType = entity.eventType,
                    titleKey = entity.titleKey,
                    titleArgsJson = entity.titleArgsJson,
                    fallbackTitle = entity.fallbackTitle,
                    bodyKey = entity.bodyKey,
                    bodyArgsJson = entity.bodyArgsJson,
                    fallbackBody = entity.fallbackBody,
                    entityType = entity.entityType,
                    entityId = entity.entityId,
                    secondaryEntityId = entity.secondaryEntityId,
                    destinationType = entity.destinationType,
                    destinationId = entity.destinationId,
                    destinationTab = entity.destinationTab,
                    priority = entity.priority,
                    dedupKey = entity.dedupKey,
                    requiresOrganizerAccess = entity.requiresOrganizerAccess,
                    createdAtMillis = entity.createdAtMillis,
                    readAtMillis = entity.readAtMillis,
                )
            }.getOrNull()
            if (uploadRes?.isSuccess == true) {
                notificationDao.markSynced(entity.id)
            }
        }

        if (!suppressSystemPush && prefs.isPushEnabledFor(eventType)) {
            val domainItem = NotificationLocalizationResolver.toDomain(appContext, entity)
            CricHubNotificationNotifier.postSystemNotification(appContext, domainItem)
        }

        return true
    }

    suspend fun handleIncomingPushPayload(
        expectedRecipientUid: String?,
        category: NotificationCategory,
        eventType: NotificationEventType,
        titleKey: String,
        titleArgs: List<String>,
        fallbackTitle: String,
        bodyKey: String,
        bodyArgs: List<String>,
        fallbackBody: String,
        entityType: NotificationEntityType,
        entityId: String,
        secondaryEntityId: String?,
        destinationType: NotificationDestinationType,
        destinationId: String,
        destinationTab: String?,
        priority: NotificationPriority,
        dedupKey: String,
        requiresOrganizerAccess: Boolean,
    ): Boolean {
        val currentUid = currentUidProvider()
        val activeRecipient = NotificationTargetingEngine.activeRecipientUid(currentUid)
        if (expectedRecipientUid != null && expectedRecipientUid != activeRecipient) {
            return false
        }
        val orgAuthorized = if (requiresOrganizerAccess && entityType == NotificationEntityType.TOURNAMENT) {
            val localT = localDb.tournamentDao().getTournamentById(entityId)
            if (localT != null) {
                val ext = CricHubJson.decodeTournamentExtendedConfig(localT.extendedConfigJson)
                NotificationTargetingEngine.isUserOrganizerOfTournament(currentUid, localT.ownerUid, ext)
            } else {
                // Cloud-targeted payload already addressed to signed-in UID; validator re-checks on open.
                currentUid != null
            }
        } else {
            true
        }

        return emitNotification(
            eventType = eventType,
            titleKey = titleKey,
            titleArgs = titleArgs,
            fallbackTitle = fallbackTitle,
            bodyKey = bodyKey,
            bodyArgs = bodyArgs,
            fallbackBody = fallbackBody,
            entityType = entityType,
            entityId = entityId,
            secondaryEntityId = secondaryEntityId,
            destinationType = destinationType,
            destinationId = destinationId,
            destinationTab = destinationTab,
            dedupKey = dedupKey,
            recipientUid = activeRecipient,
            category = category,
            priority = priority,
            suppressSystemPush = false,
            organizerAuthorizedCheck = orgAuthorized,
        )
    }

    suspend fun markAsRead(notificationId: String) {
        val recipient = activeRecipientUid()
        val readAt = nowProvider()
        notificationDao.markAsRead(notificationId, recipient, readAt)
        val currentUid = currentUidProvider()
        if (currentUid != null && recipient == currentUid) {
            runCatching {
                firestoreRepo.markUserNotificationRead(notificationId, readAt)
            }
        }
    }

    suspend fun markAllAsRead() {
        val recipient = activeRecipientUid()
        val readAt = nowProvider()
        val unreadIds = notificationDao.getNotificationsForRecipient(recipient)
            .filter { it.readAtMillis == null }
            .map { it.id }
        if (unreadIds.isEmpty()) return

        notificationDao.markAllAsRead(recipient, readAt)
        val currentUid = currentUidProvider()
        if (currentUid != null && recipient == currentUid) {
            for (id in unreadIds) {
                runCatching {
                    firestoreRepo.markUserNotificationRead(id, readAt)
                }
            }
        }
    }

    suspend fun updatePreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        preferences.updateNotificationPreferences(transform)
        val updated = preferences.preferencesFlow.first().notificationPreferences
        if (currentUidProvider() != null) {
            runCatching { firestoreRepo.upsertNotificationSettings(updated) }
        }
    }

    suspend fun setPreferences(newPreferences: NotificationPreferences) {
        preferences.setNotificationPreferences(newPreferences)
        if (currentUidProvider() != null) {
            runCatching { firestoreRepo.upsertNotificationSettings(newPreferences) }
        }
    }

    suspend fun syncWithCloud() {
        val uid = currentUidProvider() ?: return
        refreshActiveUid()
        isRefreshingState.value = true
        lastErrorState.value = null
        try {
            // 1. Pull remote notification settings if available
            val remoteSettingsRes = firestoreRepo.fetchNotificationSettings()
            remoteSettingsRes.getOrNull()?.let { remote ->
                if (remote.userId == uid) {
                    val syncedPrefs = NotificationPreferences(
                        nearbyTournamentsEnabled = remote.nearbyTournamentsEnabled,
                        nearbyDistanceKm = remote.nearbyDistanceKm.toInt()
                            .takeIf { it in NotificationPreferences.SUPPORTED_DISTANCES_KM } ?: 25,
                        preferredFormat = remote.preferredFormat?.let { PlayingFormat.fromCode(it) }
                            ?.takeIf { it != PlayingFormat.NOT_SPECIFIED },
                        preferredBallType = remote.preferredBallType?.let { raw ->
                            BallType.entries.firstOrNull { it.name == raw }
                        },
                        matchRemindersEnabled = remote.matchRemindersEnabled,
                        liveMatchAndResultEnabled = remote.liveMatchAndResultEnabled,
                        teamActivityEnabled = remote.teamActivityEnabled,
                        tournamentManagementEnabled = remote.tournamentManagementEnabled,
                        personalAchievementsEnabled = remote.personalAchievementsEnabled,
                        systemUpdatesEnabled = remote.systemUpdatesEnabled,
                        pushNearbyTournaments = remote.pushNearbyTournaments,
                        pushMatchReminders = remote.pushMatchReminders,
                        pushLiveMatchAndResults = remote.pushLiveMatchAndResults,
                        pushTeamActivity = remote.pushTeamActivity,
                        pushTournamentManagement = remote.pushTournamentManagement,
                        pushPersonalAchievements = remote.pushPersonalAchievements,
                        pushSystemUpdates = remote.pushSystemUpdates,
                    )
                    preferences.setNotificationPreferences(syncedPrefs)
                }
            }

            // 2. Push unsynced local notifications for this user
            val unsynced = notificationDao.getUnsyncedForRecipient(uid)
            for (entity in unsynced) {
                val res = firestoreRepo.upsertUserNotification(
                    notificationId = entity.id,
                    category = entity.category,
                    eventType = entity.eventType,
                    titleKey = entity.titleKey,
                    titleArgsJson = entity.titleArgsJson,
                    fallbackTitle = entity.fallbackTitle,
                    bodyKey = entity.bodyKey,
                    bodyArgsJson = entity.bodyArgsJson,
                    fallbackBody = entity.fallbackBody,
                    entityType = entity.entityType,
                    entityId = entity.entityId,
                    secondaryEntityId = entity.secondaryEntityId,
                    destinationType = entity.destinationType,
                    destinationId = entity.destinationId,
                    destinationTab = entity.destinationTab,
                    priority = entity.priority,
                    dedupKey = entity.dedupKey,
                    requiresOrganizerAccess = entity.requiresOrganizerAccess,
                    createdAtMillis = entity.createdAtMillis,
                    readAtMillis = entity.readAtMillis,
                )
                if (res.isSuccess) {
                    notificationDao.markSynced(entity.id)
                }
            }

            // 3. Merge latest cloud notifications silently (no duplicate system push on restore)
            val remoteList = firestoreRepo.observeUserNotifications(limitCount = 150).first()
            mergeRemoteNotifications(uid, remoteList)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            lastErrorState.value = e.localizedMessage ?: "Failed to refresh notifications"
        } finally {
            isRefreshingState.value = false
        }
    }

    suspend fun mergeRemoteNotifications(
        recipientUid: String,
        remoteNotifications: List<FirestoreNotification>,
    ) {
        if (recipientUid == NotificationTargetingEngine.GUEST_RECIPIENT_UID) return
        for (remote in remoteNotifications) {
            if (remote.userId.isNotBlank() && remote.userId != recipientUid) continue
            val existing = notificationDao.getByDedupKey(recipientUid, remote.dedupKey)
            if (existing == null) {
                val docId = remote.id.ifBlank { "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val entity = NotificationEntity(
                    id = docId,
                    recipientUid = recipientUid,
                    category = remote.category,
                    eventType = remote.eventType,
                    titleKey = remote.titleKey,
                    titleArgsJson = remote.titleArgsJson,
                    fallbackTitle = remote.fallbackTitle,
                    bodyKey = remote.bodyKey,
                    bodyArgsJson = remote.bodyArgsJson,
                    fallbackBody = remote.fallbackBody,
                    entityType = remote.entityType,
                    entityId = remote.entityId,
                    secondaryEntityId = remote.secondaryEntityId,
                    destinationType = remote.destinationType,
                    destinationId = remote.destinationId,
                    destinationTab = remote.destinationTab,
                    priority = remote.priority,
                    dedupKey = remote.dedupKey,
                    requiresOrganizerAccess = remote.requiresOrganizerAccess,
                    createdAtMillis = remote.createdAtMillis.takeIf { it > 0L } ?: nowProvider(),
                    readAtMillis = remote.readAtMillis,
                    syncedToCloud = true,
                )
                notificationDao.insertIgnore(entity)
            } else if (remote.readAtMillis != null && existing.readAtMillis == null) {
                notificationDao.markReadFromCloud(recipientUid, remote.dedupKey, remote.readAtMillis)
            }
        }
    }

    suspend fun evaluateNearbyPublicTournaments(tournaments: List<FirestoreTournament>) {
        val currentUid = currentUidProvider()
        val userPrefs = preferences.preferencesFlow.first()
        val notifPrefs = userPrefs.notificationPreferences
        val userLat = userPrefs.latitude
        val userLon = userPrefs.longitude
        if (!notifPrefs.nearbyTournamentsEnabled || userLat == null || userLon == null) return

        for (t in tournaments) {
            // Do not notify the organizer that their own tournament was published nearby
            if (currentUid != null && t.userId == currentUid) continue
            val pubSnap = CricHubJson.decodeTournamentPublicSnapshot(t.publicConfigJson.orEmpty())
            val format = pubSnap?.playingFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
                ?: PlayingFormat.fromCode(t.playingFormat)
            val ballType = BallType.entries.firstOrNull { it.name == t.ballType } ?: BallType.TENNIS_HARD

            val candidate = NearbyTournamentMatchCandidate(
                tournamentId = t.id,
                name = t.name,
                cityRegion = t.cityRegion,
                venue = t.venue,
                latitude = pubSnap?.location?.latitude,
                longitude = pubSnap?.location?.longitude,
                ballType = ballType,
                playingFormat = format,
                status = t.status,
                visibility = t.visibility,
                registrationOpen = t.registrationOpen,
                cancelled = false,
                archived = false,
            )

            val eval = NearbyTournamentMatcher.evaluate(
                candidate = candidate,
                preferences = notifPrefs,
                userLatitude = userLat,
                userLongitude = userLon,
            )
            if (eval.matched) {
                val placeLabel = t.cityRegion.ifBlank { t.venue.orEmpty() }.ifBlank { "your area" }
                emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED,
                    titleKey = "notif_title_tournament_nearby",
                    titleArgs = listOf(t.name),
                    fallbackTitle = "Nearby tournament: ${t.name}",
                    bodyKey = "notif_body_tournament_nearby",
                    bodyArgs = listOf(placeLabel),
                    fallbackBody = "Published in $placeLabel. Registration is open.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = t.id,
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = t.id,
                    destinationTab = "OVERVIEW",
                    dedupKey = "nearby_tournament:${t.id}",
                )
            }
        }
    }

    suspend fun evaluatePublicLiveAndCompletedMatches(matches: List<FirestoreMatch>) {
        val currentUid = currentUidProvider()
        val prefs = preferences.preferencesFlow.first()
        val savedTournamentIds = prefs.savedTournamentIds

        for (m in matches) {
            if (currentUid != null && m.userId == currentUid) continue
            if (m.visibility != "PUBLIC") continue

            val isFollowedTournamentMatch = m.tournamentId != null && m.tournamentId in savedTournamentIds
            if (m.status == MatchStatus.LIVE.name) {
                observedLivePublicMatchIds.add(m.id)
                if (isFollowedTournamentMatch) {
                    val vsLabel = "${m.teamAName} vs ${m.teamBName}"
                    val sub = m.venue?.takeIf { it.isNotBlank() } ?: "${m.overs} overs"
                    emitNotification(
                        eventType = NotificationEventType.MATCH_STARTED,
                        titleKey = "notif_title_match_started",
                        titleArgs = listOf(vsLabel),
                        fallbackTitle = "Match started: $vsLabel",
                        bodyKey = "notif_body_match_started",
                        bodyArgs = listOf(sub),
                        fallbackBody = "$sub live scoring is now underway.",
                        entityType = NotificationEntityType.MATCH,
                        entityId = m.id,
                        secondaryEntityId = m.tournamentId,
                        destinationType = NotificationDestinationType.MATCH_SPECTATOR,
                        destinationId = m.id,
                        dedupKey = "public_match_started:${m.id}",
                    )
                }
            } else if (m.status == MatchStatus.COMPLETED.name &&
                (m.id in observedLivePublicMatchIds || isFollowedTournamentMatch)
            ) {
                val updatedSec = m.updatedAt?.seconds ?: 0L
                val isRecent = updatedSec == 0L || (nowProvider() / 1000L - updatedSec) <= 10800L
                if (m.id in observedLivePublicMatchIds || isRecent) {
                    val vsLabel = "${m.teamAName} vs ${m.teamBName}"
                    val resText = m.resultText?.takeIf { it.isNotBlank() } ?: m.inningsSummary
                    emitNotification(
                        eventType = NotificationEventType.MATCH_FOLLOWED_COMPLETED,
                        titleKey = "notif_title_match_followed_completed",
                        fallbackTitle = "Followed match completed",
                        bodyKey = "notif_body_match_followed_completed",
                        bodyArgs = listOf(vsLabel, resText),
                        fallbackBody = "$vsLabel · $resText",
                        entityType = NotificationEntityType.MATCH,
                        entityId = m.id,
                        secondaryEntityId = m.tournamentId,
                        destinationType = NotificationDestinationType.MATCH_RESULT,
                        destinationId = m.id,
                        dedupKey = "public_match_completed:${m.id}",
                    )
                }
            }
        }
    }

    suspend fun evaluateOrganizerRemoteRequests(
        tournamentId: String,
        tournamentName: String,
        tournamentOwnerUid: String,
        extConfig: TournamentExtendedConfig,
        requests: List<FirestoreTournamentRequest>,
    ) {
        val currentUid = currentUidProvider() ?: return
        if (!NotificationTargetingEngine.isUserOrganizerOfTournament(currentUid, tournamentOwnerUid, extConfig)) {
            return
        }
        for (req in requests) {
            if (req.status == "PENDING") {
                emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_PARTICIPATION_REQUEST_RECEIVED,
                    titleKey = "notif_title_tournament_request_received",
                    titleArgs = listOf(req.teamName),
                    fallbackTitle = "New entry request: ${req.teamName}",
                    bodyKey = "notif_body_tournament_request_received",
                    bodyArgs = listOf(req.teamName, tournamentName),
                    fallbackBody = "${req.teamName} requested to join $tournamentName.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = tournamentId,
                    secondaryEntityId = req.id,
                    destinationType = NotificationDestinationType.ORGANIZER_TEAMS,
                    destinationId = tournamentId,
                    destinationTab = "TEAMS",
                    dedupKey = "org_request:${tournamentId}:${req.id}",
                    organizerAuthorizedCheck = true,
                )
            }
        }
    }

    suspend fun evaluateMySubmittedTournamentRequests(
        tournamentId: String,
        tournamentName: String,
        requests: List<FirestoreTournamentRequest>,
    ) {
        val currentUid = currentUidProvider() ?: return
        for (req in requests) {
            if (req.userId != currentUid) continue
            when (req.status) {
                "CONFIRMED" -> emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_CONFIRMED,
                    titleKey = "notif_title_tournament_team_confirmed",
                    titleArgs = listOf(req.teamName),
                    fallbackTitle = "Team confirmed: ${req.teamName}",
                    bodyKey = "notif_body_tournament_team_confirmed",
                    bodyArgs = listOf(req.teamName, tournamentName),
                    fallbackBody = "${req.teamName} is confirmed for $tournamentName.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = tournamentId,
                    secondaryEntityId = req.id,
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = tournamentId,
                    destinationTab = "TEAMS",
                    dedupKey = "req_decision:${tournamentId}:${req.id}:CONFIRMED",
                )
                "REJECTED" -> emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_REJECTED,
                    titleKey = "notif_title_tournament_team_rejected",
                    titleArgs = listOf(req.teamName),
                    fallbackTitle = "Entry declined: ${req.teamName}",
                    bodyKey = "notif_body_tournament_team_rejected",
                    bodyArgs = listOf(req.teamName, tournamentName),
                    fallbackBody = "${req.teamName} could not be added to $tournamentName.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = tournamentId,
                    secondaryEntityId = req.id,
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = tournamentId,
                    destinationTab = "OVERVIEW",
                    dedupKey = "req_decision:${tournamentId}:${req.id}:REJECTED",
                )
                "WAITLISTED" -> emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_WAITLISTED,
                    titleKey = "notif_title_tournament_team_waitlisted",
                    titleArgs = listOf(req.teamName),
                    fallbackTitle = "Added to waitlist: ${req.teamName}",
                    bodyKey = "notif_body_tournament_team_waitlisted",
                    bodyArgs = listOf(req.teamName, tournamentName),
                    fallbackBody = "${req.teamName} is on the waitlist for $tournamentName.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = tournamentId,
                    secondaryEntityId = req.id,
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = tournamentId,
                    destinationTab = "TEAMS",
                    dedupKey = "req_decision:${tournamentId}:${req.id}:WAITLISTED",
                )
            }
        }
    }

    fun clearSyncError() {
        lastErrorState.value = null
    }
}
