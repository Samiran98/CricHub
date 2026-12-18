package com.crichub.app.core.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.room.withTransaction
import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.DeliveryEntity
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.PendingSyncOpEntity
import com.crichub.app.core.database.PlayerAliasEntity
import com.crichub.app.core.database.PlayerClaimRequestEntity
import com.crichub.app.core.database.PlayerEditAuditEntity
import com.crichub.app.core.database.PlayerMergeRequestEntity
import com.crichub.app.core.database.PlayerProfileEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.database.TeamMembershipEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.database.TournamentPosterEntity
import com.crichub.app.core.network.FirestoreTournamentPoster
import com.crichub.app.feature.tournaments.poster.PosterAiProviderType
import com.crichub.app.feature.tournaments.poster.PosterDesignStyle
import com.crichub.app.feature.tournaments.poster.PosterLanguage
import com.crichub.app.feature.tournaments.poster.PosterQuotaPolicy
import com.crichub.app.feature.tournaments.poster.PosterQuotaSnapshot
import com.crichub.app.feature.tournaments.poster.PosterSizeOption
import com.crichub.app.feature.tournaments.poster.PosterVerificationReport
import com.crichub.app.feature.tournaments.poster.PosterVerificationStatus
import com.crichub.app.feature.tournaments.poster.TournamentPosterRecord
import com.crichub.app.domain.scoring.MatchParticipantInfo
import com.crichub.app.domain.scoring.PlayerOriginType
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.notifications.DomainNotificationDispatcher
import com.crichub.app.core.notifications.NotificationService
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.network.FirestoreTournamentRequest
import com.crichub.app.core.network.PublicTournamentsFeedState
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchPlayerAttribution
import com.crichub.app.domain.scoring.MatchRecordForStats
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.MatchVisibility
import com.crichub.app.domain.scoring.MergeCheckResult
import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.PlayerCareerStats
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.PlayerStatsEngine
import com.crichub.app.domain.scoring.PlayerTeamMembershipInfo
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.PosterAspect
import com.crichub.app.domain.scoring.PosterTemplateStyle
import com.crichub.app.domain.scoring.ProfileOwnershipStatus
import com.crichub.app.domain.scoring.PublicTournamentSnapshot
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.SquadPolicy
import com.crichub.app.domain.scoring.StatsFormatFilter
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.domain.scoring.TournamentAnnouncement
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentDraft
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExpenseItem
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentLocationConfig
import com.crichub.app.domain.scoring.TournamentOrganizerConfig
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.AttendanceStatus
import com.crichub.app.domain.scoring.FixtureChangeAuditEntry
import com.crichub.app.domain.scoring.FixtureTemplate
import com.crichub.app.domain.scoring.FlexibleFixtureEngine
import com.crichub.app.domain.scoring.ReentryCandidate
import com.crichub.app.domain.scoring.TeamAssignmentMode
import com.crichub.app.domain.scoring.TeamAttendanceRecord
import com.crichub.app.domain.scoring.TournamentFixtureConfig
import com.crichub.app.domain.scoring.VacantSlotResolutionAction
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.domain.scoring.generatePublicPlayerId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.crichub.app.core.database.OrganizerInvitationEntity
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.domain.scoring.FixtureRuleOverrides
import com.crichub.app.domain.scoring.FixtureSetupMode
import com.crichub.app.domain.scoring.FixtureSlotSpec
import com.crichub.app.domain.scoring.FixtureSlotType
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.OrganizerAuditEntry
import com.crichub.app.domain.scoring.OrganizerMemberRecord
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.ManualResultType
import com.crichub.app.domain.scoring.ProgressionConflict
import com.crichub.app.domain.scoring.ProgressionResolutionAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.crichub.app.domain.scoring.TournamentDayConfig
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentScheduleConfig
import com.crichub.app.domain.scoring.TournamentScheduleMode
import com.crichub.app.domain.scoring.AutoAssignSummary
import com.crichub.app.domain.scoring.CascadeScheduleShift
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.UUID

data class MatchOverview(
    val entity: MatchEntity,
    val scoreState: MatchScoreState,
    val lastDeliveryAtMillis: Long = entity.createdAtMillis,
)

data class MatchLockState(
    val matchId: String,
    val isLockedByAnotherSession: Boolean = false,
    val activeScorerUid: String? = null,
    val activeScorerName: String? = null,
    val activeDeviceLabel: String? = null,
    val activeSessionId: String? = null,
    val unsyncedLocalOpsCount: Int = 0,
)

data class MatchCompletionSyncResult(
    val conflicts: List<ProgressionConflict> = emptyList(),
)

data class TournamentOverview(
    val entity: TournamentEntity,
    val format: TournamentFormat,
    val ballType: BallType,
    val status: TournamentStatus,
    val category: TournamentCategory,
    val teams: List<String>,
    val fixtures: List<TournamentFixture>,
    val expenses: List<TournamentExpenseItem>,
    val config: TournamentExtendedConfig,
    val registrations: List<TournamentRegistration>,
    val transactions: List<TournamentTransaction>,
    val financialSummary: TournamentFinancialSummary,
    val playingFormat: PlayingFormat = config.playingFormat.takeIf { it != PlayingFormat.NOT_SPECIFIED }
        ?: config.playingConditions.format.takeIf { it != PlayingFormat.NOT_SPECIFIED }
        ?: PlayingFormat.fromCode(entity.playingFormat),
    val playingConditions: PlayingConditions = config.playingConditions.let { cond ->
        val resolvedFormat = config.playingFormat.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: cond.format.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: PlayingFormat.fromCode(entity.playingFormat)
        if (cond.format == PlayingFormat.NOT_SPECIFIED && resolvedFormat != PlayingFormat.NOT_SPECIFIED) {
            cond.copy(format = resolvedFormat)
        } else cond
    },
)

sealed interface PlayerEditTarget {
    data class PermanentProfile(val playerId: String) : PlayerEditTarget
    data class RegisteredTeamMember(val teamId: String, val teamPlayerId: String) : PlayerEditTarget
    data class MatchParticipant(val matchId: String, val matchPlayerId: String) : PlayerEditTarget
    data class TournamentSquadMember(
        val tournamentId: String,
        val regId: String,
        val teamPlayerId: String,
    ) : PlayerEditTarget
}

enum class PlayerReplaceRole {
    SQUAD_SLOT,
    STRIKER,
    NON_STRIKER,
    BOWLER,
}

data class PlayerIdentityUpdateReport(
    val newDisplayName: String,
    val permanentPlayerId: String? = null,
    val teamId: String? = null,
    val updatedMatchesCount: Int = 0,
    val updatedDeliveriesCount: Int = 0,
    val updatedTournamentsCount: Int = 0,
    val updatedTeamsCount: Int = 0,
)

class CricHubRepository(
    private val context: Context,
    private val localDb: CricHubDatabase,
    private val firestoreRepo: CricHubFirestoreRepository,
    private val currentUidProvider: () -> String? = {
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    },
    private val notificationService: NotificationService? = null,
) {
    private val notificationDispatcher = DomainNotificationDispatcher(
        notificationService = notificationService,
        localDb = localDb,
        currentUidProvider = currentUidProvider,
    )
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val matchDao = localDb.matchDao()
    private val deliveryDao = localDb.deliveryDao()
    private val teamDao = localDb.teamDao()
    private val tournamentDao = localDb.tournamentDao()
    private val pendingDao = localDb.pendingSyncDao()
    private val playerDao = localDb.playerDao()
    private val playerClaimDao = localDb.playerClaimDao()
    private val playerMergeDao = localDb.playerMergeDao()
    private val playerAliasDao = localDb.playerAliasDao()
    private val teamMembershipDao = localDb.teamMembershipDao()
    private val matchPlayerDao = localDb.matchPlayerDao()
    private val playerEditAuditDao = localDb.playerEditAuditDao()
    private val tournamentPosterDao = localDb.tournamentPosterDao()
    private val organizerInvitationDao = localDb.organizerInvitationDao()
    private val fixtureStartMutex = Mutex()
    private val posterQuotaPrefs by lazy {
        context.applicationContext.getSharedPreferences("crichub_poster_quota", Context.MODE_PRIVATE)
    }
    private val devicePrefs by lazy {
        context.applicationContext.getSharedPreferences("crichub_device_session", Context.MODE_PRIVATE)
    }

    val currentDeviceSessionId: String
        get() {
            val existing = devicePrefs.getString("session_id", null)
            if (!existing.isNullOrBlank()) return existing
            val created = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            devicePrefs.edit().putString("session_id", created).apply()
            return created
        }

    val currentDeviceLabel: String
        get() {
            val brand = android.os.Build.MANUFACTURER.orEmpty().trim()
            val model = android.os.Build.MODEL.orEmpty().trim()
            return listOf(brand, model)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" ")
                .ifBlank { "Android device" }
        }

    private fun currentActorDisplayName(): String {
        return runCatching { Firebase.auth.currentUser?.displayName?.trim() }
            .getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Organizer"
    }

    private val deletedTournamentIds = MutableStateFlow<Set<String>>(emptySet())
    val deletedTournaments: StateFlow<Set<String>> = deletedTournamentIds.asStateFlow()
    private val deletedMatchIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        repositoryScope.launch {
            val pendingDeletes = pendingDao.getAllPending()
                .filter { it.entityType == "DELETE_TOURNAMENT" }
                .map { it.entityId }
                .toSet()
            if (pendingDeletes.isNotEmpty()) {
                deletedTournamentIds.update { it + pendingDeletes }
            }
        }
    }

    private val _pendingProgressionConflicts = MutableStateFlow<Pair<String, List<ProgressionConflict>>?>(null)
    val pendingProgressionConflicts: StateFlow<Pair<String, List<ProgressionConflict>>?> = _pendingProgressionConflicts.asStateFlow()

    fun clearPendingProgressionConflicts() {
        _pendingProgressionConflicts.value = null
    }

    val pendingSyncCount: Flow<Int> = pendingDao.observePendingCount()
    val pendingSyncOps: Flow<List<PendingSyncOpEntity>> = pendingDao.observeAllPending()

    private fun currentUid(): String? = currentUidProvider()

    fun observeMatchPlayers(matchId: String): Flow<List<MatchPlayerEntity>> =
        matchPlayerDao.observePlayersForMatch(matchId)

    fun observeAllPlayers(): Flow<List<PlayerProfile>> =
        playerDao.observeAllPlayers().map { list ->
            list.filter { it.ownershipStatus != "MERGED" }.map { it.toDomain() }
        }

    fun observePlayerProfile(playerId: String): Flow<PlayerProfile?> =
        playerDao.observePlayerById(playerId).map { it?.takeIf { p -> p.ownershipStatus != "MERGED" }?.toDomain() }

    fun observePlayerProfileByUserUid(userUid: String): Flow<PlayerProfile?> =
        playerDao.observePlayerByUserUid(userUid).map { it?.takeIf { p -> p.ownershipStatus != "MERGED" }?.toDomain() }

    fun observeMatchPlayersByMatchForIds(matchIds: Set<String>): Flow<Map<String, List<MatchPlayerAttribution>>> {
        if (matchIds.isEmpty()) return flowOf(emptyMap())
        return matchPlayerDao.observeAllMatchPlayers().map { list ->
            list.filter { it.matchId in matchIds }
                .groupBy { it.matchId }
                .mapValues { (_, rows) ->
                    rows.map { mp ->
                        MatchPlayerAttribution(
                            matchPlayerId = mp.id,
                            matchId = mp.matchId,
                            teamId = mp.teamId,
                            teamName = mp.teamName,
                            permanentPlayerId = mp.permanentPlayerId,
                            displayName = mp.displayName,
                            isCaptain = mp.isCaptain,
                            isWicketKeeper = mp.isWicketKeeper,
                            teamPlayerId = mp.teamPlayerId,
                        )
                    }
                }
        }
    }

    fun observePlayerCareerStats(
        playerId: String,
        formatFilter: StatsFormatFilter = StatsFormatFilter.ALL,
        teamFilter: String? = null,
    ): Flow<PlayerCareerStats?> = combine(
        playerDao.observePlayerById(playerId),
        matchDao.observeAllMatches(),
        deliveryDao.observeAllActiveDeliveries(),
        matchPlayerDao.observeAllMatchPlayers(),
        teamDao.observeAllTeams(),
    ) { profileEntity, _, _, _, _ ->
        val domainProfile = profileEntity?.takeIf { it.ownershipStatus != "MERGED" }?.toDomain()
            ?: return@combine null
        computeCareerStatsForPlayer(
            profile = domainProfile,
            formatFilter = formatFilter,
            teamFilter = teamFilter,
        )
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }
        trySend(isOnline())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isOnline())
            }
            override fun onLost(network: Network) {
                trySend(isOnline())
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        }
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // ignore
            }
        }
    }.distinctUntilChanged()

    fun resolveSyncVisualState(localStateName: String, pendingCount: Int): SyncVisualState {
        val signedIn = currentUid() != null
        if (!signedIn || !isOnline()) {
            return if (pendingCount > 0 || localStateName == LocalSyncState.PENDING_SYNC.name) {
                SyncVisualState.WAITING_SYNC
            } else {
                SyncVisualState.OFFLINE_DEVICE
            }
        }
        return when (localStateName) {
            LocalSyncState.SYNCED.name -> SyncVisualState.SYNCED
            LocalSyncState.SYNCING.name -> SyncVisualState.SYNCING
            LocalSyncState.FAILED.name -> SyncVisualState.FAILED
            LocalSyncState.PENDING_SYNC.name -> SyncVisualState.WAITING_SYNC
            else -> SyncVisualState.OFFLINE_DEVICE
        }
    }

    fun observeAllMatchesWithScores(): Flow<List<MatchOverview>> =
        combine(
            matchDao.observeAllMatches(),
            deliveryDao.observeAllActiveDeliveries(),
            matchPlayerDao.observeAllMatchPlayers(),
            deletedMatchIds,
        ) { matches, allDeliveries, allMatchPlayers, deletedIds ->
            val byMatch = allDeliveries.groupBy { it.matchId }
            val mpByMatch = allMatchPlayers.groupBy { it.matchId }
            matches.filterNot { it.id in deletedIds }.map { m ->
                val deliveriesForMatch = byMatch[m.id].orEmpty()
                val lastDeliveryAt = deliveriesForMatch
                    .filter { !it.undone }
                    .maxOfOrNull { it.createdAtMillis }
                    ?: m.createdAtMillis
                val scoreState = buildScoreState(
                    entity = m,
                    deliveries = deliveriesForMatch.map { it.toDomain() },
                    matchPlayers = mpByMatch[m.id].orEmpty(),
                )
                MatchOverview(m, scoreState, lastDeliveryAtMillis = lastDeliveryAt)
            }
        }

    fun observeMatchScoreState(matchId: String): Flow<MatchOverview?> =
        combine(
            matchDao.observeMatchById(matchId),
            deliveryDao.observeDeliveriesForMatch(matchId),
            matchPlayerDao.observePlayersForMatch(matchId),
            deletedMatchIds,
        ) { match, deliveries, matchPlayers, deletedIds ->
            if (matchId in deletedIds) return@combine null
            match?.let {
                val lastDeliveryAt = deliveries
                    .filter { d -> !d.undone }
                    .maxOfOrNull { d -> d.createdAtMillis }
                    ?: it.createdAtMillis
                MatchOverview(
                    entity = it,
                    scoreState = buildScoreState(
                        entity = it,
                        deliveries = deliveries.map { d -> d.toDomain() },
                        matchPlayers = matchPlayers,
                    ),
                    lastDeliveryAtMillis = lastDeliveryAt,
                )
            }
        }

    fun observeAllTeams(): Flow<List<TeamEntity>> = teamDao.observeAllTeams()

    fun observeTeam(teamId: String): Flow<TeamEntity?> = teamDao.observeTeamById(teamId)

    fun observeAllMatchPlayers(): Flow<List<MatchPlayerEntity>> = matchPlayerDao.observeAllMatchPlayers()

    fun observeAllTournaments(): Flow<List<TournamentOverview>> =
        combine(
            tournamentDao.observeAllTournaments(),
            deletedTournamentIds,
        ) { list, deleted ->
            list.filterNot { it.id in deleted }.map { it.toOverview() }
        }

    fun observeTournament(tournamentId: String): Flow<TournamentOverview?> {
        val localFlow = tournamentDao.observeTournamentById(tournamentId).map { it?.toOverview() }
        val remoteFlow = if (currentUid() != null) {
            firestoreRepo.observeRemoteTournament(tournamentId).map { ft ->
                ft?.toPublicOverview()
            }.onStart { emit(null) }.catch { emit(null) }
        } else {
            flowOf(null)
        }
        return combine(localFlow, remoteFlow, deletedTournamentIds) { local, remote, deleted ->
            if (tournamentId in deleted) null else (local ?: remote)
        }
    }

    fun observePublicMatches(): Flow<List<FirestoreMatch>> {
        if (currentUid() == null) return flowOf(emptyList())
        return firestoreRepo.observePublicMatches()
    }

    fun observePublicLiveMatches(): Flow<List<FirestoreMatch>> = observePublicMatches()

    fun observePublicTournaments(): Flow<List<FirestoreTournament>> {
        if (currentUid() == null) return flowOf(emptyList())
        return combine(
            firestoreRepo.observePublicTournaments(),
            deletedTournamentIds,
        ) { list, deleted ->
            list.filterNot { it.id in deleted }
        }
    }

    fun observePublicTournamentsFeed(limit: Int = 20): Flow<PublicTournamentsFeedState> {
        if (currentUid() == null) {
            return flowOf(PublicTournamentsFeedState(items = emptyList(), isLoading = false, errorMessage = null, hasMore = false))
        }
        return combine(
            firestoreRepo.observePublicTournamentsFeed(limit),
            deletedTournamentIds,
        ) { state, deleted ->
            if (deleted.isEmpty()) state
            else state.copy(items = state.items.filterNot { it.id in deleted })
        }
    }

    suspend fun refreshPublicTournaments(limit: Int = 20): Result<List<FirestoreTournament>> {
        val deleted = deletedTournamentIds.value
        return firestoreRepo.fetchPublicTournamentsPage(limit).map { list ->
            if (deleted.isEmpty()) list else list.filterNot { it.id in deleted }
        }
    }

    fun observePublicTournamentOverview(tournamentId: String): Flow<TournamentOverview?> {
        return observeTournament(tournamentId)
    }

    fun observeTournamentRequests(tournamentId: String): Flow<List<FirestoreTournamentRequest>> {
        if (currentUid() == null) return flowOf(emptyList())
        return firestoreRepo.observeTournamentRequests(tournamentId)
    }

    fun observeDeliveriesByMatchForIds(matchIds: Set<String>): Flow<Map<String, List<DeliveryEvent>>> {
        if (matchIds.isEmpty()) return flowOf(emptyMap())
        return deliveryDao.observeAllActiveDeliveries().map { list ->
            list.filter { it.matchId in matchIds }.groupBy({ it.matchId }, { it.toDomain() })
        }
    }

    fun observeSpectatorMatch(matchId: String): Flow<MatchOverview?> {
        val localFlow = observeMatchScoreState(matchId)
        if (currentUid() == null) return localFlow
        val remoteFlow = combine(
            firestoreRepo.observeRemoteMatch(matchId),
            firestoreRepo.observeRemoteDeliveries(matchId),
        ) { fm, deliveries ->
            fm?.let { buildRemoteOverview(it, deliveries) }
        }.onStart { emit(null) }.catch { emit(null) }
        return combine(localFlow, remoteFlow, deletedMatchIds) { local, remote, deleted ->
            if (matchId in deleted) null else (local ?: remote)
        }
    }

    private fun buildRemoteOverview(
        fm: FirestoreMatch,
        remoteDeliveries: List<com.crichub.app.core.network.FirestoreDelivery>,
    ): MatchOverview {
        val rulesMap = fm.rules
        val rules = MatchRules(
            wideRuns = (rulesMap["wideRuns"] as? Number)?.toInt() ?: 1,
            noBallRuns = (rulesMap["noBallRuns"] as? Number)?.toInt() ?: 1,
            rebowlWide = (rulesMap["rebowlWide"] as? Boolean) ?: true,
            rebowlNoBall = (rulesMap["rebowlNoBall"] as? Boolean) ?: true,
            freeHitOnNoBall = (rulesMap["freeHitOnNoBall"] as? Boolean) ?: true,
            lastManBatting = (rulesMap["lastManBatting"] as? Boolean) ?: false,
            powerplayOvers = (rulesMap["powerplayOvers"] as? Number)?.toInt() ?: 2,
            declareAllowed = (rulesMap["declareAllowed"] as? Boolean) ?: true,
            ballsPerOver = ((rulesMap["ballsPerOver"] as? Number)?.toInt() ?: 6).coerceIn(1, 12),
            maxOversPerBowler = ((rulesMap["maxOversPerBowler"] as? Number)?.toInt() ?: 0).coerceIn(0, 50),
        )
        val battingFirst = fm.battingTeamName.ifBlank { fm.teamAName }
        val syntheticEntity = MatchEntity(
            id = fm.id,
            title = fm.title,
            matchType = fm.matchType,
            ballType = fm.ballType,
            overs = fm.overs.toInt().coerceIn(1, 100),
            playersPerTeam = fm.playersPerTeam.toInt().coerceIn(2, 15),
            venue = fm.venue.orEmpty(),
            scheduledTimeLabel = "",
            bannerUrl = fm.bannerUrl,
            teamAName = fm.teamAName,
            teamBName = fm.teamBName,
            teamAId = fm.teamAId,
            teamBId = fm.teamBId,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = battingFirst,
            tossDecision = "BAT",
            battingFirstTeam = battingFirst,
            tournamentId = fm.tournamentId,
            status = fm.status,
            visibility = fm.visibility,
            rulesJson = CricHubJson.encodeRules(rules),
            initialStrikerInnings1 = fm.currentStriker,
            initialNonStrikerInnings1 = fm.currentNonStriker,
            initialBowlerInnings1 = fm.currentBowler,
            playerOfMatchOverride = fm.playerOfMatch,
            playingFormat = PlayingFormat.fromCode(fm.playingFormat).code,
            playingConditionsJson = fm.playingConditionsJson.orEmpty(),
            ownerUid = fm.userId,
            syncState = LocalSyncState.SYNCED.name,
            updatedAtMillis = (fm.updatedAt?.seconds ?: 0L) * 1000L,
        )
        val domainDeliveries = remoteDeliveries.map { rd ->
            DeliveryEvent(
                id = rd.id,
                matchId = fm.id,
                inningsNumber = rd.inningsNumber.toInt(),
                sequence = rd.sequence.toInt(),
                batterName = rd.batterName,
                nonStrikerName = rd.nonStrikerName,
                bowlerName = rd.bowlerName,
                runsOffBat = rd.runsOffBat.toInt(),
                extraType = ExtraType.entries.firstOrNull { it.name == rd.extraType } ?: ExtraType.NONE,
                extraRuns = rd.extraRuns.toInt(),
                wicketKind = rd.wicketKind?.let { wk -> WicketKind.entries.firstOrNull { it.name == wk } },
                dismissedBatterName = rd.dismissedBatter,
                fielderName = rd.fielderName,
                commentaryOverride = rd.commentary.takeIf { it.isNotBlank() },
                undone = rd.undone,
            )
        }
        val remoteActivityAtMillis = fm.updatedAt?.toDate()?.time
            ?: fm.createdAt?.toDate()?.time
            ?: ((fm.updatedAt?.seconds ?: fm.createdAt?.seconds ?: 0L) * 1000L)
        return MatchOverview(
            entity = syntheticEntity,
            scoreState = buildScoreState(syntheticEntity, domainDeliveries),
            lastDeliveryAtMillis = remoteActivityAtMillis.takeIf { it > 0L } ?: syntheticEntity.createdAtMillis,
        )
    }

    private fun isDefaultPlaceholderName(name: String): Boolean {
        val clean = name.trim()
        return Regex("^.+\\s+Player\\s+\\d+$", RegexOption.IGNORE_CASE).matches(clean)
    }

    private fun validateDisplayName(rawName: String): Result<String> {
        val clean = rawName.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Player name cannot be blank."))
        }
        if (clean.length > 80) {
            return Result.failure(IllegalArgumentException("Player name cannot exceed 80 characters."))
        }
        return Result.success(clean)
    }

    fun resolveRoleForTournament(
        tournament: TournamentEntity,
        actorUid: String? = currentUid(),
    ): TournamentRole {
        val owner = tournament.ownerUid?.takeIf { it.isNotBlank() }
        if (owner == null) return TournamentRole.OWNER
        if (actorUid.isNullOrBlank()) return TournamentRole.NONE
        if (owner == actorUid) return TournamentRole.OWNER
        val ext = CricHubJson.decodeTournamentExtendedConfig(tournament.extendedConfigJson)
        if (actorUid in ext.organizer.coOrganizerUids) return TournamentRole.CO_ORGANIZER
        if (actorUid in ext.organizer.scorerUids) return TournamentRole.SCORER
        return TournamentRole.NONE
    }

    private fun requireTournamentOwner(
        tournament: TournamentEntity,
        actorUid: String? = currentUid(),
    ): Result<Unit> {
        val role = resolveRoleForTournament(tournament, actorUid)
        return if (role == TournamentRole.OWNER) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException("Only the tournament owner can perform this action in ${tournament.name}."))
        }
    }

    private fun requireTournamentOperator(
        tournament: TournamentEntity,
        actorUid: String? = currentUid(),
    ): Result<Unit> {
        val role = resolveRoleForTournament(tournament, actorUid)
        return if (role == TournamentRole.OWNER || role == TournamentRole.CO_ORGANIZER) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException("Only the tournament owner or a co-organizer can manage ${tournament.name}."))
        }
    }

    private fun checkTournamentPermission(
        tournament: TournamentEntity,
        actorUid: String?,
    ): Result<Unit> {
        val role = resolveRoleForTournament(tournament, actorUid)
        if (role != TournamentRole.NONE) return Result.success(Unit)
        return Result.failure(SecurityException("You do not have permission to manage or score in ${tournament.name}."))
    }

    private suspend fun checkMatchPermission(
        match: MatchEntity,
        actorUid: String?,
    ): Result<Unit> {
        val owner = match.ownerUid?.takeIf { it.isNotBlank() }
        if (owner == null || owner == actorUid) return Result.success(Unit)
        val tid = match.tournamentId?.takeIf { it.isNotBlank() }
        if (tid != null) {
            val tournament = tournamentDao.getTournamentById(tid)
            if (tournament != null && checkTournamentPermission(tournament, actorUid).isSuccess) {
                return Result.success(Unit)
            }
        }
        return Result.failure(SecurityException("Only the match scorer or tournament staff can modify this match."))
    }

    private fun checkActiveSessionLock(match: MatchEntity): Result<Unit> {
        val lockSession = match.activeSessionId?.takeIf { it.isNotBlank() }
        if (lockSession != null && lockSession != currentDeviceSessionId) {
            val holder = match.activeDeviceLabel?.takeIf { it.isNotBlank() } ?: "another device"
            val scorer = match.activeScorerName?.takeIf { it.isNotBlank() } ?: "another scorer"
            return Result.failure(
                IllegalStateException("Scoring session moved to $scorer on $holder. Tap Refresh or Take Over to resume.")
            )
        }
        return Result.success(Unit)
    }

    suspend fun canCurrentUserScoreMatch(matchId: String): Boolean {
        val match = matchDao.getMatchById(matchId) ?: return false
        return checkMatchPermission(match, currentUid()).isSuccess
    }

    private fun checkTeamPermission(
        team: TeamEntity,
        actorUid: String?,
    ): Result<Unit> {
        val owner = team.ownerUid?.takeIf { it.isNotBlank() }
        if (owner == null || owner == actorUid) return Result.success(Unit)
        return Result.failure(SecurityException("Only the team owner can edit players on ${team.name}."))
    }

    private fun checkProfileRenamePermission(
        profile: PlayerProfileEntity,
        actorUid: String?,
    ): Result<Unit> {
        if (profile.ownershipStatus == ProfileOwnershipStatus.CLAIMED.name &&
            !profile.associatedUserUid.isNullOrBlank() &&
            profile.associatedUserUid != actorUid
        ) {
            return Result.failure(
                SecurityException(
                    "${profile.fullName} (${profile.publicPlayerId}) is a claimed CricHub profile. Only the profile owner can rename it."
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun createMatch(
        title: String,
        matchType: MatchType,
        ballType: BallType,
        overs: Int,
        playersPerTeam: Int,
        venue: String,
        scheduledTimeLabel: String = "",
        bannerUrl: String? = null,
        teamAName: String,
        teamBName: String,
        teamAId: String? = null,
        teamBId: String? = null,
        teamASquad: List<String> = emptyList(),
        teamBSquad: List<String> = emptyList(),
        teamAPlayers: List<TeamPlayerOption> = emptyList(),
        teamBPlayers: List<TeamPlayerOption> = emptyList(),
        tossWinner: String = teamAName,
        tossDecision: String = "BAT",
        battingFirstTeam: String = teamAName,
        tournamentId: String? = null,
        fixtureId: String? = null,
        startImmediately: Boolean = true,
        visibility: MatchVisibility = MatchVisibility.PUBLIC,
        rules: MatchRules = MatchRules(),
        initialStriker: String = "",
        initialNonStriker: String = "",
        initialBowler: String = "",
        allowTeamNameFallback: Boolean = true,
        playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
        playingConditions: PlayingConditions = PlayingConditions(format = playingFormat),
        setupCompleted: Boolean = true,
        physicalToss: Boolean = false,
    ): String {
        require(teamAId.isNullOrBlank() || teamBId.isNullOrBlank() || teamAId != teamBId) {
            "Team A and Team B cannot reference the same team ID."
        }
        val id = "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val actorUid = currentUid()
        val status = if (startImmediately) MatchStatus.LIVE.name else MatchStatus.SCHEDULED.name

        val safeTeamA = TeamSelectionEngine.normalizeTeamName(teamAName).ifBlank { "Team A" }
        val safeTeamB = TeamSelectionEngine.normalizeTeamName(teamBName).ifBlank { "Team B" }
        val safePpt = playersPerTeam.coerceIn(2, 15)

        val allSavedTeams = teamDao.getAllTeamsOnce()
        val matchedTeamA = teamAId?.let { tid -> allSavedTeams.firstOrNull { it.id == tid } }
            ?: if (allowTeamNameFallback) allSavedTeams.firstOrNull { it.name.equals(safeTeamA, ignoreCase = true) } else null
        val matchedTeamB = teamBId?.let { tid -> allSavedTeams.firstOrNull { it.id == tid } }
            ?: if (allowTeamNameFallback) allSavedTeams.firstOrNull { it.name.equals(safeTeamB, ignoreCase = true) } else null

        val resolvedTeamAId = teamAId?.takeIf { it.isNotBlank() } ?: matchedTeamA?.id
        val resolvedTeamBId = teamBId?.takeIf { it.isNotBlank() } ?: matchedTeamB?.id

        val rosterAItems = matchedTeamA?.let { CricHubJson.decodePlayers(it.playersJson) }.orEmpty()
        val rosterBItems = matchedTeamB?.let { CricHubJson.decodePlayers(it.playersJson) }.orEmpty()

        data class BuiltSlot(
            val name: String,
            val teamPlayerId: String?,
            val permanentPlayerId: String?,
            val role: String,
            val originType: PlayerOriginType,
        )

        fun buildTeamSlots(
            rawNames: List<String>,
            structuredPlayers: List<TeamPlayerOption>,
            teamDisplayName: String,
            opponentDisplayName: String,
            isFirstTeam: Boolean,
            rosterItems: List<TeamPlayerItem>,
        ): List<BuiltSlot> {
            val cleanStructured = structuredPlayers.filter { it.name.isNotBlank() }
            val cleanNames = rawNames.filter { it.isNotBlank() }
            val baseSlots: List<BuiltSlot> = when {
                cleanStructured.isNotEmpty() -> cleanStructured.mapIndexed { idx, opt ->
                    val resolvedName = cleanNames.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: opt.name.trim()
                    val rosterMatch = rosterItems.firstOrNull { it.id == opt.id }
                        ?: opt.permanentPlayerId?.let { pid -> rosterItems.firstOrNull { it.permanentPlayerId == pid } }
                        ?: rosterItems.singleOrNull { cand ->
                            cand.name.equals(resolvedName, ignoreCase = true) &&
                                cleanStructured.count { it.name.trim().equals(resolvedName, ignoreCase = true) } == 1
                        }
                    val permId = opt.permanentPlayerId ?: rosterMatch?.permanentPlayerId
                    val origin = when {
                        rosterMatch != null -> PlayerOriginType.REGISTERED
                        isDefaultPlaceholderName(resolvedName) -> PlayerOriginType.DEFAULT
                        else -> PlayerOriginType.TEMPORARY
                    }
                    val resolvedTeamPlayerId = rosterMatch?.id
                        ?: if (tournamentId != null && opt.id.isNotBlank()) opt.id else null
                    BuiltSlot(
                        name = resolvedName,
                        teamPlayerId = resolvedTeamPlayerId,
                        permanentPlayerId = permId,
                        role = opt.role.ifBlank { rosterMatch?.role ?: "ALL_ROUNDER" },
                        originType = origin,
                    )
                }
                cleanNames.isNotEmpty() -> cleanNames.map { pName ->
                    val rosterMatch = rosterItems.singleOrNull { it.name.equals(pName, ignoreCase = true) }
                    val origin = when {
                        rosterMatch != null -> PlayerOriginType.REGISTERED
                        isDefaultPlaceholderName(pName) -> PlayerOriginType.DEFAULT
                        else -> PlayerOriginType.TEMPORARY
                    }
                    BuiltSlot(
                        name = pName.trim(),
                        teamPlayerId = rosterMatch?.id,
                        permanentPlayerId = rosterMatch?.permanentPlayerId,
                        role = rosterMatch?.role ?: "ALL_ROUNDER",
                        originType = origin,
                    )
                }
                else -> com.crichub.app.domain.scoring.generateMatchSquadForTeam(
                    teamDisplayName,
                    opponentDisplayName,
                    isFirstTeam,
                    safePpt,
                ).map { pName ->
                    BuiltSlot(
                        name = pName,
                        teamPlayerId = null,
                        permanentPlayerId = null,
                        role = "ALL_ROUNDER",
                        originType = PlayerOriginType.DEFAULT,
                    )
                }
            }
            return if (baseSlots.size < safePpt) {
                val extra = (1..(safePpt - baseSlots.size)).map { offset ->
                    BuiltSlot(
                        name = "${com.crichub.app.domain.scoring.getShortTeamName(teamDisplayName)} Player ${baseSlots.size + offset}",
                        teamPlayerId = null,
                        permanentPlayerId = null,
                        role = "ALL_ROUNDER",
                        originType = PlayerOriginType.DEFAULT,
                    )
                }
                baseSlots + extra
            } else {
                baseSlots
            }
        }

        val slotsA = buildTeamSlots(teamASquad, teamAPlayers, safeTeamA, safeTeamB, true, rosterAItems)
        val slotsB = buildTeamSlots(teamBSquad, teamBPlayers, safeTeamB, safeTeamA, false, rosterBItems)
        val finalSquadA = slotsA.map { it.name }
        val finalSquadB = slotsB.map { it.name }

        val matchPlayersA = slotsA.mapIndexed { idx, slot ->
            MatchPlayerEntity(
                id = UUID.randomUUID().toString(),
                matchId = id,
                teamId = resolvedTeamAId,
                teamName = safeTeamA,
                teamPlayerId = slot.teamPlayerId,
                permanentPlayerId = slot.permanentPlayerId,
                displayName = slot.name,
                playingRole = slot.role,
                isCaptain = matchedTeamA?.captainName?.equals(slot.name, ignoreCase = true) == true,
                isWicketKeeper = slot.role == PlayerRole.WICKETKEEPER.name,
                squadIndex = idx,
                originType = slot.originType.name,
                nameUpdatedAtMillis = now,
                lastUpdatedByUid = actorUid,
            )
        }
        val matchPlayersB = slotsB.mapIndexed { idx, slot ->
            MatchPlayerEntity(
                id = UUID.randomUUID().toString(),
                matchId = id,
                teamId = resolvedTeamBId,
                teamName = safeTeamB,
                teamPlayerId = slot.teamPlayerId,
                permanentPlayerId = slot.permanentPlayerId,
                displayName = slot.name,
                playingRole = slot.role,
                isCaptain = matchedTeamB?.captainName?.equals(slot.name, ignoreCase = true) == true,
                isWicketKeeper = slot.role == PlayerRole.WICKETKEEPER.name,
                squadIndex = idx,
                originType = slot.originType.name,
                nameUpdatedAtMillis = now,
                lastUpdatedByUid = actorUid,
            )
        }

        val safeBattingFirst = if (setupCompleted) battingFirstTeam.ifBlank { safeTeamA } else battingFirstTeam.trim()
        val battingMps = if (safeBattingFirst == safeTeamA) matchPlayersA else matchPlayersB
        val bowlingMps = if (safeBattingFirst == safeTeamA) matchPlayersB else matchPlayersA

        val strikerMp = if (!setupCompleted && initialStriker.isBlank()) {
            null
        } else if (initialStriker.isBlank()) {
            battingMps.getOrNull(0)
        } else {
            battingMps.singleOrNull { it.displayName.equals(initialStriker.trim(), ignoreCase = true) }
                ?: battingMps.firstOrNull { it.displayName.equals(initialStriker.trim(), ignoreCase = true) }
        }
        val nonStrikerMp = if (!setupCompleted && initialNonStriker.isBlank()) {
            null
        } else if (initialNonStriker.isBlank()) {
            battingMps.firstOrNull { it.id != strikerMp?.id }
        } else {
            battingMps.firstOrNull { it.id != strikerMp?.id && it.displayName.equals(initialNonStriker.trim(), ignoreCase = true) }
                ?: battingMps.firstOrNull { it.displayName.equals(initialNonStriker.trim(), ignoreCase = true) }
        }
        val bowlerMp = if (!setupCompleted && initialBowler.isBlank()) {
            null
        } else if (initialBowler.isBlank()) {
            bowlingMps.getOrNull(0)
        } else {
            bowlingMps.singleOrNull { it.displayName.equals(initialBowler.trim(), ignoreCase = true) }
                ?: bowlingMps.firstOrNull { it.displayName.equals(initialBowler.trim(), ignoreCase = true) }
        }

        val finalStriker = if (!setupCompleted) initialStriker.trim() else initialStriker.ifBlank { strikerMp?.displayName ?: "$safeBattingFirst Player 1" }
        val finalNonStriker = if (!setupCompleted) initialNonStriker.trim() else initialNonStriker.ifBlank { nonStrikerMp?.displayName ?: "$safeBattingFirst Player 2" }
        val finalBowler = if (!setupCompleted) initialBowler.trim() else initialBowler.ifBlank {
            bowlerMp?.displayName ?: "${if (safeBattingFirst == safeTeamA) safeTeamB else safeTeamA} Player 1"
        }

        val inheritedTournamentBanner = if (bannerUrl.isNullOrBlank() && !tournamentId.isNullOrBlank()) {
            tournamentDao.getTournamentById(tournamentId)?.bannerUrl
        } else null
        val persistedBannerUrl = com.crichub.app.core.common.MediaUrlResolver.resolveEffectiveMatchBanner(
            matchBannerUrl = bannerUrl,
            tournamentBannerUrl = inheritedTournamentBanner,
        ) ?: com.crichub.app.core.common.MediaUrlResolver.defaultMatchPresetUri(
            playingFormat = playingFormat,
            ballType = ballType,
        )

        val entity = MatchEntity(
            id = id,
            title = title.trim().ifBlank { "$safeTeamA vs $safeTeamB" },
            matchType = matchType.name,
            ballType = ballType.name,
            overs = overs.coerceIn(1, 100),
            playersPerTeam = safePpt,
            venue = venue.trim(),
            scheduledTimeLabel = scheduledTimeLabel.trim(),
            bannerUrl = persistedBannerUrl,
            teamAName = safeTeamA,
            teamBName = safeTeamB,
            teamAId = resolvedTeamAId,
            teamBId = resolvedTeamBId,
            teamASquadJson = CricHubJson.encodeStringList(finalSquadA),
            teamBSquadJson = CricHubJson.encodeStringList(finalSquadB),
            tossWinner = if (setupCompleted) tossWinner.ifBlank { safeTeamA } else tossWinner.trim(),
            tossDecision = if (setupCompleted) tossDecision else tossDecision.trim(),
            battingFirstTeam = safeBattingFirst,
            tournamentId = tournamentId,
            fixtureId = fixtureId,
            status = status,
            visibility = visibility.name,
            rulesJson = CricHubJson.encodeRules(rules),
            initialStrikerInnings1 = finalStriker,
            initialNonStrikerInnings1 = finalNonStriker,
            initialBowlerInnings1 = finalBowler,
            initialStrikerInnings1MatchPlayerId = strikerMp?.id,
            initialNonStrikerInnings1MatchPlayerId = nonStrikerMp?.id,
            initialBowlerInnings1MatchPlayerId = bowlerMp?.id,
            playingFormat = playingFormat.code,
            playingConditionsJson = CricHubJson.encodePlayingConditions(
                if (playingConditions.format == PlayingFormat.NOT_SPECIFIED && playingFormat != PlayingFormat.NOT_SPECIFIED) {
                    playingConditions.copy(format = playingFormat)
                } else {
                    playingConditions
                }
            ),
            ownerUid = actorUid,
            setupCompleted = setupCompleted,
            physicalToss = physicalToss,
            activeScorerUid = if (startImmediately && setupCompleted) actorUid else null,
            activeScorerName = if (startImmediately && setupCompleted) currentActorDisplayName() else null,
            activeSessionId = if (startImmediately && setupCompleted) currentDeviceSessionId else null,
            activeDeviceLabel = if (startImmediately && setupCompleted) currentDeviceLabel else null,
            lockAcquiredAtMillis = if (startImmediately && setupCompleted) now else null,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        localDb.withTransaction {
            matchDao.upsertMatch(entity)
            matchPlayerDao.upsertMatchPlayers(matchPlayersA + matchPlayersB)
        }

        enqueueSync("MATCH", id)
        runCatching {
            notificationDispatcher.onMatchCreated(entity, matchPlayersA + matchPlayersB)
        }
        return id
    }

    suspend fun recordDelivery(
        matchId: String,
        inningsNumber: Int,
        batterName: String,
        nonStrikerName: String,
        bowlerName: String,
        runsOffBat: Int = 0,
        extraType: ExtraType = ExtraType.NONE,
        extraRuns: Int = 0,
        wicketKind: WicketKind? = null,
        dismissedBatterName: String? = null,
        fielderName: String? = null,
        manualStrikerAfter: String? = null,
        manualNonStrikerAfter: String? = null,
        manualBowlerAfter: String? = null,
        batterMatchPlayerId: String? = null,
        nonStrikerMatchPlayerId: String? = null,
        bowlerMatchPlayerId: String? = null,
        dismissedMatchPlayerId: String? = null,
        fielderMatchPlayerId: String? = null,
        manualStrikerAfterMatchPlayerId: String? = null,
        manualNonStrikerAfterMatchPlayerId: String? = null,
        manualBowlerAfterMatchPlayerId: String? = null,
    ) {
        val match = matchDao.getMatchById(matchId)
            ?: throw SecurityException("Match not found or you do not have scoring permission.")
        checkMatchPermission(match, currentUid()).getOrThrow()
        checkActiveSessionLock(match).getOrThrow()
        if (!match.setupCompleted) {
            throw IllegalStateException("Complete toss and opening player selection before scoring.")
        }
        val existingDeliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val nextSeq = (existingDeliveries.maxOfOrNull { it.sequence } ?: 0) + 1
        val deliveryId = "d_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)
        val byId = matchPlayers.associateBy { it.id }

        val battingTeamName = if (match != null) {
            val firstBatting = match.battingFirstTeam.ifBlank { match.teamAName }
            val secondBatting = if (firstBatting == match.teamAName) match.teamBName else match.teamAName
            if (inningsNumber == 1) firstBatting else secondBatting
        } else null
        val bowlingTeamName = if (match != null && battingTeamName != null) {
            if (battingTeamName == match.teamAName) match.teamBName else match.teamAName
        } else null

        fun resolveMatchPlayerId(explicitId: String?, name: String?, preferredTeam: String?, excludeId: String? = null): String? {
            if (!explicitId.isNullOrBlank() && byId.containsKey(explicitId)) return explicitId
            if (name.isNullOrBlank()) return null
            val preferred = preferredTeam?.let { t ->
                val matches = matchPlayers.filter {
                    it.teamName == t && it.displayName.equals(name, ignoreCase = true)
                }
                matches.firstOrNull { it.id != excludeId } ?: matches.firstOrNull()
            }
            if (preferred != null) return preferred.id
            return matchPlayers.firstOrNull { it.id != excludeId && it.displayName.equals(name, ignoreCase = true) }?.id
                ?: matchPlayers.firstOrNull { it.displayName.equals(name, ignoreCase = true) }?.id
        }

        val resBatId = resolveMatchPlayerId(batterMatchPlayerId, batterName, battingTeamName)
        val resNonId = resolveMatchPlayerId(nonStrikerMatchPlayerId, nonStrikerName, battingTeamName, excludeId = resBatId)
        val resBowlId = resolveMatchPlayerId(bowlerMatchPlayerId, bowlerName, bowlingTeamName)
        val resDisId = resolveMatchPlayerId(
            dismissedMatchPlayerId ?: when {
                dismissedBatterName != null && dismissedBatterName == batterName -> resBatId
                dismissedBatterName != null && dismissedBatterName == nonStrikerName -> resNonId
                else -> null
            },
            dismissedBatterName,
            battingTeamName,
        )
        val resFldId = resolveMatchPlayerId(fielderMatchPlayerId, fielderName, bowlingTeamName)
        val resManBatId = resolveMatchPlayerId(manualStrikerAfterMatchPlayerId, manualStrikerAfter, battingTeamName)
        val resManNonId = resolveMatchPlayerId(manualNonStrikerAfterMatchPlayerId, manualNonStrikerAfter, battingTeamName, excludeId = resManBatId)
        val resManBowlId = resolveMatchPlayerId(manualBowlerAfterMatchPlayerId, manualBowlerAfter, bowlingTeamName)

        if (match != null) {
            val preState = buildScoreState(match, existingDeliveries.map { it.toDomain() }, matchPlayers)
            val preInnings = if (inningsNumber == 2 && preState.innings2 != null) preState.innings2 else preState.innings1
            val resolvedBowlerName = resBowlId?.let { byId[it]?.displayName } ?: bowlerName
            val bowlerLimitError = CricketScoringEngine.validateBowlerCanBowl(
                innings = preInnings,
                rules = preState.setup.rules,
                bowlerName = resolvedBowlerName,
                bowlerMatchPlayerId = resBowlId,
            )
            if (bowlerLimitError != null) {
                throw IllegalStateException(bowlerLimitError)
            }
        }

        val entity = DeliveryEntity(
            id = deliveryId,
            matchId = matchId,
            inningsNumber = inningsNumber,
            sequence = nextSeq,
            batterName = resBatId?.let { byId[it]?.displayName } ?: batterName,
            nonStrikerName = resNonId?.let { byId[it]?.displayName } ?: nonStrikerName,
            bowlerName = resBowlId?.let { byId[it]?.displayName } ?: bowlerName,
            runsOffBat = runsOffBat,
            extraType = extraType.name,
            extraRuns = extraRuns,
            wicketKind = wicketKind?.name,
            dismissedBatterName = resDisId?.let { byId[it]?.displayName } ?: dismissedBatterName,
            fielderName = resFldId?.let { byId[it]?.displayName } ?: fielderName,
            manualStrikerAfter = resManBatId?.let { byId[it]?.displayName } ?: manualStrikerAfter,
            manualNonStrikerAfter = resManNonId?.let { byId[it]?.displayName } ?: manualNonStrikerAfter,
            manualBowlerAfter = resManBowlId?.let { byId[it]?.displayName } ?: manualBowlerAfter,
            commentaryOverride = null,
            undone = false,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            batterMatchPlayerId = resBatId,
            nonStrikerMatchPlayerId = resNonId,
            bowlerMatchPlayerId = resBowlId,
            dismissedMatchPlayerId = resDisId,
            fielderMatchPlayerId = resFldId,
            manualStrikerAfterMatchPlayerId = resManBatId,
            manualNonStrikerAfterMatchPlayerId = resManNonId,
            manualBowlerAfterMatchPlayerId = resManBowlId,
        )
        deliveryDao.upsertDelivery(entity)

        if (match != null) {
            val allDeliveries = (existingDeliveries + entity).map { it.toDomain() }
            val state = buildScoreState(match, allDeliveries, matchPlayers)
            val updatedMatch = match.copy(
                status = state.status.name,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
            matchDao.upsertMatch(updatedMatch)
            if (state.status == MatchStatus.COMPLETED && !match.tournamentId.isNullOrBlank()) {
                syncCompletedMatchIntoTournament(match.tournamentId, match.id, state)
            }
            if (match.status != MatchStatus.COMPLETED.name && state.status == MatchStatus.COMPLETED) {
                runCatching {
                    notificationDispatcher.onMatchCompleted(updatedMatch, state, matchPlayers)
                }
            }
        }
        enqueueSync("MATCH", matchId)
        enqueueSync("DELIVERY", deliveryId, parentId = matchId)
    }

    suspend fun undoLastDelivery(matchId: String): Boolean {
        val match = matchDao.getMatchById(matchId) ?: return false
        checkMatchPermission(match, currentUid()).getOrThrow()
        checkActiveSessionLock(match).getOrThrow()
        val active = deliveryDao.getDeliveriesForMatch(matchId).filter { !it.undone }
        val last = active.maxByOrNull { it.sequence } ?: return false
        deliveryDao.markUndone(last.id, LocalSyncState.PENDING_SYNC.name)
        if (true) {
            val remaining = deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }
            val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)
            val recomputed = buildScoreState(match.copy(status = MatchStatus.LIVE.name), remaining, matchPlayers)
            val updatedMatch = match.copy(
                status = recomputed.status.name,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
            matchDao.upsertMatch(updatedMatch)
            if (!match.tournamentId.isNullOrBlank() && recomputed.status != MatchStatus.COMPLETED) {
                revertCompletedMatchInTournament(match.tournamentId, match.id)
            }
        }
        enqueueSync("DELIVERY", last.id, parentId = matchId)
        enqueueSync("MATCH", matchId)
        return true
    }

    suspend fun updateMatchParticipants(
        matchId: String,
        inningsNumber: Int,
        striker: String? = null,
        nonStriker: String? = null,
        bowler: String? = null,
        addPlayerToTeam: String? = null,
        newPlayerName: String? = null,
        strikerMatchPlayerId: String? = null,
        nonStrikerMatchPlayerId: String? = null,
        bowlerMatchPlayerId: String? = null,
    ) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson)
        var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson)
        var addedMp: MatchPlayerEntity? = null
        val now = System.currentTimeMillis()
        val actorUid = currentUid()

        if (!addPlayerToTeam.isNullOrBlank() && !newPlayerName.isNullOrBlank()) {
            val clean = newPlayerName.trim().replace(Regex("\\s+"), " ")
            if (addPlayerToTeam == match.teamAName && clean !in teamASquad) teamASquad = teamASquad + clean
            if (addPlayerToTeam == match.teamBName && clean !in teamBSquad) teamBSquad = teamBSquad + clean

            val existingMps = matchPlayerDao.getPlayersForMatchAndTeam(matchId, addPlayerToTeam)
            // Ad-hoc match additions remain match-only TEMPORARY participants; do not alter registered TeamEntity roster.
            addedMp = MatchPlayerEntity(
                id = UUID.randomUUID().toString(),
                matchId = matchId,
                teamId = null,
                teamName = addPlayerToTeam,
                teamPlayerId = null,
                permanentPlayerId = null,
                displayName = clean,
                squadIndex = existingMps.size,
                originType = PlayerOriginType.TEMPORARY.name,
                nameUpdatedAtMillis = now,
                lastUpdatedByUid = actorUid,
            )
            matchPlayerDao.upsertMatchPlayer(addedMp)
        }

        val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)
        val byId = matchPlayers.associateBy { it.id }
        val firstBatting = match.battingFirstTeam.ifBlank { match.teamAName }
        val battingTeam = if (inningsNumber == 1) firstBatting else if (firstBatting == match.teamAName) match.teamBName else match.teamAName
        val bowlingTeam = if (battingTeam == match.teamAName) match.teamBName else match.teamAName

        fun resolveMpId(explicitId: String?, name: String?, preferredTeam: String, excludeId: String? = null): String? {
            if (!explicitId.isNullOrBlank() && byId.containsKey(explicitId)) return explicitId
            if (name.isNullOrBlank()) return null
            if (addedMp != null && addedMp.teamName == preferredTeam && addedMp.displayName.equals(name, ignoreCase = true)) {
                return addedMp.id
            }
            return matchPlayers.firstOrNull {
                it.id != excludeId && it.teamName == preferredTeam && it.displayName.equals(name, ignoreCase = true)
            }?.id ?: matchPlayers.firstOrNull {
                it.teamName == preferredTeam && it.displayName.equals(name, ignoreCase = true)
            }?.id
        }

        val resolvedStrikerId = resolveMpId(strikerMatchPlayerId, striker, battingTeam)
        val resolvedNonStrikerId = resolveMpId(nonStrikerMatchPlayerId, nonStriker, battingTeam, excludeId = resolvedStrikerId)
        val resolvedBowlerId = resolveMpId(bowlerMatchPlayerId, bowler, bowlingTeam)

        val finalStrikerName = resolvedStrikerId?.let { byId[it]?.displayName } ?: striker
        val finalNonStrikerName = resolvedNonStrikerId?.let { byId[it]?.displayName } ?: nonStriker
        val finalBowlerName = resolvedBowlerId?.let { byId[it]?.displayName } ?: bowler

        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        if (!finalBowlerName.isNullOrBlank() || !resolvedBowlerId.isNullOrBlank()) {
            val currentState = buildScoreState(match, deliveries.map { it.toDomain() }, matchPlayers)
            val targetInnings = if (inningsNumber == 2 && currentState.innings2 != null) currentState.innings2 else currentState.innings1
            val bowlerLimitError = CricketScoringEngine.validateBowlerCanBowl(
                innings = targetInnings,
                rules = currentState.setup.rules,
                bowlerName = finalBowlerName.orEmpty(),
                bowlerMatchPlayerId = resolvedBowlerId,
            )
            if (bowlerLimitError != null) {
                throw IllegalStateException(bowlerLimitError)
            }
        }
        val activeInInn = deliveries.filter { !it.undone && it.inningsNumber == inningsNumber }.maxByOrNull { it.sequence }

        if (activeInInn != null) {
            val updated = activeInInn.copy(
                manualStrikerAfter = finalStrikerName ?: activeInInn.manualStrikerAfter,
                manualNonStrikerAfter = finalNonStrikerName ?: activeInInn.manualNonStrikerAfter,
                manualBowlerAfter = finalBowlerName ?: activeInInn.manualBowlerAfter,
                manualStrikerAfterMatchPlayerId = resolvedStrikerId ?: activeInInn.manualStrikerAfterMatchPlayerId,
                manualNonStrikerAfterMatchPlayerId = resolvedNonStrikerId ?: activeInInn.manualNonStrikerAfterMatchPlayerId,
                manualBowlerAfterMatchPlayerId = resolvedBowlerId ?: activeInInn.manualBowlerAfterMatchPlayerId,
                syncState = LocalSyncState.PENDING_SYNC.name,
            )
            deliveryDao.upsertDelivery(updated)
            enqueueSync("DELIVERY", updated.id, parentId = matchId)
        }

        val updatedMatch = if (inningsNumber == 1 && activeInInn == null) {
            match.copy(
                initialStrikerInnings1 = finalStrikerName ?: match.initialStrikerInnings1,
                initialNonStrikerInnings1 = finalNonStrikerName ?: match.initialNonStrikerInnings1,
                initialBowlerInnings1 = finalBowlerName ?: match.initialBowlerInnings1,
                initialStrikerInnings1MatchPlayerId = resolvedStrikerId ?: match.initialStrikerInnings1MatchPlayerId,
                initialNonStrikerInnings1MatchPlayerId = resolvedNonStrikerId ?: match.initialNonStrikerInnings1MatchPlayerId,
                initialBowlerInnings1MatchPlayerId = resolvedBowlerId ?: match.initialBowlerInnings1MatchPlayerId,
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        } else if (inningsNumber == 2 && activeInInn == null) {
            match.copy(
                status = MatchStatus.LIVE.name,
                initialStrikerInnings2 = finalStrikerName ?: match.initialStrikerInnings2,
                initialNonStrikerInnings2 = finalNonStrikerName ?: match.initialNonStrikerInnings2,
                initialBowlerInnings2 = finalBowlerName ?: match.initialBowlerInnings2,
                initialStrikerInnings2MatchPlayerId = resolvedStrikerId ?: match.initialStrikerInnings2MatchPlayerId,
                initialNonStrikerInnings2MatchPlayerId = resolvedNonStrikerId ?: match.initialNonStrikerInnings2MatchPlayerId,
                initialBowlerInnings2MatchPlayerId = resolvedBowlerId ?: match.initialBowlerInnings2MatchPlayerId,
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        } else {
            match.copy(
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        }
        matchDao.upsertMatch(updatedMatch)
        enqueueSync("MATCH", matchId)
    }

    suspend fun swapStrike(matchId: String) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)
        val scoreState = buildScoreState(
            entity = match,
            deliveries = deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() },
            matchPlayers = matchPlayers,
        )
        val inn = scoreState.activeInnings
        if (inn.strikerName.isBlank() || inn.nonStrikerName.isBlank()) return
        updateMatchParticipants(
            matchId = matchId,
            inningsNumber = inn.inningsNumber,
            striker = inn.nonStrikerName,
            nonStriker = inn.strikerName,
            strikerMatchPlayerId = inn.nonStrikerMatchPlayerId,
            nonStrikerMatchPlayerId = inn.strikerMatchPlayerId,
        )
    }

    suspend fun updatePlayerName(
        target: PlayerEditTarget,
        newName: String,
        actorUid: String? = currentUid(),
    ): Result<PlayerIdentityUpdateReport> {
        val cleanNew = validateDisplayName(newName).getOrElse { return Result.failure(it) }
        val syncItems = mutableListOf<Triple<String, String, String?>>()
        val result: Result<PlayerIdentityUpdateReport> = try {
            localDb.withTransaction {
                updatePlayerNameInTransaction(target, cleanNew, actorUid, syncItems)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (result.isSuccess) {
            syncItems.distinctBy { "${it.first}_${it.second}" }.forEach { (type, id, parent) ->
                enqueueSync(type, id, parent)
            }
        }
        return result
    }

    private suspend fun updatePlayerNameInTransaction(
        target: PlayerEditTarget,
        cleanNew: String,
        actorUid: String?,
        syncItems: MutableList<Triple<String, String, String?>>,
    ): Result<PlayerIdentityUpdateReport> {
        val now = System.currentTimeMillis()
        val allTeams = teamDao.getAllTeamsOnce()
        val allMatches = matchDao.getAllMatches()
        val allTournaments = tournamentDao.getAllTournamentsOnce()
        val allMps = matchPlayerDao.getAllMatchPlayers()

        var rootPermanentId: String? = null
        var rootTeamId: String? = null
        var rootTeamPlayerId: String? = null
        var scopeTournamentId: String? = null
        var scopeTournamentRegId: String? = null
        var scopeTournamentPlayerId: String? = null
        var scopeMatchId: String? = null
        var scopeMatchPlayerId: String? = null
        var scopeType = "MATCH_PARTICIPANT"
        var scopeTargetEntityId = ""
        var initialOldName = ""

        when (target) {
            is PlayerEditTarget.PermanentProfile -> {
                val profile = playerDao.getPlayerById(target.playerId)
                    ?: return Result.failure(IllegalStateException("Player profile not found."))
                checkProfileRenamePermission(profile, actorUid).getOrElse { return Result.failure(it) }
                rootPermanentId = profile.id
                scopeType = "PERMANENT"
                scopeTargetEntityId = profile.id
                initialOldName = profile.fullName
            }
            is PlayerEditTarget.RegisteredTeamMember -> {
                val team = teamDao.getTeamById(target.teamId)
                    ?: return Result.failure(IllegalStateException("Registered team not found."))
                checkTeamPermission(team, actorUid).getOrElse { return Result.failure(it) }
                val slot = CricHubJson.decodePlayers(team.playersJson).firstOrNull { it.id == target.teamPlayerId }
                    ?: return Result.failure(IllegalStateException("Player slot not found on ${team.name}."))
                slot.permanentPlayerId?.takeIf { it.isNotBlank() }?.let { pid ->
                    playerDao.getPlayerById(pid)?.let { prof ->
                        checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                    }
                    rootPermanentId = pid
                }
                rootTeamId = team.id
                rootTeamPlayerId = slot.id
                scopeType = "TEAM_SLOT"
                scopeTargetEntityId = "${team.id}:${slot.id}"
                initialOldName = slot.name
            }
            is PlayerEditTarget.MatchParticipant -> {
                val match = matchDao.getMatchById(target.matchId)
                    ?: return Result.failure(IllegalStateException("Match not found."))
                checkMatchPermission(match, actorUid).getOrElse { return Result.failure(it) }
                val mp = matchPlayerDao.getMatchPlayerById(target.matchPlayerId)
                    ?: return Result.failure(IllegalStateException("Match participant not found."))
                mp.permanentPlayerId?.takeIf { it.isNotBlank() }?.let { pid ->
                    playerDao.getPlayerById(pid)?.let { prof ->
                        checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                    }
                    rootPermanentId = pid
                }
                if (!mp.teamId.isNullOrBlank()) {
                    val linkedTeam = allTeams.firstOrNull { it.id == mp.teamId }
                    if (linkedTeam != null) {
                        val teamItems = CricHubJson.decodePlayers(linkedTeam.playersJson)
                        val matchedSlot = mp.teamPlayerId?.let { tpid -> teamItems.firstOrNull { it.id == tpid } }
                            ?: mp.permanentPlayerId?.let { pid -> teamItems.firstOrNull { it.permanentPlayerId == pid } }
                            ?: teamItems.singleOrNull { item ->
                                item.name.equals(mp.displayName, ignoreCase = true) &&
                                    allMps.count { other ->
                                        other.matchId == match.id &&
                                            other.teamName == mp.teamName &&
                                            other.displayName.equals(mp.displayName, ignoreCase = true)
                                    } == 1
                            }
                        if (matchedSlot != null) {
                            checkTeamPermission(linkedTeam, actorUid).getOrElse { return Result.failure(it) }
                            rootTeamId = linkedTeam.id
                            rootTeamPlayerId = matchedSlot.id
                            if (rootPermanentId == null && !matchedSlot.permanentPlayerId.isNullOrBlank()) {
                                playerDao.getPlayerById(matchedSlot.permanentPlayerId)?.let { prof ->
                                    checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                                }
                                rootPermanentId = matchedSlot.permanentPlayerId
                            }
                        } else if (!mp.teamPlayerId.isNullOrBlank()) {
                            checkTeamPermission(linkedTeam, actorUid).getOrElse { return Result.failure(it) }
                            rootTeamId = linkedTeam.id
                            rootTeamPlayerId = mp.teamPlayerId
                        }
                    }
                }
                if (!match.tournamentId.isNullOrBlank()) {
                    scopeTournamentId = match.tournamentId
                    val trnOverview = allTournaments.firstOrNull { it.id == match.tournamentId }?.toOverview()
                    val matchingReg = trnOverview?.registrations?.firstOrNull { reg ->
                        (!mp.teamId.isNullOrBlank() && reg.teamId == mp.teamId) ||
                            reg.teamName.equals(mp.teamName, ignoreCase = true)
                    }
                    if (matchingReg != null) {
                        scopeTournamentRegId = matchingReg.id
                        val regSquad = matchingReg.resolvedSquadPlayers()
                        val matchedOpt = mp.teamPlayerId?.let { tpid -> regSquad.firstOrNull { it.id == tpid } }
                            ?: mp.permanentPlayerId?.let { pid -> regSquad.firstOrNull { it.permanentPlayerId == pid } }
                            ?: regSquad.singleOrNull { opt ->
                                opt.name.equals(mp.displayName, ignoreCase = true) &&
                                    allMps.count { other ->
                                        other.matchId == match.id &&
                                            other.teamName == mp.teamName &&
                                            other.displayName.equals(mp.displayName, ignoreCase = true)
                                    } == 1
                            }
                        scopeTournamentPlayerId = matchedOpt?.id ?: mp.teamPlayerId
                        if (rootPermanentId == null && !matchedOpt?.permanentPlayerId.isNullOrBlank()) {
                            val pid = matchedOpt!!.permanentPlayerId!!
                            playerDao.getPlayerById(pid)?.let { prof ->
                                checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                            }
                            rootPermanentId = pid
                        }
                        if (rootTeamId == null && !matchingReg.teamId.isNullOrBlank()) {
                            val regTeam = allTeams.firstOrNull { it.id == matchingReg.teamId }
                            if (regTeam != null) {
                                val regTeamItems = CricHubJson.decodePlayers(regTeam.playersJson)
                                val matchedTeamSlot = (matchedOpt?.id ?: mp.teamPlayerId)?.let { tid ->
                                    regTeamItems.firstOrNull { it.id == tid }
                                } ?: (rootPermanentId ?: mp.permanentPlayerId)?.let { pid ->
                                    regTeamItems.firstOrNull { it.permanentPlayerId == pid }
                                } ?: regTeamItems.singleOrNull { item ->
                                    item.name.equals(mp.displayName, ignoreCase = true)
                                }
                                if (matchedTeamSlot != null && checkTeamPermission(regTeam, actorUid).isSuccess) {
                                    rootTeamId = regTeam.id
                                    rootTeamPlayerId = matchedTeamSlot.id
                                }
                            }
                        }
                    } else {
                        scopeTournamentPlayerId = mp.teamPlayerId
                    }
                }
                scopeMatchId = match.id
                scopeMatchPlayerId = mp.id
                scopeType = "MATCH_PARTICIPANT"
                scopeTargetEntityId = mp.id
                initialOldName = mp.displayName
            }
            is PlayerEditTarget.TournamentSquadMember -> {
                val tournament = tournamentDao.getTournamentById(target.tournamentId)
                    ?: return Result.failure(IllegalStateException("Tournament not found."))
                checkTournamentPermission(tournament, actorUid).getOrElse { return Result.failure(it) }
                val overview = tournament.toOverview()
                val reg = overview.registrations.firstOrNull { it.id == target.regId }
                    ?: return Result.failure(IllegalStateException("Tournament team registration not found."))
                val resolvedSquad = reg.resolvedSquadPlayers()
                val opt = resolvedSquad.firstOrNull { it.id == target.teamPlayerId }
                    ?: return Result.failure(IllegalStateException("Squad player not found."))
                opt.permanentPlayerId?.takeIf { it.isNotBlank() }?.let { pid ->
                    playerDao.getPlayerById(pid)?.let { prof ->
                        checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                    }
                    rootPermanentId = pid
                }
                val regTeam = reg.teamId?.takeIf { it.isNotBlank() }?.let { tid -> allTeams.firstOrNull { it.id == tid } }
                if (regTeam != null) {
                    val regTeamItems = CricHubJson.decodePlayers(regTeam.playersJson)
                    val matchedItem = regTeamItems.firstOrNull { it.id == opt.id }
                        ?: opt.permanentPlayerId?.let { pid -> regTeamItems.firstOrNull { it.permanentPlayerId == pid } }
                        ?: regTeamItems.singleOrNull { item ->
                            item.name.equals(opt.name, ignoreCase = true) &&
                                resolvedSquad.count { it.name.equals(opt.name, ignoreCase = true) } == 1
                        }
                    if (matchedItem != null) {
                        checkTeamPermission(regTeam, actorUid).getOrElse { return Result.failure(it) }
                        rootTeamId = regTeam.id
                        rootTeamPlayerId = matchedItem.id
                        if (rootPermanentId == null && !matchedItem.permanentPlayerId.isNullOrBlank()) {
                            playerDao.getPlayerById(matchedItem.permanentPlayerId)?.let { prof ->
                                checkProfileRenamePermission(prof, actorUid).getOrElse { return Result.failure(it) }
                            }
                            rootPermanentId = matchedItem.permanentPlayerId
                        }
                    }
                }
                scopeTournamentId = tournament.id
                scopeTournamentRegId = reg.id
                scopeTournamentPlayerId = opt.id
                scopeType = "TOURNAMENT_SLOT"
                scopeTargetEntityId = "${tournament.id}:${reg.id}:${opt.id}"
                initialOldName = opt.name
            }
        }

        val targetPermanentIds = if (rootPermanentId != null) {
            val aliases = playerAliasDao.getAliasesForCanonical(rootPermanentId).map { it.oldPlayerId }
            (listOf(rootPermanentId) + aliases).toSet()
        } else emptySet()

        val targetTeamSlots = mutableSetOf<Pair<String, String>>()
        if (rootTeamId != null && rootTeamPlayerId != null) {
            targetTeamSlots += rootTeamId to rootTeamPlayerId
        }

        // Collect all registered team slots referencing the same permanentPlayerId
        if (targetPermanentIds.isNotEmpty()) {
            allTeams.forEach { t ->
                val items = CricHubJson.decodePlayers(t.playersJson)
                items.filter { it.permanentPlayerId != null && it.permanentPlayerId in targetPermanentIds }
                    .forEach { targetTeamSlots += t.id to it.id }
            }
        }

        // 1. Update PlayerProfileEntity if linked to a permanent profile
        if (rootPermanentId != null) {
            val canonical = playerDao.getPlayerById(rootPermanentId)
            if (canonical != null) {
                checkProfileRenamePermission(canonical, actorUid).getOrElse { return Result.failure(it) }
                if (canonical.fullName != cleanNew) {
                    playerDao.upsertPlayer(
                        canonical.copy(
                            fullName = cleanNew,
                            syncState = LocalSyncState.PENDING_SYNC.name,
                            updatedAtMillis = now,
                        )
                    )
                    syncItems += Triple("PLAYER", canonical.id, null)
                }
            }
        }

        // 2. Update linked Registered Teams
        var updatedTeamsCount = 0
        val renamedOldNamesByTeam = mutableMapOf<String, String>()
        val knownSlotIdsByTeam = allTeams.associate { t ->
            t.id to CricHubJson.decodePlayers(t.playersJson).map { it.id }.toSet()
        }
        allTeams.forEach { team ->
            val items = CricHubJson.decodePlayers(team.playersJson)
            var changed = false
            var teamOldName: String? = null
            val updatedItems = items.map { item ->
                val matchesSlot = (team.id to item.id) in targetTeamSlots ||
                    (item.permanentPlayerId != null && item.permanentPlayerId in targetPermanentIds)
                if (matchesSlot) {
                    teamOldName = item.name
                    if (item.name != cleanNew) {
                        changed = true
                        item.copy(name = cleanNew)
                    } else item
                } else item
            }
            if (changed) {
                checkTeamPermission(team, actorUid).getOrElse { return Result.failure(it) }
                val oldCaptainWasRenamed = !teamOldName.isNullOrBlank() &&
                    team.captainName.equals(teamOldName, ignoreCase = true) &&
                    items.count { it.name.equals(teamOldName, ignoreCase = true) } <= 1
                teamDao.upsertTeam(
                    team.copy(
                        captainName = if (oldCaptainWasRenamed) cleanNew else team.captainName,
                        playersJson = CricHubJson.encodePlayers(updatedItems),
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = now,
                    )
                )
                updatedTeamsCount += 1
                if (teamOldName != null) renamedOldNamesByTeam[team.id] = teamOldName!!
                syncItems += Triple("TEAM", team.id, null)
            }
        }

        // Pre-scan linked tournament registration slots so matches referencing tournament slot IDs also sync
        val affectedTeamIds = targetTeamSlots.map { it.first }.toSet()
        val matchedTournamentSlots = mutableSetOf<Pair<String, String>>() // tournamentId to opt.id
        val matchedTournamentRegTeamNames = mutableSetOf<Pair<String, String>>() // tournamentId to reg.teamName
        if (scopeTournamentId != null && scopeTournamentPlayerId != null) {
            matchedTournamentSlots += scopeTournamentId to scopeTournamentPlayerId
        }
        allTournaments.forEach { tournament ->
            val overview = tournament.toOverview()
            overview.registrations.forEach { reg ->
                val resolvedSquad = reg.resolvedSquadPlayers()
                resolvedSquad.forEach { opt ->
                    val matchesPerm = opt.permanentPlayerId != null && opt.permanentPlayerId in targetPermanentIds
                    val matchesTeamSlot = reg.teamId != null && (reg.teamId to opt.id) in targetTeamSlots
                    val matchesExplicitTournamentSlot = tournament.id == scopeTournamentId &&
                        (scopeTournamentRegId == null || reg.id == scopeTournamentRegId) &&
                        opt.id == scopeTournamentPlayerId
                    val teamOldName = reg.teamId?.let { renamedOldNamesByTeam[it] }
                    val matchesUnlinkedTeamSlotByName = teamOldName != null &&
                        opt.id !in knownSlotIdsByTeam[reg.teamId].orEmpty() &&
                        opt.name == teamOldName &&
                        resolvedSquad.count { it.name == teamOldName } == 1
                    if (matchesPerm || matchesTeamSlot || matchesExplicitTournamentSlot || matchesUnlinkedTeamSlotByName) {
                        matchedTournamentSlots += tournament.id to opt.id
                        matchedTournamentRegTeamNames += tournament.id to reg.teamName
                    }
                }
            }
        }

        // 3. Determine all MatchPlayerEntity rows in scope across matches (strictly by identity + unlinked legacy fallback!)
        val allMatchesById = allMatches.associateBy { it.id }
        val legacyTeamMatchPlayers = if (rootTeamId != null && rootTeamPlayerId != null && initialOldName.isNotBlank()) {
            val knownIdsForRootTeam = knownSlotIdsByTeam[rootTeamId].orEmpty()
            allMps.filter { mp ->
                mp.teamId == rootTeamId &&
                    mp.permanentPlayerId == null &&
                    (mp.teamPlayerId == null || mp.teamPlayerId !in knownIdsForRootTeam) &&
                    mp.displayName == initialOldName &&
                    allMps.count { other -> other.matchId == mp.matchId && other.teamName == mp.teamName && other.displayName == initialOldName } == 1
            }.map { it.id }.toSet()
        } else emptySet()

        val legacyTournamentMatchPlayers = if (matchedTournamentRegTeamNames.isNotEmpty() && initialOldName.isNotBlank()) {
            allMps.filter { mp ->
                val trnId = allMatchesById[mp.matchId]?.tournamentId ?: return@filter false
                val matchesRegTeam = matchedTournamentRegTeamNames.any { (tid, rName) ->
                    tid == trnId && mp.teamName.equals(rName, ignoreCase = true)
                }
                matchesRegTeam &&
                    mp.permanentPlayerId == null &&
                    (mp.teamPlayerId.isNullOrBlank() || (trnId to mp.teamPlayerId) in matchedTournamentSlots) &&
                    mp.displayName == initialOldName &&
                    allMps.count { other -> other.matchId == mp.matchId && other.teamName == mp.teamName && other.displayName == initialOldName } == 1
            }.map { it.id }.toSet()
        } else emptySet()

        val targetMpIds = allMps.filter { mp ->
            val mpTournamentId = allMatchesById[mp.matchId]?.tournamentId
            mp.id == scopeMatchPlayerId ||
                (mp.permanentPlayerId != null && mp.permanentPlayerId in targetPermanentIds) ||
                (!mp.teamId.isNullOrBlank() && !mp.teamPlayerId.isNullOrBlank() && (mp.teamId to mp.teamPlayerId) in targetTeamSlots) ||
                (mpTournamentId != null && !mp.teamPlayerId.isNullOrBlank() && (mpTournamentId to mp.teamPlayerId) in matchedTournamentSlots) ||
                mp.id in legacyTeamMatchPlayers ||
                mp.id in legacyTournamentMatchPlayers
        }.map { it.id }.toSet()

        // 4. Propagate to every affected MatchEntity, MatchPlayerEntity, and DeliveryEntity
        var updatedMatchesCount = 0
        var updatedDeliveriesCount = 0
        val affectedMatches = allMps.filter { it.id in targetMpIds }.groupBy { it.matchId }

        for ((matchId, targetMpsInMatch) in affectedMatches) {
            val match = allMatchesById[matchId] ?: continue
            val mpsInMatch = allMps.filter { it.matchId == matchId }

            // Enforce ownership on linked matches when called directly (allow organizer/team-linked cascade for matches owned by actor or unowned)
            if (matchId == scopeMatchId) {
                checkMatchPermission(match, actorUid).getOrElse { return Result.failure(it) }
            }

            var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson).toMutableList()
            var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson).toMutableList()

            targetMpsInMatch.forEach { mp ->
                matchPlayerDao.renameMatchPlayerById(mp.id, cleanNew, now, actorUid)
                if (mp.teamName.equals(match.teamAName, ignoreCase = true)) {
                    if (mp.squadIndex in teamASquad.indices && (teamASquad[mp.squadIndex] == mp.displayName || teamASquad.count { it == mp.displayName } != 1)) {
                        teamASquad[mp.squadIndex] = cleanNew
                    } else if (teamASquad.count { it == mp.displayName } == 1) {
                        val idx = teamASquad.indexOf(mp.displayName)
                        if (idx >= 0) teamASquad[idx] = cleanNew
                    }
                } else if (mp.teamName.equals(match.teamBName, ignoreCase = true)) {
                    if (mp.squadIndex in teamBSquad.indices && (teamBSquad[mp.squadIndex] == mp.displayName || teamBSquad.count { it == mp.displayName } != 1)) {
                        teamBSquad[mp.squadIndex] = cleanNew
                    } else if (teamBSquad.count { it == mp.displayName } == 1) {
                        val idx = teamBSquad.indexOf(mp.displayName)
                        if (idx >= 0) teamBSquad[idx] = cleanNew
                    }
                }
            }

            val firstBatting = match.battingFirstTeam.ifBlank { match.teamAName }
            val secondBatting = if (firstBatting == match.teamAName) match.teamBName else match.teamAName
            val targetMpIdsInMatch = targetMpsInMatch.map { it.id }.toSet()

            fun isAmbiguousInTeam(name: String, teamName: String): Boolean =
                mpsInMatch.count { it.teamName == teamName && it.displayName == name } > 1

            fun resolveUpdatedInitial(
                currentId: String?,
                currentName: String,
                teamName: String,
            ): Pair<String?, String> {
                if (!currentId.isNullOrBlank()) {
                    return if (currentId in targetMpIdsInMatch) currentId to cleanNew else currentId to currentName
                }
                val matchedMp = targetMpsInMatch.firstOrNull {
                    it.teamName == teamName && it.displayName == currentName && !isAmbiguousInTeam(currentName, teamName)
                }
                return if (matchedMp != null) matchedMp.id to cleanNew else null to currentName
            }

            val (initBat1Id, initBat1) = resolveUpdatedInitial(match.initialStrikerInnings1MatchPlayerId, match.initialStrikerInnings1, firstBatting)
            val (initNon1Id, initNon1) = resolveUpdatedInitial(match.initialNonStrikerInnings1MatchPlayerId, match.initialNonStrikerInnings1, firstBatting)
            val (initBowl1Id, initBowl1) = resolveUpdatedInitial(match.initialBowlerInnings1MatchPlayerId, match.initialBowlerInnings1, secondBatting)
            val (initBat2Id, initBat2) = resolveUpdatedInitial(match.initialStrikerInnings2MatchPlayerId, match.initialStrikerInnings2, secondBatting)
            val (initNon2Id, initNon2) = resolveUpdatedInitial(match.initialNonStrikerInnings2MatchPlayerId, match.initialNonStrikerInnings2, secondBatting)
            val (initBowl2Id, initBowl2) = resolveUpdatedInitial(match.initialBowlerInnings2MatchPlayerId, match.initialBowlerInnings2, firstBatting)

            var nextPomId = match.playerOfMatchMatchPlayerId
            var nextPomPermId = match.playerOfMatchPermanentPlayerId
            var nextPomOverride = match.playerOfMatchOverride
            if (nextPomId != null && nextPomId in targetMpIdsInMatch) {
                nextPomOverride = cleanNew
            } else if (nextPomPermId != null && nextPomPermId in targetPermanentIds) {
                nextPomOverride = cleanNew
            } else if (nextPomId == null && !nextPomOverride.isNullOrBlank()) {
                val unambiguous = targetMpsInMatch.singleOrNull { mp ->
                    mp.displayName == nextPomOverride && mpsInMatch.count { it.displayName == mp.displayName } == 1
                }
                if (unambiguous != null) {
                    nextPomId = unambiguous.id
                    nextPomPermId = nextPomPermId ?: unambiguous.permanentPlayerId
                    nextPomOverride = cleanNew
                }
            }

            val updatedMatch = match.copy(
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                initialStrikerInnings1 = initBat1,
                initialNonStrikerInnings1 = initNon1,
                initialBowlerInnings1 = initBowl1,
                initialStrikerInnings2 = initBat2,
                initialNonStrikerInnings2 = initNon2,
                initialBowlerInnings2 = initBowl2,
                initialStrikerInnings1MatchPlayerId = initBat1Id,
                initialNonStrikerInnings1MatchPlayerId = initNon1Id,
                initialBowlerInnings1MatchPlayerId = initBowl1Id,
                initialStrikerInnings2MatchPlayerId = initBat2Id,
                initialNonStrikerInnings2MatchPlayerId = initNon2Id,
                initialBowlerInnings2MatchPlayerId = initBowl2Id,
                playerOfMatchOverride = nextPomOverride,
                playerOfMatchMatchPlayerId = nextPomId,
                playerOfMatchPermanentPlayerId = nextPomPermId,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
            matchDao.upsertMatch(updatedMatch)
            updatedMatchesCount += 1
            syncItems += Triple("MATCH", match.id, null)

            // Update DeliveryEntity rows belonging to these exact MatchPlayer IDs
            val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
            val updatedDeliveries = deliveries.mapNotNull { d ->
                val batTeam = if (d.inningsNumber == 1) firstBatting else secondBatting
                val bowlTeam = if (batTeam == match.teamAName) match.teamBName else match.teamAName
                var changed = false

                fun resolveField(
                    explicitId: String?,
                    currentName: String?,
                    expectedTeam: String?,
                ): Pair<String?, String?> {
                    if (!explicitId.isNullOrBlank()) {
                        return if (explicitId in targetMpIdsInMatch) {
                            if (currentName != cleanNew) changed = true
                            explicitId to cleanNew
                        } else {
                            explicitId to currentName
                        }
                    }
                    if (!currentName.isNullOrBlank()) {
                        val matchingTarget = targetMpsInMatch.firstOrNull { mp ->
                            (expectedTeam == null || mp.teamName == expectedTeam) &&
                                mp.displayName == currentName &&
                                mpsInMatch.count {
                                    (expectedTeam == null || it.teamName == expectedTeam) && it.displayName == currentName
                                } == 1
                        }
                        if (matchingTarget != null) {
                            changed = true
                            return matchingTarget.id to cleanNew
                        }
                    }
                    return null to currentName
                }

                val (batId, batName) = resolveField(d.batterMatchPlayerId, d.batterName, batTeam)
                val (nonId, nonName) = resolveField(d.nonStrikerMatchPlayerId, d.nonStrikerName, batTeam)
                val (bowlId, bowlName) = resolveField(d.bowlerMatchPlayerId, d.bowlerName, bowlTeam)
                val (disId, disName) = resolveField(d.dismissedMatchPlayerId, d.dismissedBatterName, batTeam)
                val (fldId, fldName) = resolveField(d.fielderMatchPlayerId, d.fielderName, bowlTeam)
                val (manBatId, manBatName) = resolveField(d.manualStrikerAfterMatchPlayerId, d.manualStrikerAfter, batTeam)
                val (manNonId, manNonName) = resolveField(d.manualNonStrikerAfterMatchPlayerId, d.manualNonStrikerAfter, batTeam)
                val (manBowlId, manBowlName) = resolveField(d.manualBowlerAfterMatchPlayerId, d.manualBowlerAfter, bowlTeam)

                if (changed) {
                    d.copy(
                        batterName = batName ?: d.batterName,
                        nonStrikerName = nonName ?: d.nonStrikerName,
                        bowlerName = bowlName ?: d.bowlerName,
                        dismissedBatterName = disName,
                        fielderName = fldName,
                        manualStrikerAfter = manBatName,
                        manualNonStrikerAfter = manNonName,
                        manualBowlerAfter = manBowlName,
                        batterMatchPlayerId = batId,
                        nonStrikerMatchPlayerId = nonId,
                        bowlerMatchPlayerId = bowlId,
                        dismissedMatchPlayerId = disId,
                        fielderMatchPlayerId = fldId,
                        manualStrikerAfterMatchPlayerId = manBatId,
                        manualNonStrikerAfterMatchPlayerId = manNonId,
                        manualBowlerAfterMatchPlayerId = manBowlId,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                    )
                } else null
            }

            if (updatedDeliveries.isNotEmpty()) {
                deliveryDao.upsertDeliveries(updatedDeliveries)
                updatedDeliveriesCount += updatedDeliveries.size
                updatedDeliveries.forEach { syncItems += Triple("DELIVERY", it.id, match.id) }
            }
        }

        // 5. Propagate to linked TournamentEntity registrations and awards
        var updatedTournamentsCount = 0
        val affectedAwardPlayerKeys = buildSet {
            addAll(targetPermanentIds)
            targetTeamSlots.forEach { add(it.second) }
            addAll(targetMpIds)
            scopeTournamentPlayerId?.let { add(it) }
            matchedTournamentSlots.forEach { add(it.second) }
        }

        for (tournament in allTournaments) {
            val overview = tournament.toOverview()
            var trnChanged = false
            val renamedOldNamesInTournament = mutableListOf<String>()
            val allOldNamesInTournament = overview.registrations
                .flatMap { it.resolvedSquadPlayers() }
                .map { it.name.trim() }
            val updatedRegs = overview.registrations.map { reg ->
                val resolvedSquad = reg.resolvedSquadPlayers()
                var regChanged = false
                var captainShouldRename = false
                val updatedSquad = resolvedSquad.map { opt ->
                    val matched = (tournament.id to opt.id) in matchedTournamentSlots &&
                        (tournament.id != scopeTournamentId || scopeTournamentRegId == null || reg.id == scopeTournamentRegId)
                    if (matched) {
                        renamedOldNamesInTournament += opt.name.trim()
                        if (reg.captainPlayerId == opt.id ||
                            (reg.captainPermanentPlayerId != null && reg.captainPermanentPlayerId in targetPermanentIds) ||
                            (reg.captainPlayerId == null && reg.captainName.equals(opt.name, ignoreCase = true) && resolvedSquad.count { it.name.equals(opt.name, ignoreCase = true) } == 1)
                        ) {
                            captainShouldRename = true
                        }
                        if (opt.name != cleanNew) {
                            regChanged = true
                            opt.copy(name = cleanNew)
                        } else opt
                    } else opt
                }
                if (regChanged || captainShouldRename || reg.squadPlayers.isEmpty() && regChanged) {
                    trnChanged = true
                    reg.copy(
                        captainName = if (captainShouldRename) cleanNew else reg.captainName,
                        squadPlayers = updatedSquad,
                        squadNames = updatedSquad.map { it.name },
                        updatedAtMillis = now,
                    )
                } else reg
            }

            fun matchesUnambiguousAwardName(awardPlayerId: String?, awardPlayerName: String?): Boolean {
                val cleanAward = awardPlayerName?.trim().orEmpty()
                if (cleanAward.isBlank() || cleanAward == cleanNew) return false
                if (awardPlayerId != null) return awardPlayerId in affectedAwardPlayerKeys
                if (!trnChanged && initialOldName.isBlank()) return false
                val candidateOldNames = if (renamedOldNamesInTournament.isNotEmpty()) {
                    renamedOldNamesInTournament
                } else {
                    listOf(initialOldName)
                }
                return candidateOldNames.any { it.equals(cleanAward, ignoreCase = true) } &&
                    allOldNamesInTournament.count { it.equals(cleanAward, ignoreCase = true) } <= 1
            }

            val oldAwards = overview.config.awards
            var awardsChanged = false
            var nextMvpName = oldAwards.mvpPlayerName
            var nextBatName = oldAwards.bestBatterName
            var nextBowlName = oldAwards.bestBowlerName
            val nextCustomWinners = oldAwards.customWinners.toMutableMap()

            if (matchesUnambiguousAwardName(oldAwards.mvpPlayerId, nextMvpName)) {
                nextMvpName = cleanNew; awardsChanged = true
            }
            if (matchesUnambiguousAwardName(oldAwards.bestBatterPlayerId, nextBatName)) {
                nextBatName = cleanNew; awardsChanged = true
            }
            if (matchesUnambiguousAwardName(oldAwards.bestBowlerPlayerId, nextBowlName)) {
                nextBowlName = cleanNew; awardsChanged = true
            }
            oldAwards.customWinners.forEach { (awardLabel, winnerName) ->
                val winnerPid = oldAwards.customWinnerPlayerIds[awardLabel]
                if (matchesUnambiguousAwardName(winnerPid, winnerName)) {
                    nextCustomWinners[awardLabel] = cleanNew
                    awardsChanged = true
                }
            }

            if (trnChanged || awardsChanged) {
                val updatedAwards = oldAwards.copy(
                    mvpPlayerName = nextMvpName,
                    bestBatterName = nextBatName,
                    bestBowlerName = nextBowlName,
                    customWinners = nextCustomWinners,
                )
                val updatedConfig = overview.config.copy(
                    registrations = updatedRegs,
                    awards = updatedAwards,
                )
                tournamentDao.upsertTournament(
                    tournament.copy(
                        extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = now,
                    )
                )
                updatedTournamentsCount += 1
                syncItems += Triple("TOURNAMENT", tournament.id, null)
            }
        }

        // 6. Persist audit log entry
        playerEditAuditDao.insertAudit(
            PlayerEditAuditEntity(
                id = UUID.randomUUID().toString(),
                actionType = "RENAME",
                scopeType = scopeType,
                targetEntityId = scopeTargetEntityId,
                matchId = scopeMatchId,
                teamId = rootTeamId,
                tournamentId = scopeTournamentId,
                permanentPlayerId = rootPermanentId,
                oldDisplayName = initialOldName,
                newDisplayName = cleanNew,
                actorUid = actorUid,
                timestampMillis = now,
            )
        )

        return Result.success(
            PlayerIdentityUpdateReport(
                newDisplayName = cleanNew,
                permanentPlayerId = rootPermanentId,
                teamId = rootTeamId,
                updatedMatchesCount = updatedMatchesCount,
                updatedDeliveriesCount = updatedDeliveriesCount,
                updatedTournamentsCount = updatedTournamentsCount,
                updatedTeamsCount = updatedTeamsCount,
            )
        )
    }

    suspend fun replaceMatchPlayer(
        matchId: String,
        matchPlayerId: String,
        replacementName: String,
        role: PlayerReplaceRole = PlayerReplaceRole.SQUAD_SLOT,
        replacementTeamPlayerId: String? = null,
        replacementPermanentPlayerId: String? = null,
        inningsNumber: Int? = null,
        actorUid: String? = currentUid(),
    ): Result<MatchPlayerEntity> {
        val cleanName = validateDisplayName(replacementName).getOrElse { return Result.failure(it) }
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(match, actorUid).getOrElse { return Result.failure(it) }

        val allMps = matchPlayerDao.getPlayersForMatch(matchId)
        val oldMp = allMps.firstOrNull { it.id == matchPlayerId }
            ?: return Result.failure(IllegalStateException("Original match player not found."))

        if (!replacementPermanentPlayerId.isNullOrBlank()) {
            val dup = allMps.firstOrNull { it.id != matchPlayerId && it.permanentPlayerId == replacementPermanentPlayerId }
            if (dup != null) {
                return Result.failure(
                    IllegalStateException("${dup.displayName} is already in this match with that CricHub ID.")
                )
            }
        }

        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val activeDeliveries = deliveries.filter { !it.undone }
        val oldHasDeliveries = activeDeliveries.any { d ->
            d.batterMatchPlayerId == oldMp.id ||
                d.nonStrikerMatchPlayerId == oldMp.id ||
                d.bowlerMatchPlayerId == oldMp.id ||
                d.dismissedMatchPlayerId == oldMp.id ||
                d.fielderMatchPlayerId == oldMp.id ||
                (d.batterMatchPlayerId == null && d.batterName == oldMp.displayName) ||
                (d.nonStrikerMatchPlayerId == null && d.nonStrikerName == oldMp.displayName) ||
                (d.bowlerMatchPlayerId == null && d.bowlerName == oldMp.displayName) ||
                (d.dismissedMatchPlayerId == null && d.dismissedBatterName == oldMp.displayName) ||
                (d.fielderMatchPlayerId == null && d.fielderName == oldMp.displayName)
        }

        val now = System.currentTimeMillis()
        val sameTeamMps = allMps.filter { it.teamName == oldMp.teamName }
        val newMpId = UUID.randomUUID().toString()
        val resolvedOrigin = when {
            replacementTeamPlayerId != null || replacementPermanentPlayerId != null -> PlayerOriginType.REGISTERED.name
            isDefaultPlaceholderName(cleanName) -> PlayerOriginType.DEFAULT.name
            else -> PlayerOriginType.TEMPORARY.name
        }

        val newMp = MatchPlayerEntity(
            id = newMpId,
            matchId = matchId,
            teamId = if (replacementTeamPlayerId != null) oldMp.teamId else null,
            teamName = oldMp.teamName,
            teamPlayerId = replacementTeamPlayerId,
            permanentPlayerId = replacementPermanentPlayerId,
            displayName = cleanName,
            playingRole = oldMp.playingRole,
            isCaptain = false,
            isWicketKeeper = false,
            squadIndex = if (!oldHasDeliveries && role == PlayerReplaceRole.SQUAD_SLOT) oldMp.squadIndex else sameTeamMps.size,
            originType = resolvedOrigin,
            nameUpdatedAtMillis = now,
            lastUpdatedByUid = actorUid,
        )

        val syncDeliveries = mutableListOf<String>()

        localDb.withTransaction {
            var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson).toMutableList()
            var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson).toMutableList()

            if (!oldHasDeliveries && role == PlayerReplaceRole.SQUAD_SLOT) {
                // Pre-scoring squad replacement: swap slot ID and name without touching original PlayerProfile or TeamEntity
                matchPlayerDao.deletePlayersForMatch(matchId)
                val updatedMps = allMps.map { if (it.id == oldMp.id) newMp else it }
                matchPlayerDao.upsertMatchPlayers(updatedMps)
                if (oldMp.teamName == match.teamAName && oldMp.squadIndex in teamASquad.indices) {
                    teamASquad[oldMp.squadIndex] = cleanName
                } else if (oldMp.teamName == match.teamBName && oldMp.squadIndex in teamBSquad.indices) {
                    teamBSquad[oldMp.squadIndex] = cleanName
                }
            } else {
                // Live or mid-match replacement: preserve oldMp + all historical deliveries intact, append newMp as substitute
                matchPlayerDao.upsertMatchPlayer(newMp)
                if (oldMp.teamName == match.teamAName && cleanName !in teamASquad) {
                    teamASquad.add(cleanName)
                } else if (oldMp.teamName == match.teamBName && cleanName !in teamBSquad) {
                    teamBSquad.add(cleanName)
                }
            }

            // Update current opener/active slot if replacing an active striker/non-striker/bowler
            val targetInn = inningsNumber ?: if (activeDeliveries.any { it.inningsNumber == 2 }) 2 else 1
            val latestInnDelivery = activeDeliveries.filter { it.inningsNumber == targetInn }.maxByOrNull { it.sequence }
            if (latestInnDelivery != null) {
                val updatedDel = when (role) {
                    PlayerReplaceRole.STRIKER -> latestInnDelivery.copy(
                        manualStrikerAfter = cleanName,
                        manualStrikerAfterMatchPlayerId = newMp.id,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                    )
                    PlayerReplaceRole.NON_STRIKER -> latestInnDelivery.copy(
                        manualNonStrikerAfter = cleanName,
                        manualNonStrikerAfterMatchPlayerId = newMp.id,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                    )
                    PlayerReplaceRole.BOWLER -> latestInnDelivery.copy(
                        manualBowlerAfter = cleanName,
                        manualBowlerAfterMatchPlayerId = newMp.id,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                    )
                    PlayerReplaceRole.SQUAD_SLOT -> {
                        var changed = false
                        var nextManBat = latestInnDelivery.manualStrikerAfter
                        var nextManBatId = latestInnDelivery.manualStrikerAfterMatchPlayerId
                        var nextManNon = latestInnDelivery.manualNonStrikerAfter
                        var nextManNonId = latestInnDelivery.manualNonStrikerAfterMatchPlayerId
                        var nextManBowl = latestInnDelivery.manualBowlerAfter
                        var nextManBowlId = latestInnDelivery.manualBowlerAfterMatchPlayerId
                        if (latestInnDelivery.manualStrikerAfterMatchPlayerId == oldMp.id) {
                            nextManBat = cleanName; nextManBatId = newMp.id; changed = true
                        }
                        if (latestInnDelivery.manualNonStrikerAfterMatchPlayerId == oldMp.id) {
                            nextManNon = cleanName; nextManNonId = newMp.id; changed = true
                        }
                        if (latestInnDelivery.manualBowlerAfterMatchPlayerId == oldMp.id) {
                            nextManBowl = cleanName; nextManBowlId = newMp.id; changed = true
                        }
                        if (changed) {
                            latestInnDelivery.copy(
                                manualStrikerAfter = nextManBat,
                                manualNonStrikerAfter = nextManNon,
                                manualBowlerAfter = nextManBowl,
                                manualStrikerAfterMatchPlayerId = nextManBatId,
                                manualNonStrikerAfterMatchPlayerId = nextManNonId,
                                manualBowlerAfterMatchPlayerId = nextManBowlId,
                                syncState = LocalSyncState.PENDING_SYNC.name,
                            )
                        } else null
                    }
                }
                if (updatedDel != null) {
                    deliveryDao.upsertDelivery(updatedDel)
                    syncDeliveries += updatedDel.id
                }
            }

            var updatedMatch = match.copy(
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
            if (latestInnDelivery == null) {
                val replaceS1 = role == PlayerReplaceRole.STRIKER && targetInn == 1 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialStrikerInnings1MatchPlayerId == oldMp.id)
                val replaceN1 = role == PlayerReplaceRole.NON_STRIKER && targetInn == 1 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialNonStrikerInnings1MatchPlayerId == oldMp.id)
                val replaceB1 = role == PlayerReplaceRole.BOWLER && targetInn == 1 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialBowlerInnings1MatchPlayerId == oldMp.id)
                val replaceS2 = role == PlayerReplaceRole.STRIKER && targetInn == 2 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialStrikerInnings2MatchPlayerId == oldMp.id)
                val replaceN2 = role == PlayerReplaceRole.NON_STRIKER && targetInn == 2 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialNonStrikerInnings2MatchPlayerId == oldMp.id)
                val replaceB2 = role == PlayerReplaceRole.BOWLER && targetInn == 2 ||
                    (role == PlayerReplaceRole.SQUAD_SLOT && updatedMatch.initialBowlerInnings2MatchPlayerId == oldMp.id)

                updatedMatch = updatedMatch.copy(
                    initialStrikerInnings1 = if (replaceS1) cleanName else updatedMatch.initialStrikerInnings1,
                    initialStrikerInnings1MatchPlayerId = if (replaceS1) newMp.id else updatedMatch.initialStrikerInnings1MatchPlayerId,
                    initialNonStrikerInnings1 = if (replaceN1) cleanName else updatedMatch.initialNonStrikerInnings1,
                    initialNonStrikerInnings1MatchPlayerId = if (replaceN1) newMp.id else updatedMatch.initialNonStrikerInnings1MatchPlayerId,
                    initialBowlerInnings1 = if (replaceB1) cleanName else updatedMatch.initialBowlerInnings1,
                    initialBowlerInnings1MatchPlayerId = if (replaceB1) newMp.id else updatedMatch.initialBowlerInnings1MatchPlayerId,
                    initialStrikerInnings2 = if (replaceS2) cleanName else updatedMatch.initialStrikerInnings2,
                    initialStrikerInnings2MatchPlayerId = if (replaceS2) newMp.id else updatedMatch.initialStrikerInnings2MatchPlayerId,
                    initialNonStrikerInnings2 = if (replaceN2) cleanName else updatedMatch.initialNonStrikerInnings2,
                    initialNonStrikerInnings2MatchPlayerId = if (replaceN2) newMp.id else updatedMatch.initialNonStrikerInnings2MatchPlayerId,
                    initialBowlerInnings2 = if (replaceB2) cleanName else updatedMatch.initialBowlerInnings2,
                    initialBowlerInnings2MatchPlayerId = if (replaceB2) newMp.id else updatedMatch.initialBowlerInnings2MatchPlayerId,
                )
            }
            matchDao.upsertMatch(updatedMatch)

            playerEditAuditDao.insertAudit(
                PlayerEditAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = "REPLACE",
                    scopeType = "MATCH_PARTICIPANT",
                    targetEntityId = newMp.id,
                    matchId = matchId,
                    teamId = newMp.teamId,
                    tournamentId = match.tournamentId,
                    permanentPlayerId = newMp.permanentPlayerId,
                    oldDisplayName = oldMp.displayName,
                    newDisplayName = cleanName,
                    actorUid = actorUid,
                    timestampMillis = now,
                    notes = "Replaced ${oldMp.id} (${role.name}); preserved historical stats",
                )
            )
        }

        enqueueSync("MATCH", matchId)
        syncDeliveries.forEach { enqueueSync("DELIVERY", it, parentId = matchId) }
        return Result.success(newMp)
    }

    suspend fun renameTeamPlayer(
        teamId: String,
        teamPlayerId: String,
        newName: String,
        actorUid: String? = currentUid(),
    ): Result<PlayerIdentityUpdateReport> = updatePlayerName(
        target = PlayerEditTarget.RegisteredTeamMember(teamId = teamId, teamPlayerId = teamPlayerId),
        newName = newName,
        actorUid = actorUid,
    )

    suspend fun renamePlayer(
        matchId: String,
        oldName: String,
        newName: String,
    ) {
        val matchForAuth = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(matchForAuth, currentUid()).getOrThrow()
        val cleanOld = oldName.trim()
        val cleanNew = newName.trim()
        if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld == cleanNew) return

        val mps = matchPlayerDao.getPlayersForMatch(matchId)
        val matchingMps = mps.filter { it.displayName == cleanOld }
        if (matchingMps.size == 1) {
            updatePlayerName(
                target = PlayerEditTarget.MatchParticipant(matchId = matchId, matchPlayerId = matchingMps.first().id),
                newName = cleanNew,
            )
            return
        }
        // Ambiguous duplicate names or missing match_players row: refuse silent name-based collision if > 1 match
        if (matchingMps.size > 1) return

        val match = matchDao.getMatchById(matchId) ?: return
        var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson)
        var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson)
        teamASquad = teamASquad.map { if (it == cleanOld) cleanNew else it }
        teamBSquad = teamBSquad.map { if (it == cleanOld) cleanNew else it }

        val updatedMatch = match.copy(
            initialStrikerInnings1 = if (match.initialStrikerInnings1 == cleanOld) cleanNew else match.initialStrikerInnings1,
            initialNonStrikerInnings1 = if (match.initialNonStrikerInnings1 == cleanOld) cleanNew else match.initialNonStrikerInnings1,
            initialBowlerInnings1 = if (match.initialBowlerInnings1 == cleanOld) cleanNew else match.initialBowlerInnings1,
            initialStrikerInnings2 = if (match.initialStrikerInnings2 == cleanOld) cleanNew else match.initialStrikerInnings2,
            initialNonStrikerInnings2 = if (match.initialNonStrikerInnings2 == cleanOld) cleanNew else match.initialNonStrikerInnings2,
            initialBowlerInnings2 = if (match.initialBowlerInnings2 == cleanOld) cleanNew else match.initialBowlerInnings2,
            teamASquadJson = CricHubJson.encodeStringList(teamASquad),
            teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        matchDao.upsertMatch(updatedMatch)

        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val updatedDeliveries = deliveries.mapNotNull { d ->
            var changed = false
            val newBatter = if (d.batterName == cleanOld) { changed = true; cleanNew } else d.batterName
            val newNonStriker = if (d.nonStrikerName == cleanOld) { changed = true; cleanNew } else d.nonStrikerName
            val newBowler = if (d.bowlerName == cleanOld) { changed = true; cleanNew } else d.bowlerName
            val newDismissed = if (d.dismissedBatterName == cleanOld) { changed = true; cleanNew } else d.dismissedBatterName
            val newFielder = if (d.fielderName == cleanOld) { changed = true; cleanNew } else d.fielderName
            val newManualStriker = if (d.manualStrikerAfter == cleanOld) { changed = true; cleanNew } else d.manualStrikerAfter
            val newManualNonStriker = if (d.manualNonStrikerAfter == cleanOld) { changed = true; cleanNew } else d.manualNonStrikerAfter
            val newManualBowler = if (d.manualBowlerAfter == cleanOld) { changed = true; cleanNew } else d.manualBowlerAfter

            if (changed) {
                d.copy(
                    batterName = newBatter,
                    nonStrikerName = newNonStriker,
                    bowlerName = newBowler,
                    dismissedBatterName = newDismissed,
                    fielderName = newFielder,
                    manualStrikerAfter = newManualStriker,
                    manualNonStrikerAfter = newManualNonStriker,
                    manualBowlerAfter = newManualBowler,
                    syncState = LocalSyncState.PENDING_SYNC.name,
                )
            } else null
        }

        if (updatedDeliveries.isNotEmpty()) {
            deliveryDao.upsertDeliveries(updatedDeliveries)
            updatedDeliveries.forEach { enqueueSync("DELIVERY", it.id, parentId = matchId) }
        }
        enqueueSync("MATCH", matchId)
    }

    suspend fun declareOrEndInnings(matchId: String, inningsNumber: Int) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        checkActiveSessionLock(match).getOrThrow()
        val updated = if (inningsNumber == 1) {
            match.copy(innings1Declared = true, status = MatchStatus.INNINGS_BREAK.name, syncState = LocalSyncState.PENDING_SYNC.name, updatedAtMillis = System.currentTimeMillis())
        } else {
            match.copy(innings2Declared = true, status = MatchStatus.COMPLETED.name, syncState = LocalSyncState.PENDING_SYNC.name, updatedAtMillis = System.currentTimeMillis())
        }
        matchDao.upsertMatch(updated)
        enqueueSync("MATCH", matchId)
        if (updated.status == MatchStatus.COMPLETED.name) {
            val deliveries = deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }
            val mps = matchPlayerDao.getPlayersForMatch(matchId)
            val state = buildScoreState(updated, deliveries, mps)
            if (!updated.tournamentId.isNullOrBlank()) {
                syncCompletedMatchIntoTournament(updated.tournamentId, updated.id, state)
            }
            if (match.status != MatchStatus.COMPLETED.name) {
                runCatching { notificationDispatcher.onMatchCompleted(updated, state, mps) }
            }
        }
    }

    suspend fun updateMatchStatus(matchId: String, newStatus: MatchStatus) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        checkActiveSessionLock(match).getOrThrow()
        val updated = match.copy(
            status = newStatus.name,
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        matchDao.upsertMatch(updated)
        enqueueSync("MATCH", matchId)
        val mps = matchPlayerDao.getPlayersForMatch(matchId)
        val scoreState = if (newStatus == MatchStatus.COMPLETED) {
            buildScoreState(updated, deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }, mps)
        } else null
        if (newStatus == MatchStatus.COMPLETED && scoreState != null && !updated.tournamentId.isNullOrBlank()) {
            syncCompletedMatchIntoTournament(updated.tournamentId, updated.id, scoreState)
        }
        runCatching {
            notificationDispatcher.onMatchStatusTransition(updated, match.status, newStatus, scoreState, mps)
        }
    }

    suspend fun overridePlayerOfMatch(
        matchId: String,
        playerName: String,
        playerMatchPlayerId: String? = null,
        permanentPlayerId: String? = null,
    ) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        val mps = matchPlayerDao.getPlayersForMatch(matchId)
        val clean = playerName.trim()
        val resolvedMp = playerMatchPlayerId?.let { pid -> mps.firstOrNull { it.id == pid } }
            ?: permanentPlayerId?.let { permId -> mps.firstOrNull { it.permanentPlayerId == permId } }
            ?: mps.singleOrNull { it.displayName.equals(clean, ignoreCase = true) }
        val resolvedPermId = resolvedMp?.permanentPlayerId ?: permanentPlayerId
        val resolvedName = resolvedMp?.displayName ?: clean
        val updated = match.copy(
            playerOfMatchOverride = resolvedName,
            playerOfMatchMatchPlayerId = resolvedMp?.id ?: playerMatchPlayerId,
            playerOfMatchPermanentPlayerId = resolvedPermId,
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        matchDao.upsertMatch(updated)
        enqueueSync("MATCH", matchId)
        runCatching {
            notificationDispatcher.onPlayerOfMatchOverridden(updated, resolvedName, resolvedPermId)
        }
    }

    suspend fun toggleMatchVisibility(matchId: String) {
        val match = matchDao.getMatchById(matchId) ?: return
        checkMatchPermission(match, currentUid()).getOrThrow()
        val next = if (match.visibility == MatchVisibility.PUBLIC.name) MatchVisibility.PRIVATE.name else MatchVisibility.PUBLIC.name
        matchDao.upsertMatch(
            match.copy(
                visibility = next,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("MATCH", matchId)
    }

    suspend fun updateMatchRules(matchId: String, newRules: MatchRules): Result<Unit> {
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(match, currentUid()).onFailure { return Result.failure(it) }
        val existingRules = CricHubJson.decodeRules(match.rulesJson)
        val sanitized = newRules.copy(
            wideRuns = newRules.wideRuns.coerceIn(0, 5),
            noBallRuns = newRules.noBallRuns.coerceIn(0, 5),
            powerplayOvers = newRules.powerplayOvers.coerceIn(0, match.overs.coerceAtLeast(1)),
            ballsPerOver = newRules.ballsPerOver.coerceIn(1, 12),
            maxOversPerBowler = newRules.maxOversPerBowler.coerceIn(0, match.overs.coerceAtLeast(1)),
        )
        if (sanitized.maxOversPerBowler > 0) {
            val deliveries = deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }
            val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)
            val state = buildScoreState(match, deliveries, matchPlayers)
            val bpo = existingRules.ballsPerOver.coerceAtLeast(1)
            val allBowlers = state.innings1.bowlers + (state.innings2?.bowlers ?: emptyList())
            val offending = allBowlers
                .map { bowler ->
                    val startedOvers = if (bowler.legalBalls <= 0) 0 else (bowler.legalBalls + bpo - 1) / bpo
                    bowler to startedOvers
                }
                .filter { (_, startedOvers) -> startedOvers > sanitized.maxOversPerBowler }
                .maxByOrNull { (_, startedOvers) -> startedOvers }
            if (offending != null) {
                val (bowler, startedOvers) = offending
                return Result.failure(
                    IllegalArgumentException(
                        "Cannot set max ${sanitized.maxOversPerBowler} overs per bowler because ${bowler.name} has already bowled ${bowler.oversFormatted} ov (needs at least $startedOvers)."
                    )
                )
            }
        }
        matchDao.upsertMatch(
            match.copy(
                rulesJson = CricHubJson.encodeRules(sanitized),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("MATCH", matchId)
        return Result.success(Unit)
    }

    suspend fun deleteMatch(
        matchId: String,
        preferencesRepo: AppPreferencesRepository? = null,
    ) = withContext(NonCancellable) {
        val existingMatch = matchDao.getMatchById(matchId)
        if (existingMatch != null) {
            checkMatchPermission(existingMatch, currentUid()).getOrThrow()
        }
        deletedMatchIds.update { it + matchId }
        pendingDao.deleteById("MATCH_$matchId")
        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        for (delivery in deliveries) {
            pendingDao.deleteById("DELIVERY_${delivery.id}")
        }
        deliveryDao.deleteDeliveriesForMatch(matchId)
        matchPlayerDao.deletePlayersForMatch(matchId)
        matchDao.deleteMatch(matchId)

        if (preferencesRepo != null) {
            val activeId = runCatching { preferencesRepo.preferencesFlow.first().activeUnfinishedMatchId }.getOrNull()
            if (activeId == matchId) {
                preferencesRepo.setActiveUnfinishedMatchId(null)
            }
        }

        if (currentUid() != null) {
            val remoteResult = firestoreRepo.deleteMatchCascade(matchId)
            if (remoteResult.isFailure) {
                enqueueSync("DELETE_MATCH", matchId)
            }
        }
    }

    private fun buildDefaultTeamPlayers(
        teamId: String,
        shortCode: String,
        existingPlayers: List<TeamPlayerItem>,
        targetCount: Int = 11,
    ): List<TeamPlayerItem> {
        val cleanShort = shortCode.trim().ifBlank { "TEAM" }
        val result = existingPlayers.toMutableList()
        val usedIds = result.map { it.id }.toMutableSet()
        val usedNames = result.map { it.name.trim().lowercase() }.toMutableSet()
        var slotNumber = result.size + 1
        while (result.size < targetCount) {
            var candidateName = "$cleanShort Player $slotNumber"
            var counter = slotNumber
            while (candidateName.lowercase() in usedNames) {
                counter++
                candidateName = "$cleanShort Player $counter"
            }
            var candidateId = "${teamId}_p_${result.size + 1}"
            while (candidateId in usedIds) {
                candidateId = "${teamId}_p_${result.size + 1}_${UUID.randomUUID().toString().take(4)}"
            }
            usedNames += candidateName.lowercase()
            usedIds += candidateId
            result += TeamPlayerItem(
                id = candidateId,
                name = candidateName,
                role = PlayerRole.ALL_ROUNDER.name,
                isGuest = true,
            )
            slotNumber = counter + 1
        }
        return result
    }

    suspend fun saveTeam(
        teamId: String? = null,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String? = null,
        players: List<TeamPlayerItem>,
        autoFillDefaultPlayers: Boolean = true,
    ): String {
        val id = teamId ?: "team_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val actorUid = currentUid()
        val existing = teamDao.getTeamById(id)
        if (existing != null) {
            checkTeamPermission(existing, actorUid).getOrElse { throw it }
        }
        val cleanName = name.trim()
        val resolvedShort = shortName.trim().ifBlank { TeamSelectionEngine.deriveShortName(cleanName) }
        val cleanCaptain = captainName.trim()

        val initialNormalized = players
            .filter { it.name.isNotBlank() }
            .mapIndexed { idx, p ->
                val stableId = p.id.takeIf { it.isNotBlank() } ?: "${id}_p_${idx + 1}_${UUID.randomUUID().toString().take(4)}"
                p.copy(id = stableId, name = p.name.trim())
            }
        val normalizedPlayers = if (existing == null && autoFillDefaultPlayers) {
            val shouldGenerateDefaults = initialNormalized.isEmpty() ||
                (initialNormalized.size == 1 && cleanCaptain.isNotBlank() && initialNormalized.first().name.equals(cleanCaptain, ignoreCase = true))
            if (shouldGenerateDefaults) {
                buildDefaultTeamPlayers(
                    teamId = id,
                    shortCode = resolvedShort,
                    existingPlayers = initialNormalized,
                    targetCount = 11,
                )
            } else {
                initialNormalized
            }
        } else {
            initialNormalized
        }

        val oldItemsById = existing?.let { CricHubJson.decodePlayers(it.playersJson) }
            .orEmpty()
            .associateBy { it.id }

        val renamedItems = normalizedPlayers.mapNotNull { newItem ->
            val oldItem = oldItemsById[newItem.id]
            if (oldItem != null && oldItem.name != newItem.name && newItem.name.isNotBlank()) {
                oldItem to newItem
            } else {
                null
            }
        }

        // Reject renames on players whose CricHub profile is claimed by another user
        for ((_, renamedItem) in renamedItems) {
            val pid = renamedItem.permanentPlayerId?.takeIf { it.isNotBlank() } ?: continue
            playerDao.getPlayerById(pid)?.let { prof ->
                checkProfileRenamePermission(prof, actorUid).getOrElse { throw it }
            }
        }

        // Propagate any renamed members FIRST while existing team still has the old player names
        if (existing != null && renamedItems.isNotEmpty()) {
            for ((oldItem, newItem) in renamedItems) {
                updatePlayerName(
                    target = PlayerEditTarget.RegisteredTeamMember(teamId = id, teamPlayerId = oldItem.id),
                    newName = newItem.name,
                    actorUid = actorUid,
                ).getOrElse { throw it }
            }
        }

        val latestExisting = if (existing != null) teamDao.getTeamById(id) ?: existing else null
        val renamedOldToNew = renamedItems.associate { (oldItem, newItem) -> oldItem.name.lowercase() to newItem.name }
        val resolvedCaptainName = if (
            existing != null &&
            cleanCaptain.equals(existing.captainName.trim(), ignoreCase = true) &&
            renamedOldToNew.containsKey(cleanCaptain.lowercase())
        ) {
            renamedOldToNew[cleanCaptain.lowercase()]!!
        } else {
            cleanCaptain
        }

        val entity = TeamEntity(
            id = id,
            name = cleanName,
            shortName = resolvedShort,
            city = city.trim(),
            captainName = resolvedCaptainName,
            logoUrl = logoUrl ?: latestExisting?.logoUrl,
            playersJson = CricHubJson.encodePlayers(normalizedPlayers),
            ownerUid = latestExisting?.ownerUid ?: actorUid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = latestExisting?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        teamDao.upsertTeam(entity)

        // Sync TeamMembershipEntity rows for linked permanent players without deleting historical match records
        val existingMemberships = teamMembershipDao.getMembershipsForTeam(id)
        val activePermanentIds = normalizedPlayers.mapNotNull { it.permanentPlayerId?.takeIf { pid -> pid.isNotBlank() } }.toSet()

        normalizedPlayers.forEach { p ->
            val pid = p.permanentPlayerId?.takeIf { it.isNotBlank() } ?: return@forEach
            val teamRole = when {
                resolvedCaptainName.equals(p.name, ignoreCase = true) -> "CAPTAIN"
                p.role == PlayerRole.WICKETKEEPER.name -> "WICKETKEEPER"
                else -> "PLAYER"
            }
            val currentMem = existingMemberships.firstOrNull { it.playerId == pid }
            val membership = if (currentMem != null) {
                currentMem.copy(teamRole = teamRole, status = "ACTIVE", leftDateMillis = null)
            } else {
                TeamMembershipEntity(
                    id = UUID.randomUUID().toString(),
                    teamId = id,
                    playerId = pid,
                    teamRole = teamRole,
                    status = "ACTIVE",
                    joinedDateMillis = now,
                )
            }
            teamMembershipDao.upsertMembership(membership)
            enqueueSync("MEMBERSHIP", membership.id, parentId = id)
            if (currentMem == null || currentMem.status != "ACTIVE") {
                runCatching {
                    notificationDispatcher.onTeamMembershipAdded(entity, p.name, pid)
                }
            }
        }

        existingMemberships.forEach { mem ->
            if (mem.status == "ACTIVE" && mem.playerId !in activePermanentIds) {
                teamMembershipDao.markInactive(mem.id, now)
                enqueueSync("MEMBERSHIP", mem.id, parentId = id)
            }
        }

        enqueueSync("TEAM", id)
        return id
    }

    suspend fun deleteTeamWithPermission(teamId: String): Result<Unit> = runCatching {
        val existing = teamDao.getTeamById(teamId) ?: return@runCatching
        checkTeamPermission(existing, currentUid()).getOrElse { throw it }
        teamDao.deleteTeam(teamId)
    }

    suspend fun saveInlineTeamToLibrary(
        slot: SelectedTeamSlot,
        squadNames: List<String>,
        city: String = slot.city,
    ): TeamEntity {
        val permanentId = TeamSelectionEngine.toPermanentTeamId(slot.teamId)
        val existing = teamDao.getTeamById(permanentId)
        if (existing != null) return existing

        val cleanPlayers = squadNames
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { slot.players.map { it.name } }

        val teamItems = cleanPlayers.mapIndexed { idx, pName ->
            val existingOpt = slot.players.getOrNull(idx)
            TeamPlayerItem(
                id = existingOpt?.id ?: "${permanentId}_p_${idx + 1}",
                name = pName,
                role = existingOpt?.role ?: "ALL_ROUNDER",
                isGuest = existingOpt?.permanentPlayerId == null,
                permanentPlayerId = existingOpt?.permanentPlayerId,
            )
        }
        saveTeam(
            teamId = permanentId,
            name = TeamSelectionEngine.normalizeTeamName(slot.name),
            shortName = slot.shortName.ifBlank { TeamSelectionEngine.deriveShortName(slot.name) },
            city = city.trim(),
            captainName = teamItems.firstOrNull()?.name.orEmpty(),
            logoUrl = slot.logoUrl,
            players = teamItems,
            autoFillDefaultPlayers = teamItems.isEmpty(),
        )
        return teamDao.getTeamById(permanentId)!!
    }

    suspend fun createOrUpdateTournamentFromWizard(
        existingTournamentId: String? = null,
        draft: TournamentDraft,
        publishImmediately: Boolean,
        initialSelectedTeams: List<SelectedTeamSlot> = emptyList(),
    ): String {
        val now = System.currentTimeMillis()
        val existing = existingTournamentId?.let { tournamentDao.getTournamentById(it) }
        if (existing != null) {
            requireTournamentOperator(existing).getOrThrow()
        }
        val existingOverview = existing?.toOverview()
        val id = existing?.id ?: "trn_${UUID.randomUUID().toString().replace("-", "").take(14)}"

        val fallbackCoords = TournamentDistanceHelper.knownCoordinatesForPlace(
            listOf(draft.city, draft.district, draft.venueName).firstOrNull { it.isNotBlank() }
        )
        val locationConfig = TournamentLocationConfig(
            venueName = draft.venueName.trim(),
            areaVillage = draft.areaVillage.trim(),
            city = draft.city.trim(),
            district = draft.district.trim(),
            state = draft.state.trim(),
            latitude = draft.latitude ?: existingOverview?.config?.location?.latitude ?: fallbackCoords?.first,
            longitude = draft.longitude ?: existingOverview?.config?.location?.longitude ?: fallbackCoords?.second,
            extraGrounds = draft.extraGrounds.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
        )
        val cityRegion = locationConfig.shortPlaceLabel.ifBlank {
            draft.city.trim().ifBlank { draft.venueName.trim().ifBlank { "India" } }
        }
        val prizesConfig = TournamentPrizeConfig(
            winnerCashInr = draft.winnerCashInr.coerceAtLeast(0),
            winnerTrophy = draft.winnerTrophy,
            winnerExtraLabel = draft.winnerExtraLabel.trim(),
            runnerUpCashInr = draft.runnerUpCashInr.coerceAtLeast(0),
            runnerUpTrophy = draft.runnerUpTrophy,
            runnerUpExtraLabel = draft.runnerUpExtraLabel.trim(),
            enableMvpAward = draft.enableMvpAward,
            enableBestBatterAward = draft.enableBestBatterAward,
            enableBestBowlerAward = draft.enableBestBowlerAward,
            customAwardLabels = draft.customAwardLabels.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            prizesDistributed = existingOverview?.config?.prizes?.prizesDistributed ?: false,
        )
        val organizerConfig = TournamentOrganizerConfig(
            contactName = draft.contactName.trim(),
            primaryMobile = draft.primaryMobile.trim(),
            secondaryMobile = draft.secondaryMobile.trim(),
            whatsappNumber = draft.whatsappNumber.trim().ifBlank { draft.primaryMobile.trim() },
            organizationName = draft.organizationName.trim(),
            email = draft.email.trim(),
            publicShowPhone = draft.publicShowPhone,
            publicShowWhatsapp = draft.publicShowWhatsapp,
            publicShowName = draft.publicShowName,
            coOrganizerUids = existingOverview?.config?.organizer?.coOrganizerUids.orEmpty(),
            scorerUids = existingOverview?.config?.organizer?.scorerUids.orEmpty(),
        )

        val registrations: List<TournamentRegistration> = if (existingOverview != null) {
            existingOverview.registrations.map { reg ->
                reg.copy(agreedFeeInr = draft.entryFeeInr.coerceAtLeast(0))
            }
        } else {
            initialSelectedTeams.distinctBy { it.teamId }.map { slot ->
                val squadPlayers = slot.players.filter { it.name.isNotBlank() }.map {
                    it.copy(name = it.name.trim())
                }
                val captainOpt = squadPlayers.firstOrNull()
                TournamentRegistration(
                    id = "reg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    teamId = if (slot.isExisting) slot.teamId else null,
                    teamName = slot.name.trim(),
                    shortName = slot.shortName.ifBlank { TeamSelectionEngine.deriveShortName(slot.name) },
                    city = slot.city,
                    isExistingTeam = slot.isExisting,
                    captainName = captainOpt?.name.orEmpty(),
                    captainPlayerId = captainOpt?.id,
                    captainPermanentPlayerId = captainOpt?.permanentPlayerId,
                    status = RegistrationStatus.CONFIRMED,
                    agreedFeeInr = draft.entryFeeInr.coerceAtLeast(0),
                    squadNames = squadPlayers.map { it.name },
                    squadPlayers = squadPlayers,
                )
            }
        }

        val confirmedTeamNames = registrations
            .filter { it.status == RegistrationStatus.CONFIRMED }
            .map { it.teamName }

        val hasStartedMatches = existingOverview?.fixtures?.any { !it.linkedMatchId.isNullOrBlank() } == true
        val prevFormat = existingOverview?.playingFormat ?: PlayingFormat.NOT_SPECIFIED
        val resolvedPlayingFormat = if (hasStartedMatches && prevFormat != PlayingFormat.NOT_SPECIFIED) {
            prevFormat
        } else {
            draft.playingFormat
        }
        val resolvedPlayingConditions = if (hasStartedMatches && prevFormat != PlayingFormat.NOT_SPECIFIED) {
            existingOverview?.playingConditions ?: PlayingConditions(format = prevFormat)
        } else {
            PlayingConditions(
                format = resolvedPlayingFormat,
                customFormatName = if (resolvedPlayingFormat == PlayingFormat.CUSTOM) draft.customFormatName.trim() else "",
                customFormatDescription = if (resolvedPlayingFormat == PlayingFormat.CUSTOM) draft.customFormatDescription.trim() else "",
                pitchLengthYards = draft.pitchLengthYards?.takeIf { it > 0 },
                bowlingDeliveryStyle = draft.bowlingDeliveryStyle.trim(),
                runUpRestrictions = draft.runUpRestrictions.trim(),
                customRules = draft.customRules.map { it.trim() }.filter { it.isNotBlank() },
            )
        }

        val resolvedStartDateLabel = draft.startDateLabel.trim().ifBlank { "Upcoming" }
        val resolvedEndDateLabel = draft.endDateLabel.trim()
        val resolvedOvers = draft.oversPerMatch.coerceIn(1, 50)
        val resolvedVenueName = draft.venueName.trim()
        val baseExtendedConfig = TournamentExtendedConfig(
            category = draft.category,
            description = draft.description.trim(),
            endDateLabel = resolvedEndDateLabel,
            logoUrl = existingOverview?.config?.logoUrl,
            maxTeams = draft.maxTeams.coerceIn(2, 128),
            playersPerTeam = draft.playersPerTeam.coerceIn(2, 15),
            advanceRequired = draft.advanceRequired,
            requiredAdvanceInr = if (draft.advanceRequired) draft.requiredAdvanceInr.coerceAtLeast(0) else 0,
            registrationDeadlineLabel = draft.registrationDeadlineLabel.trim(),
            waitlistEnabled = draft.waitlistEnabled,
            squadPolicy = draft.squadPolicy,
            matchRules = draft.matchRules,
            customRules = draft.customRules.map { it.trim() }.filter { it.isNotBlank() },
            location = locationConfig,
            prizes = prizesConfig,
            organizer = organizerConfig,
            posterConfig = draft.posterConfig,
            awards = existingOverview?.config?.awards ?: TournamentAwardsConfig(),
            playingFormat = resolvedPlayingFormat,
            playingConditions = resolvedPlayingConditions,
            formatAuditLog = existingOverview?.config?.formatAuditLog.orEmpty(),
            fixturesPublished = existingOverview?.config?.fixturesPublished ?: false,
            registrationOpen = existingOverview?.config?.registrationOpen ?: true,
            archived = existingOverview?.config?.archived ?: false,
            draftStep = if (publishImmediately) 1 else draft.currentStep.coerceIn(1, 6),
            registrations = registrations,
            transactions = existingOverview?.transactions.orEmpty(),
            announcements = existingOverview?.config?.announcements.orEmpty(),
            fixtureSetupMode = existingOverview?.config?.fixtureSetupMode ?: FixtureSetupMode.AUTO_GENERATE,
            scheduleConfig = existingOverview?.config?.scheduleConfig ?: TournamentScheduleConfig(),
            organizerMembers = existingOverview?.config?.organizerMembers.orEmpty(),
            organizerAuditLog = existingOverview?.config?.organizerAuditLog.orEmpty(),
            fixtureConfig = existingOverview?.config?.fixtureConfig ?: TournamentFixtureConfig(),
            attendanceRecords = existingOverview?.config?.attendanceRecords.orEmpty(),
            reentryEvents = existingOverview?.config?.reentryEvents.orEmpty(),
            fixtureAuditLog = existingOverview?.config?.fixtureAuditLog.orEmpty(),
        )

        val (syncedFixtures, syncedScheduleCfg, syncedFixtureCfg) = if (existingOverview != null) {
            TournamentSchedulePlanner.syncFixturesWithTournamentDetails(
                existingFixtures = existingOverview.fixtures,
                startDateLabel = resolvedStartDateLabel,
                endDateLabel = resolvedEndDateLabel,
                defaultVenue = resolvedVenueName,
                extraGrounds = locationConfig.extraGrounds,
                oversPerMatch = resolvedOvers,
                existingScheduleConfig = baseExtendedConfig.scheduleConfig,
                existingFixtureConfig = baseExtendedConfig.fixtureConfig,
                previousDefaultVenue = existing.venue,
                previousOversPerMatch = existing.oversPerMatch,
            )
        } else {
            val inclusiveDays = TournamentSchedulePlanner.calculateInclusiveTournamentDays(
                startDateLabel = resolvedStartDateLabel,
                endDateLabel = resolvedEndDateLabel,
            )
            val days = TournamentSchedulePlanner.buildCalendarDayConfigs(
                startDateLabel = resolvedStartDateLabel,
                endDateLabel = resolvedEndDateLabel,
                expectedTeamCount = baseExtendedConfig.maxTeams,
                explicitDaysCount = inclusiveDays,
            )
            val derivedFxCfg = TournamentFixtureConfig(
                template = when (draft.format) {
                    TournamentFormat.LEAGUE -> FixtureTemplate.LEAGUE
                    TournamentFormat.GROUP_KNOCKOUT -> FixtureTemplate.LEAGUE_KNOCKOUT
                    TournamentFormat.CUSTOM -> FixtureTemplate.CUSTOM
                    TournamentFormat.KNOCKOUT -> FixtureTemplate.CLASSIC_KNOCKOUT
                },
                expectedTeamCount = baseExtendedConfig.maxTeams.coerceIn(2, 64),
                daysCount = inclusiveDays,
                dayConfigs = days,
                finalMatchDay = inclusiveDays,
                defaultOversPerMatch = resolvedOvers,
                firstTimeSlot = "08:00 AM",
            )
            val derivedSchedCfg = TournamentScheduleConfig(
                mode = when (inclusiveDays) {
                    1 -> TournamentScheduleMode.SINGLE_DAY
                    2 -> TournamentScheduleMode.TWO_DAY
                    3 -> TournamentScheduleMode.THREE_DAY
                    else -> TournamentScheduleMode.CUSTOM_MULTI_DAY
                },
                days = days,
            )
            Triple(emptyList(), derivedSchedCfg, derivedFxCfg)
        }
        val extendedConfig = baseExtendedConfig.copy(
            scheduleConfig = syncedScheduleCfg,
            fixtureConfig = syncedFixtureCfg,
        )

        val rulesSummary = buildString {
            if (resolvedPlayingFormat != PlayingFormat.NOT_SPECIFIED) {
                append("${resolvedPlayingConditions.displayFormatLabel} · ")
            }
            append("$resolvedOvers overs · ${draft.ballType.displayName}")
            if (draft.customRules.isNotEmpty()) {
                append(" · ")
                append(draft.customRules.take(2).joinToString(" · "))
            }
        }.take(500)

        val targetStatus = when {
            !publishImmediately -> TournamentStatus.DRAFT.name
            existingOverview != null && (existingOverview.status == TournamentStatus.ONGOING || existingOverview.status == TournamentStatus.COMPLETED) ->
                existingOverview.status.name
            else -> TournamentStatus.REGISTRATION_OPEN.name
        }

        val resolvedCreatorName = existing?.creatorName?.takeIf { it.isNotBlank() }
            ?: runCatching { Firebase.auth.currentUser?.displayName?.trim() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: organizerConfig.contactName.trim().takeIf { it.isNotBlank() }
            ?: ""

        val entity = TournamentEntity(
            id = id,
            name = draft.name.trim().ifBlank { "Local Cup" },
            format = draft.format.name,
            ballType = draft.ballType.name,
            oversPerMatch = resolvedOvers,
            cityRegion = cityRegion,
            venue = resolvedVenueName,
            startDateLabel = resolvedStartDateLabel,
            endDateLabel = resolvedEndDateLabel,
            category = draft.category.name,
            entryFeeInr = draft.entryFeeInr.coerceAtLeast(0),
            prizePoolInr = prizesConfig.totalCashPoolInr,
            bannerUrl = com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(draft.bannerUrl)
                ?: com.crichub.app.core.common.MediaUrlResolver.defaultTournamentPresetUri(
                    category = draft.category,
                    playingFormat = resolvedPlayingFormat,
                    ballType = draft.ballType,
                ),
            status = targetStatus,
            visibility = if (publishImmediately) MatchVisibility.PUBLIC.name else MatchVisibility.PRIVATE.name,
            rulesSummary = rulesSummary,
            teamsJson = CricHubJson.encodeStringList(confirmedTeamNames),
            fixturesJson = if (existingOverview != null) CricHubJson.encodeTournamentFixtures(syncedFixtures) else (existing?.fixturesJson ?: "[]"),
            expensesJson = existing?.expensesJson ?: "[]",
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(extendedConfig),
            isDraft = !publishImmediately,
            isSavedBookmark = existing?.isSavedBookmark ?: false,
            playingFormat = resolvedPlayingFormat.code,
            ownerUid = existing?.ownerUid ?: currentUid(),
            creatorName = resolvedCreatorName,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        tournamentDao.upsertTournament(entity)
        enqueueSync("TOURNAMENT", id)
        runCatching {
            notificationDispatcher.onTournamentSaved(existingOverview, entity.toOverview())
        }
        return id
    }

    suspend fun createTournament(
        name: String,
        format: TournamentFormat,
        ballType: BallType,
        oversPerMatch: Int,
        cityRegion: String,
        venue: String,
        startDateLabel: String,
        entryFeeInr: Int,
        prizePoolInr: Int,
        bannerUrl: String?,
        teams: List<String>,
        rulesSummary: String,
        autoGenerateFixtures: Boolean = true,
        playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
        playingConditions: PlayingConditions = PlayingConditions(format = playingFormat),
    ): String {
        val id = "trn_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val cleanTeams = teams.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val registrations = cleanTeams.map { teamName ->
            TournamentRegistration(
                id = "reg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                teamName = teamName,
                shortName = TeamSelectionEngine.deriveShortName(teamName),
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = entryFeeInr.coerceAtLeast(0),
            )
        }
        val fixtures = if (autoGenerateFixtures && cleanTeams.size >= 2) {
            TournamentEngine.generateFixtures(cleanTeams, format, oversPerMatch, venue, registrations = registrations)
        } else {
            emptyList()
        }
        val extConfig = TournamentExtendedConfig(
            prizes = TournamentPrizeConfig(winnerCashInr = prizePoolInr.coerceAtLeast(0)),
            location = TournamentLocationConfig(venueName = venue.trim(), city = cityRegion.trim()),
            registrations = registrations,
            playingFormat = playingFormat,
            playingConditions = if (playingConditions.format == PlayingFormat.NOT_SPECIFIED && playingFormat != PlayingFormat.NOT_SPECIFIED) {
                playingConditions.copy(format = playingFormat)
            } else playingConditions,
            fixturesPublished = fixtures.isNotEmpty(),
        )
        val resolvedCreatorName = runCatching { Firebase.auth.currentUser?.displayName?.trim() }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: ""
        val entity = TournamentEntity(
            id = id,
            name = name.trim(),
            format = format.name,
            ballType = ballType.name,
            oversPerMatch = oversPerMatch.coerceIn(1, 50),
            cityRegion = cityRegion.trim().ifBlank { venue.trim() },
            venue = venue.trim(),
            startDateLabel = startDateLabel.trim().ifBlank { "Upcoming" },
            entryFeeInr = entryFeeInr.coerceAtLeast(0),
            prizePoolInr = prizePoolInr.coerceAtLeast(0),
            bannerUrl = com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(bannerUrl)
                ?: com.crichub.app.core.common.MediaUrlResolver.defaultTournamentPresetUri(
                    category = TournamentCategory.VILLAGE,
                    playingFormat = playingFormat,
                    ballType = ballType,
                ),
            status = if (fixtures.isNotEmpty()) TournamentStatus.ONGOING.name else TournamentStatus.REGISTRATION_OPEN.name,
            visibility = MatchVisibility.PUBLIC.name,
            rulesSummary = rulesSummary.trim(),
            teamsJson = CricHubJson.encodeStringList(cleanTeams),
            fixturesJson = CricHubJson.encodeTournamentFixtures(fixtures),
            expensesJson = "[]",
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(extConfig),
            playingFormat = playingFormat.code,
            ownerUid = currentUid(),
            creatorName = resolvedCreatorName,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        tournamentDao.upsertTournament(entity)
        enqueueSync("TOURNAMENT", id)
        return id
    }

    suspend fun addTeamToTournament(
        tournamentId: String,
        teamSlot: SelectedTeamSlot?,
        manualTeamName: String,
        captainName: String,
        captainMobile: String,
        initialStatus: RegistrationStatus,
        squadNames: List<String> = emptyList(),
        saveNewTeamToLibrary: Boolean = false,
        advanceAmountInr: Int = 0,
        advanceMethod: PaymentMethod = PaymentMethod.CASH,
        advanceNote: String = "",
    ): Result<TournamentRegistration> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val config = overview.config

        val resolvedName = TeamSelectionEngine.normalizeTeamName(teamSlot?.name ?: manualTeamName)
        if (resolvedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Team name cannot be empty."))
        }
        val activeStatuses = setOf(
            RegistrationStatus.CONFIRMED,
            RegistrationStatus.PENDING_CONFIRMATION,
            RegistrationStatus.REQUESTED,
            RegistrationStatus.WAITLISTED,
        )
        val dup = overview.registrations.firstOrNull { reg ->
            reg.status in activeStatuses && (
                (teamSlot?.isExisting == true && reg.teamId == teamSlot.teamId) ||
                    reg.teamName.equals(resolvedName, ignoreCase = true)
                )
        }
        if (dup != null) {
            return Result.failure(IllegalStateException("$resolvedName is already in this tournament (${dup.status.label})."))
        }

        val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
        val effectiveStatus = if (initialStatus == RegistrationStatus.CONFIRMED && confirmedCount >= config.maxTeams) {
            if (config.waitlistEnabled) RegistrationStatus.WAITLISTED
            else return Result.failure(IllegalStateException("Maximum ${config.maxTeams} confirmed teams reached."))
        } else {
            initialStatus
        }

        val cleanSquadNames = squadNames.map { it.trim() }.filter { it.isNotBlank() }
        val baseSlotPlayers = teamSlot?.players?.filter { it.name.isNotBlank() }.orEmpty()
        val finalSquadPlayers: List<TeamPlayerOption> = when {
            cleanSquadNames.isNotEmpty() -> cleanSquadNames.mapIndexed { idx, pName ->
                val matched = baseSlotPlayers.getOrNull(idx)?.takeIf { it.name.equals(pName, ignoreCase = true) }
                    ?: baseSlotPlayers.singleOrNull { it.name.equals(pName, ignoreCase = true) }
                matched?.copy(name = pName) ?: TeamPlayerOption(
                    id = "treg_${UUID.randomUUID().toString().replace("-", "").take(8)}_${idx + 1}",
                    name = pName,
                    role = "ALL_ROUNDER",
                    permanentPlayerId = null,
                )
            }
            baseSlotPlayers.isNotEmpty() -> baseSlotPlayers.map { it.copy(name = it.name.trim()) }
            config.squadPolicy != SquadPolicy.OPEN_SQUAD -> {
                val short = teamSlot?.shortName ?: TeamSelectionEngine.deriveShortName(resolvedName)
                (1..config.playersPerTeam).map { idx ->
                    TeamPlayerOption(
                        id = "def_${UUID.randomUUID().toString().replace("-", "").take(8)}_$idx",
                        name = "$short Player $idx",
                        role = "ALL_ROUNDER",
                        permanentPlayerId = null,
                    )
                }
            }
            else -> emptyList()
        }
        val finalSquad = finalSquadPlayers.map { it.name }

        var savedTeamId = teamSlot?.takeIf { it.isExisting }?.teamId
        if (saveNewTeamToLibrary && teamSlot != null && !teamSlot.isExisting) {
            val saved = saveInlineTeamToLibrary(
                slot = teamSlot,
                squadNames = finalSquad,
                city = entity.cityRegion,
            )
            savedTeamId = saved.id
        }

        val cleanCapName = captainName.trim()
        val captainOpt = finalSquadPlayers.singleOrNull { it.name.equals(cleanCapName, ignoreCase = true) }
            ?: finalSquadPlayers.firstOrNull { it.name.equals(cleanCapName, ignoreCase = true) }

        val reg = TournamentRegistration(
            id = "reg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            teamId = savedTeamId,
            teamName = resolvedName,
            shortName = teamSlot?.shortName?.ifBlank { TeamSelectionEngine.deriveShortName(resolvedName) }
                ?: TeamSelectionEngine.deriveShortName(resolvedName),
            city = teamSlot?.city?.ifBlank { entity.cityRegion } ?: entity.cityRegion,
            isExistingTeam = savedTeamId != null,
            captainName = cleanCapName,
            captainMobile = captainMobile.trim(),
            captainPlayerId = captainOpt?.id,
            captainPermanentPlayerId = captainOpt?.permanentPlayerId,
            status = effectiveStatus,
            agreedFeeInr = entity.entryFeeInr,
            squadNames = finalSquad,
            squadPlayers = finalSquadPlayers,
        )

        val updatedRegs = overview.registrations + reg
        val updatedConfirmed = updatedRegs.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName }

        val newTransactions = if (advanceAmountInr > 0) {
            val advanceTx = TournamentTransaction(
                id = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                kind = TransactionKind.ADVANCE_PAYMENT,
                amountInr = advanceAmountInr,
                teamRegId = reg.id,
                teamName = reg.teamName,
                category = TransactionKind.ADVANCE_PAYMENT.label,
                method = advanceMethod,
                referenceNote = advanceNote.trim().ifBlank { "Advance received on registration" },
                timestampMillis = System.currentTimeMillis(),
                recordedByUid = currentUid(),
            )
            overview.transactions + advanceTx
        } else {
            overview.transactions
        }

        val updatedConfig = config.copy(
            registrations = updatedRegs,
            transactions = newTransactions,
        )

        val updatedEntity = entity.copy(
            teamsJson = CricHubJson.encodeStringList(updatedConfirmed),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onRegistrationUpdated(updatedEntity.toOverview(), reg, null)
        }
        return Result.success(reg)
    }

    suspend fun updateTeamRegistrationStatus(
        tournamentId: String,
        regId: String,
        newStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean = false,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val config = overview.config
        val target = overview.registrations.firstOrNull { it.id == regId }
            ?: return Result.failure(IllegalStateException("Team registration not found."))

        if (newStatus == RegistrationStatus.CONFIRMED && target.status != RegistrationStatus.CONFIRMED) {
            val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
            if (confirmedCount >= config.maxTeams) {
                return Result.failure(IllegalStateException("Tournament is full ($confirmedCount/${config.maxTeams} confirmed)."))
            }
            if (config.advanceRequired && config.requiredAdvanceInr > 0 && !overrideAdvanceCheck) {
                val breakdown = overview.financialSummary.teamBreakdowns.firstOrNull { it.registration.id == regId }
                val paidPlusWaived = (breakdown?.netReceivedInr ?: 0) + (breakdown?.waivedInr ?: 0)
                if (paidPlusWaived < config.requiredAdvanceInr) {
                    return Result.failure(
                        IllegalStateException(
                            "ADVANCE_REQUIRED:₹${config.requiredAdvanceInr} advance required before confirming (received ₹$paidPlusWaived)."
                        )
                    )
                }
            }
        }

        val updatedRegs = overview.registrations.map {
            if (it.id == regId) it.copy(status = newStatus, updatedAtMillis = System.currentTimeMillis()) else it
        }
        val updatedConfirmed = updatedRegs.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName }
        val updatedConfig = config.copy(registrations = updatedRegs)
        val updatedEntity = entity.copy(
            teamsJson = CricHubJson.encodeStringList(updatedConfirmed),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        val updatedOverview = updatedEntity.toOverview()
        val updatedReg = updatedOverview.registrations.firstOrNull { it.id == regId }
        if (updatedReg != null) {
            runCatching {
                notificationDispatcher.onRegistrationUpdated(updatedOverview, updatedReg, target.status)
            }
        }
        return Result.success(Unit)
    }

    suspend fun updateTeamRegistrationSquad(
        tournamentId: String,
        regId: String,
        squadNames: List<String>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val reg = overview.registrations.firstOrNull { it.id == regId } ?: return
        val existingOpts = reg.resolvedSquadPlayers()
        val cleanSquad = squadNames.map { it.trim() }.filter { it.isNotBlank() }
        val updatedOpts = cleanSquad.mapIndexed { idx, name ->
            val oldOpt = existingOpts.getOrNull(idx)
            if (oldOpt != null) {
                oldOpt.copy(name = name)
            } else {
                TeamPlayerOption(
                    id = "treg_${reg.id}_p_${idx + 1}_${UUID.randomUUID().toString().take(4)}",
                    name = name,
                    role = "ALL_ROUNDER",
                    permanentPlayerId = null,
                )
            }
        }
        updateTeamRegistrationSquadOptions(tournamentId, regId, updatedOpts)
    }

    suspend fun updateTeamRegistrationSquadOptions(
        tournamentId: String,
        regId: String,
        squadPlayers: List<TeamPlayerOption>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val cleanPlayers = squadPlayers.filter { it.name.isNotBlank() }.mapIndexed { idx, opt ->
            val stableId = opt.id.takeIf { it.isNotBlank() } ?: "treg_${regId}_p_${idx + 1}_${UUID.randomUUID().toString().take(4)}"
            opt.copy(id = stableId, name = opt.name.trim())
        }
        val cleanNames = cleanPlayers.map { it.name }
        val existingReg = overview.registrations.firstOrNull { it.id == regId }
        val oldOptsById = existingReg?.resolvedSquadPlayers().orEmpty().associateBy { it.id }

        val renamedPairs = cleanPlayers.mapNotNull { newOpt ->
            val oldOpt = oldOptsById[newOpt.id]
            if (oldOpt != null && oldOpt.name != newOpt.name) oldOpt to newOpt else null
        }

        // Propagate renames FIRST while existing registration still has old names
        for ((oldOpt, newOpt) in renamedPairs) {
            updatePlayerName(
                target = PlayerEditTarget.TournamentSquadMember(
                    tournamentId = tournamentId,
                    regId = regId,
                    teamPlayerId = oldOpt.id,
                ),
                newName = newOpt.name,
            ).getOrElse { throw it }
        }

        val latestEntity = tournamentDao.getTournamentById(tournamentId) ?: entity
        val latestOverview = latestEntity.toOverview()
        val renamedOldToNew = renamedPairs.associate { (oldOpt, newOpt) -> oldOpt.name.lowercase() to newOpt.name }
        val updatedRegs = latestOverview.registrations.map { reg ->
            if (reg.id == regId) {
                val nextCaptain = if (
                    reg.captainName.isNotBlank() &&
                    renamedOldToNew.containsKey(reg.captainName.trim().lowercase())
                ) {
                    renamedOldToNew[reg.captainName.trim().lowercase()]!!
                } else {
                    reg.captainName
                }
                reg.copy(
                    captainName = nextCaptain,
                    squadNames = cleanNames,
                    squadPlayers = cleanPlayers,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            } else reg
        }
        val updatedConfig = latestOverview.config.copy(registrations = updatedRegs)
        tournamentDao.upsertTournament(
            latestEntity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun submitParticipationRequest(
        tournamentId: String,
        teamSlot: SelectedTeamSlot?,
        teamName: String,
        captainName: String,
        captainMobile: String,
        playerCount: Int,
        note: String,
    ): Result<Unit> {
        val cleanName = TeamSelectionEngine.normalizeTeamName(teamSlot?.name ?: teamName)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Enter your team name."))
        if (captainName.trim().isBlank()) return Result.failure(IllegalArgumentException("Enter captain name."))
        if (captainMobile.trim().length < 6) return Result.failure(IllegalArgumentException("Enter a valid contact mobile."))

        val localEntity = tournamentDao.getTournamentById(tournamentId)
        val reqId = "req_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val uid = currentUid()

        if (uid != null && (localEntity == null || localEntity.visibility == MatchVisibility.PUBLIC.name)) {
            val remoteRes = kotlinx.coroutines.withTimeoutOrNull(6000L) {
                firestoreRepo.submitTournamentParticipationRequest(
                    tournamentId = tournamentId,
                    requestId = reqId,
                    teamName = cleanName,
                    teamId = teamSlot?.takeIf { it.isExisting }?.teamId,
                    captainName = captainName.trim(),
                    captainMobile = captainMobile.trim(),
                    playerCount = playerCount.coerceIn(2, 25),
                    note = note.trim(),
                )
            } ?: Result.failure(IllegalStateException("Request timed out. Please check your internet connection."))
            if (remoteRes.isFailure && localEntity == null) {
                return remoteRes
            }
        } else if (localEntity == null) {
            return Result.failure(IllegalStateException("Sign in with Google to submit participation requests to other organizers."))
        }

        // Also mirror locally if organizer/creator is testing or offline on own device
        if (localEntity != null) {
            val overview = localEntity.toOverview()
            if (overview.registrations.none { it.teamName.equals(cleanName, ignoreCase = true) }) {
                val squad = teamSlot?.players?.map { it.name }?.filter { it.isNotBlank() }.orEmpty()
                val reg = TournamentRegistration(
                    id = reqId,
                    teamId = teamSlot?.takeIf { it.isExisting }?.teamId,
                    teamName = cleanName,
                    shortName = teamSlot?.shortName ?: TeamSelectionEngine.deriveShortName(cleanName),
                    city = teamSlot?.city.orEmpty(),
                    isExistingTeam = teamSlot?.isExisting == true,
                    captainName = captainName.trim(),
                    captainMobile = captainMobile.trim(),
                    captainUid = uid,
                    status = RegistrationStatus.REQUESTED,
                    agreedFeeInr = localEntity.entryFeeInr,
                    squadNames = squad,
                    notes = note.trim(),
                )
                val updatedConfig = overview.config.copy(registrations = overview.registrations + reg)
                val updatedEntity = localEntity.copy(
                    extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                    syncState = LocalSyncState.PENDING_SYNC.name,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                tournamentDao.upsertTournament(updatedEntity)
                enqueueSync("TOURNAMENT", tournamentId)
                runCatching {
                    notificationDispatcher.onLocalParticipationRequestSubmitted(
                        tournamentId = tournamentId,
                        tournamentName = localEntity.name,
                        teamName = cleanName,
                        requestId = reqId,
                        tournamentOwnerUid = localEntity.ownerUid,
                        ext = updatedConfig,
                    )
                }
            }
        }
        return Result.success(Unit)
    }

    suspend fun processRemoteParticipationRequest(
        tournamentId: String,
        request: FirestoreTournamentRequest,
        targetStatus: RegistrationStatus,
        overrideAdvanceCheck: Boolean = false,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val config = overview.config

        if (targetStatus == RegistrationStatus.CONFIRMED) {
            val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
            if (confirmedCount >= config.maxTeams) {
                return Result.failure(IllegalStateException("Tournament is full ($confirmedCount/${config.maxTeams} confirmed)."))
            }
            if (config.advanceRequired && config.requiredAdvanceInr > 0 && !overrideAdvanceCheck) {
                val existingPaid = overview.registrations.firstOrNull {
                    it.id == request.id || it.teamName.equals(request.teamName, ignoreCase = true)
                }?.let { reg ->
                    overview.financialSummary.teamBreakdowns.firstOrNull { it.registration.id == reg.id }?.netReceivedInr ?: 0
                } ?: 0
                if (existingPaid < config.requiredAdvanceInr) {
                    return Result.failure(
                        IllegalStateException("ADVANCE_REQUIRED:₹${config.requiredAdvanceInr} advance not yet recorded for ${request.teamName}.")
                    )
                }
            }
        }

        val remoteStatus = when (targetStatus) {
            RegistrationStatus.CONFIRMED -> "CONFIRMED"
            RegistrationStatus.WAITLISTED -> "WAITLISTED"
            RegistrationStatus.REJECTED -> "REJECTED"
            else -> "PENDING"
        }
        firestoreRepo.updateTournamentRequestStatus(tournamentId, request.id, remoteStatus)

        val existingIdx = overview.registrations.indexOfFirst {
            it.id == request.id || it.teamName.equals(request.teamName, ignoreCase = true)
        }
        val updatedRegs = if (existingIdx >= 0) {
            overview.registrations.mapIndexed { idx, reg ->
                if (idx == existingIdx) {
                    reg.copy(
                        status = targetStatus,
                        captainName = request.captainName.ifBlank { reg.captainName },
                        captainMobile = request.captainMobile.ifBlank { reg.captainMobile },
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                } else reg
            }
        } else {
            overview.registrations + TournamentRegistration(
                id = request.id,
                teamId = request.teamId,
                teamName = request.teamName.trim(),
                shortName = TeamSelectionEngine.deriveShortName(request.teamName),
                isExistingTeam = !request.teamId.isNullOrBlank(),
                captainName = request.captainName,
                captainMobile = request.captainMobile,
                captainUid = request.userId,
                status = targetStatus,
                agreedFeeInr = entity.entryFeeInr,
                notes = request.note.orEmpty(),
            )
        }
        val confirmedNames = updatedRegs.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName }
        val updatedConfig = config.copy(registrations = updatedRegs)
        val updatedEntity = entity.copy(
            teamsJson = CricHubJson.encodeStringList(confirmedNames),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        val updatedOverview = updatedEntity.toOverview()
        val updatedReg = updatedOverview.registrations.firstOrNull {
            it.id == request.id || it.teamName.equals(request.teamName, ignoreCase = true)
        }
        if (updatedReg != null) {
            runCatching {
                notificationDispatcher.onRegistrationUpdated(updatedOverview, updatedReg, null)
            }
        }
        return Result.success(Unit)
    }

    suspend fun recordTournamentTransaction(
        tournamentId: String,
        kind: TransactionKind,
        amountInr: Int,
        teamRegId: String? = null,
        category: String = "",
        method: PaymentMethod = PaymentMethod.CASH,
        referenceNote: String = "",
        isPlanned: Boolean = false,
    ): Result<TournamentTransaction> {
        if (amountInr <= 0) return Result.failure(IllegalArgumentException("Amount must be greater than ₹0."))
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val reg = teamRegId?.let { id -> overview.registrations.firstOrNull { it.id == id } }
        val tx = TournamentTransaction(
            id = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            kind = kind,
            amountInr = amountInr,
            teamRegId = reg?.id,
            teamName = reg?.teamName,
            category = category.trim().ifBlank { kind.label },
            method = method,
            referenceNote = referenceNote.trim(),
            timestampMillis = System.currentTimeMillis(),
            recordedByUid = currentUid(),
            isPlanned = isPlanned,
        )
        val updatedConfig = overview.config.copy(
            transactions = overview.transactions + tx,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(tx)
    }

    suspend fun reverseTournamentTransaction(
        tournamentId: String,
        originalTxId: String,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val orig = overview.transactions.firstOrNull { it.id == originalTxId }
            ?: return Result.failure(IllegalStateException("Transaction not found."))
        if (overview.transactions.any { it.reversesTxId == originalTxId } || orig.reversesTxId != null) {
            return Result.failure(IllegalStateException("This entry has already been reversed."))
        }
        val reversal = TournamentTransaction(
            id = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            kind = orig.kind,
            amountInr = orig.amountInr,
            teamRegId = orig.teamRegId,
            teamName = orig.teamName,
            category = "Reversal: ${orig.category.ifBlank { orig.kind.label }}",
            method = orig.method,
            referenceNote = "Reverses entry",
            timestampMillis = System.currentTimeMillis(),
            recordedByUid = currentUid(),
            isPlanned = orig.isPlanned,
            reversesTxId = orig.id,
        )
        val updatedConfig = overview.config.copy(
            transactions = overview.transactions + reversal,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun generateAndSaveFixtures(
        tournamentId: String,
        format: TournamentFormat,
        startDateLabel: String,
        firstTimeSlot: String,
        randomizeSeeding: Boolean,
        publishImmediately: Boolean,
        setupMode: FixtureSetupMode? = null,
        allowOverwriteManual: Boolean = false,
    ): Result<List<TournamentFixture>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val hasStartedOrCompleted = overview.fixtures.any { it.isCompleted || !it.linkedMatchId.isNullOrBlank() }
        if (hasStartedOrCompleted) {
            return Result.failure(IllegalStateException("Cannot regenerate fixtures after a match has already started or completed."))
        }
        val hasManualFixtures = overview.fixtures.any { it.manualCreated }
        if (hasManualFixtures && !allowOverwriteManual) {
            return Result.failure(IllegalStateException("Manual fixtures already exist. Confirm replacement or edit fixtures individually."))
        }
        val confirmedRegs = overview.registrations.filter { it.status == RegistrationStatus.CONFIRMED }
        val teamNames = if (confirmedRegs.isNotEmpty()) confirmedRegs.map { it.teamName } else overview.teams
        if (teamNames.size < 2) {
            return Result.failure(IllegalStateException("Confirm at least 2 teams before generating fixtures."))
        }
        val generatedRaw = TournamentEngine.generateFixtures(
            teams = teamNames,
            format = format,
            oversQuota = entity.oversPerMatch,
            defaultVenue = entity.venue,
            registrations = confirmedRegs,
            startDateLabel = startDateLabel.ifBlank { entity.startDateLabel },
            firstTimeSlot = firstTimeSlot,
            extraGrounds = overview.config.location.extraGrounds,
            randomizeSeeding = randomizeSeeding,
        )
        val generated = TournamentEngine.assignDaysToGeneratedFixtures(
            fixtures = generatedRaw,
            scheduleConfig = overview.config.scheduleConfig,
            defaultStartDateLabel = startDateLabel.ifBlank { entity.startDateLabel },
        )
        val nextSetupMode = setupMode ?: overview.config.fixtureSetupMode.let {
            if (it == FixtureSetupMode.MANUAL) FixtureSetupMode.AUTO_AND_CUSTOMIZE else it
        }
        val updatedConfig = overview.config.copy(
            fixturesPublished = publishImmediately || overview.config.fixturesPublished,
            fixtureSetupMode = nextSetupMode,
        )
        val nextStatus = if (publishImmediately && overview.status == TournamentStatus.REGISTRATION_OPEN) {
            TournamentStatus.ONGOING.name
        } else {
            entity.status
        }
        val updatedEntity = entity.copy(
            format = format.name,
            status = nextStatus,
            fixturesJson = CricHubJson.encodeTournamentFixtures(generated),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onFixturesUpdated(
                overview = updatedEntity.toOverview(),
                previousFixtures = overview.fixtures,
                newlyPublished = !overview.config.fixturesPublished && updatedConfig.fixturesPublished,
            )
        }
        return Result.success(generated)
    }

    suspend fun updateTournamentSchedule(
        tournamentId: String,
        setupMode: FixtureSetupMode,
        scheduleConfig: TournamentScheduleConfig,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val sanitizedDays = scheduleConfig.days
            .sortedBy { it.dayNumber }
            .mapIndexed { idx, d -> d.copy(dayNumber = idx + 1, dateLabel = d.dateLabel.trim().ifBlank { "Day ${idx + 1}" }) }
        val nextSchedule = scheduleConfig.copy(days = sanitizedDays)
        val dayMap = sanitizedDays.associateBy { it.dayNumber }
        val syncedFixtures = overview.fixtures.map { fx ->
            val matchingDay = dayMap[fx.dayNumber]
            if (!fx.isCompleted && fx.linkedMatchId.isNullOrBlank() && matchingDay != null) {
                fx.copy(dateLabel = matchingDay.dateLabel)
            } else fx
        }
        val updatedConfig = overview.config.copy(
            fixtureSetupMode = setupMode,
            scheduleConfig = nextSchedule,
        )
        val firstDayDate = sanitizedDays.firstOrNull()?.dateLabel?.takeIf { it.isNotBlank() }
        val lastDayDate = sanitizedDays.lastOrNull()?.dateLabel?.takeIf { it.isNotBlank() }
        tournamentDao.upsertTournament(
            entity.copy(
                startDateLabel = firstDayDate ?: entity.startDateLabel,
                endDateLabel = lastDayDate ?: entity.endDateLabel,
                fixturesJson = CricHubJson.encodeTournamentFixtures(syncedFixtures),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun addOrUpdateManualFixture(
        tournamentId: String,
        fixture: TournamentFixture,
        slotA: FixtureSlotSpec? = null,
        slotB: FixtureSlotSpec? = null,
        publishIfRequested: Boolean? = null,
    ): Result<TournamentFixture> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val existingIdx = overview.fixtures.indexOfFirst { it.id == fixture.id }
        val isEdit = existingIdx >= 0
        if (isEdit) {
            val prev = overview.fixtures[existingIdx]
            if (prev.isCompleted || !prev.linkedMatchId.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Started or completed matches cannot be modified."))
            }
        }
        val assignedNumber = if (isEdit) fixture.matchNumber else (overview.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1
        var prepared = fixture.copy(
            matchNumber = assignedNumber,
            manualCreated = true,
        )
        if (slotA != null) {
            val (nameA, srcLabelA) = TournamentEngine.buildSlotDisplayLabel(
                slotType = slotA.slotType,
                teamName = slotA.teamName,
                sourceFixtureId = slotA.sourceFixtureId,
                groupName = slotA.groupName,
                position = slotA.position,
                allFixtures = overview.fixtures,
            )
            prepared = prepared.copy(
                teamAName = nameA,
                teamARegId = if (slotA.slotType == FixtureSlotType.EXISTING_TEAM) slotA.teamRegId else null,
                teamASlotType = slotA.slotType,
                teamASourceFixtureId = if (slotA.slotType in setOf(FixtureSlotType.WINNER_OF_FIXTURE, FixtureSlotType.LOSER_OF_FIXTURE)) slotA.sourceFixtureId else null,
                teamASourceLabel = srcLabelA,
                teamASourceGroup = if (slotA.slotType == FixtureSlotType.GROUP_QUALIFIER) slotA.groupName else null,
                teamASourcePosition = slotA.position,
            )
        }
        if (slotB != null) {
            val (nameB, srcLabelB) = TournamentEngine.buildSlotDisplayLabel(
                slotType = slotB.slotType,
                teamName = slotB.teamName,
                sourceFixtureId = slotB.sourceFixtureId,
                groupName = slotB.groupName,
                position = slotB.position,
                allFixtures = overview.fixtures,
            )
            prepared = prepared.copy(
                teamBName = nameB,
                teamBRegId = if (slotB.slotType == FixtureSlotType.EXISTING_TEAM) slotB.teamRegId else null,
                teamBSlotType = slotB.slotType,
                teamBSourceFixtureId = if (slotB.slotType in setOf(FixtureSlotType.WINNER_OF_FIXTURE, FixtureSlotType.LOSER_OF_FIXTURE)) slotB.sourceFixtureId else null,
                teamBSourceLabel = srcLabelB,
                teamBSourceGroup = if (slotB.slotType == FixtureSlotType.GROUP_QUALIFIER) slotB.groupName else null,
                teamBSourcePosition = slotB.position,
            )
        }
        val dayMatch = overview.config.scheduleConfig.days.firstOrNull { it.dayNumber == prepared.dayNumber }
        if (prepared.dateLabel.isBlank() || prepared.dateLabel == "TBD") {
            prepared = prepared.copy(
                dateLabel = dayMatch?.dateLabel?.takeIf { it.isNotBlank() } ?: entity.startDateLabel,
            )
        }
        val validationError = TournamentEngine.validateManualFixture(
            candidate = prepared,
            existingFixtures = overview.fixtures,
            tournamentFormat = overview.format,
            isEdit = isEdit,
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val updatedList = if (isEdit) {
            overview.fixtures.mapIndexed { idx, old -> if (idx == existingIdx) prepared else old }
        } else {
            overview.fixtures + prepared
        }
        val resolvedList = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedList,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        val nextMode = if (overview.config.fixtureSetupMode == FixtureSetupMode.AUTO_GENERATE && !isEdit) {
            FixtureSetupMode.AUTO_AND_CUSTOMIZE
        } else overview.config.fixtureSetupMode
        val updatedConfig = overview.config.copy(
            fixturesPublished = publishIfRequested ?: overview.config.fixturesPublished,
            fixtureSetupMode = nextMode,
        )
        val updatedEntity = entity.copy(
            fixturesJson = CricHubJson.encodeTournamentFixtures(resolvedList),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onFixturesUpdated(
                overview = updatedEntity.toOverview(),
                previousFixtures = overview.fixtures,
                newlyPublished = !overview.config.fixturesPublished && updatedConfig.fixturesPublished,
            )
        }
        return Result.success(resolvedList.firstOrNull { it.id == prepared.id } ?: prepared)
    }

    suspend fun reorderTournamentFixtures(
        tournamentId: String,
        reorderedFixtures: List<TournamentFixture>,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val reordered = TournamentEngine.reorderFixturesChronologically(reorderedFixtures)
        val resolved = TournamentEngine.resolveFixtureProgression(
            fixtures = reordered,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun rescheduleTournamentFixture(
        tournamentId: String,
        fixtureId: String,
        dayNumber: Int,
        dateLabel: String,
        timeSlotLabel: String,
        venue: String,
        cascadeShifts: List<CascadeScheduleShift> = emptyList(),
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val target = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (target.isCompleted || !target.linkedMatchId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Started or completed matches cannot be rescheduled."))
        }
        val shiftById = cascadeShifts.associateBy { it.fixtureId }
        val updated = overview.fixtures.map { fx ->
            when {
                fx.id == fixtureId -> fx.copy(
                    dayNumber = dayNumber.coerceAtLeast(1),
                    dateLabel = dateLabel.trim().ifBlank { fx.dateLabel },
                    timeSlotLabel = timeSlotLabel.trim(),
                    venue = venue.trim().ifBlank { fx.venue },
                )
                shiftById.containsKey(fx.id) && !fx.isTerminalStatus && fx.linkedMatchId.isNullOrBlank() -> {
                    val shift = shiftById.getValue(fx.id)
                    fx.copy(
                        dayNumber = shift.newDayNumber.coerceAtLeast(1),
                        dateLabel = shift.newDateLabel.ifBlank { fx.dateLabel },
                        timeSlotLabel = shift.newTimeSlotLabel.ifBlank { fx.timeSlotLabel },
                    )
                }
                else -> fx
            }
        }
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(updated),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun deleteUnstartedFixture(
        tournamentId: String,
        fixtureId: String,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val target = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (target.isCompleted || !target.linkedMatchId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Started or completed fixtures cannot be removed."))
        }
        val remaining = overview.fixtures
            .filterNot { it.id == fixtureId }
            .map { fx ->
                var next = fx
                if (fx.teamASourceFixtureId == fixtureId) {
                    next = next.copy(
                        teamASourceFixtureId = null,
                        teamASlotType = FixtureSlotType.TBD,
                        teamASourceLabel = "TBD",
                        teamAName = "TBD",
                        teamARegId = null,
                    )
                }
                if (fx.teamBSourceFixtureId == fixtureId) {
                    next = next.copy(
                        teamBSourceFixtureId = null,
                        teamBSlotType = FixtureSlotType.TBD,
                        teamBSourceLabel = "TBD",
                        teamBName = "TBD",
                        teamBRegId = null,
                    )
                }
                next
            }
        val renumbered = TournamentEngine.renumberFixtures(remaining)
        val resolved = TournamentEngine.resolveFixtureProgression(renumbered, overview.teams, overview.registrations)
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun applyFixtureStatus(
        tournamentId: String,
        fixtureId: String,
        status: FixtureStatus,
        awardedWinnerName: String? = null,
        note: String = "",
        rescheduledDateLabel: String? = null,
        rescheduledTimeLabel: String? = null,
    ): Result<List<ProgressionConflict>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val target = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (target.isCompleted && target.effectiveStatus == FixtureStatus.COMPLETED && !target.linkedMatchId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Match already completed on scorecard."))
        }
        val updatedFx = TournamentEngine.applyFixtureStatusOutcome(
            fixture = target,
            newStatus = status,
            awardedWinnerName = awardedWinnerName,
            note = note,
            rescheduledDateLabel = rescheduledDateLabel,
            rescheduledTimeLabel = rescheduledTimeLabel,
        )
        val updatedList = overview.fixtures.map { if (it.id == fixtureId) updatedFx else it }
        val progressed = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedList,
            teams = overview.teams,
            registrations = overview.registrations,
            preserveStartedMatches = true,
        )
        val conflicts = TournamentEngine.detectDownstreamProgressionConflicts(
            upstreamFixtureId = fixtureId,
            fixtures = progressed,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(progressed),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(conflicts)
    }

    suspend fun resolveFixtureProgressionConflict(
        tournamentId: String,
        conflict: ProgressionConflict,
        action: ProgressionResolutionAction,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val downstreamBefore = overview.fixtures.firstOrNull { it.id == conflict.downstreamFixtureId }
        val updatedFixtures = TournamentEngine.applyProgressionConflictResolution(
            fixtures = overview.fixtures,
            conflict = conflict,
            action = action,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(updatedFixtures),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        if (action == ProgressionResolutionAction.RESET_DOWNSTREAM_TO_SCHEDULED && downstreamBefore?.linkedMatchId != null) {
            val linkedMatch = matchDao.getMatchById(downstreamBefore.linkedMatchId)
            if (linkedMatch != null) {
                matchDao.upsertMatch(
                    linkedMatch.copy(
                        fixtureId = null,
                        status = MatchStatus.ABANDONED.name,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                enqueueSync("MATCH", linkedMatch.id)
            }
        }
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun saveManualOrUpdatedFixture(
        tournamentId: String,
        fixture: TournamentFixture,
        publishIfRequested: Boolean? = null,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val existingIdx = overview.fixtures.indexOfFirst { it.id == fixture.id }
        val updatedList = if (existingIdx >= 0) {
            overview.fixtures.mapIndexed { idx, old -> if (idx == existingIdx) fixture else old }
        } else {
            overview.fixtures + fixture.copy(
                matchNumber = (overview.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1,
                manualCreated = true,
            )
        }
        val resolvedList = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedList,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        val updatedConfig = if (publishIfRequested != null) {
            overview.config.copy(fixturesPublished = publishIfRequested)
        } else {
            overview.config
        }
        val updatedEntity = entity.copy(
            fixturesJson = CricHubJson.encodeTournamentFixtures(resolvedList),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onFixturesUpdated(
                overview = updatedEntity.toOverview(),
                previousFixtures = overview.fixtures,
                newlyPublished = !overview.config.fixturesPublished && updatedConfig.fixturesPublished,
            )
        }
    }

    suspend fun setFixturesPublished(tournamentId: String, published: Boolean) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(fixturesPublished = published)
        val updatedEntity = entity.copy(
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        if (!overview.config.fixturesPublished && published) {
            runCatching {
                notificationDispatcher.onFixturesUpdated(
                    overview = updatedEntity.toOverview(),
                    previousFixtures = overview.fixtures,
                    newlyPublished = true,
                )
            }
        }
    }

    suspend fun deleteTournamentFixture(tournamentId: String, fixtureId: String) {
        deleteUnstartedFixture(tournamentId, fixtureId).getOrThrow()
    }

    suspend fun updateTournamentFixtures(tournamentId: String, fixtures: List<TournamentFixture>) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val resolved = TournamentEngine.resolveFixtureProgression(fixtures, overview.teams, overview.registrations)
        val updatedEntity = entity.copy(
            fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onFixturesUpdated(
                overview = updatedEntity.toOverview(),
                previousFixtures = overview.fixtures,
                newlyPublished = false,
            )
        }
    }

    suspend fun updateTournamentTeamsAndRegenerate(tournamentId: String, teams: List<String>) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val preserveManual = overview.config.fixtureSetupMode == FixtureSetupMode.MANUAL ||
            overview.fixtures.any { it.manualCreated || it.isCompleted || !it.linkedMatchId.isNullOrBlank() }
        val fixtures = if (preserveManual) {
            TournamentEngine.resolveFixtureProgression(overview.fixtures, teams, overview.registrations)
        } else {
            TournamentEngine.generateFixtures(
                teams = teams,
                format = overview.format,
                oversQuota = entity.oversPerMatch,
                defaultVenue = entity.venue,
                registrations = overview.registrations,
            )
        }
        tournamentDao.upsertTournament(
            entity.copy(
                teamsJson = CricHubJson.encodeStringList(teams),
                fixturesJson = CricHubJson.encodeTournamentFixtures(fixtures),
                status = if (fixtures.isNotEmpty()) TournamentStatus.ONGOING.name else TournamentStatus.REGISTRATION_OPEN.name,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentExpenses(tournamentId: String, expenses: List<TournamentExpenseItem>) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        tournamentDao.upsertTournament(
            entity.copy(
                expensesJson = CricHubJson.encodeTournamentExpenses(expenses),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentBanner(
        tournamentId: String,
        bannerUrl: String?,
        posterConfig: TournamentPosterConfig? = null,
        allowClear: Boolean = false,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = if (posterConfig != null) {
            overview.config.copy(posterConfig = posterConfig)
        } else {
            overview.config
        }
        val normalizedBanner = com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(bannerUrl)
        val fallbackDefaultBanner = com.crichub.app.core.common.MediaUrlResolver.defaultTournamentPresetUri(
            category = overview.category,
            playingFormat = overview.playingFormat,
            ballType = overview.ballType,
        )
        val resolvedBanner = if (allowClear) {
            normalizedBanner ?: fallbackDefaultBanner
        } else {
            normalizedBanner ?: entity.bannerUrl ?: fallbackDefaultBanner
        }
        tournamentDao.upsertTournament(
            entity.copy(
                bannerUrl = resolvedBanner,
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentSettings(
        tournamentId: String,
        name: String,
        status: TournamentStatus,
        organizerContactName: String,
        organizerMobile: String,
        squadPolicy: SquadPolicy,
        registrationOpen: Boolean,
        fixturesPublished: Boolean,
        publicShowPhone: Boolean,
        publicShowWhatsapp: Boolean,
        publicShowName: Boolean,
        coOrganizerUids: List<String> = emptyList(),
        playingFormat: PlayingFormat? = null,
        playingConditions: PlayingConditions? = null,
        formatChangeReason: String? = null,
        allowAdminOverrideAfterStart: Boolean = false,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val isOwnerActor = resolveRoleForTournament(entity) == TournamentRole.OWNER
        val overview = entity.toOverview()
        val hasStartedMatches = overview.fixtures.any { !it.linkedMatchId.isNullOrBlank() }
        val requestedFormat = playingFormat ?: overview.playingFormat
        val requestedConditions = playingConditions ?: overview.playingConditions
        val formatChanged = requestedFormat != overview.playingFormat
        val conditionsChanged = requestedConditions != overview.playingConditions
        val canModifyFormat = !hasStartedMatches || allowAdminOverrideAfterStart

        val nextFormat = if (canModifyFormat) requestedFormat else overview.playingFormat
        val nextConditions = if (canModifyFormat) {
            if (requestedConditions.format == PlayingFormat.NOT_SPECIFIED && nextFormat != PlayingFormat.NOT_SPECIFIED) {
                requestedConditions.copy(format = nextFormat)
            } else requestedConditions
        } else {
            overview.playingConditions
        }

        val updatedAuditLog = if (canModifyFormat && (formatChanged || conditionsChanged)) {
            overview.config.formatAuditLog + com.crichub.app.domain.scoring.FormatChangeAuditEntry(
                previousFormat = overview.playingFormat.code,
                newFormat = nextFormat.code,
                reason = formatChangeReason?.trim().orEmpty().ifBlank {
                    if (hasStartedMatches) "Administrative format correction after matches started" else "Updated in tournament settings"
                },
                changedByUid = currentUid(),
            )
        } else {
            overview.config.formatAuditLog
        }

        val effectiveCoOrgs = if (isOwnerActor) coOrganizerUids else overview.config.organizer.coOrganizerUids
        val updatedConfig = overview.config.copy(
            squadPolicy = squadPolicy,
            registrationOpen = registrationOpen,
            fixturesPublished = fixturesPublished,
            playingFormat = nextFormat,
            playingConditions = nextConditions,
            formatAuditLog = updatedAuditLog,
            organizer = overview.config.organizer.copy(
                contactName = organizerContactName.trim(),
                primaryMobile = organizerMobile.trim(),
                publicShowPhone = publicShowPhone,
                publicShowWhatsapp = publicShowWhatsapp,
                publicShowName = publicShowName,
                coOrganizerUids = effectiveCoOrgs,
            ),
        )
        val updatedEntity = entity.copy(
            name = name.trim().ifBlank { entity.name },
            status = status.name,
            visibility = if (status == TournamentStatus.DRAFT) MatchVisibility.PRIVATE.name else MatchVisibility.PUBLIC.name,
            isDraft = status == TournamentStatus.DRAFT,
            playingFormat = nextFormat.code,
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onTournamentSaved(overview, updatedEntity.toOverview())
        }
    }

    suspend fun publishDraftTournament(tournamentId: String) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            registrationOpen = true,
            draftStep = 1,
        )
        val updatedEntity = entity.copy(
            status = TournamentStatus.REGISTRATION_OPEN.name,
            visibility = MatchVisibility.PUBLIC.name,
            isDraft = false,
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onTournamentSaved(overview, updatedEntity.toOverview())
        }
    }

    suspend fun updateTournamentAwardsAndComplete(
        tournamentId: String,
        awards: TournamentAwardsConfig,
        prizesDistributed: Boolean,
        markCompleted: Boolean,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            awards = awards,
            prizes = overview.config.prizes.copy(prizesDistributed = prizesDistributed),
        )
        val updatedEntity = entity.copy(
            status = if (markCompleted) TournamentStatus.COMPLETED.name else entity.status,
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onTournamentAwardsAndCompleted(
                overview = updatedEntity.toOverview(),
                awards = awards,
                markCompleted = markCompleted && overview.status != TournamentStatus.COMPLETED,
            )
        }
    }

    suspend fun saveTournamentAnnouncements(
        tournamentId: String,
        announcements: List<TournamentAnnouncement>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            announcements = announcements.sortedWith(
                compareByDescending<TournamentAnnouncement> { it.pinned }.thenByDescending { it.createdAtMillis }
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateOrganizerPermissions(
        tournamentId: String,
        coOrganizerUids: List<String>,
        scorerUids: List<String>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOwner(entity).getOrThrow()
        val overview = entity.toOverview()
        val ownerUid = entity.ownerUid
        val cleanCoOrgs = coOrganizerUids.map { it.trim() }.filter { it.isNotBlank() && it != ownerUid }.distinct()
        val cleanScorers = scorerUids.map { it.trim() }.filter { it.isNotBlank() && it != ownerUid && it !in cleanCoOrgs }.distinct()
        val updatedConfig = overview.config.copy(
            organizer = overview.config.organizer.copy(
                coOrganizerUids = cleanCoOrgs,
                scorerUids = cleanScorers,
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun toggleTournamentArchive(tournamentId: String, archived: Boolean) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOperator(entity).getOrThrow()
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(archived = archived)
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun cancelTournament(tournamentId: String) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        requireTournamentOwner(entity).getOrThrow()
        val overview = entity.toOverview()
        if (overview.config.cancelled) return
        val updatedConfig = overview.config.copy(
            cancelled = true,
            registrationOpen = false,
        )
        val updatedEntity = entity.copy(
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onTournamentSaved(overview, updatedEntity.toOverview())
        }
    }

    suspend fun deleteTournament(tournamentId: String) = withContext(NonCancellable) {
        val existingTournament = tournamentDao.getTournamentById(tournamentId)
        val actorUid = currentUid()
        if (existingTournament != null && !actorUid.isNullOrBlank() && !existingTournament.ownerUid.isNullOrBlank()) {
            if (existingTournament.ownerUid != actorUid) {
                throw SecurityException("Only the tournament owner can delete ${existingTournament.name}.")
            }
        }
        deletedTournamentIds.update { it + tournamentId }
        pendingDao.deleteById("TOURNAMENT_$tournamentId")

        val linkedMatches = matchDao.getAllMatches().filter { it.tournamentId == tournamentId }
        for (match in linkedMatches) {
            deletedMatchIds.update { it + match.id }
            pendingDao.deleteById("MATCH_${match.id}")
            val deliveries = deliveryDao.getDeliveriesForMatch(match.id)
            for (delivery in deliveries) {
                pendingDao.deleteById("DELIVERY_${delivery.id}")
            }
            deliveryDao.deleteDeliveriesForMatch(match.id)
            matchPlayerDao.deletePlayersForMatch(match.id)
            matchDao.deleteMatch(match.id)
        }

        tournamentDao.deleteTournament(tournamentId)

        if (currentUid() != null) {
            val remoteResult = firestoreRepo.deleteTournamentCascade(tournamentId)
            if (remoteResult.isFailure) {
                enqueueSync("DELETE_TOURNAMENT", tournamentId)
            }
        }
    }

    suspend fun startTournamentFixtureMatch(
        tournamentId: String,
        fixtureId: String,
        tossWinner: String = "",
        tossDecision: String = "BAT",
    ): String {
        val t = tournamentDao.getTournamentById(tournamentId) ?: error("Tournament not found")
        checkTournamentPermission(t, currentUid()).getOrThrow()
        val overview = t.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId } ?: error("Fixture not found")
        if (!fx.linkedMatchId.isNullOrBlank()) return fx.linkedMatchId
        val linkedStatusMap = matchDao.getAllMatches()
            .filter { it.tournamentId == tournamentId }
            .associate { m ->
                m.id to (runCatching { MatchStatus.valueOf(m.status) }.getOrNull() ?: MatchStatus.LIVE)
            }
        val eligibility = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = fx,
            allFixtures = overview.fixtures,
            linkedMatchStatusById = linkedStatusMap,
        )
        require(eligibility.canStart) {
            eligibility.blockingReason ?: "Participants for ${fx.roundName} are not decided yet."
        }
        require(fx.isTeamsResolved) {
            "Participants for ${fx.roundName} are not decided yet."
        }
        require(!fx.isTerminalStatus && fx.effectiveStatus != FixtureStatus.POSTPONED) {
            "This fixture cannot be started while marked ${fx.effectiveStatus.label}."
        }
        val safeTossWinner = tossWinner.trim()
        require(safeTossWinner.equals(fx.teamAName, ignoreCase = true) || safeTossWinner.equals(fx.teamBName, ignoreCase = true)) {
            "Please select the toss winner before starting live scoring."
        }
        val normalizedTossWinner = if (safeTossWinner.equals(fx.teamAName, ignoreCase = true)) fx.teamAName else fx.teamBName
        val safeTossDecision = tossDecision.uppercase().takeIf { it == "BAT" || it == "BOWL" }
            ?: error("Please select Bat or Bowl after the toss.")
        val safeBattingFirst = if (safeTossDecision == "BAT") {
            normalizedTossWinner
        } else if (normalizedTossWinner.equals(fx.teamAName, ignoreCase = true)) {
            fx.teamBName
        } else {
            fx.teamAName
        }

        val allSavedTeams = teamDao.getAllTeamsOnce()
        val regA = overview.registrations.firstOrNull {
            (fx.teamARegId != null && it.id == fx.teamARegId) || it.teamName.equals(fx.teamAName, ignoreCase = true)
        }
        val regB = overview.registrations.firstOrNull {
            (fx.teamBRegId != null && it.id == fx.teamBRegId) || it.teamName.equals(fx.teamBName, ignoreCase = true)
        }
        val libTeamA = regA?.teamId?.let { id -> allSavedTeams.firstOrNull { it.id == id } }
            ?: allSavedTeams.firstOrNull { it.name.equals(fx.teamAName, ignoreCase = true) }
        val libTeamB = regB?.teamId?.let { id -> allSavedTeams.firstOrNull { it.id == id } }
            ?: allSavedTeams.firstOrNull { it.name.equals(fx.teamBName, ignoreCase = true) }

        val ppt = overview.config.playersPerTeam.coerceIn(2, 15)

        fun resolveStartPlayers(reg: TournamentRegistration?, libTeam: TeamEntity?): List<TeamPlayerOption> {
            val libOptions = libTeam?.let {
                CricHubJson.decodePlayers(it.playersJson).map { p ->
                    TeamPlayerOption(id = p.id, name = p.name, role = p.role, permanentPlayerId = p.permanentPlayerId)
                }
            }.orEmpty()
            val regPlayers = reg?.resolvedSquadPlayers()?.take(ppt).orEmpty()
            if (regPlayers.isEmpty()) return libOptions.take(ppt)
            val libById = libOptions.associateBy { it.id }
            return regPlayers.map { opt ->
                val libMatch = libById[opt.id]
                    ?: opt.permanentPlayerId?.let { pid -> libOptions.firstOrNull { it.permanentPlayerId == pid } }
                    ?: libOptions.singleOrNull { cand ->
                        cand.name.equals(opt.name, ignoreCase = true) &&
                            regPlayers.count { it.name.equals(opt.name, ignoreCase = true) } == 1
                    }
                if (libMatch != null) opt.copy(id = libMatch.id, name = libMatch.name, permanentPlayerId = libMatch.permanentPlayerId) else opt
            }
        }

        val teamPlayersA = resolveStartPlayers(regA, libTeamA)
        val teamPlayersB = resolveStartPlayers(regB, libTeamB)
        val squadA = teamPlayersA.map { it.name }
        val squadB = teamPlayersB.map { it.name }
        val effectiveOvers = (fx.ruleOverrides?.oversQuota ?: fx.oversQuota ?: t.oversPerMatch).coerceIn(1, 50)
        val effectiveRules = fx.ruleOverrides?.applyTo(overview.config.matchRules) ?: overview.config.matchRules
        val effectiveFormat = fx.ruleOverrides?.playingFormat ?: overview.playingFormat

        val matchId = createMatch(
            title = "${t.name} • ${fx.roundName}",
            matchType = MatchType.TOURNAMENT,
            ballType = overview.ballType,
            overs = effectiveOvers,
            playersPerTeam = ppt,
            venue = fx.venue.ifBlank { t.venue },
            scheduledTimeLabel = listOf(fx.dateLabel, fx.timeSlotLabel).filter { it.isNotBlank() }.joinToString(" · "),
            bannerUrl = t.bannerUrl,
            teamAName = fx.teamAName,
            teamBName = fx.teamBName,
            teamAId = libTeamA?.id ?: regA?.teamId,
            teamBId = libTeamB?.id ?: regB?.teamId,
            teamASquad = squadA,
            teamBSquad = squadB,
            teamAPlayers = teamPlayersA,
            teamBPlayers = teamPlayersB,
            tossWinner = normalizedTossWinner,
            tossDecision = safeTossDecision,
            battingFirstTeam = safeBattingFirst,
            tournamentId = tournamentId,
            fixtureId = fx.id,
            startImmediately = true,
            setupCompleted = true,
            visibility = MatchVisibility.PUBLIC,
            rules = effectiveRules,
            playingFormat = effectiveFormat,
            playingConditions = overview.playingConditions,
        )
        val updatedFixtures = overview.fixtures.map {
            if (it.id == fixtureId) it.copy(linkedMatchId = matchId, status = FixtureStatus.LIVE) else it
        }
        val nextStatus = if (overview.status == TournamentStatus.REGISTRATION_OPEN) {
            TournamentStatus.ONGOING.name
        } else {
            t.status
        }
        tournamentDao.upsertTournament(
            t.copy(
                status = nextStatus,
                fixturesJson = CricHubJson.encodeTournamentFixtures(updatedFixtures),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return matchId
    }

    suspend fun beginOrResumeFixtureMatchSetup(
        tournamentId: String,
        fixtureId: String,
    ): Result<String> = fixtureStartMutex.withLock {
        val t = tournamentDao.getTournamentById(tournamentId)
            ?: return@withLock Result.failure(IllegalStateException("Tournament not found."))
        checkTournamentPermission(t, currentUid()).getOrElse { return@withLock Result.failure(it) }
        val overview = t.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return@withLock Result.failure(IllegalStateException("Fixture not found."))
        val existingLinked = fx.linkedMatchId?.takeIf { it.isNotBlank() }
            ?: matchDao.getAllMatches().firstOrNull { it.tournamentId == tournamentId && it.fixtureId == fixtureId }?.id
        if (!existingLinked.isNullOrBlank()) {
            val existingLocal = matchDao.getMatchById(existingLinked)
            if (existingLocal == null && currentUid() != null) {
                val remoteMatch = firestoreRepo.fetchMatchOnce(existingLinked).getOrNull()
                if (remoteMatch != null) {
                    val deliveries = firestoreRepo.fetchMatchDeliveriesOnce(existingLinked).getOrDefault(emptyList())
                    importRemoteMatchIntoRoom(remoteMatch, deliveries)
                }
            }
            if (fx.linkedMatchId != existingLinked) {
                val syncedFixtures = overview.fixtures.map {
                    if (it.id == fixtureId) {
                        val nextStatus = if (existingLocal?.setupCompleted == true) FixtureStatus.LIVE else FixtureStatus.SETUP_IN_PROGRESS
                        it.copy(linkedMatchId = existingLinked, status = nextStatus)
                    } else it
                }
                tournamentDao.upsertTournament(
                    t.copy(
                        fixturesJson = CricHubJson.encodeTournamentFixtures(syncedFixtures),
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
            }
            return@withLock Result.success(existingLinked)
        }
        if (!fx.isTeamsResolved) {
            return@withLock Result.failure(IllegalStateException("Participants for ${fx.roundName} are not decided yet."))
        }
        if (fx.teamAName.equals(fx.teamBName, ignoreCase = true)) {
            return@withLock Result.failure(IllegalStateException("Fixture cannot match a team against itself."))
        }
        if (fx.isTerminalStatus || fx.effectiveStatus == FixtureStatus.POSTPONED) {
            return@withLock Result.failure(IllegalStateException("This fixture is marked ${fx.effectiveStatus.label} and cannot be started."))
        }
        val linkedStatusMap = matchDao.getAllMatches()
            .filter { it.tournamentId == tournamentId }
            .associate { m ->
                m.id to (runCatching { MatchStatus.valueOf(m.status) }.getOrNull() ?: MatchStatus.LIVE)
            }
        val eligibility = TournamentSchedulePlanner.evaluateMatchStartEligibility(
            fixture = fx,
            allFixtures = overview.fixtures,
            linkedMatchStatusById = linkedStatusMap,
        )
        if (!eligibility.canStart) {
            return@withLock Result.failure(
                IllegalStateException(eligibility.blockingReason ?: "This match cannot be started yet.")
            )
        }

        val allSavedTeams = teamDao.getAllTeamsOnce()
        val regA = overview.registrations.firstOrNull {
            (fx.teamARegId != null && it.id == fx.teamARegId) || it.teamName.equals(fx.teamAName, ignoreCase = true)
        }
        val regB = overview.registrations.firstOrNull {
            (fx.teamBRegId != null && it.id == fx.teamBRegId) || it.teamName.equals(fx.teamBName, ignoreCase = true)
        }
        val libTeamA = regA?.teamId?.let { id -> allSavedTeams.firstOrNull { it.id == id } }
            ?: allSavedTeams.firstOrNull { it.name.equals(fx.teamAName, ignoreCase = true) }
        val libTeamB = regB?.teamId?.let { id -> allSavedTeams.firstOrNull { it.id == id } }
            ?: allSavedTeams.firstOrNull { it.name.equals(fx.teamBName, ignoreCase = true) }

        val ppt = overview.config.playersPerTeam.coerceIn(2, 15)
        fun resolveStartPlayers(reg: TournamentRegistration?, libTeam: TeamEntity?): List<TeamPlayerOption> {
            val libOptions = libTeam?.let {
                CricHubJson.decodePlayers(it.playersJson).map { p ->
                    TeamPlayerOption(id = p.id, name = p.name, role = p.role, permanentPlayerId = p.permanentPlayerId)
                }
            }.orEmpty()
            val regPlayers = reg?.resolvedSquadPlayers()?.take(ppt).orEmpty()
            if (regPlayers.isEmpty()) return libOptions.take(ppt)
            val libById = libOptions.associateBy { it.id }
            return regPlayers.map { opt ->
                val libMatch = libById[opt.id]
                    ?: opt.permanentPlayerId?.let { pid -> libOptions.firstOrNull { it.permanentPlayerId == pid } }
                    ?: libOptions.singleOrNull { cand ->
                        cand.name.equals(opt.name, ignoreCase = true) &&
                            regPlayers.count { it.name.equals(opt.name, ignoreCase = true) } == 1
                    }
                if (libMatch != null) opt.copy(id = libMatch.id, name = libMatch.name, permanentPlayerId = libMatch.permanentPlayerId) else opt
            }
        }

        val teamPlayersA = resolveStartPlayers(regA, libTeamA)
        val teamPlayersB = resolveStartPlayers(regB, libTeamB)
        val effectiveOvers = (fx.ruleOverrides?.oversQuota ?: fx.oversQuota ?: t.oversPerMatch).coerceIn(1, 50)
        val effectiveRules = fx.ruleOverrides?.applyTo(overview.config.matchRules) ?: overview.config.matchRules
        val effectiveFormat = fx.ruleOverrides?.playingFormat ?: overview.playingFormat

        val matchId = createMatch(
            title = "${t.name} • ${fx.roundName}",
            matchType = MatchType.TOURNAMENT,
            ballType = overview.ballType,
            overs = effectiveOvers,
            playersPerTeam = ppt,
            venue = fx.venue.ifBlank { t.venue },
            scheduledTimeLabel = listOf(fx.dateLabel, fx.timeSlotLabel).filter { it.isNotBlank() }.joinToString(" · "),
            bannerUrl = t.bannerUrl,
            teamAName = fx.teamAName,
            teamBName = fx.teamBName,
            teamAId = libTeamA?.id ?: regA?.teamId,
            teamBId = libTeamB?.id ?: regB?.teamId,
            teamASquad = teamPlayersA.map { it.name },
            teamBSquad = teamPlayersB.map { it.name },
            teamAPlayers = teamPlayersA,
            teamBPlayers = teamPlayersB,
            tossWinner = "",
            tossDecision = "",
            battingFirstTeam = "",
            tournamentId = tournamentId,
            fixtureId = fx.id,
            startImmediately = false,
            setupCompleted = false,
            visibility = MatchVisibility.PUBLIC,
            rules = effectiveRules,
            playingFormat = effectiveFormat,
            playingConditions = overview.playingConditions,
        )
        val updatedFixtures = overview.fixtures.map {
            if (it.id == fixtureId) it.copy(linkedMatchId = matchId, status = FixtureStatus.SETUP_IN_PROGRESS) else it
        }
        val nextStatus = if (overview.status == TournamentStatus.REGISTRATION_OPEN) {
            TournamentStatus.ONGOING.name
        } else {
            t.status
        }
        tournamentDao.upsertTournament(
            t.copy(
                status = nextStatus,
                fixturesJson = CricHubJson.encodeTournamentFixtures(updatedFixtures),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        Result.success(matchId)
    }

    suspend fun updateTournamentExpectedTeamsCount(
        tournamentId: String,
        expectedTeams: Int,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val safeExpected = expectedTeams.coerceIn(2, 128)
        val updatedConfig = overview.config.copy(
            maxTeams = safeExpected,
            fixtureConfig = overview.config.fixtureConfig.copy(expectedTeamCount = safeExpected),
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                action = "EXPECTED_TEAMS_UPDATED",
                reason = "Organizer updated expected team count to $safeExpected",
                details = "Existing registrations, payments, and completed fixtures preserved.",
                actorUid = currentUid(),
            ),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun generateFixturesFromConfig(
        tournamentId: String,
        config: TournamentFixtureConfig,
        autoAssignMode: TeamAssignmentMode,
        publishImmediately: Boolean,
        preserveStartedMatches: Boolean = true,
    ): Result<List<TournamentFixture>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val hasStartedOrCompleted = overview.fixtures.any { it.isTerminalStatus || !it.linkedMatchId.isNullOrBlank() }
        if (hasStartedOrCompleted && !preserveStartedMatches) {
            return Result.failure(IllegalStateException("Started or completed matches exist. Restructure safely preserving active matches."))
        }

        val normalizedDays = if (config.dayConfigs.size >= config.daysCount) {
            config.dayConfigs.sortedBy { it.dayNumber }.take(config.daysCount.coerceIn(1, 30))
        } else {
            FlexibleFixtureEngine.buildDefaultDayConfigs(
                daysCount = config.daysCount,
                startDateLabel = entity.startDateLabel,
                expectedTeamCount = config.expectedTeamCount,
                qualifiersPerDay = config.qualifiersPerDay,
                endDateLabel = overview.config.endDateLabel.ifBlank { entity.endDateLabel },
            )
        }
        val normalizedConfig = config.copy(
            expectedTeamCount = config.expectedTeamCount.coerceIn(2, 64),
            daysCount = config.daysCount.coerceIn(1, 30),
            dayConfigs = normalizedDays,
            finalMatchDay = config.finalMatchDay.coerceIn(1, config.daysCount.coerceIn(1, 30)),
        )

        val (resultFixtures, auditEntry) = if (hasStartedOrCompleted) {
            FlexibleFixtureEngine.applySafeFixtureRestructure(
                existingFixtures = overview.fixtures,
                newConfig = normalizedConfig,
                registrations = overview.registrations,
                oversQuota = normalizedConfig.defaultOversPerMatch.coerceIn(1, 50),
                defaultVenue = entity.venue,
                extraGrounds = overview.config.location.extraGrounds,
                actorUid = currentUid(),
                reason = "${normalizedConfig.template.label} restructure",
            )
        } else {
            val generated = FlexibleFixtureEngine.generateTemplateFixtures(
                config = normalizedConfig,
                registrations = overview.registrations,
                oversQuota = normalizedConfig.defaultOversPerMatch.coerceIn(1, 50),
                defaultVenue = entity.venue,
                extraGrounds = overview.config.location.extraGrounds,
                existingTeamNames = overview.teams,
                teamAssignmentMode = autoAssignMode,
                autoAssignTeams = normalizedConfig.autoPopulateFromConfirmed,
                startDateLabel = entity.startDateLabel,
                endDateLabel = overview.config.endDateLabel.ifBlank { entity.endDateLabel },
            )
            val entry = FixtureChangeAuditEntry(
                action = "FIXTURES_GENERATED",
                reason = "${normalizedConfig.template.label} · ${normalizedConfig.expectedTeamCount} teams · ${normalizedConfig.daysCount} day(s)",
                details = "${generated.size} fixtures built (${autoAssignMode.label})",
                actorUid = currentUid(),
            )
            generated to entry
        }

        val mappedFormat = when (normalizedConfig.template) {
            FixtureTemplate.LEAGUE -> TournamentFormat.LEAGUE
            FixtureTemplate.LEAGUE_KNOCKOUT -> TournamentFormat.GROUP_KNOCKOUT
            FixtureTemplate.CUSTOM -> TournamentFormat.CUSTOM
            FixtureTemplate.CLASSIC_KNOCKOUT,
            FixtureTemplate.DAY_WISE_KNOCKOUT -> TournamentFormat.KNOCKOUT
        }

        val updatedConfig = overview.config.copy(
            maxTeams = maxOf(overview.config.maxTeams, normalizedConfig.expectedTeamCount),
            fixturesPublished = publishImmediately || overview.config.fixturesPublished,
            fixtureConfig = normalizedConfig,
            scheduleConfig = overview.config.scheduleConfig.copy(
                mode = when (normalizedConfig.daysCount) {
                    1 -> TournamentScheduleMode.SINGLE_DAY
                    2 -> TournamentScheduleMode.TWO_DAY
                    3 -> TournamentScheduleMode.THREE_DAY
                    else -> TournamentScheduleMode.CUSTOM_MULTI_DAY
                },
                days = normalizedDays,
            ),
            fixtureAuditLog = overview.config.fixtureAuditLog + auditEntry,
        )
        val updatedEntity = entity.copy(
            format = mappedFormat.name,
            oversPerMatch = normalizedConfig.defaultOversPerMatch.coerceIn(1, 50),
            fixturesJson = CricHubJson.encodeTournamentFixtures(resultFixtures),
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        tournamentDao.upsertTournament(updatedEntity)
        enqueueSync("TOURNAMENT", tournamentId)
        runCatching {
            notificationDispatcher.onFixturesUpdated(
                overview = updatedEntity.toOverview(),
                previousFixtures = overview.fixtures,
                newlyPublished = !overview.config.fixturesPublished && updatedConfig.fixturesPublished,
            )
        }
        return Result.success(resultFixtures)
    }

    suspend fun assignTeamToFixtureSlot(
        tournamentId: String,
        fixtureId: String,
        slot: String, // "A" or "B"
        teamName: String,
        teamRegId: String? = null,
        lockSlot: Boolean = true,
        applyToMatchingSlotPlaceholder: Boolean = false,
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (fx.isCompleted || !fx.linkedMatchId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Started or completed matches cannot have slots reassigned."))
        }
        val cleanName = teamName.trim()
        val isClearing = cleanName.isBlank() || TournamentFixture.isSlotPlaceholderName(cleanName)
        val finalName = if (isClearing) "Assign Team" else cleanName
        val finalRegId = if (isClearing) null else (
            teamRegId ?: overview.registrations.firstOrNull {
                it.teamName.equals(cleanName, ignoreCase = true)
            }?.id
        )

        if (!isClearing) {
            val opponentName = if (slot == "A") fx.teamBName else fx.teamAName
            if (opponentName.equals(finalName, ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("$finalName cannot be scheduled to play against itself."))
            }
            if (!applyToMatchingSlotPlaceholder &&
                FlexibleFixtureEngine.isTeamBusyInOtherActiveFixture(
                    fixtures = overview.fixtures.filter { it.dayNumber == fx.dayNumber && it.roundIndex == fx.roundIndex },
                    candidateName = finalName,
                    candidateRegId = finalRegId,
                    targetFixtureId = fixtureId,
                )
            ) {
                return Result.failure(IllegalStateException("$finalName is already assigned in another active match of this round."))
            }
        }

        val placeholderToReplace = if (slot == "A") fx.teamAName.trim() else fx.teamBName.trim()
        val isPlaceholderPattern = Regex("^(?:Team )?Slot \\d+$", RegexOption.IGNORE_CASE).matches(placeholderToReplace)

        val updatedFixtures = overview.fixtures.map { item ->
            when {
                item.id == fixtureId -> {
                    if (slot == "A") {
                        item.copy(
                            teamAName = finalName,
                            teamARegId = finalRegId,
                            teamASlotType = FixtureSlotType.EXISTING_TEAM,
                            teamASourceFixtureId = null,
                            teamASourceLabel = null,
                            teamAReentryEventId = null,
                            slotALocked = lockSlot && !isClearing,
                        )
                    } else {
                        item.copy(
                            teamBName = finalName,
                            teamBRegId = finalRegId,
                            teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                            teamBSourceFixtureId = null,
                            teamBSourceLabel = null,
                            teamBReentryEventId = null,
                            slotBLocked = lockSlot && !isClearing,
                        )
                    }
                }
                applyToMatchingSlotPlaceholder && isPlaceholderPattern && !item.isCompleted && item.linkedMatchId.isNullOrBlank() -> {
                    var next = item
                    if (item.teamAName.trim().equals(placeholderToReplace, ignoreCase = true)) {
                        next = next.copy(teamAName = finalName, teamARegId = finalRegId, slotALocked = lockSlot && !isClearing)
                    }
                    if (item.teamBName.trim().equals(placeholderToReplace, ignoreCase = true)) {
                        next = next.copy(teamBName = finalName, teamBRegId = finalRegId, slotBLocked = lockSlot && !isClearing)
                    }
                    next
                }
                else -> item
            }
        }

        val resolved = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedFixtures,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        val updatedConfig = overview.config.copy(
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                fixtureId = fx.id,
                matchNumber = fx.matchNumber,
                action = if (isClearing) "SLOT_CLEARED" else "TEAM_ASSIGNED",
                details = "M${fx.matchNumber} Slot $slot -> $finalName",
                actorUid = currentUid(),
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun removeTeamFromFixtureSlot(
        tournamentId: String,
        fixtureId: String,
        slot: String, // "A" or "B"
        reason: String = "",
    ): Result<Unit> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Cannot directly remove a team from a started or completed match. Use authorized correction instead."),
            )
        }
        val removedName = if (slot == "A") fx.teamAName else fx.teamBName
        if (TournamentFixture.isSlotPlaceholderName(removedName)) {
            return Result.success(Unit)
        }
        val updatedFixtures = overview.fixtures.map { item ->
            if (item.id != fixtureId) {
                item
            } else if (slot == "A") {
                item.copy(
                    teamAName = "Assign Team",
                    teamARegId = null,
                    teamASlotType = FixtureSlotType.EXISTING_TEAM,
                    teamASourceFixtureId = null,
                    teamASourceLabel = null,
                    teamAReentryEventId = null,
                    slotALocked = false,
                )
            } else {
                item.copy(
                    teamBName = "Assign Team",
                    teamBRegId = null,
                    teamBSlotType = FixtureSlotType.EXISTING_TEAM,
                    teamBSourceFixtureId = null,
                    teamBSourceLabel = null,
                    teamBReentryEventId = null,
                    slotBLocked = false,
                )
            }
        }
        val resolved = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedFixtures,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        val updatedConfig = overview.config.copy(
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                fixtureId = fx.id,
                matchNumber = fx.matchNumber,
                action = "FIXTURE_TEAM_REMOVED",
                reason = reason.trim().ifBlank { "Removed team from fixture slot (registration preserved)" },
                details = "M${fx.matchNumber} Slot $slot cleared: $removedName",
                actorUid = currentUid(),
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun registerAndAssignTeamToFixtureSlot(
        tournamentId: String,
        fixtureId: String,
        slot: String,
        teamName: String,
        captainName: String = "",
        captainMobile: String = "",
        saveNewTeamToLibrary: Boolean = true,
    ): Result<TournamentRegistration> {
        val regRes = addTeamToTournament(
            tournamentId = tournamentId,
            teamSlot = null,
            manualTeamName = teamName,
            captainName = captainName,
            captainMobile = captainMobile,
            initialStatus = RegistrationStatus.CONFIRMED,
            saveNewTeamToLibrary = saveNewTeamToLibrary,
        )
        val reg = regRes.getOrElse { return Result.failure(it) }
        val assignRes = assignTeamToFixtureSlot(
            tournamentId = tournamentId,
            fixtureId = fixtureId,
            slot = slot,
            teamName = reg.teamName,
            teamRegId = reg.id,
            lockSlot = true,
        )
        return assignRes.map { reg }
    }

    suspend fun autoPopulateFixtureSlots(
        tournamentId: String,
        mode: TeamAssignmentMode,
        overwriteUnlockedOnly: Boolean = true,
        preferPresentDay: Int? = null,
    ): Result<List<TournamentFixture>> =
        autoPopulateFixtureSlotsWithSummary(
            tournamentId = tournamentId,
            mode = mode,
            overwriteUnlockedOnly = overwriteUnlockedOnly,
            preferPresentDay = preferPresentDay,
        ).map { it.updatedFixtures }

    suspend fun autoPopulateFixtureSlotsWithSummary(
        tournamentId: String,
        mode: TeamAssignmentMode,
        overwriteUnlockedOnly: Boolean = true,
        preferPresentDay: Int? = null,
    ): Result<AutoAssignSummary> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val eligibleRegs = overview.registrations.filter { reg ->
            if (reg.status != RegistrationStatus.CONFIRMED) return@filter false
            if (preferPresentDay != null) {
                val att = FlexibleFixtureEngine.getAttendanceStatus(
                    overview.config.attendanceRecords,
                    reg.id,
                    preferPresentDay,
                )
                att != AttendanceStatus.NOT_ARRIVED && att != AttendanceStatus.WITHDRAWN
            } else {
                true
            }
        }
        if (eligibleRegs.isEmpty()) {
            return Result.failure(IllegalStateException("No eligible confirmed teams available to assign."))
        }
        val summary = FlexibleFixtureEngine.populateFixturesWithTeamsSummary(
            fixtures = overview.fixtures,
            candidateRegistrations = eligibleRegs,
            mode = mode,
            dayConfigs = overview.config.scheduleConfig.days,
            overwriteUnlockedOnly = overwriteUnlockedOnly,
        )
        val updatedConfig = overview.config.copy(
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                action = "AUTO_POPULATE_TEAMS",
                details = "Filled ${summary.slotsFilledCount} slot(s), ${summary.slotsRemainingVacantCount} vacant (${mode.label})",
                actorUid = currentUid(),
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(summary.updatedFixtures),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(summary)
    }

    suspend fun markTeamAttendance(
        tournamentId: String,
        teamRegId: String,
        dayNumber: Int,
        status: AttendanceStatus,
        note: String = "",
    ): Result<List<TournamentFixture>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val reg = overview.registrations.firstOrNull { it.id == teamRegId }
            ?: return Result.failure(IllegalStateException("Team registration not found."))

        val safeDay = dayNumber.coerceAtLeast(1)
        val filtered = overview.config.attendanceRecords.filterNot {
            it.teamRegId == teamRegId && it.dayNumber == safeDay
        }
        val record = TeamAttendanceRecord(
            teamRegId = teamRegId,
            dayNumber = safeDay,
            status = status,
            note = note.trim(),
            updatedByUid = currentUid(),
        )
        val updatedConfig = overview.config.copy(
            attendanceRecords = filtered + record,
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                action = "ATTENDANCE_UPDATED",
                reason = note.trim(),
                details = "${reg.teamName} · Day $safeDay -> ${status.label}",
                actorUid = currentUid(),
            ),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        val affected = if (status == AttendanceStatus.NOT_ARRIVED || status == AttendanceStatus.WITHDRAWN) {
            FlexibleFixtureEngine.findAffectedFixturesForTeam(
                fixtures = overview.fixtures,
                teamRegId = reg.id,
                teamName = reg.teamName,
                dayNumber = if (status == AttendanceStatus.WITHDRAWN) null else safeDay,
            )
        } else {
            emptyList()
        }
        return Result.success(affected)
    }

    suspend fun resolveVacantFixtureSlot(
        tournamentId: String,
        fixtureId: String,
        vacantSlot: String,
        action: VacantSlotResolutionAction,
        replacementTeamName: String? = null,
        replacementTeamRegId: String? = null,
        waitlistedRegId: String? = null,
        reentryCandidate: ReentryCandidate? = null,
        reason: String = "",
    ): Result<String> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val resolved = FlexibleFixtureEngine.applyMissingTeamResolution(
            fixtures = overview.fixtures,
            registrations = overview.registrations,
            reentryEvents = overview.config.reentryEvents,
            targetFixtureId = fixtureId,
            vacantSlot = vacantSlot,
            action = action,
            replacementTeamName = replacementTeamName,
            replacementTeamRegId = replacementTeamRegId,
            waitlistedRegId = waitlistedRegId,
            reentryCandidate = reentryCandidate,
            reason = reason,
            actorUid = currentUid(),
        ).getOrElse { return Result.failure(it) }

        val confirmedNames = resolved.updatedRegistrations
            .filter { it.status == RegistrationStatus.CONFIRMED }
            .map { it.teamName }
        val updatedConfig = overview.config.copy(
            registrations = resolved.updatedRegistrations,
            reentryEvents = resolved.updatedReentryEvents,
            fixtureAuditLog = overview.config.fixtureAuditLog + resolved.auditEntries,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                teamsJson = CricHubJson.encodeStringList(confirmedNames),
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved.updatedFixtures),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(resolved.message)
    }

    suspend fun correctCompletedFixtureResult(
        tournamentId: String,
        fixtureId: String,
        correctedWinnerName: String?,
        newResultSummary: String? = null,
        reason: String = "",
    ): Result<List<ProgressionConflict>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))

        val updatedList = overview.fixtures.map { item ->
            if (item.id != fixtureId) item
            else if (correctedWinnerName.isNullOrBlank()) {
                item.copy(
                    isCompleted = false,
                    winnerName = null,
                    resultSummary = newResultSummary?.takeIf { it.isNotBlank() },
                    status = if (item.linkedMatchId.isNullOrBlank()) FixtureStatus.READY else FixtureStatus.LIVE,
                    statusNote = reason.trim().ifBlank { "Result cleared for correction" },
                )
            } else {
                item.copy(
                    isCompleted = true,
                    winnerName = correctedWinnerName.trim(),
                    resultSummary = newResultSummary?.takeIf { it.isNotBlank() } ?: "$correctedWinnerName declared winner",
                    status = FixtureStatus.COMPLETED,
                    statusNote = reason.trim(),
                )
            }
        }
        val progressed = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedList,
            teams = overview.teams,
            registrations = overview.registrations,
            preserveStartedMatches = true,
        )
        val conflicts = TournamentEngine.detectDownstreamProgressionConflicts(
            upstreamFixtureId = fixtureId,
            fixtures = progressed,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        val updatedConfig = overview.config.copy(
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                fixtureId = fx.id,
                matchNumber = fx.matchNumber,
                action = "RESULT_CORRECTED",
                reason = reason.trim().ifBlank { "Organizer corrected fixture result" },
                details = "M${fx.matchNumber}: ${correctedWinnerName ?: "Cleared"}",
                actorUid = currentUid(),
            )
        )
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(progressed),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        if (conflicts.isNotEmpty()) {
            _pendingProgressionConflicts.value = tournamentId to conflicts
        }
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(conflicts)
    }

    suspend fun submitManualFixtureResult(
        tournamentId: String,
        submission: ManualResultSubmission,
        isCorrection: Boolean = false,
    ): Result<List<ProgressionConflict>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(entity).getOrElse { return Result.failure(it) }
        val overview = entity.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == submission.fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))

        if (!isCorrection && fx.isTerminalStatus && fx.isManualResult) {
            return Result.failure(IllegalStateException("Result has already been submitted for this fixture."))
        }
        if (!fx.isTeamsResolved && submission.resultType != ManualResultType.ABANDONED) {
            return Result.failure(IllegalStateException("Assign both teams before submitting a match result."))
        }

        val linkedMatchId = fx.linkedMatchId?.takeIf { it.isNotBlank() }
        if (linkedMatchId != null && !submission.overrideExistingDeliveries) {
            val activeDeliveriesCount = deliveryDao.getDeliveriesForMatch(linkedMatchId).count { !it.undone }
            if (activeDeliveriesCount > 0) {
                return Result.failure(
                    IllegalStateException("SCORED_MATCH_OVERRIDE_REQUIRED:$activeDeliveriesCount"),
                )
            }
        }

        val cleanWinner = submission.winnerName?.trim()?.takeIf { it.isNotBlank() }
        if (submission.resultType != ManualResultType.ABANDONED && cleanWinner == null) {
            return Result.failure(IllegalArgumentException("Select the winning team before confirming."))
        }
        if (cleanWinner != null &&
            !cleanWinner.equals(fx.teamAName, ignoreCase = true) &&
            !cleanWinner.equals(fx.teamBName, ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Selected winner must be one of the fixture's participating teams."))
        }

        val canonicalWinner = when {
            cleanWinner == null -> null
            cleanWinner.equals(fx.teamAName, ignoreCase = true) -> fx.teamAName
            else -> fx.teamBName
        }

        val cleanMargin = submission.winningMargin.trim()
        val cleanNotes = submission.notes.trim()
        val formattedA = listOf(submission.teamAScore.trim(), submission.teamAOvers.trim())
            .filter { it.isNotBlank() }
            .let { parts ->
                when (parts.size) {
                    2 -> "${parts[0]} (${parts[1]} ov)"
                    1 -> parts[0]
                    else -> ""
                }
            }
        val formattedB = listOf(submission.teamBScore.trim(), submission.teamBOvers.trim())
            .filter { it.isNotBlank() }
            .let { parts ->
                when (parts.size) {
                    2 -> "${parts[0]} (${parts[1]} ov)"
                    1 -> parts[0]
                    else -> ""
                }
            }

        val computedSummary = buildString {
            when (submission.resultType) {
                ManualResultType.NORMAL_WIN -> {
                    append("${canonicalWinner ?: "Winner"} won")
                    if (cleanMargin.isNotBlank()) append(" by $cleanMargin")
                }
                ManualResultType.WALKOVER -> append("${canonicalWinner ?: "Winner"} won by walkover")
                ManualResultType.FORFEIT -> append("${canonicalWinner ?: "Winner"} won by forfeit")
                ManualResultType.TIE_RESOLVED -> {
                    append("${canonicalWinner ?: "Winner"} won (tie resolved)")
                    if (cleanMargin.isNotBlank()) append(" · $cleanMargin")
                }
                ManualResultType.ABANDONED -> append("Match abandoned / No result")
            }
            if (cleanNotes.isNotBlank()) append(" · $cleanNotes")
        }

        val nextFixtureStatus = when (submission.resultType) {
            ManualResultType.WALKOVER -> FixtureStatus.WALKOVER
            ManualResultType.ABANDONED -> FixtureStatus.ABANDONED
            else -> FixtureStatus.COMPLETED
        }
        val now = System.currentTimeMillis()
        val updatedFixtures = overview.fixtures.map { item ->
            if (item.id != fx.id) {
                item
            } else {
                item.copy(
                    status = nextFixtureStatus,
                    isCompleted = submission.resultType != ManualResultType.ABANDONED,
                    winnerName = canonicalWinner,
                    resultSummary = computedSummary,
                    teamAScore = formattedA.ifBlank { item.teamAScore },
                    teamBScore = formattedB.ifBlank { item.teamBScore },
                    statusNote = cleanNotes.ifBlank { "Manual result (${submission.resultType.label})" },
                    isManualResult = true,
                    manualResultType = submission.resultType,
                    manualMargin = cleanMargin,
                    manualNotes = cleanNotes,
                    manualSubmittedAtMillis = now,
                )
            }
        }

        val progressed = TournamentEngine.resolveFixtureProgression(
            fixtures = updatedFixtures,
            teams = overview.teams,
            registrations = overview.registrations,
            preserveStartedMatches = true,
        )
        val conflicts = TournamentEngine.detectDownstreamProgressionConflicts(
            upstreamFixtureId = fx.id,
            fixtures = progressed,
            teams = overview.teams,
            registrations = overview.registrations,
        )

        var nextConfig = overview.config.copy(
            fixtureAuditLog = overview.config.fixtureAuditLog + FixtureChangeAuditEntry(
                fixtureId = fx.id,
                matchNumber = fx.matchNumber,
                action = if (isCorrection) "MANUAL_RESULT_CORRECTED" else "MANUAL_RESULT_SUBMITTED",
                reason = cleanNotes.ifBlank { submission.resultType.label },
                details = "M${fx.matchNumber}: $computedSummary",
                actorUid = currentUid(),
            )
        )
        nextConfig = applyFinalAwardsIfResolved(
            config = nextConfig,
            resolvedFixture = progressed.firstOrNull { it.id == fx.id } ?: fx,
            allFixtures = progressed,
        )

        val allTerminal = progressed.isNotEmpty() && progressed.all { it.isTerminalStatus }
        val nextTournamentStatus = if (allTerminal && TournamentEngine.isFinalFixture(fx, progressed)) {
            TournamentStatus.COMPLETED.name
        } else if (overview.status == TournamentStatus.REGISTRATION_OPEN) {
            TournamentStatus.ONGOING.name
        } else {
            entity.status
        }

        tournamentDao.upsertTournament(
            entity.copy(
                status = nextTournamentStatus,
                fixturesJson = CricHubJson.encodeTournamentFixtures(progressed),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(nextConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        )
        if (conflicts.isNotEmpty()) {
            _pendingProgressionConflicts.value = tournamentId to conflicts
        }
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(conflicts)
    }

    private fun applyFinalAwardsIfResolved(
        config: TournamentExtendedConfig,
        resolvedFixture: TournamentFixture,
        allFixtures: List<TournamentFixture>,
    ): TournamentExtendedConfig {
        val winner = resolvedFixture.winnerName?.trim()?.takeIf { it.isNotBlank() } ?: return config
        if (!TournamentEngine.isFinalFixture(resolvedFixture, allFixtures)) return config
        val runnerUp = when {
            winner.equals(resolvedFixture.teamAName, ignoreCase = true) ->
                resolvedFixture.teamBName.takeUnless { TournamentFixture.isSlotPlaceholderName(it) }
            else ->
                resolvedFixture.teamAName.takeUnless { TournamentFixture.isSlotPlaceholderName(it) }
        }
        return config.copy(
            awards = config.awards.copy(
                championTeam = winner,
                runnerUpTeam = runnerUp ?: config.awards.runnerUpTeam,
            )
        )
    }

    suspend fun updateFixtureMatchSetup(
        matchId: String,
        oversOverride: Int? = null,
        rulesOverride: MatchRules? = null,
        tossWinner: String? = null,
        tossDecision: String? = null,
        physicalToss: Boolean? = null,
        initialStriker: String? = null,
        initialNonStriker: String? = null,
        initialBowler: String? = null,
        initialStrikerMatchPlayerId: String? = null,
        initialNonStrikerMatchPlayerId: String? = null,
        initialBowlerMatchPlayerId: String? = null,
        finalizeSetup: Boolean = false,
    ): Result<Unit> {
        val existing = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(existing, currentUid()).getOrElse { return Result.failure(it) }
        checkActiveSessionLock(existing).getOrElse { return Result.failure(it) }

        val nextOvers = (oversOverride ?: existing.overs).coerceIn(1, 100)
        val nextRulesJson = rulesOverride?.let { CricHubJson.encodeRules(it) } ?: existing.rulesJson
        val nextTossWinnerRaw = (tossWinner ?: existing.tossWinner).trim()
        val nextTossWinner = when {
            nextTossWinnerRaw.equals(existing.teamAName, ignoreCase = true) -> existing.teamAName
            nextTossWinnerRaw.equals(existing.teamBName, ignoreCase = true) -> existing.teamBName
            else -> nextTossWinnerRaw
        }
        val nextTossDecision = (tossDecision ?: existing.tossDecision).trim().uppercase()
        val nextBattingFirst = if (nextTossWinner.isNotBlank() && (nextTossDecision == "BAT" || nextTossDecision == "BOWL")) {
            if (nextTossDecision == "BAT") nextTossWinner
            else if (nextTossWinner.equals(existing.teamAName, ignoreCase = true)) existing.teamBName else existing.teamAName
        } else {
            existing.battingFirstTeam
        }

        val mps = matchPlayerDao.getPlayersForMatch(matchId)
        val nextStriker = (initialStriker ?: existing.initialStrikerInnings1).trim()
        val nextNonStriker = (initialNonStriker ?: existing.initialNonStrikerInnings1).trim()
        val nextBowler = (initialBowler ?: existing.initialBowlerInnings1).trim()

        val bowlingFirst = when {
            nextBattingFirst.equals(existing.teamAName, ignoreCase = true) -> existing.teamBName
            nextBattingFirst.equals(existing.teamBName, ignoreCase = true) -> existing.teamAName
            else -> ""
        }
        val resolvedStrikerId = initialStrikerMatchPlayerId
            ?: mps.firstOrNull { it.teamName == nextBattingFirst && it.displayName.equals(nextStriker, ignoreCase = true) }?.id
            ?: existing.initialStrikerInnings1MatchPlayerId
        val resolvedNonStrikerId = initialNonStrikerMatchPlayerId
            ?: mps.firstOrNull { it.teamName == nextBattingFirst && it.id != resolvedStrikerId && it.displayName.equals(nextNonStriker, ignoreCase = true) }?.id
            ?: existing.initialNonStrikerInnings1MatchPlayerId
        val resolvedBowlerId = initialBowlerMatchPlayerId
            ?: mps.firstOrNull { it.teamName == bowlingFirst && it.displayName.equals(nextBowler, ignoreCase = true) }?.id
            ?: existing.initialBowlerInnings1MatchPlayerId

        if (finalizeSetup) {
            if (nextTossWinner.isBlank() ||
                (!nextTossWinner.equals(existing.teamAName, ignoreCase = true) && !nextTossWinner.equals(existing.teamBName, ignoreCase = true))
            ) {
                return Result.failure(IllegalArgumentException("Select the actual toss winner before starting."))
            }
            if (nextTossDecision != "BAT" && nextTossDecision != "BOWL") {
                return Result.failure(IllegalArgumentException("Select whether the toss winner chose to Bat or Bowl."))
            }
            if (nextStriker.isBlank() || nextNonStriker.isBlank()) {
                return Result.failure(IllegalArgumentException("Select both opening batters before starting."))
            }
            if (resolvedStrikerId != null && resolvedStrikerId == resolvedNonStrikerId ||
                nextStriker.equals(nextNonStriker, ignoreCase = true) && resolvedStrikerId == null
            ) {
                return Result.failure(IllegalArgumentException("Opening striker and non-striker must be different players."))
            }
            if (nextBowler.isBlank()) {
                return Result.failure(IllegalArgumentException("Select the opening bowler before starting."))
            }
        }

        val now = System.currentTimeMillis()
        val uid = currentUid()
        val updatedMatch = existing.copy(
            overs = nextOvers,
            rulesJson = nextRulesJson,
            tossWinner = nextTossWinner,
            tossDecision = nextTossDecision,
            battingFirstTeam = nextBattingFirst,
            physicalToss = physicalToss ?: existing.physicalToss,
            initialStrikerInnings1 = nextStriker,
            initialNonStrikerInnings1 = nextNonStriker,
            initialBowlerInnings1 = nextBowler,
            initialStrikerInnings1MatchPlayerId = resolvedStrikerId,
            initialNonStrikerInnings1MatchPlayerId = resolvedNonStrikerId,
            initialBowlerInnings1MatchPlayerId = resolvedBowlerId,
            setupCompleted = if (finalizeSetup) true else existing.setupCompleted,
            status = if (finalizeSetup) MatchStatus.LIVE.name else existing.status,
            activeScorerUid = if (finalizeSetup) uid else existing.activeScorerUid,
            activeScorerName = if (finalizeSetup) currentActorDisplayName() else existing.activeScorerName,
            activeSessionId = if (finalizeSetup) currentDeviceSessionId else existing.activeSessionId,
            activeDeviceLabel = if (finalizeSetup) currentDeviceLabel else existing.activeDeviceLabel,
            lockAcquiredAtMillis = if (finalizeSetup) now else existing.lockAcquiredAtMillis,
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = now,
        )
        matchDao.upsertMatch(updatedMatch)
        enqueueSync("MATCH", matchId)

        if (finalizeSetup && !updatedMatch.tournamentId.isNullOrBlank() && !updatedMatch.fixtureId.isNullOrBlank()) {
            val t = tournamentDao.getTournamentById(updatedMatch.tournamentId)
            if (t != null) {
                val overview = t.toOverview()
                val nextFixtures = overview.fixtures.map { fx ->
                    if (fx.id == updatedMatch.fixtureId) fx.copy(linkedMatchId = matchId, status = FixtureStatus.LIVE) else fx
                }
                tournamentDao.upsertTournament(
                    t.copy(
                        status = if (overview.status == TournamentStatus.REGISTRATION_OPEN) TournamentStatus.ONGOING.name else t.status,
                        fixturesJson = CricHubJson.encodeTournamentFixtures(nextFixtures),
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = now,
                    )
                )
                enqueueSync("TOURNAMENT", t.id)
            }
            if (updatedMatch.activeSessionId == currentDeviceSessionId && uid != null) {
                firestoreRepo.claimOrHandoverMatchLock(
                    matchId = matchId,
                    scorerUid = uid,
                    scorerName = currentActorDisplayName(),
                    sessionId = currentDeviceSessionId,
                    deviceLabel = currentDeviceLabel,
                )
            }
        }
        return Result.success(Unit)
    }

    private suspend fun syncCompletedMatchIntoTournament(
        tournamentId: String,
        matchId: String,
        state: MatchScoreState,
    ): List<ProgressionConflict> {
        val t = tournamentDao.getTournamentById(tournamentId) ?: return emptyList()
        val overview = t.toOverview()
        val inn1 = state.innings1
        val inn2 = state.innings2 ?: return emptyList()
        var completedFixtureId: String? = null
        val updated = overview.fixtures.map { fx ->
            if (fx.linkedMatchId == matchId) {
                completedFixtureId = fx.id
                val teamAIsInn1 = inn1.battingTeamName.equals(fx.teamAName, ignoreCase = true)
                val aRuns = if (teamAIsInn1) inn1.totalRuns else inn2.totalRuns
                val aBalls = if (teamAIsInn1) {
                    if (inn1.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * state.setup.rules.ballsPerOver else inn1.legalBalls
                } else {
                    if (inn2.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * state.setup.rules.ballsPerOver else inn2.legalBalls
                }
                val bRuns = if (teamAIsInn1) inn2.totalRuns else inn1.totalRuns
                val bBalls = if (teamAIsInn1) {
                    if (inn2.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * state.setup.rules.ballsPerOver else inn2.legalBalls
                } else {
                    if (inn1.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * state.setup.rules.ballsPerOver else inn1.legalBalls
                }
                fx.copy(
                    status = FixtureStatus.COMPLETED,
                    isCompleted = true,
                    winnerName = state.resultSummary?.winnerTeamName,
                    resultSummary = state.resultSummary?.resultText,
                    teamAScore = if (teamAIsInn1) "${inn1.totalRuns}/${inn1.wickets}" else "${inn2.totalRuns}/${inn2.wickets}",
                    teamBScore = if (teamAIsInn1) "${inn2.totalRuns}/${inn2.wickets}" else "${inn1.totalRuns}/${inn1.wickets}",
                    teamARuns = aRuns,
                    teamABallsFaced = aBalls,
                    teamBRuns = bRuns,
                    teamBBallsFaced = bBalls,
                )
            } else fx
        }
        val progressed = TournamentEngine.resolveFixtureProgression(
            fixtures = updated,
            teams = overview.teams,
            registrations = overview.registrations,
            preserveStartedMatches = true,
        )
        val conflicts = completedFixtureId?.let { cid ->
            TournamentEngine.detectDownstreamProgressionConflicts(
                upstreamFixtureId = cid,
                fixtures = progressed,
                teams = overview.teams,
                registrations = overview.registrations,
            )
        }.orEmpty()
        val resolvedCompletedFx = completedFixtureId?.let { cid -> progressed.firstOrNull { it.id == cid } }
        val updatedConfig = if (resolvedCompletedFx != null) {
            applyFinalAwardsIfResolved(overview.config, resolvedCompletedFx, progressed)
        } else {
            overview.config
        }
        tournamentDao.upsertTournament(
            t.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(progressed),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        if (conflicts.isNotEmpty()) {
            _pendingProgressionConflicts.value = tournamentId to conflicts
        }
        return conflicts
    }

    private suspend fun revertCompletedMatchInTournament(
        tournamentId: String,
        matchId: String,
    ) {
        val t = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = t.toOverview()
        val updated = overview.fixtures.map { fx ->
            if (fx.linkedMatchId == matchId && fx.isCompleted) {
                fx.copy(
                    isCompleted = false,
                    winnerName = null,
                    resultSummary = null,
                    teamAScore = null,
                    teamBScore = null,
                    teamARuns = 0,
                    teamABallsFaced = 0,
                    teamBRuns = 0,
                    teamBBallsFaced = 0,
                )
            } else fx
        }
        val reverted = TournamentEngine.resolveFixtureProgression(
            fixtures = updated,
            teams = overview.teams,
            registrations = overview.registrations,
        )
        tournamentDao.upsertTournament(
            t.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(reverted),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun syncUserProfile(
        displayName: String,
        region: String,
        preferredLanguage: String,
        photoUrl: String?,
        latitude: Double? = null,
        longitude: Double? = null,
    ) {
        if (currentUid() != null) {
            firestoreRepo.upsertUserProfile(displayName, region, preferredLanguage, photoUrl, latitude, longitude)
        }
    }

    fun triggerSyncNow() {
        val activeUid = currentUid()
        if (activeUid != null) {
            repositoryScope.launch {
                val pendingOps = pendingDao.getAllPending()
                pendingOps.forEach { op ->
                    when (op.entityType) {
                        "TOURNAMENT" -> {
                            val t = tournamentDao.getTournamentById(op.entityId)
                            if (t != null && t.ownerUid.isNullOrBlank()) {
                                tournamentDao.updateSyncState(t.id, t.syncState, activeUid)
                            }
                        }
                        "MATCH" -> {
                            val m = matchDao.getMatchById(op.entityId)
                            if (m != null && m.ownerUid.isNullOrBlank()) {
                                matchDao.updateSyncState(m.id, m.syncState, activeUid)
                            }
                        }
                        "TEAM" -> {
                            val tm = teamDao.getTeamById(op.entityId)
                            if (tm != null && tm.ownerUid.isNullOrBlank()) {
                                teamDao.updateSyncState(tm.id, tm.syncState, activeUid)
                            }
                        }
                    }
                }
                SyncWorker.schedule(context)
            }
        }
    }

    suspend fun clearUserDataOnLogout(preferencesRepo: AppPreferencesRepository? = null) {
        SyncWorker.cancel(context)
        withContext(Dispatchers.IO) {
            localDb.clearAllTables()
        }
        deletedTournamentIds.value = emptySet()
        deletedMatchIds.value = emptySet()
        preferencesRepo?.clearUserSessionData()
    }

    suspend fun renameMatchPlayer(
        matchId: String,
        matchPlayerId: String,
        newName: String,
    ) {
        updatePlayerName(
            target = PlayerEditTarget.MatchParticipant(matchId = matchId, matchPlayerId = matchPlayerId),
            newName = newName,
        )
    }

    suspend fun linkMatchPlayerToPermanentProfile(
        matchId: String,
        matchPlayerId: String,
        permanentPlayerId: String,
    ): Result<Unit> {
        val actorUid = currentUid()
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(match, actorUid).getOrElse { return Result.failure(it) }

        val profile = playerDao.getPlayerById(permanentPlayerId)
            ?: return Result.failure(IllegalStateException("Permanent CricHub player profile not found."))

        val allInMatch = matchPlayerDao.getPlayersForMatch(matchId)
        val duplicate = allInMatch.firstOrNull { it.id != matchPlayerId && it.permanentPlayerId == permanentPlayerId }
        if (duplicate != null) {
            return Result.failure(IllegalStateException("${duplicate.displayName} is already linked to that CricHub ID in this match."))
        }
        val targetMp = allInMatch.firstOrNull { it.id == matchPlayerId }
            ?: return Result.failure(IllegalStateException("Match player record not found."))

        val now = System.currentTimeMillis()
        val oldDisplayName = targetMp.displayName
        val isOldNameUnambiguous = allInMatch.count { it.displayName == oldDisplayName } == 1
        var linkedTeamSyncId: String? = null
        var linkedMembershipSyncId: String? = null
        val syncDeliveries = mutableListOf<String>()

        localDb.withTransaction {
            val updatedMp = targetMp.copy(
                permanentPlayerId = profile.id,
                displayName = profile.fullName,
                nameUpdatedAtMillis = now,
                lastUpdatedByUid = actorUid,
            )
            matchPlayerDao.upsertMatchPlayer(updatedMp)

            var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson).toMutableList()
            var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson).toMutableList()
            if (targetMp.teamName == match.teamAName && targetMp.squadIndex in teamASquad.indices) {
                teamASquad[targetMp.squadIndex] = profile.fullName
            } else if (targetMp.teamName == match.teamBName && targetMp.squadIndex in teamBSquad.indices) {
                teamBSquad[targetMp.squadIndex] = profile.fullName
            }

            fun resolveInit(id: String?, name: String): Pair<String?, String> =
                if (id == matchPlayerId || (id == null && isOldNameUnambiguous && name == oldDisplayName)) {
                    matchPlayerId to profile.fullName
                } else id to name

            val (initBat1Id, initBat1) = resolveInit(match.initialStrikerInnings1MatchPlayerId, match.initialStrikerInnings1)
            val (initNon1Id, initNon1) = resolveInit(match.initialNonStrikerInnings1MatchPlayerId, match.initialNonStrikerInnings1)
            val (initBowl1Id, initBowl1) = resolveInit(match.initialBowlerInnings1MatchPlayerId, match.initialBowlerInnings1)
            val (initBat2Id, initBat2) = resolveInit(match.initialStrikerInnings2MatchPlayerId, match.initialStrikerInnings2)
            val (initNon2Id, initNon2) = resolveInit(match.initialNonStrikerInnings2MatchPlayerId, match.initialNonStrikerInnings2)
            val (initBowl2Id, initBowl2) = resolveInit(match.initialBowlerInnings2MatchPlayerId, match.initialBowlerInnings2)

            val pomMatch = match.playerOfMatchMatchPlayerId == matchPlayerId ||
                (match.playerOfMatchMatchPlayerId == null && isOldNameUnambiguous && match.playerOfMatchOverride == oldDisplayName)

            matchDao.upsertMatch(
                match.copy(
                    teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                    teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                    initialStrikerInnings1 = initBat1,
                    initialNonStrikerInnings1 = initNon1,
                    initialBowlerInnings1 = initBowl1,
                    initialStrikerInnings2 = initBat2,
                    initialNonStrikerInnings2 = initNon2,
                    initialBowlerInnings2 = initBowl2,
                    initialStrikerInnings1MatchPlayerId = initBat1Id,
                    initialNonStrikerInnings1MatchPlayerId = initNon1Id,
                    initialBowlerInnings1MatchPlayerId = initBowl1Id,
                    initialStrikerInnings2MatchPlayerId = initBat2Id,
                    initialNonStrikerInnings2MatchPlayerId = initNon2Id,
                    initialBowlerInnings2MatchPlayerId = initBowl2Id,
                    playerOfMatchOverride = if (pomMatch) profile.fullName else match.playerOfMatchOverride,
                    playerOfMatchMatchPlayerId = if (pomMatch) matchPlayerId else match.playerOfMatchMatchPlayerId,
                    playerOfMatchPermanentPlayerId = if (pomMatch) profile.id else match.playerOfMatchPermanentPlayerId,
                    syncState = LocalSyncState.PENDING_SYNC.name,
                    updatedAtMillis = now,
                )
            )

            // Backfill missing *MatchPlayerId and synchronize displayName on deliveries in this match
            val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
            val updatedDeliveries = deliveries.mapNotNull { d ->
                var changed = false
                fun syncSlot(id: String?, name: String?): Pair<String?, String?> {
                    val matchesId = id == matchPlayerId || (id == null && isOldNameUnambiguous && name == oldDisplayName)
                    return if (matchesId) {
                        if (id == null || name != profile.fullName) changed = true
                        matchPlayerId to profile.fullName
                    } else id to name
                }
                val (batId, batName) = syncSlot(d.batterMatchPlayerId, d.batterName)
                val (nonId, nonName) = syncSlot(d.nonStrikerMatchPlayerId, d.nonStrikerName)
                val (bowlId, bowlName) = syncSlot(d.bowlerMatchPlayerId, d.bowlerName)
                val (disId, disName) = syncSlot(d.dismissedMatchPlayerId, d.dismissedBatterName)
                val (fldId, fldName) = syncSlot(d.fielderMatchPlayerId, d.fielderName)
                val (manBatId, manBatName) = syncSlot(d.manualStrikerAfterMatchPlayerId, d.manualStrikerAfter)
                val (manNonId, manNonName) = syncSlot(d.manualNonStrikerAfterMatchPlayerId, d.manualNonStrikerAfter)
                val (manBowlId, manBowlName) = syncSlot(d.manualBowlerAfterMatchPlayerId, d.manualBowlerAfter)
                if (changed) {
                    d.copy(
                        batterName = batName ?: d.batterName,
                        nonStrikerName = nonName ?: d.nonStrikerName,
                        bowlerName = bowlName ?: d.bowlerName,
                        dismissedBatterName = disName,
                        fielderName = fldName,
                        manualStrikerAfter = manBatName,
                        manualNonStrikerAfter = manNonName,
                        manualBowlerAfter = manBowlName,
                        batterMatchPlayerId = batId,
                        nonStrikerMatchPlayerId = nonId,
                        bowlerMatchPlayerId = bowlId,
                        dismissedMatchPlayerId = disId,
                        fielderMatchPlayerId = fldId,
                        manualStrikerAfterMatchPlayerId = manBatId,
                        manualNonStrikerAfterMatchPlayerId = manNonId,
                        manualBowlerAfterMatchPlayerId = manBowlId,
                        syncState = LocalSyncState.PENDING_SYNC.name,
                    )
                } else null
            }
            if (updatedDeliveries.isNotEmpty()) {
                deliveryDao.upsertDeliveries(updatedDeliveries)
                updatedDeliveries.forEach { syncDeliveries += it.id }
            }

            // Link only if participant belongs to a registered team slot owned by actor (never auto-add temporary players to teams)
            if (!targetMp.teamId.isNullOrBlank() && !targetMp.teamPlayerId.isNullOrBlank()) {
                val linkedTeam = teamDao.getTeamById(targetMp.teamId)
                if (linkedTeam != null && checkTeamPermission(linkedTeam, actorUid).isSuccess) {
                    val items = CricHubJson.decodePlayers(linkedTeam.playersJson)
                    val updatedItems = items.map { item ->
                        if (item.id == targetMp.teamPlayerId) {
                            item.copy(name = profile.fullName, isGuest = false, permanentPlayerId = profile.id)
                        } else item
                    }
                    teamDao.upsertTeam(
                        linkedTeam.copy(
                            playersJson = CricHubJson.encodePlayers(updatedItems),
                            syncState = LocalSyncState.PENDING_SYNC.name,
                            updatedAtMillis = now,
                        )
                    )
                    val mem = teamMembershipDao.getMembership(linkedTeam.id, profile.id)
                    val nextMem = mem?.copy(status = "ACTIVE", leftDateMillis = null) ?: TeamMembershipEntity(
                        id = UUID.randomUUID().toString(),
                        teamId = linkedTeam.id,
                        playerId = profile.id,
                        teamRole = "PLAYER",
                        status = "ACTIVE",
                        joinedDateMillis = now,
                    )
                    teamMembershipDao.upsertMembership(nextMem)
                    linkedTeamSyncId = linkedTeam.id
                    linkedMembershipSyncId = nextMem.id
                }
            }

            playerEditAuditDao.insertAudit(
                PlayerEditAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = "LINK",
                    scopeType = "MATCH_PARTICIPANT",
                    targetEntityId = matchPlayerId,
                    matchId = matchId,
                    teamId = linkedTeamSyncId,
                    tournamentId = match.tournamentId,
                    permanentPlayerId = profile.id,
                    oldDisplayName = oldDisplayName,
                    newDisplayName = profile.fullName,
                    actorUid = actorUid,
                    timestampMillis = now,
                )
            )
        }

        enqueueSync("MATCH", matchId)
        syncDeliveries.forEach { enqueueSync("DELIVERY", it, parentId = matchId) }
        linkedTeamSyncId?.let { tid ->
            enqueueSync("TEAM", tid)
            linkedMembershipSyncId?.let { mid -> enqueueSync("MEMBERSHIP", mid, parentId = tid) }
        }
        runCatching {
            notificationDispatcher.onPlayerLinked(
                playerName = profile.fullName,
                profileId = profile.id,
                contextLabel = "${match.teamAName} vs ${match.teamBName}",
                matchId = matchId,
            )
        }
        return Result.success(Unit)
    }

    suspend fun promoteMatchPlayerToPermanentProfile(
        matchId: String,
        matchPlayerId: String,
    ): Result<PlayerProfile> {
        val mp = matchPlayerDao.getMatchPlayerById(matchPlayerId)
            ?: return Result.failure(IllegalStateException("Player not found in match squad."))
        if (!mp.permanentPlayerId.isNullOrBlank()) {
            val existing = playerDao.getPlayerById(mp.permanentPlayerId)
            if (existing != null) return Result.success(existing.toDomain())
        }
        val uid = currentUid()
        val now = System.currentTimeMillis()
        val newEntity = PlayerProfileEntity(
            id = UUID.randomUUID().toString(),
            publicPlayerId = generatePublicPlayerId(),
            fullName = mp.displayName.ifBlank { "CricHub Player" },
            playingRole = mp.playingRole,
            ownershipStatus = ProfileOwnershipStatus.UNCLAIMED.name,
            createdByUid = uid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        playerDao.upsertPlayer(newEntity)
        matchPlayerDao.linkPermanentPlayer(matchPlayerId, newEntity.id)
        enqueueSync("PLAYER", newEntity.id)
        return Result.success(newEntity.toDomain())
    }

    suspend fun getPlayerProfileForUserOrNull(userUid: String): PlayerProfile? {
        return playerDao.getPlayerByUserUid(userUid)?.takeIf { it.ownershipStatus != "MERGED" }?.toDomain()
    }

    suspend fun getOrCreatePlayerProfileForUser(userUid: String, name: String): PlayerProfile {
        val existing = playerDao.getPlayerByUserUid(userUid)
        if (existing != null && existing.ownershipStatus != "MERGED") {
            return existing.toDomain()
        }
        val now = System.currentTimeMillis()
        val newProfile = PlayerProfileEntity(
            id = UUID.randomUUID().toString(),
            publicPlayerId = generatePublicPlayerId(),
            fullName = name.ifBlank { "CricHub Player" },
            associatedUserUid = userUid,
            ownershipStatus = ProfileOwnershipStatus.CLAIMED.name,
            createdByUid = userUid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        playerDao.upsertPlayer(newProfile)
        enqueueSync("PLAYER", newProfile.id)
        return newProfile.toDomain()
    }

    suspend fun createOrUpdatePlayerProfile(
        existingId: String? = null,
        userUid: String,
        fullName: String,
        nickname: String?,
        city: String?,
        playingRole: PlayerRole,
        battingStyle: String,
        bowlingArm: String,
        bowlingStyle: String,
        preferredFormat: String,
        ownershipStatus: ProfileOwnershipStatus = ProfileOwnershipStatus.CLAIMED,
    ): PlayerProfile {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { playerDao.getPlayerById(it) }
        val cleanNewName = fullName.trim().replace(Regex("\\s+"), " ").ifBlank {
            existing?.fullName ?: "CricHub Player"
        }
        val entity = if (existing != null) {
            checkProfileRenamePermission(existing, userUid).getOrElse { throw it }
            existing.copy(
                fullName = cleanNewName,
                nickname = nickname?.trim()?.takeIf { it.isNotBlank() },
                city = city?.trim()?.takeIf { it.isNotBlank() },
                playingRole = playingRole.name,
                battingStyle = battingStyle,
                bowlingArm = bowlingArm,
                bowlingStyle = bowlingStyle,
                preferredFormat = preferredFormat,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        } else {
            PlayerProfileEntity(
                id = UUID.randomUUID().toString(),
                publicPlayerId = generatePublicPlayerId(),
                fullName = cleanNewName,
                nickname = nickname?.trim()?.takeIf { it.isNotBlank() },
                city = city?.trim()?.takeIf { it.isNotBlank() },
                playingRole = playingRole.name,
                battingStyle = battingStyle,
                bowlingArm = bowlingArm,
                bowlingStyle = bowlingStyle,
                preferredFormat = preferredFormat,
                associatedUserUid = if (ownershipStatus == ProfileOwnershipStatus.CLAIMED) userUid else null,
                ownershipStatus = ownershipStatus.name,
                createdByUid = userUid,
                syncState = LocalSyncState.PENDING_SYNC.name,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
        }
        playerDao.upsertPlayer(entity)
        if (existing != null && existing.fullName != cleanNewName) {
            updatePlayerName(
                target = PlayerEditTarget.PermanentProfile(existing.id),
                newName = cleanNewName,
                actorUid = userUid,
            )
        } else {
            enqueueSync("PLAYER", entity.id)
        }
        return (playerDao.getPlayerById(entity.id) ?: entity).toDomain()
    }

    suspend fun getPlayerProfileById(playerId: String): PlayerProfile? {
        return playerDao.getPlayerById(playerId)?.toDomain()
    }

    suspend fun updateMatchToss(
        matchId: String,
        tossWinner: String,
        tossDecision: String,
    ): Result<Unit> {
        val existing = matchDao.getMatchById(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val safeWinner = tossWinner.trim()
        val safeDecision = tossDecision.uppercase().takeIf { it == "BOWL" } ?: "BAT"
        val safeBattingFirst = if (safeDecision == "BAT") {
            safeWinner
        } else {
            if (safeWinner.equals(existing.teamAName, ignoreCase = true)) existing.teamBName else existing.teamAName
        }

        val updated = existing.copy(
            tossWinner = safeWinner,
            tossDecision = safeDecision,
            battingFirstTeam = safeBattingFirst,
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = System.currentTimeMillis(),
        )
        matchDao.upsertMatch(updated)
        enqueueSync("MATCH", matchId)
        return Result.success(Unit)
    }

    suspend fun searchUsersForPermissions(query: String): List<com.crichub.app.domain.scoring.UserSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        return firestoreRepo.searchUsersAndProfiles(clean)
    }

    suspend fun searchRegisteredUsersForTournament(
        tournamentId: String,
        query: String,
    ): List<com.crichub.app.domain.scoring.UserSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val t = tournamentDao.getTournamentById(tournamentId)
        val ownerUid = t?.ownerUid

        val remoteResults = runCatching { searchUsersForPermissions(clean) }.getOrDefault(emptyList())
        val localPlayers = runCatching {
            playerDao.searchPlayers(clean).map { p ->
                com.crichub.app.domain.scoring.UserSearchResult(
                    userUid = p.associatedUserUid ?: p.id,
                    fullName = p.fullName,
                    profileImageUrl = p.photoUrl,
                    city = p.city.orEmpty(),
                )
            }
        }.getOrDefault(emptyList())

        val matchPlayers = runCatching {
            matchPlayerDao.getAllMatchPlayers()
                .filter { mp -> mp.displayName.contains(clean, ignoreCase = true) }
                .map { mp ->
                    com.crichub.app.domain.scoring.UserSearchResult(
                        userUid = mp.permanentPlayerId ?: mp.teamPlayerId ?: mp.id,
                        fullName = mp.displayName,
                        profileImageUrl = null,
                        city = "",
                    )
                }
        }.getOrDefault(emptyList())

        val teamPlayers = runCatching {
            teamDao.getAllTeamsOnce().flatMap { team ->
                val squad = CricHubJson.decodeStringList(team.playersJson)
                val matchingSquad = squad.filter { name -> name.contains(clean, ignoreCase = true) }
                val captainMatch = if (team.captainName.contains(clean, ignoreCase = true)) listOf(team.captainName) else emptyList()
                (matchingSquad + captainMatch).distinct().map { name ->
                    com.crichub.app.domain.scoring.UserSearchResult(
                        userUid = "player_${team.id}_${name.lowercase().replace(" ", "_")}",
                        fullName = name,
                        profileImageUrl = null,
                        city = team.city,
                    )
                }
            }
        }.getOrDefault(emptyList())

        return (remoteResults + localPlayers + matchPlayers + teamPlayers)
            .distinctBy { it.userUid }
            .filter { user ->
                user.userUid.isNotBlank() && (ownerUid.isNullOrBlank() || user.userUid != ownerUid)
            }
    }

    suspend fun searchPlayerProfiles(query: String): List<PlayerProfile> {
        val clean = query.trim()
            .removePrefix("crichub://player/")
            .removePrefix("CRICHUB://PLAYER/")
            .trim()
        if (clean.isBlank()) return emptyList()
        val direct = playerDao.searchPlayers(clean)
        val alias = playerAliasDao.getByOldPublicId(clean.uppercase())
            ?.let { playerDao.getPlayerById(it.canonicalPlayerId) }
        return (direct + listOfNotNull(alias))
            .distinctBy { it.id }
            .filter { it.ownershipStatus != "MERGED" }
            .map { it.toDomain() }
    }

    suspend fun computeCareerStatsForPlayer(
        profile: PlayerProfile,
        formatFilter: StatsFormatFilter = StatsFormatFilter.ALL,
        teamFilter: String? = null,
    ): PlayerCareerStats {
        val aliases = playerAliasDao.getAliasesForCanonical(profile.id)
        val allPlayerIds = (listOf(profile.id) + aliases.map { it.oldPlayerId }).toSet()

        val matchPlayers = matchPlayerDao.getMatchPlayersByPermanentIds(allPlayerIds.toList())
        val allMatches = matchDao.getAllMatches()
        val allMatchPlayersByMatch = matchPlayerDao.getAllMatchPlayers().groupBy { it.matchId }
        val allDeliveries = deliveryDao.getAllActiveDeliveries().map { it.toDomain() }
        val memberships = teamMembershipDao.getMembershipsForPlayers(allPlayerIds.toList())
        val teamsById = teamDao.getAllTeamsOnce().associateBy { it.id }

        val matchRecords = allMatches.map { m ->
            val mps = allMatchPlayersByMatch[m.id].orEmpty()
            val setupWithPlayers = m.toMatchSetup().copy(
                teamAPlayers = mps.filter { it.teamName == m.teamAName }.map { mp ->
                    TeamPlayerOption(id = mp.id, name = mp.displayName, role = mp.playingRole, permanentPlayerId = mp.permanentPlayerId)
                },
                teamBPlayers = mps.filter { it.teamName == m.teamBName }.map { mp ->
                    TeamPlayerOption(id = mp.id, name = mp.displayName, role = mp.playingRole, permanentPlayerId = mp.permanentPlayerId)
                },
            )
            MatchRecordForStats(
                setup = setupWithPlayers,
                status = MatchStatus.entries.firstOrNull { it.name == m.status } ?: MatchStatus.LIVE,
                createdAtMillis = m.createdAtMillis,
                updatedAtMillis = m.updatedAtMillis,
                innings1Declared = m.innings1Declared,
                innings2Declared = m.innings2Declared,
                initialStrikerInnings1 = m.initialStrikerInnings1,
                initialNonStrikerInnings1 = m.initialNonStrikerInnings1,
                initialBowlerInnings1 = m.initialBowlerInnings1,
                initialStrikerInnings2 = m.initialStrikerInnings2,
                initialNonStrikerInnings2 = m.initialNonStrikerInnings2,
                initialBowlerInnings2 = m.initialBowlerInnings2,
                playerOfMatchOverride = m.playerOfMatchOverride,
                initialStrikerInnings1MatchPlayerId = m.initialStrikerInnings1MatchPlayerId,
                initialNonStrikerInnings1MatchPlayerId = m.initialNonStrikerInnings1MatchPlayerId,
                initialBowlerInnings1MatchPlayerId = m.initialBowlerInnings1MatchPlayerId,
                initialStrikerInnings2MatchPlayerId = m.initialStrikerInnings2MatchPlayerId,
                initialNonStrikerInnings2MatchPlayerId = m.initialNonStrikerInnings2MatchPlayerId,
                initialBowlerInnings2MatchPlayerId = m.initialBowlerInnings2MatchPlayerId,
                playerOfMatchMatchPlayerId = m.playerOfMatchMatchPlayerId,
                playerOfMatchPermanentPlayerId = m.playerOfMatchPermanentPlayerId,
            )
        }
        val mpAttributions = matchPlayers.map { mp ->
            MatchPlayerAttribution(
                matchPlayerId = mp.id,
                matchId = mp.matchId,
                teamId = mp.teamId,
                teamName = mp.teamName,
                permanentPlayerId = mp.permanentPlayerId,
                displayName = mp.displayName,
                isCaptain = mp.isCaptain,
                isWicketKeeper = mp.isWicketKeeper,
                teamPlayerId = mp.teamPlayerId,
            )
        }
        val membershipInfos = memberships.mapNotNull { mem ->
            val tName = teamsById[mem.teamId]?.name ?: return@mapNotNull null
            PlayerTeamMembershipInfo(
                teamId = mem.teamId,
                teamName = tName,
                playerId = mem.playerId,
                teamRole = mem.teamRole,
                status = mem.status,
            )
        }

        return PlayerStatsEngine.computeCareerStats(
            profile = profile,
            allKnownPlayerIds = allPlayerIds,
            linkedMatchPlayers = mpAttributions,
            matches = matchRecords,
            allDeliveries = allDeliveries,
            memberships = membershipInfos,
            formatFilter = formatFilter,
            teamFilter = teamFilter,
        )
    }

    suspend fun submitPlayerClaim(playerId: String, contact: String): Result<PlayerProfile> {
        val userUid = currentUid() ?: "guest"
        val cleanContact = contact.trim()
        if (cleanContact.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter mobile number or email."))
        }
        val target = playerDao.getPlayerById(playerId)
            ?: return Result.failure(IllegalStateException("Player profile not found."))

        val canImmediateClaim = target.ownershipStatus != ProfileOwnershipStatus.CLAIMED.name &&
            (target.associatedUserUid == null || target.associatedUserUid == userUid)

        val status = if (canImmediateClaim) "APPROVED" else "PENDING"
        val claim = PlayerClaimRequestEntity(
            id = UUID.randomUUID().toString(),
            playerId = playerId,
            requesterUserUid = userUid,
            requesterContact = cleanContact,
            status = status,
        )
        playerClaimDao.insertClaim(claim)
        enqueueSync("PLAYER_CLAIM", claim.id)

        val updatedProfile = if (canImmediateClaim) {
            val isEmail = cleanContact.contains("@")
            val claimed = target.copy(
                associatedUserUid = userUid,
                ownershipStatus = ProfileOwnershipStatus.CLAIMED.name,
                verifiedEmail = if (isEmail) cleanContact else target.verifiedEmail,
                verifiedMobile = if (!isEmail) cleanContact else target.verifiedMobile,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
            playerDao.upsertPlayer(claimed)
            enqueueSync("PLAYER", claimed.id)
            claimed
        } else {
            target
        }
        runCatching {
            notificationDispatcher.onPlayerClaimSubmitted(updatedProfile.id, updatedProfile.fullName)
        }
        return Result.success(updatedProfile.toDomain())
    }

    suspend fun submitPlayerMerge(canonicalPlayerId: String, duplicatePublicId: String): Result<String> {
        val userUid = currentUid() ?: "guest"
        val normalizedPublicId = duplicatePublicId.trim()
            .removePrefix("crichub://player/")
            .removePrefix("CRICHUB://PLAYER/")
            .trim()
            .uppercase()

        if (normalizedPublicId.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a valid CricHub Player ID (e.g. CH-8K29F4)."))
        }

        val dup = playerDao.getPlayerByPublicId(normalizedPublicId)
            ?: return Result.failure(IllegalStateException("No player found with ID $normalizedPublicId."))

        if (dup.id == canonicalPlayerId) {
            return Result.failure(IllegalStateException("Cannot merge a profile into itself."))
        }
        if (dup.ownershipStatus == "MERGED") {
            return Result.failure(IllegalStateException("$normalizedPublicId has already been merged."))
        }

        val canonicalAliases = playerAliasDao.getAliasesForCanonical(canonicalPlayerId).map { it.oldPlayerId }
        val canonicalMps = matchPlayerDao.getMatchPlayersByPermanentIds(listOf(canonicalPlayerId) + canonicalAliases)
        val duplicateMps = matchPlayerDao.getMatchPlayersByPermanentIds(listOf(dup.id))

        val eligibility = PlayerStatsEngine.checkMergeEligibility(
            canonicalPlayers = canonicalMps.map {
                MatchPlayerAttribution(it.id, it.matchId, it.teamId, it.teamName, it.permanentPlayerId, it.displayName, it.isCaptain, it.isWicketKeeper)
            },
            duplicatePlayers = duplicateMps.map {
                MatchPlayerAttribution(it.id, it.matchId, it.teamId, it.teamName, it.permanentPlayerId, it.displayName, it.isCaptain, it.isWicketKeeper)
            },
        )

        if (eligibility is MergeCheckResult.Conflict) {
            val conflictMerge = PlayerMergeRequestEntity(
                id = UUID.randomUUID().toString(),
                canonicalPlayerId = canonicalPlayerId,
                duplicatePlayerId = dup.id,
                requesterUserUid = userUid,
                status = "CONFLICT_REVIEW",
            )
            playerMergeDao.insertMerge(conflictMerge)
            enqueueSync("PLAYER_MERGE", conflictMerge.id)
            return Result.failure(IllegalStateException(eligibility.reason))
        }

        // Safe merge: create alias, reassign match_players and memberships, mark duplicate MERGED
        val alias = PlayerAliasEntity(
            id = UUID.randomUUID().toString(),
            canonicalPlayerId = canonicalPlayerId,
            oldPlayerId = dup.id,
            oldPublicPlayerId = dup.publicPlayerId,
            mergedByUid = userUid,
        )
        playerAliasDao.insertAlias(alias)
        matchPlayerDao.reassignPermanentPlayer(dup.id, canonicalPlayerId)
        teamMembershipDao.reassignPlayer(dup.id, canonicalPlayerId)
        playerDao.upsertPlayer(
            dup.copy(
                ownershipStatus = "MERGED",
                associatedUserUid = null,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        val approvedMerge = PlayerMergeRequestEntity(
            id = UUID.randomUUID().toString(),
            canonicalPlayerId = canonicalPlayerId,
            duplicatePlayerId = dup.id,
            requesterUserUid = userUid,
            status = "APPROVED",
        )
        playerMergeDao.insertMerge(approvedMerge)
        enqueueSync("PLAYER", dup.id)
        enqueueSync("PLAYER_MERGE", approvedMerge.id)
        return Result.success("Merged ${dup.fullName} (${dup.publicPlayerId}) into this profile.")
    }

    private suspend fun enqueueSync(entityType: String, entityId: String, parentId: String? = null) {
        val activeUid = currentUid()
        if (!activeUid.isNullOrBlank()) {
            when (entityType) {
                "TOURNAMENT" -> {
                    val t = tournamentDao.getTournamentById(entityId)
                    if (t != null && t.ownerUid.isNullOrBlank()) {
                        tournamentDao.updateSyncState(t.id, t.syncState, activeUid)
                    }
                }
                "MATCH" -> {
                    val m = matchDao.getMatchById(entityId)
                    if (m != null && m.ownerUid.isNullOrBlank()) {
                        matchDao.updateSyncState(m.id, m.syncState, activeUid)
                    }
                }
                "TEAM" -> {
                    val tm = teamDao.getTeamById(entityId)
                    if (tm != null && tm.ownerUid.isNullOrBlank()) {
                        teamDao.updateSyncState(tm.id, tm.syncState, activeUid)
                    }
                }
            }
        }
        pendingDao.enqueue(
            PendingSyncOpEntity(
                id = "${entityType}_$entityId",
                entityType = entityType,
                entityId = entityId,
                parentId = parentId,
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        if (activeUid != null) {
            SyncWorker.schedule(context)
        }
    }

    private fun buildScoreState(
        entity: MatchEntity,
        deliveries: List<DeliveryEvent>,
        matchPlayers: List<MatchPlayerEntity> = emptyList(),
    ): MatchScoreState {
        val participantDirectory = matchPlayers.associate { mp ->
            mp.id to MatchParticipantInfo(
                matchPlayerId = mp.id,
                displayName = mp.displayName,
                teamName = mp.teamName,
                teamId = mp.teamId,
                teamPlayerId = mp.teamPlayerId,
                permanentPlayerId = mp.permanentPlayerId,
                originType = PlayerOriginType.entries.firstOrNull { it.name == mp.originType }
                    ?: PlayerOriginType.TEMPORARY,
            )
        }
        val baseSetup = entity.toMatchSetup()
        val setup = if (matchPlayers.isNotEmpty()) {
            baseSetup.copy(
                teamAPlayers = matchPlayers.filter { it.teamName == entity.teamAName }.map { mp ->
                    TeamPlayerOption(id = mp.id, name = mp.displayName, role = mp.playingRole, permanentPlayerId = mp.permanentPlayerId)
                },
                teamBPlayers = matchPlayers.filter { it.teamName == entity.teamBName }.map { mp ->
                    TeamPlayerOption(id = mp.id, name = mp.displayName, role = mp.playingRole, permanentPlayerId = mp.permanentPlayerId)
                },
            )
        } else {
            baseSetup
        }
        return CricketScoringEngine.computeMatchState(
            setup = setup,
            deliveries = deliveries,
            persistedStatus = MatchStatus.entries.firstOrNull { it.name == entity.status } ?: MatchStatus.LIVE,
            innings1Declared = entity.innings1Declared,
            innings2Declared = entity.innings2Declared,
            initialStrikerInnings1 = entity.initialStrikerInnings1,
            initialNonStrikerInnings1 = entity.initialNonStrikerInnings1,
            initialBowlerInnings1 = entity.initialBowlerInnings1,
            initialStrikerInnings2 = entity.initialStrikerInnings2,
            initialNonStrikerInnings2 = entity.initialNonStrikerInnings2,
            initialBowlerInnings2 = entity.initialBowlerInnings2,
            playerOfMatchOverride = entity.playerOfMatchOverride,
            initialStrikerInnings1MatchPlayerId = entity.initialStrikerInnings1MatchPlayerId,
            initialNonStrikerInnings1MatchPlayerId = entity.initialNonStrikerInnings1MatchPlayerId,
            initialBowlerInnings1MatchPlayerId = entity.initialBowlerInnings1MatchPlayerId,
            initialStrikerInnings2MatchPlayerId = entity.initialStrikerInnings2MatchPlayerId,
            initialNonStrikerInnings2MatchPlayerId = entity.initialNonStrikerInnings2MatchPlayerId,
            initialBowlerInnings2MatchPlayerId = entity.initialBowlerInnings2MatchPlayerId,
            playerOfMatchMatchPlayerId = entity.playerOfMatchMatchPlayerId,
            playerOfMatchPermanentPlayerId = entity.playerOfMatchPermanentPlayerId,
            participantDirectory = participantDirectory,
        )
    }

    private fun TournamentEntity.toOverview(): TournamentOverview {
        val teams = CricHubJson.decodeStringList(teamsJson)
        val fixtures = CricHubJson.decodeTournamentFixtures(fixturesJson)
        val expenses = CricHubJson.decodeTournamentExpenses(expensesJson)
        val rawConfig = CricHubJson.decodeTournamentExtendedConfig(extendedConfigJson)
        val parsedFormat = TournamentFormat.entries.firstOrNull { it.name == format } ?: TournamentFormat.LEAGUE
        val parsedBall = BallType.entries.firstOrNull { it.name == ballType } ?: BallType.TENNIS_HARD
        val parsedStatus = if (isDraft) {
            TournamentStatus.DRAFT
        } else {
            TournamentStatus.entries.firstOrNull { it.name == status } ?: TournamentStatus.REGISTRATION_OPEN
        }
        val parsedCategory = TournamentCategory.entries.firstOrNull { it.name == category } ?: rawConfig.category

        val regs = if (rawConfig.registrations.isEmpty() && teams.isNotEmpty()) {
            teams.map { tName ->
                TournamentRegistration(
                    id = "reg_${tName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    teamName = tName,
                    shortName = TeamSelectionEngine.deriveShortName(tName),
                    status = RegistrationStatus.CONFIRMED,
                    agreedFeeInr = entryFeeInr,
                )
            }
        } else {
            rawConfig.registrations
        }

        val txs = if (rawConfig.transactions.isEmpty() && expenses.any { it.isPaid }) {
            expenses.filter { it.isPaid }.map { item ->
                val kind = when (item.category) {
                    com.crichub.app.domain.scoring.ExpenseCategory.ENTRY_FEE -> TransactionKind.ENTRY_PAYMENT
                    com.crichub.app.domain.scoring.ExpenseCategory.SPONSORSHIP -> TransactionKind.SPONSORSHIP
                    com.crichub.app.domain.scoring.ExpenseCategory.PRIZE_MONEY -> TransactionKind.PRIZE_PAYOUT
                    else -> TransactionKind.EXPENSE
                }
                val matchedReg = regs.firstOrNull { it.teamName.equals(item.teamOrParty, ignoreCase = true) }
                TournamentTransaction(
                    id = item.id,
                    kind = kind,
                    amountInr = item.amountInr,
                    teamRegId = matchedReg?.id,
                    teamName = matchedReg?.teamName ?: item.teamOrParty.takeIf { it.isNotBlank() },
                    category = item.title,
                    method = PaymentMethod.CASH,
                )
            }
        } else {
            rawConfig.transactions
        }

        val effectivePrizes = if (rawConfig.prizes.winnerCashInr == 0 && prizePoolInr > 0) {
            rawConfig.prizes.copy(winnerCashInr = prizePoolInr)
        } else {
            rawConfig.prizes
        }

        val resolvedPlayingFormat = rawConfig.playingFormat.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: rawConfig.playingConditions.format.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: PlayingFormat.fromCode(playingFormat)
        val resolvedPlayingConditions = if (
            rawConfig.playingConditions.format == PlayingFormat.NOT_SPECIFIED &&
            resolvedPlayingFormat != PlayingFormat.NOT_SPECIFIED
        ) {
            rawConfig.playingConditions.copy(format = resolvedPlayingFormat)
        } else rawConfig.playingConditions

        val effectiveConfig = rawConfig.copy(
            category = parsedCategory,
            endDateLabel = endDateLabel.ifBlank { rawConfig.endDateLabel },
            prizes = effectivePrizes,
            registrations = regs,
            transactions = txs,
            playingFormat = resolvedPlayingFormat,
            playingConditions = resolvedPlayingConditions,
            location = if (rawConfig.location.venueName.isBlank() && venue.isNotBlank()) {
                rawConfig.location.copy(venueName = venue, city = rawConfig.location.city.ifBlank { cityRegion })
            } else rawConfig.location,
        )

        val confirmedTeams = if (regs.isNotEmpty()) {
            regs.filter { it.status == RegistrationStatus.CONFIRMED }.map { it.teamName }
        } else teams

        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = entryFeeInr,
            registrations = regs,
            transactions = txs,
            prizes = effectivePrizes,
            maxTeams = effectiveConfig.maxTeams,
        )

        return TournamentOverview(
            entity = this,
            format = parsedFormat,
            ballType = parsedBall,
            status = parsedStatus,
            category = parsedCategory,
            teams = confirmedTeams,
            fixtures = fixtures,
            expenses = expenses,
            config = effectiveConfig,
            registrations = regs,
            transactions = txs,
            financialSummary = summary,
            playingFormat = resolvedPlayingFormat,
            playingConditions = resolvedPlayingConditions,
        )
    }

    private fun FirestoreTournament.toPublicOverview(): TournamentOverview {
        val snap = CricHubJson.decodeTournamentPublicSnapshot(publicConfigJson.orEmpty())
        val parsedFormat = TournamentFormat.entries.firstOrNull { it.name == format } ?: TournamentFormat.LEAGUE
        val parsedBall = BallType.entries.firstOrNull { it.name == ballType } ?: BallType.TENNIS_HARD
        val parsedStatus = TournamentStatus.entries.firstOrNull { it.name == status } ?: TournamentStatus.REGISTRATION_OPEN
        val parsedCategory = snap?.category
            ?: TournamentCategory.entries.firstOrNull { it.name == category }
            ?: TournamentCategory.VILLAGE

        val regs = teamNames.map { tName ->
            TournamentRegistration(
                id = "pub_${tName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                teamName = tName,
                shortName = TeamSelectionEngine.deriveShortName(tName),
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = entryFeeInr.toInt(),
            )
        }
        val organizer = TournamentOrganizerConfig(
            contactName = snap?.publicOrganizerName.orEmpty(),
            primaryMobile = snap?.publicOrganizerPhone.orEmpty(),
            whatsappNumber = snap?.publicOrganizerWhatsapp.orEmpty(),
            organizationName = snap?.publicOrganizerOrg.orEmpty(),
            publicShowPhone = !snap?.publicOrganizerPhone.isNullOrBlank(),
            publicShowWhatsapp = !snap?.publicOrganizerWhatsapp.isNullOrBlank(),
            publicShowName = !snap?.publicOrganizerName.isNullOrBlank(),
            coOrganizerUids = snap?.coOrganizerUids.orEmpty(),
            scorerUids = snap?.scorerUids.orEmpty(),
        )
        val prizes = snap?.prizes ?: TournamentPrizeConfig(winnerCashInr = prizePoolInr.toInt())
        val decodedCond = playingConditionsJson?.takeIf { it.isNotBlank() }?.let { CricHubJson.decodePlayingConditions(it) }
        val resolvedPlayingFormat = snap?.playingFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: snap?.playingConditions?.format?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: decodedCond?.format?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
            ?: PlayingFormat.fromCode(playingFormat)
        val resolvedPlayingConditions = (snap?.playingConditions?.takeIf {
            it.format != PlayingFormat.NOT_SPECIFIED || it.pitchLengthYards != null || it.bowlingDeliveryStyle.isNotBlank()
        } ?: decodedCond ?: PlayingConditions()).let { cond ->
            if (cond.format == PlayingFormat.NOT_SPECIFIED && resolvedPlayingFormat != PlayingFormat.NOT_SPECIFIED) {
                cond.copy(format = resolvedPlayingFormat)
            } else cond
        }
        val config = TournamentExtendedConfig(
            category = parsedCategory,
            description = snap?.description.orEmpty(),
            endDateLabel = snap?.endDateLabel ?: endDateLabel,
            logoUrl = snap?.logoUrl,
            maxTeams = snap?.maxTeams ?: maxTeams.toInt().coerceIn(2, 128),
            playersPerTeam = snap?.playersPerTeam ?: playersPerTeam.toInt().coerceIn(2, 15),
            advanceRequired = snap?.advanceRequired ?: false,
            requiredAdvanceInr = snap?.requiredAdvanceInr ?: 0,
            registrationDeadlineLabel = snap?.registrationDeadlineLabel.orEmpty(),
            waitlistEnabled = snap?.waitlistEnabled ?: true,
            squadPolicy = snap?.squadPolicy ?: SquadPolicy.OPEN_SQUAD,
            matchRules = snap?.matchRules ?: MatchRules(),
            customRules = snap?.customRules.orEmpty(),
            location = snap?.location ?: TournamentLocationConfig(venueName = venue.orEmpty(), city = cityRegion),
            prizes = prizes,
            organizer = organizer,
            posterConfig = snap?.posterConfig ?: TournamentPosterConfig(),
            awards = snap?.awards ?: TournamentAwardsConfig(),
            playingFormat = resolvedPlayingFormat,
            playingConditions = resolvedPlayingConditions,
            fixturesPublished = snap?.fixturesPublished ?: fixturesPublished,
            registrationOpen = snap?.registrationOpen ?: registrationOpen,
            registrations = regs,
            transactions = emptyList(),
            fixtureSetupMode = snap?.fixtureSetupMode ?: FixtureSetupMode.AUTO_GENERATE,
            scheduleConfig = snap?.scheduleConfig ?: TournamentScheduleConfig(),
            organizerMembers = snap?.organizerMembers.orEmpty(),
            fixtureConfig = snap?.fixtureConfig ?: TournamentFixtureConfig(),
            reentryEvents = snap?.reentryEvents.orEmpty(),
        )
        val syntheticEntity = TournamentEntity(
            id = id,
            name = name,
            format = parsedFormat.name,
            ballType = parsedBall.name,
            oversPerMatch = oversPerMatch.toInt().coerceIn(1, 50),
            cityRegion = cityRegion,
            venue = venue.orEmpty(),
            startDateLabel = startDateLabel,
            endDateLabel = endDateLabel.ifBlank { snap?.endDateLabel.orEmpty() },
            category = parsedCategory.name,
            entryFeeInr = entryFeeInr.toInt(),
            prizePoolInr = prizePoolInr.toInt(),
            bannerUrl = com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(bannerUrl)
                ?: com.crichub.app.core.common.MediaUrlResolver.normalizeUrl(snap?.bannerUrl),
            status = parsedStatus.name,
            visibility = visibility,
            rulesSummary = rulesSummary,
            teamsJson = CricHubJson.encodeStringList(teamNames),
            fixturesJson = CricHubJson.encodeTournamentFixtures(if (config.fixturesPublished) snap?.fixtures.orEmpty() else emptyList()),
            expensesJson = "[]",
            extendedConfigJson = "",
            playingFormat = resolvedPlayingFormat.code,
            ownerUid = userId,
            creatorName = creatorName.ifBlank { snap?.creatorName.orEmpty() },
            syncState = LocalSyncState.SYNCED.name,
            createdAtMillis = (createdAt?.seconds ?: 0L) * 1000L,
            updatedAtMillis = (updatedAt?.seconds ?: 0L) * 1000L,
        )
        return TournamentOverview(
            entity = syntheticEntity,
            format = parsedFormat,
            ballType = parsedBall,
            status = parsedStatus,
            category = parsedCategory,
            teams = teamNames,
            fixtures = if (config.fixturesPublished) snap?.fixtures.orEmpty() else emptyList(),
            expenses = emptyList(),
            config = config,
            registrations = regs,
            transactions = emptyList(),
            playingFormat = resolvedPlayingFormat,
            playingConditions = resolvedPlayingConditions,
            financialSummary = TournamentFinancialSummary(
                expectedEntryFeesInr = 0,
                totalCollectedInr = 0,
                advancePortionInr = 0,
                totalWaivedInr = 0,
                totalRefundedInr = 0,
                outstandingEntryFeesInr = 0,
                sponsorshipAndIncomeInr = 0,
                totalExpensesInr = 0,
                plannedExpensesInr = 0,
                prizePayoutsInr = 0,
                availableCashBalanceInr = 0,
                projectedSurplusDeficitInr = 0,
                teamBreakdowns = emptyList(),
            ),
        )
    }

    private fun PlayerProfileEntity.toDomain(): com.crichub.app.domain.scoring.PlayerProfile =
        com.crichub.app.domain.scoring.PlayerProfile(
            id = id,
            publicPlayerId = publicPlayerId,
            fullName = fullName,
            nickname = nickname,
            photoUrl = photoUrl,
            city = city,
            district = district,
            state = state,
            country = country ?: "India",
            playingRole = com.crichub.app.domain.scoring.PlayerRole.entries.firstOrNull { it.name == playingRole } ?: com.crichub.app.domain.scoring.PlayerRole.ALL_ROUNDER,
            battingStyle = battingStyle,
            bowlingArm = bowlingArm ?: "Right-arm",
            bowlingStyle = bowlingStyle ?: "Medium",
            preferredFormat = preferredFormat ?: "Tennis Ball",
            preferredBallType = BallType.entries.firstOrNull { it.name == preferredBallType } ?: BallType.TENNIS_HARD,
            ownershipStatus = com.crichub.app.domain.scoring.ProfileOwnershipStatus.entries.firstOrNull { it.name == ownershipStatus } ?: com.crichub.app.domain.scoring.ProfileOwnershipStatus.UNCLAIMED,
            associatedUserUid = associatedUserUid,
            verifiedMobile = verifiedMobile,
            verifiedEmail = verifiedEmail,
            dateOfBirth = dateOfBirth,
            updatedAtMillis = updatedAtMillis,
        )

    // region Tournament Posters & Quotas

    fun observeTournamentPosters(tournamentId: String): Flow<List<TournamentPosterRecord>> =
        tournamentPosterDao.observePostersForTournament(tournamentId).map { list ->
            list.map { it.toDomainPoster() }
        }

    suspend fun refreshTournamentPostersFromCloud(tournamentId: String) = withContext(Dispatchers.IO) {
        val remote = firestoreRepo.fetchTournamentPosters(tournamentId).getOrNull() ?: return@withContext
        val localExisting = tournamentPosterDao.getPostersForTournament(tournamentId).associateBy { it.id }
        val merged = remote.map { fp ->
            val existingLocal = localExisting[fp.id]
            TournamentPosterEntity(
                id = fp.id,
                tournamentId = fp.tournamentId.ifBlank { tournamentId },
                imageUrl = fp.imageUrl,
                localFilePath = existingLocal?.localFilePath,
                cloudinaryPublicId = fp.cloudinaryPublicId,
                aiProvider = fp.aiProvider,
                aiModel = fp.aiModel,
                designStyle = fp.designStyle,
                language = fp.language,
                aspectRatio = fp.aspectRatio,
                tournamentDataRevision = fp.tournamentDataRevision,
                verificationStatus = fp.verificationStatus,
                verificationSummaryJson = fp.verificationSummaryJson ?: "{}",
                approved = fp.approved,
                customPromptNote = fp.customPromptNote.orEmpty(),
                createdBy = fp.createdBy.ifBlank { fp.userId },
                createdAtMillis = fp.createdAtMillis,
                updatedAtMillis = System.currentTimeMillis(),
                syncState = LocalSyncState.SYNCED.name,
            )
        }
        if (merged.isNotEmpty()) {
            tournamentPosterDao.upsertPosters(merged)
        }
    }

    suspend fun loadPosterQuotaSnapshot(
        tournamentId: String,
        policy: PosterQuotaPolicy = PosterQuotaPolicy(),
    ): PosterQuotaSnapshot = withContext(Dispatchers.IO) {
        val dayKey = currentPosterDayKey()
        val uidKey = currentUid() ?: "local"

        var genUsed = posterQuotaPrefs.getInt("t_${tournamentId}_gen", 0)
        var regenUsed = posterQuotaPrefs.getInt("t_${tournamentId}_regen", 0)
        var dailyUsed = posterQuotaPrefs.getInt("u_${uidKey}_day_$dayKey", 0)

        val remoteTQuota = firestoreRepo.fetchTournamentPosterQuota(tournamentId).getOrNull()
        if (remoteTQuota != null) {
            genUsed = maxOf(genUsed, remoteTQuota.generationsUsed.toInt())
            regenUsed = maxOf(regenUsed, remoteTQuota.regenerationsUsed.toInt())
        }
        val remoteDayQuota = firestoreRepo.fetchUserDailyPosterQuota(dayKey).getOrNull()
        if (remoteDayQuota != null) {
            dailyUsed = maxOf(dailyUsed, remoteDayQuota.generationsCount.toInt())
        }

        posterQuotaPrefs.edit()
            .putInt("t_${tournamentId}_gen", genUsed)
            .putInt("t_${tournamentId}_regen", regenUsed)
            .putInt("u_${uidKey}_day_$dayKey", dailyUsed)
            .commit()

        PosterQuotaSnapshot(
            generationsUsed = genUsed,
            regenerationsUsed = regenUsed,
            dailyGenerationsUsed = dailyUsed,
            policy = policy,
        )
    }

    suspend fun consumePosterGenerationQuota(
        tournamentId: String,
        isRegeneration: Boolean,
        policy: PosterQuotaPolicy = PosterQuotaPolicy(),
    ): PosterQuotaSnapshot = withContext(Dispatchers.IO) {
        val before = loadPosterQuotaSnapshot(tournamentId, policy)
        val dayKey = currentPosterDayKey()
        val uidKey = currentUid() ?: "local"

        val newGen = if (!isRegeneration) before.generationsUsed + 1 else before.generationsUsed
        val newRegen = if (isRegeneration) before.regenerationsUsed + 1 else before.regenerationsUsed
        val newDaily = before.dailyGenerationsUsed + 1

        posterQuotaPrefs.edit()
            .putInt("t_${tournamentId}_gen", newGen)
            .putInt("t_${tournamentId}_regen", newRegen)
            .putInt("u_${uidKey}_day_$dayKey", newDaily)
            .commit()

        firestoreRepo.upsertTournamentPosterQuota(
            tournamentId = tournamentId,
            generationsUsed = newGen.toLong(),
            regenerationsUsed = newRegen.toLong(),
            freeGenerationLimit = policy.freeGenerationLimit.toLong(),
            freeRegenerationLimit = policy.freeRegenerationLimit.toLong(),
        )
        firestoreRepo.upsertUserDailyPosterQuota(
            dayKey = dayKey,
            generationsCount = newDaily.toLong(),
            dailyGlobalCap = policy.dailyGlobalCap.toLong(),
        )

        PosterQuotaSnapshot(
            generationsUsed = newGen,
            regenerationsUsed = newRegen,
            dailyGenerationsUsed = newDaily,
            policy = policy,
        )
    }

    suspend fun saveTournamentPoster(
        record: TournamentPosterRecord,
    ): Result<TournamentPosterRecord> = withContext(Dispatchers.IO) {
        val uid = currentUid().orEmpty()
        val effectiveCreator = record.createdBy.ifBlank { uid.ifBlank { "organizer" } }
        val reportJson = record.verificationReport?.let {
            runCatching { CricHubJson.json.encodeToString(it) }.getOrNull()
        } ?: "{}"

        val entity = TournamentPosterEntity(
            id = record.id,
            tournamentId = record.tournamentId,
            imageUrl = record.imageUrl,
            localFilePath = record.localFilePath,
            cloudinaryPublicId = record.cloudinaryPublicId,
            aiProvider = record.aiProvider.name,
            aiModel = record.aiModel,
            designStyle = record.designStyle.name,
            language = record.language.code,
            aspectRatio = record.aspectRatio.firestoreKey,
            tournamentDataRevision = record.tournamentDataRevision,
            verificationStatus = record.verificationStatus.name,
            verificationSummaryJson = reportJson,
            approved = record.approved,
            customPromptNote = record.customPromptNote,
            createdBy = effectiveCreator,
            createdAtMillis = record.createdAtMillis,
            updatedAtMillis = System.currentTimeMillis(),
            syncState = LocalSyncState.PENDING_SYNC.name,
        )
        tournamentPosterDao.upsertPoster(entity)

        val isCloudUrl = !com.crichub.app.core.common.MediaUrlResolver.isLocalUri(entity.imageUrl)
        val synced = if (uid.isNotBlank() && isCloudUrl) {
            firestoreRepo.upsertTournamentPoster(
                FirestoreTournamentPoster(
                    id = entity.id,
                    userId = uid,
                    tournamentId = entity.tournamentId,
                    imageUrl = entity.imageUrl,
                    cloudinaryPublicId = entity.cloudinaryPublicId,
                    aiProvider = entity.aiProvider,
                    aiModel = entity.aiModel,
                    designStyle = entity.designStyle,
                    language = entity.language,
                    aspectRatio = entity.aspectRatio,
                    tournamentDataRevision = entity.tournamentDataRevision,
                    verificationStatus = entity.verificationStatus,
                    verificationSummaryJson = entity.verificationSummaryJson.takeIf { it != "{}" },
                    approved = entity.approved,
                    customPromptNote = entity.customPromptNote.takeIf { it.isNotBlank() },
                    createdBy = entity.createdBy,
                    createdAtMillis = entity.createdAtMillis,
                )
            ).isSuccess
        } else {
            false
        }

        val finalEntity = if (synced) {
            entity.copy(syncState = LocalSyncState.SYNCED.name).also { tournamentPosterDao.upsertPoster(it) }
        } else {
            enqueueSync("TOURNAMENT_POSTER", entity.id, parentId = entity.tournamentId)
            entity
        }
        Result.success(finalEntity.toDomainPoster())
    }

    suspend fun updatePosterApproval(
        tournamentId: String,
        posterId: String,
        approved: Boolean,
        verificationStatus: PosterVerificationStatus,
        verificationReport: PosterVerificationReport?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = tournamentPosterDao.getPosterById(posterId)
            ?: return@withContext Result.failure(IllegalStateException("Poster not found locally"))
        val updatedReportJson = verificationReport?.let {
            runCatching { CricHubJson.json.encodeToString(it) }.getOrNull()
        } ?: existing.verificationSummaryJson
        val updated = existing.copy(
            approved = approved,
            verificationStatus = verificationStatus.name,
            verificationSummaryJson = updatedReportJson,
            updatedAtMillis = System.currentTimeMillis(),
            syncState = LocalSyncState.PENDING_SYNC.name,
        )
        tournamentPosterDao.upsertPoster(updated)
        val uid = currentUid()
        val isCloudUrl = !com.crichub.app.core.common.MediaUrlResolver.isLocalUri(updated.imageUrl)
        if (!uid.isNullOrBlank() && isCloudUrl) {
            val res = firestoreRepo.upsertTournamentPoster(
                FirestoreTournamentPoster(
                    id = updated.id,
                    userId = uid,
                    tournamentId = tournamentId,
                    imageUrl = updated.imageUrl,
                    cloudinaryPublicId = updated.cloudinaryPublicId,
                    aiProvider = updated.aiProvider,
                    aiModel = updated.aiModel,
                    designStyle = updated.designStyle,
                    language = updated.language,
                    aspectRatio = updated.aspectRatio,
                    tournamentDataRevision = updated.tournamentDataRevision,
                    verificationStatus = updated.verificationStatus,
                    verificationSummaryJson = updated.verificationSummaryJson.takeIf { it != "{}" },
                    approved = updated.approved,
                    customPromptNote = updated.customPromptNote.takeIf { it.isNotBlank() },
                    createdBy = updated.createdBy,
                    createdAtMillis = updated.createdAtMillis,
                )
            )
            if (res.isSuccess) {
                tournamentPosterDao.upsertPoster(updated.copy(syncState = LocalSyncState.SYNCED.name))
            } else {
                enqueueSync("TOURNAMENT_POSTER", updated.id, parentId = tournamentId)
            }
        } else {
            enqueueSync("TOURNAMENT_POSTER", updated.id, parentId = tournamentId)
        }
        Result.success(Unit)
    }

    suspend fun deleteTournamentPoster(
        tournamentId: String,
        posterId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        tournamentPosterDao.deletePoster(posterId)
        if (currentUid() != null) {
            val remote = firestoreRepo.deleteTournamentPoster(tournamentId, posterId)
            if (remote.isFailure) {
                enqueueSync("DELETE_TOURNAMENT_POSTER", posterId, parentId = tournamentId)
            }
        } else {
            enqueueSync("DELETE_TOURNAMENT_POSTER", posterId, parentId = tournamentId)
        }
        Result.success(Unit)
    }

    private fun currentPosterDayKey(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())

    private fun TournamentPosterEntity.toDomainPoster(): TournamentPosterRecord {
        val parsedReport = verificationSummaryJson
            .takeIf { it.isNotBlank() && it != "{}" }
            ?.let { raw -> runCatching { CricHubJson.json.decodeFromString<PosterVerificationReport>(raw) }.getOrNull() }
        return TournamentPosterRecord(
            id = id,
            tournamentId = tournamentId,
            imageUrl = imageUrl,
            localFilePath = localFilePath,
            cloudinaryPublicId = cloudinaryPublicId,
            aiProvider = PosterAiProviderType.fromName(aiProvider),
            aiModel = aiModel,
            designStyle = PosterDesignStyle.fromName(designStyle),
            language = PosterLanguage.fromCode(language),
            aspectRatio = PosterSizeOption.fromKey(aspectRatio),
            tournamentDataRevision = tournamentDataRevision,
            verificationStatus = PosterVerificationStatus.fromName(verificationStatus),
            verificationReport = parsedReport,
            approved = approved,
            customPromptNote = customPromptNote,
            createdBy = createdBy,
            createdAtMillis = createdAtMillis,
        )
    }

    // endregion

    // region Organizer Invitations, Multi-Device Sync, Match Handover & Quick Match Linking

    fun observeIncomingOrganizerInvitations(): Flow<List<OrganizerInvitationEntity>> {
        val uid = currentUid()
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        val localFlow = organizerInvitationDao.observeIncomingInvitations(uid)
        val remoteFlow = firestoreRepo.observeIncomingOrganizerInvitations(uid)
            .map { remotes -> remotes.map { it.toEntity() } }
            .onStart { emit(emptyList()) }
            .catch { emit(emptyList()) }
        return combine(localFlow, remoteFlow) { local, remote ->
            val byId = LinkedHashMap<String, OrganizerInvitationEntity>()
            local.forEach { byId[it.id] = it }
            remote.forEach { r ->
                val prev = byId[r.id]
                if (prev == null || r.updatedAtMillis >= prev.updatedAtMillis) {
                    byId[r.id] = r
                }
            }
            byId.values.sortedByDescending { it.updatedAtMillis }
        }
    }

    fun observeTournamentInvitations(tournamentId: String): Flow<List<OrganizerInvitationEntity>> {
        val uid = currentUid()
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        return organizerInvitationDao.observeTournamentInvitations(tournamentId)
    }

    suspend fun inviteTournamentStaff(
        tournamentId: String,
        user: com.crichub.app.domain.scoring.UserSearchResult,
        role: TournamentRole,
    ): Result<Unit> {
        val actorUid = currentUid()
            ?: return Result.failure(IllegalStateException("Sign in with Google to invite organizers."))
        if (role != TournamentRole.CO_ORGANIZER && role != TournamentRole.SCORER) {
            return Result.failure(IllegalArgumentException("Select Co-organizer or Scorer role."))
        }
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOwner(entity, actorUid).getOrElse { return Result.failure(it) }

        val targetUid = user.userUid.trim()
        if (targetUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid user selection."))
        }
        if (targetUid == entity.ownerUid || targetUid == actorUid) {
            return Result.failure(IllegalArgumentException("Tournament owner already has full access."))
        }
        val overview = entity.toOverview()
        if (targetUid in overview.config.organizer.coOrganizerUids || targetUid in overview.config.organizer.scorerUids) {
            return Result.failure(IllegalStateException("${user.fullName} already has an active role in this tournament."))
        }
        val invId = "${tournamentId}__${targetUid}"
        val existingInv = organizerInvitationDao.getById(invId)
        if (existingInv != null && existingInv.status == "PENDING") {
            return Result.failure(IllegalStateException("An invitation is already pending for ${user.fullName}."))
        }

        val ownerDisplay = overview.config.organizer.contactName.ifBlank {
            entity.creatorName.ifBlank { currentActorDisplayName() }
        }
        val remoteRes = firestoreRepo.sendOrganizerInvitation(
            tournamentId = tournamentId,
            tournamentName = entity.name,
            ownerName = ownerDisplay,
            inviteeUid = targetUid,
            inviteeName = user.fullName,
            inviteeCity = user.city,
            role = role.name,
        )
        if (remoteRes.isFailure) {
            android.util.Log.w("CricHubRepository", "Remote sendOrganizerInvitation failed or offline (continuing locally): ${remoteRes.exceptionOrNull()?.message}")
        }

        val now = System.currentTimeMillis()
        val invEntity = OrganizerInvitationEntity(
            id = invId,
            tournamentId = tournamentId,
            tournamentName = entity.name,
            ownerUid = entity.ownerUid ?: actorUid,
            ownerName = ownerDisplay,
            inviteeUid = targetUid,
            inviteeName = user.fullName,
            inviteeCity = user.city,
            role = role.name,
            status = "PENDING",
            createdAtMillis = existingInv?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        organizerInvitationDao.upsert(invEntity)

        val memberStub = OrganizerMemberRecord(
            userUid = targetUid,
            displayName = user.fullName,
            city = user.city,
            photoUrl = user.profileImageUrl,
            role = role,
            assignedAtMillis = now,
            assignedByUid = actorUid,
        )
        val audit = OrganizerAuditEntry(
            tournamentId = tournamentId,
            action = "INVITED",
            targetUid = targetUid,
            targetName = user.fullName,
            role = role.name,
            actorUid = actorUid,
            actorName = ownerDisplay,
            timestampMillis = now,
        )
        val updatedConfig = overview.config.copy(
            organizerMembers = (overview.config.organizerMembers.filterNot { it.userUid == targetUid } + memberStub),
            organizerAuditLog = (overview.config.organizerAuditLog + audit).takeLast(60),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)

        runCatching {
            firestoreRepo.appendOrganizerAuditEntry(
                tournamentId = tournamentId,
                auditId = audit.id,
                action = audit.action,
                targetUid = audit.targetUid,
                targetName = audit.targetName,
                role = audit.role,
                actorName = audit.actorName,
                timestampMillis = audit.timestampMillis,
            )
        }
        runCatching {
            val roleLabel = role.label
            firestoreRepo.sendTargetedUserNotification(
                recipientUid = targetUid,
                notificationId = "org_inv_${tournamentId}_${now}",
                category = NotificationCategory.ORGANIZER.name,
                eventType = NotificationEventType.ORGANIZER_INVITATION_RECEIVED.name,
                titleKey = "notif_title_organizer_invite",
                titleArgsJson = CricHubJson.encodeStringList(listOf(entity.name)),
                fallbackTitle = "Tournament invitation: ${entity.name}",
                bodyKey = "notif_body_organizer_invite",
                bodyArgsJson = CricHubJson.encodeStringList(listOf(ownerDisplay, roleLabel)),
                fallbackBody = "$ownerDisplay invited you as $roleLabel for ${entity.name}.",
                entityType = NotificationEntityType.TOURNAMENT.name,
                entityId = tournamentId,
                destinationType = NotificationDestinationType.ORGANIZER_INVITATIONS.name,
                destinationId = tournamentId,
                destinationTab = null,
                priority = NotificationPriority.HIGH.name,
                dedupKey = "org_inv:$tournamentId:$targetUid:$now",
                requiresOrganizerAccess = false,
                createdAtMillis = now,
            )
        }
        return Result.success(Unit)
    }

    suspend fun respondToOrganizerInvitation(
        tournamentId: String,
        accept: Boolean,
    ): Result<Unit> {
        val uid = currentUid()
            ?: return Result.failure(IllegalStateException("Sign in with Google to respond to invitations."))
        val res = firestoreRepo.respondToOrganizerInvitation(tournamentId, accept)
        if (res.isFailure) return res

        val invId = "${tournamentId}__${uid}"
        val existing = organizerInvitationDao.getById(invId)
        val now = System.currentTimeMillis()
        if (existing != null) {
            organizerInvitationDao.upsert(
                existing.copy(
                    status = if (accept) "ACCEPTED" else "DECLINED",
                    updatedAtMillis = now,
                )
            )
        }
        if (accept) {
            syncAccessibleTournamentsAndMatchesFromCloud()
        }
        return Result.success(Unit)
    }

    suspend fun cancelOrganizerInvitation(
        tournamentId: String,
        inviteeUid: String,
    ): Result<Unit> {
        val actorUid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOwner(entity, actorUid).getOrElse { return Result.failure(it) }

        val res = firestoreRepo.cancelOrRevokeOrganizerInvitation(tournamentId, inviteeUid, "CANCELLED")
        if (res.isFailure) return res

        val invId = "${tournamentId}__${inviteeUid}"
        val inv = organizerInvitationDao.getById(invId)
        val now = System.currentTimeMillis()
        if (inv != null) {
            organizerInvitationDao.upsert(inv.copy(status = "CANCELLED", updatedAtMillis = now))
        }
        val overview = entity.toOverview()
        val audit = OrganizerAuditEntry(
            tournamentId = tournamentId,
            action = "CANCELLED_INVITE",
            targetUid = inviteeUid,
            targetName = inv?.inviteeName ?: "Invited user",
            role = inv?.role ?: TournamentRole.SCORER.name,
            actorUid = actorUid,
            actorName = currentActorDisplayName(),
            timestampMillis = now,
        )
        val updatedConfig = overview.config.copy(
            organizerMembers = overview.config.organizerMembers.filterNot {
                it.userUid == inviteeUid &&
                    it.userUid !in overview.config.organizer.coOrganizerUids &&
                    it.userUid !in overview.config.organizer.scorerUids
            },
            organizerAuditLog = (overview.config.organizerAuditLog + audit).takeLast(60),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun changeOrganizerRole(
        tournamentId: String,
        targetUid: String,
        newRole: TournamentRole,
    ): Result<Unit> {
        val actorUid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        if (newRole != TournamentRole.CO_ORGANIZER && newRole != TournamentRole.SCORER) {
            return Result.failure(IllegalArgumentException("Select Co-organizer or Scorer role."))
        }
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOwner(entity, actorUid).getOrElse { return Result.failure(it) }
        if (targetUid == entity.ownerUid) {
            return Result.failure(IllegalArgumentException("Cannot change the tournament owner's role."))
        }

        val overview = entity.toOverview()
        val nextCoOrgs = if (newRole == TournamentRole.CO_ORGANIZER) {
            (overview.config.organizer.coOrganizerUids + targetUid).distinct()
        } else {
            overview.config.organizer.coOrganizerUids.filterNot { it == targetUid }
        }
        val nextScorers = if (newRole == TournamentRole.SCORER) {
            (overview.config.organizer.scorerUids + targetUid).filterNot { it in nextCoOrgs }.distinct()
        } else {
            overview.config.organizer.scorerUids.filterNot { it == targetUid }
        }
        val now = System.currentTimeMillis()
        val memberName = overview.config.organizerMembers.firstOrNull { it.userUid == targetUid }?.displayName ?: "Staff member"
        val updatedMembers = overview.config.organizerMembers.map { m ->
            if (m.userUid == targetUid) m.copy(role = newRole) else m
        }
        val audit = OrganizerAuditEntry(
            tournamentId = tournamentId,
            action = "ROLE_CHANGED",
            targetUid = targetUid,
            targetName = memberName,
            role = newRole.name,
            actorUid = actorUid,
            actorName = currentActorDisplayName(),
            timestampMillis = now,
        )
        val updatedConfig = overview.config.copy(
            organizer = overview.config.organizer.copy(
                coOrganizerUids = nextCoOrgs,
                scorerUids = nextScorers,
            ),
            organizerMembers = updatedMembers,
            organizerAuditLog = (overview.config.organizerAuditLog + audit).takeLast(60),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        )
        val invId = "${tournamentId}__${targetUid}"
        organizerInvitationDao.getById(invId)?.let { inv ->
            organizerInvitationDao.upsert(inv.copy(role = newRole.name, updatedAtMillis = now))
        }
        enqueueSync("TOURNAMENT", tournamentId)

        runCatching {
            firestoreRepo.appendOrganizerAuditEntry(
                tournamentId = tournamentId,
                auditId = audit.id,
                action = audit.action,
                targetUid = targetUid,
                targetName = memberName,
                role = newRole.name,
                actorName = audit.actorName,
                timestampMillis = now,
            )
            firestoreRepo.sendTargetedUserNotification(
                recipientUid = targetUid,
                notificationId = "org_role_${tournamentId}_${now}",
                category = NotificationCategory.ORGANIZER.name,
                eventType = NotificationEventType.ORGANIZER_ROLE_UPDATED.name,
                titleKey = "notif_title_organizer_role",
                titleArgsJson = CricHubJson.encodeStringList(listOf(entity.name)),
                fallbackTitle = "Role updated in ${entity.name}",
                bodyKey = "notif_body_organizer_role",
                bodyArgsJson = CricHubJson.encodeStringList(listOf(newRole.label)),
                fallbackBody = "Your tournament role is now ${newRole.label}.",
                entityType = NotificationEntityType.TOURNAMENT.name,
                entityId = tournamentId,
                destinationType = NotificationDestinationType.ORGANIZER_TOURNAMENT.name,
                destinationId = tournamentId,
                destinationTab = null,
                priority = NotificationPriority.HIGH.name,
                dedupKey = "org_role:$tournamentId:$targetUid:$now",
                requiresOrganizerAccess = true,
                createdAtMillis = now,
            )
        }
        return Result.success(Unit)
    }

    suspend fun revokeOrganizerAccess(
        tournamentId: String,
        targetUid: String,
    ): Result<Unit> {
        val actorUid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOwner(entity, actorUid).getOrElse { return Result.failure(it) }
        if (targetUid == entity.ownerUid) {
            return Result.failure(IllegalArgumentException("Cannot remove the tournament owner."))
        }

        val overview = entity.toOverview()
        val now = System.currentTimeMillis()
        val memberName = overview.config.organizerMembers.firstOrNull { it.userUid == targetUid }?.displayName ?: "Staff member"
        val prevRole = when {
            targetUid in overview.config.organizer.coOrganizerUids -> TournamentRole.CO_ORGANIZER.name
            targetUid in overview.config.organizer.scorerUids -> TournamentRole.SCORER.name
            else -> TournamentRole.NONE.name
        }
        val nextCoOrgs = overview.config.organizer.coOrganizerUids.filterNot { it == targetUid }
        val nextScorers = overview.config.organizer.scorerUids.filterNot { it == targetUid }
        val audit = OrganizerAuditEntry(
            tournamentId = tournamentId,
            action = "REVOKED",
            targetUid = targetUid,
            targetName = memberName,
            role = prevRole,
            actorUid = actorUid,
            actorName = currentActorDisplayName(),
            timestampMillis = now,
        )
        val updatedConfig = overview.config.copy(
            organizer = overview.config.organizer.copy(
                coOrganizerUids = nextCoOrgs,
                scorerUids = nextScorers,
            ),
            organizerMembers = overview.config.organizerMembers.filterNot { it.userUid == targetUid },
            organizerAuditLog = (overview.config.organizerAuditLog + audit).takeLast(60),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = now,
            )
        )
        val invId = "${tournamentId}__${targetUid}"
        organizerInvitationDao.getById(invId)?.let { inv ->
            organizerInvitationDao.upsert(inv.copy(status = "REVOKED", updatedAtMillis = now))
        }
        runCatching {
            firestoreRepo.cancelOrRevokeOrganizerInvitation(tournamentId, targetUid, "REVOKED")
        }
        enqueueSync("TOURNAMENT", tournamentId)

        runCatching {
            firestoreRepo.appendOrganizerAuditEntry(
                tournamentId = tournamentId,
                auditId = audit.id,
                action = audit.action,
                targetUid = targetUid,
                targetName = memberName,
                role = prevRole,
                actorName = audit.actorName,
                timestampMillis = now,
            )
            firestoreRepo.sendTargetedUserNotification(
                recipientUid = targetUid,
                notificationId = "org_rev_${tournamentId}_${now}",
                category = NotificationCategory.ORGANIZER.name,
                eventType = NotificationEventType.ORGANIZER_ACCESS_REVOKED.name,
                titleKey = "notif_title_organizer_revoked",
                titleArgsJson = CricHubJson.encodeStringList(listOf(entity.name)),
                fallbackTitle = "Access updated: ${entity.name}",
                bodyKey = "notif_body_organizer_revoked",
                bodyArgsJson = CricHubJson.encodeStringList(listOf(entity.name)),
                fallbackBody = "Your organizer or scorer access for ${entity.name} was removed.",
                entityType = NotificationEntityType.TOURNAMENT.name,
                entityId = tournamentId,
                destinationType = NotificationDestinationType.ORGANIZER_TOURNAMENT.name,
                destinationId = tournamentId,
                destinationTab = null,
                priority = NotificationPriority.NORMAL.name,
                dedupKey = "org_rev:$tournamentId:$targetUid:$now",
                requiresOrganizerAccess = false,
                createdAtMillis = now,
            )
        }
        return Result.success(Unit)
    }

    suspend fun syncAccessibleTournamentsAndMatchesFromCloud(): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext Result.success(Unit)
        try {
            val remoteInvites = firestoreRepo.fetchIncomingInvitationsOnce().getOrDefault(emptyList())
            if (remoteInvites.isNotEmpty()) {
                organizerInvitationDao.upsertAll(remoteInvites.map { it.toEntity() })
            }

            val accessibleRes = firestoreRepo.fetchAccessibleTournaments()
            if (accessibleRes.isFailure) {
                return@withContext Result.failure(
                    accessibleRes.exceptionOrNull() ?: IllegalStateException("Unable to refresh cloud tournaments.")
                )
            }
            val remoteTournaments = accessibleRes.getOrDefault(emptyList())
            val accessibleIds = remoteTournaments.map { it.id }.toSet()

            // Revoke local copies of delegated tournaments the user no longer belongs to (if no pending edits)
            val localTournaments = tournamentDao.getAllTournamentsOnce()
            for (localT in localTournaments) {
                val isDelegatedCopy = !localT.ownerUid.isNullOrBlank() && localT.ownerUid != uid
                if (isDelegatedCopy && localT.id !in accessibleIds && localT.syncState == LocalSyncState.SYNCED.name) {
                    tournamentDao.deleteTournament(localT.id)
                }
            }

            for (ft in remoteTournaments) {
                if (ft.id in deletedTournamentIds.value) continue
                val existingLocal = tournamentDao.getTournamentById(ft.id)
                val snap = CricHubJson.decodeTournamentPublicSnapshot(ft.publicConfigJson.orEmpty())
                val isOwner = ft.userId == uid
                val isCoOrg = !isOwner && uid in ft.coOrganizerUids
                val canAccessLedger = isOwner || isCoOrg

                val ledger = if (canAccessLedger) {
                    firestoreRepo.fetchTournamentLedgerOnce(ft.id).getOrNull()
                        ?.let { CricHubJson.decodePrivateTournamentLedger(it.ledgerJson) }
                } else null

                if (isOwner) {
                    val sentInvites = firestoreRepo.fetchTournamentInvitationsOnce(ft.id, ft.userId).getOrDefault(emptyList())
                    if (sentInvites.isNotEmpty()) {
                        organizerInvitationDao.upsertAll(sentInvites.map { it.toEntity() })
                    }
                }

                if (existingLocal == null || existingLocal.syncState != LocalSyncState.PENDING_SYNC.name) {
                    val prevConfig = existingLocal?.extendedConfigJson
                        ?.let { CricHubJson.decodeTournamentExtendedConfig(it) }
                    val mergedConfig = TournamentExtendedConfig(
                        category = snap?.category ?: prevConfig?.category ?: TournamentCategory.VILLAGE,
                        description = snap?.description ?: prevConfig?.description.orEmpty(),
                        endDateLabel = snap?.endDateLabel ?: ft.endDateLabel,
                        logoUrl = snap?.logoUrl ?: prevConfig?.logoUrl,
                        maxTeams = snap?.maxTeams ?: ft.maxTeams.toInt().coerceIn(2, 128),
                        playersPerTeam = snap?.playersPerTeam ?: ft.playersPerTeam.toInt().coerceIn(2, 15),
                        advanceRequired = snap?.advanceRequired ?: prevConfig?.advanceRequired ?: false,
                        requiredAdvanceInr = snap?.requiredAdvanceInr ?: prevConfig?.requiredAdvanceInr ?: 0,
                        registrationDeadlineLabel = snap?.registrationDeadlineLabel ?: prevConfig?.registrationDeadlineLabel.orEmpty(),
                        waitlistEnabled = snap?.waitlistEnabled ?: prevConfig?.waitlistEnabled ?: true,
                        squadPolicy = snap?.squadPolicy ?: prevConfig?.squadPolicy ?: SquadPolicy.OPEN_SQUAD,
                        matchRules = snap?.matchRules ?: prevConfig?.matchRules ?: MatchRules(),
                        customRules = snap?.customRules ?: prevConfig?.customRules.orEmpty(),
                        location = snap?.location ?: prevConfig?.location ?: TournamentLocationConfig(
                            venueName = ft.venue.orEmpty(),
                            city = ft.cityRegion,
                        ),
                        prizes = snap?.prizes ?: prevConfig?.prizes ?: TournamentPrizeConfig(winnerCashInr = ft.prizePoolInr.toInt()),
                        organizer = (ledger?.organizer ?: prevConfig?.organizer ?: TournamentOrganizerConfig(
                            contactName = snap?.publicOrganizerName.orEmpty(),
                            primaryMobile = snap?.publicOrganizerPhone.orEmpty(),
                            whatsappNumber = snap?.publicOrganizerWhatsapp.orEmpty(),
                            organizationName = snap?.publicOrganizerOrg.orEmpty(),
                            publicShowPhone = !snap?.publicOrganizerPhone.isNullOrBlank(),
                            publicShowWhatsapp = !snap?.publicOrganizerWhatsapp.isNullOrBlank(),
                            publicShowName = !snap?.publicOrganizerName.isNullOrBlank(),
                        )).copy(
                            coOrganizerUids = ft.coOrganizerUids,
                            scorerUids = ft.scorerUids,
                        ),
                        posterConfig = snap?.posterConfig ?: prevConfig?.posterConfig ?: TournamentPosterConfig(),
                        awards = snap?.awards ?: prevConfig?.awards ?: TournamentAwardsConfig(),
                        playingFormat = snap?.playingFormat ?: PlayingFormat.fromCode(ft.playingFormat),
                        playingConditions = snap?.playingConditions
                            ?: ft.playingConditionsJson?.let { CricHubJson.decodePlayingConditions(it) }
                            ?: PlayingConditions(),
                        formatAuditLog = prevConfig?.formatAuditLog.orEmpty(),
                        fixturesPublished = snap?.fixturesPublished ?: ft.fixturesPublished,
                        registrationOpen = snap?.registrationOpen ?: ft.registrationOpen,
                        registrations = ledger?.registrations ?: prevConfig?.registrations ?: ft.teamNames.map { tName ->
                            TournamentRegistration(
                                id = "reg_${tName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                                teamName = tName,
                                shortName = TeamSelectionEngine.deriveShortName(tName),
                                status = RegistrationStatus.CONFIRMED,
                                agreedFeeInr = ft.entryFeeInr.toInt(),
                            )
                        },
                        transactions = if (canAccessLedger) (ledger?.transactions ?: prevConfig?.transactions.orEmpty()) else emptyList(),
                        announcements = snap?.announcements ?: prevConfig?.announcements.orEmpty(),
                        fixtureSetupMode = snap?.fixtureSetupMode ?: prevConfig?.fixtureSetupMode ?: FixtureSetupMode.AUTO_GENERATE,
                        scheduleConfig = snap?.scheduleConfig ?: prevConfig?.scheduleConfig ?: TournamentScheduleConfig(),
                        organizerMembers = snap?.organizerMembers ?: prevConfig?.organizerMembers.orEmpty(),
                        organizerAuditLog = prevConfig?.organizerAuditLog.orEmpty(),
                        fixtureConfig = snap?.fixtureConfig ?: prevConfig?.fixtureConfig ?: TournamentFixtureConfig(),
                        attendanceRecords = if (canAccessLedger) (ledger?.attendanceRecords ?: prevConfig?.attendanceRecords.orEmpty()) else emptyList(),
                        reentryEvents = snap?.reentryEvents ?: prevConfig?.reentryEvents.orEmpty(),
                        fixtureAuditLog = if (canAccessLedger) (ledger?.fixtureAuditLog ?: prevConfig?.fixtureAuditLog.orEmpty()) else emptyList(),
                    )
                    val remoteFixtures = snap?.fixtures ?: existingLocal?.fixturesJson?.let {
                        CricHubJson.decodeTournamentFixtures(it)
                    }.orEmpty()
                    val remoteEntity = TournamentEntity(
                        id = ft.id,
                        name = ft.name,
                        format = ft.format,
                        ballType = ft.ballType,
                        oversPerMatch = ft.oversPerMatch.toInt().coerceIn(1, 50),
                        cityRegion = ft.cityRegion,
                        venue = ft.venue.orEmpty(),
                        startDateLabel = ft.startDateLabel,
                        entryFeeInr = ft.entryFeeInr.toInt(),
                        prizePoolInr = ft.prizePoolInr.toInt(),
                        bannerUrl = ft.bannerUrl ?: snap?.bannerUrl,
                        status = ft.status,
                        visibility = ft.visibility,
                        rulesSummary = ft.rulesSummary,
                        teamsJson = CricHubJson.encodeStringList(ft.teamNames),
                        fixturesJson = CricHubJson.encodeTournamentFixtures(remoteFixtures),
                        expensesJson = existingLocal?.expensesJson ?: "[]",
                        category = ft.category,
                        endDateLabel = ft.endDateLabel.ifBlank { snap?.endDateLabel.orEmpty() },
                        extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(mergedConfig),
                        isDraft = ft.status == TournamentStatus.DRAFT.name,
                        isSavedBookmark = existingLocal?.isSavedBookmark ?: false,
                        playingFormat = ft.playingFormat,
                        ownerUid = ft.userId,
                        creatorName = ft.creatorName.ifBlank { snap?.creatorName.orEmpty() },
                        syncState = LocalSyncState.SYNCED.name,
                        createdAtMillis = (ft.createdAt?.seconds ?: 0L) * 1000L,
                        updatedAtMillis = (ft.updatedAt?.seconds ?: System.currentTimeMillis() / 1000L) * 1000L,
                    )
                    tournamentDao.upsertTournament(remoteEntity)
                }

                // Pull tournament matches and deliveries for cross-device continuity
                val remoteMatches = firestoreRepo.fetchTournamentMatchesOnce(ft.id).getOrDefault(emptyList())
                for (fm in remoteMatches) {
                    if (fm.id in deletedMatchIds.value) continue
                    val localMatch = matchDao.getMatchById(fm.id)
                    if (localMatch == null || localMatch.syncState != LocalSyncState.PENDING_SYNC.name) {
                        val deliveries = firestoreRepo.fetchMatchDeliveriesOnce(fm.id).getOrDefault(emptyList())
                        importRemoteMatchIntoRoom(fm, deliveries)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun importRemoteMatchIntoRoom(
        fm: FirestoreMatch,
        remoteDeliveries: List<com.crichub.app.core.network.FirestoreDelivery>,
    ) {
        val localMatch = matchDao.getMatchById(fm.id)
        val rulesMap = fm.rules
        val rules = MatchRules(
            wideRuns = (rulesMap["wideRuns"] as? Number)?.toInt() ?: 1,
            noBallRuns = (rulesMap["noBallRuns"] as? Number)?.toInt() ?: 1,
            rebowlWide = (rulesMap["rebowlWide"] as? Boolean) ?: true,
            rebowlNoBall = (rulesMap["rebowlNoBall"] as? Boolean) ?: true,
            freeHitOnNoBall = (rulesMap["freeHitOnNoBall"] as? Boolean) ?: true,
            lastManBatting = (rulesMap["lastManBatting"] as? Boolean) ?: false,
            powerplayOvers = (rulesMap["powerplayOvers"] as? Number)?.toInt() ?: 2,
            declareAllowed = (rulesMap["declareAllowed"] as? Boolean) ?: true,
            ballsPerOver = ((rulesMap["ballsPerOver"] as? Number)?.toInt() ?: 6).coerceIn(1, 12),
            maxOversPerBowler = ((rulesMap["maxOversPerBowler"] as? Number)?.toInt() ?: 0).coerceIn(0, 50),
        )
        val remotePlayers = fm.matchPlayersJson?.takeIf { it.isNotBlank() }
            ?.let { CricHubJson.decodeRemoteMatchPlayers(it) }
            .orEmpty()
        val importedPlayers = if (remotePlayers.isNotEmpty()) {
            remotePlayers.map { rp ->
                MatchPlayerEntity(
                    id = rp.id,
                    matchId = fm.id,
                    teamId = rp.teamId,
                    teamName = rp.teamName,
                    teamPlayerId = rp.teamPlayerId,
                    permanentPlayerId = rp.permanentPlayerId,
                    displayName = rp.displayName,
                    playingRole = rp.playingRole,
                    isCaptain = rp.isCaptain,
                    isWicketKeeper = rp.isWicketKeeper,
                    squadIndex = rp.squadIndex,
                    originType = rp.originType,
                )
            }
        } else {
            matchPlayerDao.getPlayersForMatch(fm.id)
        }

        val squadA = importedPlayers.filter { it.teamName == fm.teamAName }.sortedBy { it.squadIndex }.map { it.displayName }
        val squadB = importedPlayers.filter { it.teamName == fm.teamBName }.sortedBy { it.squadIndex }.map { it.displayName }

        val inn1BatTeam = remoteDeliveries.firstOrNull { it.inningsNumber == 1L && !it.undone }
            ?.let { d -> importedPlayers.firstOrNull { it.displayName == d.batterName }?.teamName }
            ?: fm.battingTeamName.ifBlank { localMatch?.battingFirstTeam.orEmpty() }

        val entity = MatchEntity(
            id = fm.id,
            title = fm.title,
            matchType = fm.matchType,
            ballType = fm.ballType,
            overs = fm.overs.toInt().coerceIn(1, 100),
            playersPerTeam = fm.playersPerTeam.toInt().coerceIn(2, 15),
            venue = fm.venue.orEmpty(),
            scheduledTimeLabel = localMatch?.scheduledTimeLabel.orEmpty(),
            bannerUrl = fm.bannerUrl ?: localMatch?.bannerUrl,
            teamAName = fm.teamAName,
            teamBName = fm.teamBName,
            teamAId = fm.teamAId,
            teamBId = fm.teamBId,
            teamASquadJson = if (squadA.isNotEmpty()) CricHubJson.encodeStringList(squadA) else localMatch?.teamASquadJson ?: "[]",
            teamBSquadJson = if (squadB.isNotEmpty()) CricHubJson.encodeStringList(squadB) else localMatch?.teamBSquadJson ?: "[]",
            tossWinner = localMatch?.tossWinner?.takeIf { it.isNotBlank() } ?: inn1BatTeam,
            tossDecision = localMatch?.tossDecision?.takeIf { it.isNotBlank() } ?: if (inn1BatTeam.isNotBlank()) "BAT" else "",
            battingFirstTeam = inn1BatTeam,
            tournamentId = fm.tournamentId,
            fixtureId = fm.fixtureId ?: localMatch?.fixtureId,
            status = fm.status,
            visibility = fm.visibility,
            rulesJson = CricHubJson.encodeRules(rules),
            innings1Declared = localMatch?.innings1Declared ?: false,
            innings2Declared = localMatch?.innings2Declared ?: false,
            initialStrikerInnings1 = localMatch?.initialStrikerInnings1?.takeIf { it.isNotBlank() } ?: fm.currentStriker,
            initialNonStrikerInnings1 = localMatch?.initialNonStrikerInnings1?.takeIf { it.isNotBlank() } ?: fm.currentNonStriker,
            initialBowlerInnings1 = localMatch?.initialBowlerInnings1?.takeIf { it.isNotBlank() } ?: fm.currentBowler,
            playerOfMatchOverride = fm.playerOfMatch ?: localMatch?.playerOfMatchOverride,
            playingFormat = fm.playingFormat,
            playingConditionsJson = fm.playingConditionsJson ?: localMatch?.playingConditionsJson.orEmpty(),
            ownerUid = fm.userId,
            setupCompleted = fm.setupCompleted,
            physicalToss = fm.physicalToss,
            activeScorerUid = fm.activeScorerUid,
            activeScorerName = fm.activeScorerName,
            activeSessionId = fm.activeSessionId,
            activeDeviceLabel = fm.activeDeviceLabel,
            lockAcquiredAtMillis = localMatch?.lockAcquiredAtMillis,
            syncState = LocalSyncState.SYNCED.name,
            createdAtMillis = (fm.createdAt?.seconds ?: 0L) * 1000L,
            updatedAtMillis = (fm.updatedAt?.seconds ?: System.currentTimeMillis() / 1000L) * 1000L,
        )

        val existingDeliveriesById = deliveryDao.getDeliveriesForMatch(fm.id).associateBy { it.id }
        val deliveriesToUpsert = remoteDeliveries.mapNotNull { rd ->
            val localD = existingDeliveriesById[rd.id]
            if (localD != null && localD.syncState == LocalSyncState.PENDING_SYNC.name) {
                null
            } else {
                val batMp = importedPlayers.firstOrNull { it.displayName == rd.batterName }?.id
                val nonMp = importedPlayers.firstOrNull { it.displayName == rd.nonStrikerName && it.id != batMp }?.id
                val bowlMp = importedPlayers.firstOrNull { it.displayName == rd.bowlerName }?.id
                val disMp = rd.dismissedBatter?.let { name -> importedPlayers.firstOrNull { it.displayName == name }?.id }
                val fldMp = rd.fielderName?.let { name -> importedPlayers.firstOrNull { it.displayName == name }?.id }
                DeliveryEntity(
                    id = rd.id,
                    matchId = fm.id,
                    inningsNumber = rd.inningsNumber.toInt(),
                    sequence = rd.sequence.toInt(),
                    batterName = rd.batterName,
                    nonStrikerName = rd.nonStrikerName,
                    bowlerName = rd.bowlerName,
                    runsOffBat = rd.runsOffBat.toInt(),
                    extraType = rd.extraType,
                    extraRuns = rd.extraRuns.toInt(),
                    wicketKind = rd.wicketKind,
                    dismissedBatterName = rd.dismissedBatter,
                    fielderName = rd.fielderName,
                    manualStrikerAfter = localD?.manualStrikerAfter,
                    manualNonStrikerAfter = localD?.manualNonStrikerAfter,
                    manualBowlerAfter = localD?.manualBowlerAfter,
                    commentaryOverride = rd.commentary.takeIf { it.isNotBlank() },
                    undone = rd.undone,
                    syncState = LocalSyncState.SYNCED.name,
                    createdAtMillis = (rd.createdAt?.seconds ?: 0L) * 1000L,
                    batterMatchPlayerId = localD?.batterMatchPlayerId ?: batMp,
                    nonStrikerMatchPlayerId = localD?.nonStrikerMatchPlayerId ?: nonMp,
                    bowlerMatchPlayerId = localD?.bowlerMatchPlayerId ?: bowlMp,
                    dismissedMatchPlayerId = localD?.dismissedMatchPlayerId ?: disMp,
                    fielderMatchPlayerId = localD?.fielderMatchPlayerId ?: fldMp,
                )
            }
        }

        localDb.withTransaction {
            matchDao.upsertMatch(entity)
            if (remotePlayers.isNotEmpty()) {
                matchPlayerDao.upsertMatchPlayers(importedPlayers)
            }
            if (deliveriesToUpsert.isNotEmpty()) {
                deliveryDao.upsertDeliveries(deliveriesToUpsert)
            }
        }
    }

    suspend fun checkMatchScoringLock(matchId: String): MatchLockState {
        val local = matchDao.getMatchById(matchId)
        val pendingCount = pendingDao.getAllPending().count { op ->
            (op.entityType == "MATCH" && op.entityId == matchId) ||
                (op.entityType == "DELIVERY" && op.parentId == matchId)
        }
        val remote = if (currentUid() != null) firestoreRepo.fetchMatchOnce(matchId).getOrNull() else null
        val holderUid = remote?.activeScorerUid ?: local?.activeScorerUid
        val holderName = remote?.activeScorerName ?: local?.activeScorerName
        val holderSession = remote?.activeSessionId ?: local?.activeSessionId
        val holderDevice = remote?.activeDeviceLabel ?: local?.activeDeviceLabel
        val isOther = !holderSession.isNullOrBlank() && holderSession != currentDeviceSessionId
        return MatchLockState(
            matchId = matchId,
            isLockedByAnotherSession = isOther,
            activeScorerUid = holderUid,
            activeScorerName = holderName,
            activeDeviceLabel = holderDevice,
            activeSessionId = holderSession,
            unsyncedLocalOpsCount = pendingCount,
        )
    }

    suspend fun acquireOrResumeMatchSession(matchId: String): Result<MatchLockState> {
        val uid = currentUid()
        var match = matchDao.getMatchById(matchId)
        if (uid != null) {
            val remote = firestoreRepo.fetchMatchOnce(matchId).getOrNull()
            if (remote != null && (match == null || match.syncState != LocalSyncState.PENDING_SYNC.name)) {
                val deliveries = firestoreRepo.fetchMatchDeliveriesOnce(matchId).getOrDefault(emptyList())
                importRemoteMatchIntoRoom(remote, deliveries)
                match = matchDao.getMatchById(matchId)
            }
        }
        val currentMatch = match ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(currentMatch, uid).getOrElse { return Result.failure(it) }

        val pendingCount = pendingDao.getAllPending().count { op ->
            (op.entityType == "MATCH" && op.entityId == matchId) ||
                (op.entityType == "DELIVERY" && op.parentId == matchId)
        }
        val holderSession = currentMatch.activeSessionId?.takeIf { it.isNotBlank() }
        if (holderSession != null && holderSession != currentDeviceSessionId) {
            return Result.success(
                MatchLockState(
                    matchId = matchId,
                    isLockedByAnotherSession = true,
                    activeScorerUid = currentMatch.activeScorerUid,
                    activeScorerName = currentMatch.activeScorerName,
                    activeDeviceLabel = currentMatch.activeDeviceLabel,
                    activeSessionId = holderSession,
                    unsyncedLocalOpsCount = pendingCount,
                )
            )
        }

        if (uid != null && holderSession == null && currentMatch.status != MatchStatus.COMPLETED.name) {
            val now = System.currentTimeMillis()
            val updated = currentMatch.copy(
                activeScorerUid = uid,
                activeScorerName = currentActorDisplayName(),
                activeSessionId = currentDeviceSessionId,
                activeDeviceLabel = currentDeviceLabel,
                lockAcquiredAtMillis = now,
                updatedAtMillis = now,
            )
            matchDao.upsertMatch(updated)
            firestoreRepo.claimOrHandoverMatchLock(
                matchId = matchId,
                scorerUid = uid,
                scorerName = currentActorDisplayName(),
                sessionId = currentDeviceSessionId,
                deviceLabel = currentDeviceLabel,
            )
        }
        return Result.success(
            MatchLockState(
                matchId = matchId,
                isLockedByAnotherSession = false,
                activeScorerUid = uid,
                activeScorerName = currentActorDisplayName(),
                activeDeviceLabel = currentDeviceLabel,
                activeSessionId = currentDeviceSessionId,
                unsyncedLocalOpsCount = pendingCount,
            )
        )
    }

    suspend fun transferMatchScoringAccess(matchId: String): Result<MatchLockState> {
        val uid = currentUid()
            ?: return Result.failure(IllegalStateException("Sign in with Google to transfer scoring access."))
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(match, uid).getOrElse { return Result.failure(it) }

        // Flush pending match/delivery operations for this match first
        val pendingOps = pendingDao.getAllPending().filter { op ->
            (op.entityType == "MATCH" && op.entityId == matchId) ||
                (op.entityType == "DELIVERY" && op.parentId == matchId)
        }
        var unsyncedRemaining = pendingOps.size
        if (pendingOps.isNotEmpty() && isOnline()) {
            val mps = matchPlayerDao.getPlayersForMatch(matchId)
            val allDeliveries = deliveryDao.getDeliveriesForMatch(matchId)
            val scoreState = buildScoreState(match, allDeliveries.map { it.toDomain() }, mps)
            val currentInn = if (scoreState.currentInningsNumber == 2 && scoreState.innings2 != null) scoreState.innings2 else scoreState.innings1
            val rules = CricHubJson.decodeRules(match.rulesJson)

            // Upsert match summary first so the parent match document exists and activeScorerUid is populated
            val mpJson = CricHubJson.encodeRemoteMatchPlayers(
                mps.map { mp ->
                    RemoteMatchPlayerItem(
                        id = mp.id,
                        teamId = mp.teamId,
                        teamName = mp.teamName,
                        teamPlayerId = mp.teamPlayerId,
                        permanentPlayerId = mp.permanentPlayerId,
                        displayName = mp.displayName,
                        playingRole = mp.playingRole,
                        isCaptain = mp.isCaptain,
                        isWicketKeeper = mp.isWicketKeeper,
                        squadIndex = mp.squadIndex,
                        originType = mp.originType,
                    )
                }
            )
            val mRes = firestoreRepo.upsertMatch(
                matchId = match.id,
                title = match.title,
                matchType = match.matchType,
                ballType = match.ballType,
                overs = match.overs,
                playersPerTeam = match.playersPerTeam,
                venue = match.venue,
                bannerUrl = match.bannerUrl,
                teamAName = match.teamAName,
                teamBName = match.teamBName,
                teamAId = match.teamAId,
                teamBId = match.teamBId,
                tournamentId = match.tournamentId,
                status = match.status,
                visibility = match.visibility,
                battingTeamName = currentInn.battingTeamName,
                inningsSummary = "${currentInn.totalRuns}/${currentInn.wickets} (${currentInn.oversFormatted} ov)",
                targetRuns = scoreState.targetRuns,
                currentStriker = currentInn.strikerName,
                currentNonStriker = currentInn.nonStrikerName,
                currentBowler = currentInn.currentBowlerName,
                recentBalls = currentInn.recentBalls.map { it.shortBadge },
                resultText = scoreState.resultSummary?.resultText,
                playerOfMatch = scoreState.activePlayerOfMatch,
                rulesMap = mapOf(
                    "wideRuns" to rules.wideRuns,
                    "noBallRuns" to rules.noBallRuns,
                    "rebowlWide" to rules.rebowlWide,
                    "rebowlNoBall" to rules.rebowlNoBall,
                    "freeHitOnNoBall" to rules.freeHitOnNoBall,
                    "lastManBatting" to rules.lastManBatting,
                    "powerplayOvers" to rules.powerplayOvers,
                    "declareAllowed" to rules.declareAllowed,
                    "ballsPerOver" to rules.ballsPerOver,
                    "maxOversPerBowler" to rules.maxOversPerBowler,
                ),
                playingFormat = match.playingFormat,
                playingConditionsJson = match.playingConditionsJson.takeIf { it.isNotBlank() },
                fixtureId = match.fixtureId,
                setupCompleted = match.setupCompleted,
                physicalToss = match.physicalToss,
                activeScorerUid = match.activeScorerUid,
                activeScorerName = match.activeScorerName,
                activeSessionId = match.activeSessionId,
                activeDeviceLabel = match.activeDeviceLabel,
                matchPlayersJson = mpJson,
            )
            if (mRes.isSuccess) {
                matchDao.updateSyncState(match.id, LocalSyncState.SYNCED.name, match.ownerUid)
                pendingDao.deleteById("MATCH_${match.id}")
            }

            // Upload deliveries now that parent match document is verified in Firestore
            val deliveryOps = pendingOps.filter { it.entityType == "DELIVERY" }
            for (dOp in deliveryOps) {
                val d = deliveryDao.getDeliveryById(dOp.entityId)
                if (d == null) {
                    pendingDao.deleteById(dOp.id)
                    continue
                }
                val extra = ExtraType.entries.firstOrNull { it.name == d.extraType } ?: ExtraType.NONE
                val isLegal = when (extra) {
                    ExtraType.WIDE -> !rules.rebowlWide
                    ExtraType.NO_BALL -> !rules.rebowlNoBall
                    ExtraType.PENALTY -> false
                    else -> true
                }
                val res = firestoreRepo.upsertDelivery(
                    matchId = matchId,
                    deliveryId = d.id,
                    visibility = match.visibility,
                    inningsNumber = d.inningsNumber,
                    sequence = d.sequence,
                    overNumber = 0,
                    ballInOver = 0,
                    batterName = d.batterName,
                    nonStrikerName = d.nonStrikerName,
                    bowlerName = d.bowlerName,
                    runsOffBat = d.runsOffBat,
                    extraType = d.extraType,
                    extraRuns = d.extraRuns,
                    legalDelivery = isLegal,
                    boundaryFour = d.runsOffBat == 4,
                    boundarySix = d.runsOffBat == 6,
                    wicketKind = d.wicketKind,
                    dismissedBatter = d.dismissedBatterName,
                    fielderName = d.fielderName,
                    commentary = d.commentaryOverride ?: "",
                    undone = d.undone,
                )
                if (res.isSuccess) {
                    deliveryDao.updateSyncState(d.id, LocalSyncState.SYNCED.name)
                    pendingDao.deleteById(dOp.id)
                }
            }

            unsyncedRemaining = pendingDao.getAllPending().count { op ->
                (op.entityType == "MATCH" && op.entityId == matchId) ||
                    (op.entityType == "DELIVERY" && op.parentId == matchId)
            }
        }

        if (unsyncedRemaining > 0) {
            return Result.success(
                MatchLockState(
                    matchId = matchId,
                    isLockedByAnotherSession = false,
                    activeScorerUid = match.activeScorerUid,
                    activeScorerName = match.activeScorerName,
                    activeDeviceLabel = match.activeDeviceLabel,
                    activeSessionId = match.activeSessionId,
                    unsyncedLocalOpsCount = unsyncedRemaining,
                )
            )
        }

        // Release lock cleanly so another authorized device can pick up without conflict
        val now = System.currentTimeMillis()
        matchDao.upsertMatch(
            match.copy(
                activeScorerUid = "",
                activeScorerName = "",
                activeSessionId = "",
                activeDeviceLabel = "",
                lockAcquiredAtMillis = null,
                updatedAtMillis = now,
            )
        )
        firestoreRepo.claimOrHandoverMatchLock(
            matchId = matchId,
            scorerUid = "",
            scorerName = "Available for handover",
            sessionId = "",
            deviceLabel = "",
        )
        return Result.success(
            MatchLockState(
                matchId = matchId,
                isLockedByAnotherSession = false,
                unsyncedLocalOpsCount = 0,
            )
        )
    }

    suspend fun takeoverMatchScoringSession(matchId: String): Result<Unit> {
        val uid = currentUid()
            ?: return Result.failure(IllegalStateException("Sign in with Google to take over scoring."))
        val remoteMatch = firestoreRepo.fetchMatchOnce(matchId).getOrNull()
        if (remoteMatch != null) {
            val remoteDeliveries = firestoreRepo.fetchMatchDeliveriesOnce(matchId).getOrDefault(emptyList())
            importRemoteMatchIntoRoom(remoteMatch, remoteDeliveries)
        }
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Match not found."))
        checkMatchPermission(match, uid).getOrElse { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val claimRes = firestoreRepo.claimOrHandoverMatchLock(
            matchId = matchId,
            scorerUid = uid,
            scorerName = currentActorDisplayName(),
            sessionId = currentDeviceSessionId,
            deviceLabel = currentDeviceLabel,
        )
        if (claimRes.isFailure) return claimRes

        matchDao.upsertMatch(
            match.copy(
                activeScorerUid = uid,
                activeScorerName = currentActorDisplayName(),
                activeSessionId = currentDeviceSessionId,
                activeDeviceLabel = currentDeviceLabel,
                lockAcquiredAtMillis = now,
                updatedAtMillis = now,
            )
        )
        enqueueSync("MATCH", matchId)
        return Result.success(Unit)
    }

    suspend fun getLinkableCompletedMatchesForFixture(
        tournamentId: String,
        fixtureId: String,
    ): List<MatchOverview> {
        val t = tournamentDao.getTournamentById(tournamentId) ?: return emptyList()
        val overview = t.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId } ?: return emptyList()
        val allMatches = matchDao.getAllMatches()
        val allDeliveries = deliveryDao.getAllActiveDeliveries().groupBy { it.matchId }
        val allMps = matchPlayerDao.getAllMatchPlayers().groupBy { it.matchId }

        return allMatches.filter { m ->
            m.status == MatchStatus.COMPLETED.name &&
                m.tournamentId.isNullOrBlank() &&
                m.fixtureId.isNullOrBlank() &&
                (
                    !fx.isTeamsResolved ||
                        (m.teamAName.equals(fx.teamAName, ignoreCase = true) && m.teamBName.equals(fx.teamBName, ignoreCase = true)) ||
                        (m.teamAName.equals(fx.teamBName, ignoreCase = true) && m.teamBName.equals(fx.teamAName, ignoreCase = true))
                    )
        }.map { m ->
            val deliveriesForMatch = allDeliveries[m.id].orEmpty()
            val lastDeliveryAt = deliveriesForMatch.filter { !it.undone }.maxOfOrNull { it.createdAtMillis } ?: m.createdAtMillis
            MatchOverview(
                entity = m,
                scoreState = buildScoreState(
                    entity = m,
                    deliveries = deliveriesForMatch.map { it.toDomain() },
                    matchPlayers = allMps[m.id].orEmpty(),
                ),
                lastDeliveryAtMillis = lastDeliveryAt,
            )
        }
    }

    suspend fun linkExistingMatchToFixture(
        tournamentId: String,
        fixtureId: String,
        matchId: String,
    ): Result<MatchCompletionSyncResult> {
        val actorUid = currentUid()
        val t = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        requireTournamentOperator(t, actorUid).getOrElse { return Result.failure(it) }

        val overview = t.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId }
            ?: return Result.failure(IllegalStateException("Fixture not found."))
        if (!fx.linkedMatchId.isNullOrBlank() || fx.isCompleted) {
            return Result.failure(IllegalStateException("This fixture already has a linked or completed match."))
        }
        val match = matchDao.getMatchById(matchId)
            ?: return Result.failure(IllegalStateException("Selected match not found."))
        if (match.status != MatchStatus.COMPLETED.name) {
            return Result.failure(IllegalArgumentException("Only completed matches can be linked into a fixture."))
        }
        if (!match.tournamentId.isNullOrBlank() || !match.fixtureId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("This match is already linked to a tournament fixture."))
        }
        if (fx.isTeamsResolved) {
            val directMatch = match.teamAName.equals(fx.teamAName, ignoreCase = true) && match.teamBName.equals(fx.teamBName, ignoreCase = true)
            val swappedMatch = match.teamAName.equals(fx.teamBName, ignoreCase = true) && match.teamBName.equals(fx.teamAName, ignoreCase = true)
            if (!directMatch && !swappedMatch) {
                return Result.failure(
                    IllegalArgumentException(
                        "Match teams (${match.teamAName} vs ${match.teamBName}) do not match fixture (${fx.teamAName} vs ${fx.teamBName})."
                    )
                )
            }
        }

        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val mps = matchPlayerDao.getPlayersForMatch(matchId)
        val state = buildScoreState(match, deliveries.map { it.toDomain() }, mps)
        val now = System.currentTimeMillis()

        val updatedMatch = match.copy(
            tournamentId = tournamentId,
            fixtureId = fixtureId,
            matchType = MatchType.TOURNAMENT.name,
            visibility = MatchVisibility.PUBLIC.name,
            syncState = LocalSyncState.PENDING_SYNC.name,
            updatedAtMillis = now,
        )
        localDb.withTransaction {
            matchDao.upsertMatch(updatedMatch)
            val regMap = overview.registrations.associateBy { it.teamName.lowercase() }
            val nextFixtures = overview.fixtures.map { item ->
                if (item.id == fixtureId) {
                    val resolvedA = item.teamAName.ifBlank { match.teamAName }
                    val resolvedB = item.teamBName.ifBlank { match.teamBName }
                    item.copy(
                        teamAName = resolvedA,
                        teamBName = resolvedB,
                        teamARegId = item.teamARegId ?: regMap[resolvedA.lowercase()]?.id,
                        teamBRegId = item.teamBRegId ?: regMap[resolvedB.lowercase()]?.id,
                        linkedMatchId = matchId,
                    )
                } else item
            }
            tournamentDao.upsertTournament(
                t.copy(
                    status = if (overview.status == TournamentStatus.REGISTRATION_OPEN) TournamentStatus.ONGOING.name else t.status,
                    fixturesJson = CricHubJson.encodeTournamentFixtures(nextFixtures),
                    syncState = LocalSyncState.PENDING_SYNC.name,
                    updatedAtMillis = now,
                )
            )
        }
        val conflicts = syncCompletedMatchIntoTournament(tournamentId, matchId, state)
        if (actorUid != null) {
            firestoreRepo.linkCompletedMatchToTournament(matchId, tournamentId, fixtureId)
        }
        enqueueSync("MATCH", matchId)
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(MatchCompletionSyncResult(conflicts = conflicts))
    }

    private fun com.crichub.app.core.network.FirestoreOrganizerInvitation.toEntity(): OrganizerInvitationEntity {
        val docId = id.ifBlank { "${tournamentId}__${inviteeUid}" }
        val createdMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = updatedAt?.toDate()?.time ?: createdMs
        return OrganizerInvitationEntity(
            id = docId,
            tournamentId = tournamentId,
            tournamentName = tournamentName,
            ownerUid = ownerUid,
            ownerName = ownerName,
            inviteeUid = inviteeUid,
            inviteeName = inviteeName,
            inviteeCity = inviteeCity.orEmpty(),
            role = role,
            status = status,
            createdAtMillis = createdMs,
            updatedAtMillis = updatedMs,
        )
    }

    // endregion
}



