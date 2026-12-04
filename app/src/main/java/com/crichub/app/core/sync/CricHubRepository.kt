package com.crichub.app.core.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.DeliveryEntity
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.PendingSyncOpEntity
import com.crichub.app.core.database.PlayerAliasEntity
import com.crichub.app.core.database.PlayerClaimRequestEntity
import com.crichub.app.core.database.PlayerMergeRequestEntity
import com.crichub.app.core.database.PlayerProfileEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.database.TeamMembershipEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.CricHubFirestoreRepository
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
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.domain.scoring.generatePublicPlayerId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

data class MatchOverview(
    val entity: MatchEntity,
    val scoreState: MatchScoreState,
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

class CricHubRepository(
    private val context: Context,
    private val localDb: CricHubDatabase,
    private val firestoreRepo: CricHubFirestoreRepository,
) {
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

    private val deletedTournamentIds = MutableStateFlow<Set<String>>(emptySet())
    val deletedTournaments: StateFlow<Set<String>> = deletedTournamentIds.asStateFlow()

    val pendingSyncCount: Flow<Int> = pendingDao.observePendingCount()

    fun observeMatchPlayers(matchId: String): Flow<List<MatchPlayerEntity>> =
        matchPlayerDao.observePlayersForMatch(matchId)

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
        val signedIn = Firebase.auth.currentUser != null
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
        ) { matches, allDeliveries ->
            val byMatch = allDeliveries.groupBy { it.matchId }
            matches.map { m ->
                val scoreState = buildScoreState(m, byMatch[m.id].orEmpty().map { it.toDomain() })
                MatchOverview(m, scoreState)
            }
        }

    fun observeMatchScoreState(matchId: String): Flow<MatchOverview?> =
        combine(
            matchDao.observeMatchById(matchId),
            deliveryDao.observeDeliveriesForMatch(matchId),
        ) { match, deliveries ->
            match?.let {
                MatchOverview(it, buildScoreState(it, deliveries.map { d -> d.toDomain() }))
            }
        }

    fun observeAllTeams(): Flow<List<TeamEntity>> = teamDao.observeAllTeams()

    fun observeTeam(teamId: String): Flow<TeamEntity?> = teamDao.observeTeamById(teamId)

    fun observeAllTournaments(): Flow<List<TournamentOverview>> =
        combine(
            tournamentDao.observeAllTournaments(),
            deletedTournamentIds,
        ) { list, deleted ->
            list.filterNot { it.id in deleted }.map { it.toOverview() }
        }

    fun observeTournament(tournamentId: String): Flow<TournamentOverview?> =
        combine(
            tournamentDao.observeTournamentById(tournamentId),
            deletedTournamentIds,
        ) { entity, deleted ->
            entity?.takeIf { it.id !in deleted }?.toOverview()
        }

    fun observePublicLiveMatches(): Flow<List<FirestoreMatch>> {
        if (Firebase.auth.currentUser == null) return flowOf(emptyList())
        return firestoreRepo.observePublicMatches()
    }

    fun observePublicTournaments(): Flow<List<FirestoreTournament>> {
        if (Firebase.auth.currentUser == null) return flowOf(emptyList())
        return combine(
            firestoreRepo.observePublicTournaments(),
            deletedTournamentIds,
        ) { list, deleted ->
            list.filterNot { it.id in deleted }
        }
    }

    fun observePublicTournamentsFeed(limit: Int = 20): Flow<PublicTournamentsFeedState> {
        if (Firebase.auth.currentUser == null) {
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
        val localFlow = observeTournament(tournamentId)
        if (Firebase.auth.currentUser == null) return localFlow
        val remoteFlow = firestoreRepo.observeRemoteTournament(tournamentId).map { ft ->
            ft?.toPublicOverview()
        }
        return combine(localFlow, remoteFlow, deletedTournamentIds) { local, remote, deleted ->
            if (tournamentId in deleted) null else (local ?: remote)
        }
    }

    fun observeTournamentRequests(tournamentId: String): Flow<List<FirestoreTournamentRequest>> {
        if (Firebase.auth.currentUser == null) return flowOf(emptyList())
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
        if (Firebase.auth.currentUser == null) return localFlow
        val remoteFlow = combine(
            firestoreRepo.observeRemoteMatch(matchId),
            firestoreRepo.observeRemoteDeliveries(matchId),
        ) { fm, deliveries ->
            fm?.let { buildRemoteOverview(it, deliveries) }
        }
        return combine(localFlow, remoteFlow) { local, remote -> local ?: remote }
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
        return MatchOverview(syntheticEntity, buildScoreState(syntheticEntity, domainDeliveries))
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
    ): String {
        require(teamAId.isNullOrBlank() || teamBId.isNullOrBlank() || teamAId != teamBId) {
            "Team A and Team B cannot reference the same team ID."
        }
        val id = "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val status = if (startImmediately) MatchStatus.LIVE.name else MatchStatus.SCHEDULED.name

        val safeTeamA = TeamSelectionEngine.normalizeTeamName(teamAName).ifBlank { "Team A" }
        val safeTeamB = TeamSelectionEngine.normalizeTeamName(teamBName).ifBlank { "Team B" }
        val safePpt = playersPerTeam.coerceIn(2, 15)

        val finalSquadA = if (teamASquad.filter { it.isNotBlank() }.isEmpty()) {
            com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamA, safeTeamB, true, safePpt)
        } else if (teamASquad.size < safePpt) {
            val existing = teamASquad.filter { it.isNotBlank() }
            existing + (1..(safePpt - existing.size)).map { "${com.crichub.app.domain.scoring.getShortTeamName(safeTeamA)} Player ${existing.size + it}" }
        } else {
            teamASquad
        }

        val finalSquadB = if (teamBSquad.filter { it.isNotBlank() }.isEmpty()) {
            com.crichub.app.domain.scoring.generateMatchSquadForTeam(safeTeamB, safeTeamA, false, safePpt)
        } else if (teamBSquad.size < safePpt) {
            val existing = teamBSquad.filter { it.isNotBlank() }
            existing + (1..(safePpt - existing.size)).map { "${com.crichub.app.domain.scoring.getShortTeamName(safeTeamB)} Player ${existing.size + it}" }
        } else {
            teamBSquad
        }

        val safeBattingFirst = battingFirstTeam.ifBlank { safeTeamA }
        val battingSquad = if (safeBattingFirst == safeTeamA) finalSquadA else finalSquadB
        val bowlingSquad = if (safeBattingFirst == safeTeamA) finalSquadB else finalSquadA

        val finalStriker = initialStriker.ifBlank { battingSquad.getOrNull(0) ?: "$safeBattingFirst Player 1" }
        val finalNonStriker = initialNonStriker.ifBlank { battingSquad.getOrNull(1) ?: "$safeBattingFirst Player 2" }
        val finalBowler = initialBowler.ifBlank { bowlingSquad.getOrNull(0) ?: "${if (safeBattingFirst == safeTeamA) safeTeamB else safeTeamA} Player 1" }

        val allSavedTeams = teamDao.observeAllTeams().first()
        val matchedTeamA = teamAId?.let { tid -> allSavedTeams.firstOrNull { it.id == tid } }
            ?: if (allowTeamNameFallback) allSavedTeams.firstOrNull { it.name.equals(safeTeamA, ignoreCase = true) } else null
        val matchedTeamB = teamBId?.let { tid -> allSavedTeams.firstOrNull { it.id == tid } }
            ?: if (allowTeamNameFallback) allSavedTeams.firstOrNull { it.name.equals(safeTeamB, ignoreCase = true) } else null

        val resolvedTeamAId = teamAId?.takeIf { it.isNotBlank() } ?: matchedTeamA?.id
        val resolvedTeamBId = teamBId?.takeIf { it.isNotBlank() } ?: matchedTeamB?.id

        val rosterAItems = matchedTeamA?.let { CricHubJson.decodePlayers(it.playersJson) }.orEmpty()
        val rosterBItems = matchedTeamB?.let { CricHubJson.decodePlayers(it.playersJson) }.orEmpty()

        val entity = MatchEntity(
            id = id,
            title = title.trim().ifBlank { "$safeTeamA vs $safeTeamB" },
            matchType = matchType.name,
            ballType = ballType.name,
            overs = overs.coerceIn(1, 100),
            playersPerTeam = safePpt,
            venue = venue.trim(),
            scheduledTimeLabel = scheduledTimeLabel.trim(),
            bannerUrl = bannerUrl,
            teamAName = safeTeamA,
            teamBName = safeTeamB,
            teamAId = resolvedTeamAId,
            teamBId = resolvedTeamBId,
            teamASquadJson = CricHubJson.encodeStringList(finalSquadA),
            teamBSquadJson = CricHubJson.encodeStringList(finalSquadB),
            tossWinner = tossWinner.ifBlank { safeTeamA },
            tossDecision = tossDecision,
            battingFirstTeam = safeBattingFirst,
            tournamentId = tournamentId,
            fixtureId = fixtureId,
            status = status,
            visibility = visibility.name,
            rulesJson = CricHubJson.encodeRules(rules),
            initialStrikerInnings1 = finalStriker,
            initialNonStrikerInnings1 = finalNonStriker,
            initialBowlerInnings1 = finalBowler,
            playingFormat = playingFormat.code,
            playingConditionsJson = CricHubJson.encodePlayingConditions(
                if (playingConditions.format == PlayingFormat.NOT_SPECIFIED && playingFormat != PlayingFormat.NOT_SPECIFIED) {
                    playingConditions.copy(format = playingFormat)
                } else {
                    playingConditions
                }
            ),
            ownerUid = Firebase.auth.currentUser?.uid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        matchDao.upsertMatch(entity)

        val matchPlayersA = finalSquadA.mapIndexed { idx, pName ->
            val rosterMatch = rosterAItems.firstOrNull { it.name.equals(pName, ignoreCase = true) }
            MatchPlayerEntity(
                id = UUID.randomUUID().toString(),
                matchId = id,
                teamId = resolvedTeamAId,
                teamName = safeTeamA,
                permanentPlayerId = rosterMatch?.permanentPlayerId,
                displayName = pName,
                playingRole = rosterMatch?.role ?: "ALL_ROUNDER",
                isCaptain = matchedTeamA?.captainName?.equals(pName, ignoreCase = true) == true,
                squadIndex = idx,
            )
        }
        val matchPlayersB = finalSquadB.mapIndexed { idx, pName ->
            val rosterMatch = rosterBItems.firstOrNull { it.name.equals(pName, ignoreCase = true) }
            MatchPlayerEntity(
                id = UUID.randomUUID().toString(),
                matchId = id,
                teamId = resolvedTeamBId,
                teamName = safeTeamB,
                permanentPlayerId = rosterMatch?.permanentPlayerId,
                displayName = pName,
                playingRole = rosterMatch?.role ?: "ALL_ROUNDER",
                isCaptain = matchedTeamB?.captainName?.equals(pName, ignoreCase = true) == true,
                squadIndex = idx,
            )
        }
        matchPlayerDao.upsertMatchPlayers(matchPlayersA + matchPlayersB)

        enqueueSync("MATCH", id)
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
    ) {
        val existingDeliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val nextSeq = (existingDeliveries.maxOfOrNull { it.sequence } ?: 0) + 1
        val deliveryId = "d_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val match = matchDao.getMatchById(matchId)
        val matchPlayers = matchPlayerDao.getPlayersForMatch(matchId)

        val battingTeamName = if (match != null) {
            val firstBatting = match.battingFirstTeam.ifBlank { match.teamAName }
            val secondBatting = if (firstBatting == match.teamAName) match.teamBName else match.teamAName
            if (inningsNumber == 1) firstBatting else secondBatting
        } else null
        val bowlingTeamName = if (match != null && battingTeamName != null) {
            if (battingTeamName == match.teamAName) match.teamBName else match.teamAName
        } else null

        fun resolveMatchPlayerId(name: String?, preferredTeam: String?): String? {
            if (name.isNullOrBlank()) return null
            val preferred = preferredTeam?.let { t ->
                matchPlayers.firstOrNull { it.teamName == t && it.displayName.equals(name, ignoreCase = true) }
            }
            return preferred?.id ?: matchPlayers.firstOrNull { it.displayName.equals(name, ignoreCase = true) }?.id
        }

        val entity = DeliveryEntity(
            id = deliveryId,
            matchId = matchId,
            inningsNumber = inningsNumber,
            sequence = nextSeq,
            batterName = batterName,
            nonStrikerName = nonStrikerName,
            bowlerName = bowlerName,
            runsOffBat = runsOffBat,
            extraType = extraType.name,
            extraRuns = extraRuns,
            wicketKind = wicketKind?.name,
            dismissedBatterName = dismissedBatterName,
            fielderName = fielderName,
            manualStrikerAfter = manualStrikerAfter,
            manualNonStrikerAfter = manualNonStrikerAfter,
            manualBowlerAfter = manualBowlerAfter,
            commentaryOverride = null,
            undone = false,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = now,
            batterMatchPlayerId = resolveMatchPlayerId(batterName, battingTeamName),
            nonStrikerMatchPlayerId = resolveMatchPlayerId(nonStrikerName, battingTeamName),
            bowlerMatchPlayerId = resolveMatchPlayerId(bowlerName, bowlingTeamName),
            dismissedMatchPlayerId = resolveMatchPlayerId(dismissedBatterName, battingTeamName),
            fielderMatchPlayerId = resolveMatchPlayerId(fielderName, bowlingTeamName),
        )
        deliveryDao.upsertDelivery(entity)

        if (match != null) {
            val allDeliveries = (existingDeliveries + entity).map { it.toDomain() }
            val state = buildScoreState(match, allDeliveries)
            matchDao.upsertMatch(
                match.copy(
                    status = state.status.name,
                    syncState = LocalSyncState.PENDING_SYNC.name,
                    updatedAtMillis = now,
                )
            )
            // Also keep tournament fixture linked if completed
            if (state.status == MatchStatus.COMPLETED && !match.tournamentId.isNullOrBlank()) {
                syncCompletedMatchIntoTournament(match.tournamentId, match.id, state)
            }
        }
        enqueueSync("MATCH", matchId)
        enqueueSync("DELIVERY", deliveryId, parentId = matchId)
    }

    suspend fun undoLastDelivery(matchId: String): Boolean {
        val active = deliveryDao.getDeliveriesForMatch(matchId).filter { !it.undone }
        val last = active.maxByOrNull { it.sequence } ?: return false
        deliveryDao.markUndone(last.id, LocalSyncState.PENDING_SYNC.name)
        val match = matchDao.getMatchById(matchId)
        if (match != null) {
            val remaining = deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }
            val recomputed = buildScoreState(match.copy(status = MatchStatus.LIVE.name), remaining)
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
    ) {
        val match = matchDao.getMatchById(matchId) ?: return
        var teamASquad = CricHubJson.decodeStringList(match.teamASquadJson)
        var teamBSquad = CricHubJson.decodeStringList(match.teamBSquadJson)
        if (!addPlayerToTeam.isNullOrBlank() && !newPlayerName.isNullOrBlank()) {
            val clean = newPlayerName.trim()
            if (addPlayerToTeam == match.teamAName && clean !in teamASquad) teamASquad = teamASquad + clean
            if (addPlayerToTeam == match.teamBName && clean !in teamBSquad) teamBSquad = teamBSquad + clean

            val existingMps = matchPlayerDao.getPlayersForMatchAndTeam(matchId, addPlayerToTeam)
            if (existingMps.none { it.displayName.equals(clean, ignoreCase = true) }) {
                matchPlayerDao.upsertMatchPlayer(
                    MatchPlayerEntity(
                        id = UUID.randomUUID().toString(),
                        matchId = matchId,
                        teamId = if (addPlayerToTeam == match.teamAName) match.teamAId else match.teamBId,
                        teamName = addPlayerToTeam,
                        displayName = clean,
                        squadIndex = existingMps.size,
                    )
                )
            }
        }

        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val activeInInn = deliveries.filter { !it.undone && it.inningsNumber == inningsNumber }.maxByOrNull { it.sequence }

        if (activeInInn != null) {
            val updated = activeInInn.copy(
                manualStrikerAfter = striker ?: activeInInn.manualStrikerAfter,
                manualNonStrikerAfter = nonStriker ?: activeInInn.manualNonStrikerAfter,
                manualBowlerAfter = bowler ?: activeInInn.manualBowlerAfter,
                syncState = LocalSyncState.PENDING_SYNC.name,
            )
            deliveryDao.upsertDelivery(updated)
            enqueueSync("DELIVERY", updated.id, parentId = matchId)
        }

        val updatedMatch = if (inningsNumber == 1 && activeInInn == null) {
            match.copy(
                initialStrikerInnings1 = striker ?: match.initialStrikerInnings1,
                initialNonStrikerInnings1 = nonStriker ?: match.initialNonStrikerInnings1,
                initialBowlerInnings1 = bowler ?: match.initialBowlerInnings1,
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                updatedAtMillis = System.currentTimeMillis(),
            )
        } else if (inningsNumber == 2 && activeInInn == null) {
            match.copy(
                status = MatchStatus.LIVE.name,
                initialStrikerInnings2 = striker ?: match.initialStrikerInnings2,
                initialNonStrikerInnings2 = nonStriker ?: match.initialNonStrikerInnings2,
                initialBowlerInnings2 = bowler ?: match.initialBowlerInnings2,
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                updatedAtMillis = System.currentTimeMillis(),
            )
        } else {
            match.copy(
                teamASquadJson = CricHubJson.encodeStringList(teamASquad),
                teamBSquadJson = CricHubJson.encodeStringList(teamBSquad),
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        matchDao.upsertMatch(updatedMatch)
        enqueueSync("MATCH", matchId)
    }

    suspend fun swapStrike(matchId: String) {
        val overview = matchDao.getMatchById(matchId)?.let { m ->
            MatchOverview(m, buildScoreState(m, deliveryDao.getDeliveriesForMatch(matchId).map { it.toDomain() }))
        } ?: return
        val inn = overview.scoreState.activeInnings
        if (inn.strikerName.isBlank() || inn.nonStrikerName.isBlank()) return
        updateMatchParticipants(
            matchId = matchId,
            inningsNumber = inn.inningsNumber,
            striker = inn.nonStrikerName,
            nonStriker = inn.strikerName,
        )
    }

    suspend fun renamePlayer(
        matchId: String,
        oldName: String,
        newName: String,
    ) {
        val cleanOld = oldName.trim()
        val cleanNew = newName.trim()
        if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld == cleanNew) return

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
        val updated = if (inningsNumber == 1) {
            match.copy(innings1Declared = true, status = MatchStatus.INNINGS_BREAK.name, syncState = LocalSyncState.PENDING_SYNC.name, updatedAtMillis = System.currentTimeMillis())
        } else {
            match.copy(innings2Declared = true, status = MatchStatus.COMPLETED.name, syncState = LocalSyncState.PENDING_SYNC.name, updatedAtMillis = System.currentTimeMillis())
        }
        matchDao.upsertMatch(updated)
        enqueueSync("MATCH", matchId)
    }

    suspend fun updateMatchStatus(matchId: String, newStatus: MatchStatus) {
        val match = matchDao.getMatchById(matchId) ?: return
        matchDao.upsertMatch(
            match.copy(
                status = newStatus.name,
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("MATCH", matchId)
    }

    suspend fun overridePlayerOfMatch(matchId: String, playerName: String) {
        val match = matchDao.getMatchById(matchId) ?: return
        matchDao.upsertMatch(
            match.copy(
                playerOfMatchOverride = playerName.trim(),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("MATCH", matchId)
    }

    suspend fun toggleMatchVisibility(matchId: String) {
        val match = matchDao.getMatchById(matchId) ?: return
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

    suspend fun saveTeam(
        teamId: String? = null,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String? = null,
        players: List<TeamPlayerItem>,
    ): String {
        val id = teamId ?: "team_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val existing = teamDao.getTeamById(id)
        val entity = TeamEntity(
            id = id,
            name = name.trim(),
            shortName = shortName.trim().ifBlank { name.trim().take(3).uppercase() },
            city = city.trim(),
            captainName = captainName.trim(),
            logoUrl = logoUrl ?: existing?.logoUrl,
            playersJson = CricHubJson.encodePlayers(players),
            ownerUid = Firebase.auth.currentUser?.uid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        teamDao.upsertTeam(entity)

        // Sync TeamMembershipEntity rows for linked permanent players without deleting historical match records
        val existingMemberships = teamMembershipDao.getMembershipsForTeam(id)
        val activePermanentIds = players.mapNotNull { it.permanentPlayerId?.takeIf { pid -> pid.isNotBlank() } }.toSet()

        players.forEach { p ->
            val pid = p.permanentPlayerId?.takeIf { it.isNotBlank() } ?: return@forEach
            val teamRole = when {
                captainName.trim().equals(p.name, ignoreCase = true) -> "CAPTAIN"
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
        )

        val registrations: List<TournamentRegistration> = if (existingOverview != null) {
            existingOverview.registrations.map { reg ->
                reg.copy(agreedFeeInr = draft.entryFeeInr.coerceAtLeast(0))
            }
        } else {
            initialSelectedTeams.distinctBy { it.teamId }.map { slot ->
                TournamentRegistration(
                    id = "reg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    teamId = if (slot.isExisting) slot.teamId else null,
                    teamName = slot.name.trim(),
                    shortName = slot.shortName.ifBlank { TeamSelectionEngine.deriveShortName(slot.name) },
                    city = slot.city,
                    isExistingTeam = slot.isExisting,
                    captainName = slot.players.firstOrNull()?.name.orEmpty(),
                    status = RegistrationStatus.CONFIRMED,
                    agreedFeeInr = draft.entryFeeInr.coerceAtLeast(0),
                    squadNames = slot.players.map { it.name }.filter { it.isNotBlank() },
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

        val extendedConfig = TournamentExtendedConfig(
            category = draft.category,
            description = draft.description.trim(),
            endDateLabel = draft.endDateLabel.trim(),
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
        )

        val rulesSummary = buildString {
            if (resolvedPlayingFormat != PlayingFormat.NOT_SPECIFIED) {
                append("${resolvedPlayingConditions.displayFormatLabel} · ")
            }
            append("${draft.oversPerMatch} overs · ${draft.ballType.displayName}")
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

        val entity = TournamentEntity(
            id = id,
            name = draft.name.trim().ifBlank { "Local Cup" },
            format = draft.format.name,
            ballType = draft.ballType.name,
            oversPerMatch = draft.oversPerMatch.coerceIn(1, 50),
            cityRegion = cityRegion,
            venue = draft.venueName.trim(),
            startDateLabel = draft.startDateLabel.trim().ifBlank { "Upcoming" },
            endDateLabel = draft.endDateLabel.trim(),
            category = draft.category.name,
            entryFeeInr = draft.entryFeeInr.coerceAtLeast(0),
            prizePoolInr = prizesConfig.totalCashPoolInr,
            bannerUrl = draft.bannerUrl ?: existing?.bannerUrl,
            status = targetStatus,
            visibility = if (publishImmediately) MatchVisibility.PUBLIC.name else MatchVisibility.PRIVATE.name,
            rulesSummary = rulesSummary,
            teamsJson = CricHubJson.encodeStringList(confirmedTeamNames),
            fixturesJson = existing?.fixturesJson ?: "[]",
            expensesJson = existing?.expensesJson ?: "[]",
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(extendedConfig),
            isDraft = !publishImmediately,
            isSavedBookmark = existing?.isSavedBookmark ?: false,
            playingFormat = resolvedPlayingFormat.code,
            ownerUid = existing?.ownerUid ?: Firebase.auth.currentUser?.uid,
            syncState = LocalSyncState.PENDING_SYNC.name,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
        )
        tournamentDao.upsertTournament(entity)
        if (!publishImmediately || existing == null) {
            enqueueSync("TOURNAMENT", id)
        } else {
            enqueueSync("TOURNAMENT", id)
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
        val entity = TournamentEntity(
            id = id,
            name = name.trim(),
            format = format.name,
            ballType = ballType.name,
            oversPerMatch = oversPerMatch.coerceIn(1, 50),
            cityRegion = cityRegion.trim().ifBlank { "Kolkata, WB" },
            venue = venue.trim(),
            startDateLabel = startDateLabel.trim().ifBlank { "Upcoming" },
            entryFeeInr = entryFeeInr.coerceAtLeast(0),
            prizePoolInr = prizePoolInr.coerceAtLeast(0),
            bannerUrl = bannerUrl,
            status = if (fixtures.isNotEmpty()) TournamentStatus.ONGOING.name else TournamentStatus.REGISTRATION_OPEN.name,
            visibility = MatchVisibility.PUBLIC.name,
            rulesSummary = rulesSummary.trim(),
            teamsJson = CricHubJson.encodeStringList(cleanTeams),
            fixturesJson = CricHubJson.encodeTournamentFixtures(fixtures),
            expensesJson = "[]",
            extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(extConfig),
            playingFormat = playingFormat.code,
            ownerUid = Firebase.auth.currentUser?.uid,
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

        val cleanSquad = squadNames.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty {
            teamSlot?.players?.map { it.name }?.filter { it.isNotBlank() }.orEmpty()
        }
        val finalSquad = if (cleanSquad.isNotEmpty()) {
            cleanSquad
        } else if (config.squadPolicy != SquadPolicy.OPEN_SQUAD) {
            val short = teamSlot?.shortName ?: TeamSelectionEngine.deriveShortName(resolvedName)
            (1..config.playersPerTeam).map { "$short Player $it" }
        } else {
            emptyList()
        }

        var savedTeamId = teamSlot?.takeIf { it.isExisting }?.teamId
        if (saveNewTeamToLibrary && teamSlot != null && !teamSlot.isExisting) {
            val saved = saveInlineTeamToLibrary(
                slot = teamSlot,
                squadNames = finalSquad,
                city = entity.cityRegion,
            )
            savedTeamId = saved.id
        }

        val reg = TournamentRegistration(
            id = "reg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            teamId = savedTeamId,
            teamName = resolvedName,
            shortName = teamSlot?.shortName?.ifBlank { TeamSelectionEngine.deriveShortName(resolvedName) }
                ?: TeamSelectionEngine.deriveShortName(resolvedName),
            city = teamSlot?.city?.ifBlank { entity.cityRegion } ?: entity.cityRegion,
            isExistingTeam = savedTeamId != null,
            captainName = captainName.trim(),
            captainMobile = captainMobile.trim(),
            status = effectiveStatus,
            agreedFeeInr = entity.entryFeeInr,
            squadNames = finalSquad,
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
                recordedByUid = Firebase.auth.currentUser?.uid,
            )
            overview.transactions + advanceTx
        } else {
            overview.transactions
        }

        val updatedConfig = config.copy(
            registrations = updatedRegs,
            transactions = newTransactions,
        )

        tournamentDao.upsertTournament(
            entity.copy(
                teamsJson = CricHubJson.encodeStringList(updatedConfirmed),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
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
        tournamentDao.upsertTournament(
            entity.copy(
                teamsJson = CricHubJson.encodeStringList(updatedConfirmed),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(Unit)
    }

    suspend fun updateTeamRegistrationSquad(
        tournamentId: String,
        regId: String,
        squadNames: List<String>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val cleanSquad = squadNames.map { it.trim() }.filter { it.isNotBlank() }
        val updatedRegs = overview.registrations.map {
            if (it.id == regId) it.copy(squadNames = cleanSquad, updatedAtMillis = System.currentTimeMillis()) else it
        }
        val updatedConfig = overview.config.copy(registrations = updatedRegs)
        tournamentDao.upsertTournament(
            entity.copy(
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
        val uid = Firebase.auth.currentUser?.uid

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
                tournamentDao.upsertTournament(
                    localEntity.copy(
                        extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                        syncState = LocalSyncState.PENDING_SYNC.name,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                enqueueSync("TOURNAMENT", tournamentId)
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
        tournamentDao.upsertTournament(
            entity.copy(
                teamsJson = CricHubJson.encodeStringList(confirmedNames),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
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
            recordedByUid = Firebase.auth.currentUser?.uid,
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
            recordedByUid = Firebase.auth.currentUser?.uid,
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
    ): Result<List<TournamentFixture>> {
        val entity = tournamentDao.getTournamentById(tournamentId)
            ?: return Result.failure(IllegalStateException("Tournament not found."))
        val overview = entity.toOverview()
        val confirmedRegs = overview.registrations.filter { it.status == RegistrationStatus.CONFIRMED }
        val teamNames = if (confirmedRegs.isNotEmpty()) confirmedRegs.map { it.teamName } else overview.teams
        if (teamNames.size < 2) {
            return Result.failure(IllegalStateException("Confirm at least 2 teams before generating fixtures."))
        }
        val generated = TournamentEngine.generateFixtures(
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
        val updatedConfig = overview.config.copy(
            fixturesPublished = publishImmediately || overview.config.fixturesPublished,
        )
        val nextStatus = if (publishImmediately && overview.status == TournamentStatus.REGISTRATION_OPEN) {
            TournamentStatus.ONGOING.name
        } else {
            entity.status
        }
        tournamentDao.upsertTournament(
            entity.copy(
                format = format.name,
                status = nextStatus,
                fixturesJson = CricHubJson.encodeTournamentFixtures(generated),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
        return Result.success(generated)
    }

    suspend fun saveManualOrUpdatedFixture(
        tournamentId: String,
        fixture: TournamentFixture,
        publishIfRequested: Boolean? = null,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val existingIdx = overview.fixtures.indexOfFirst { it.id == fixture.id }
        val updatedList = if (existingIdx >= 0) {
            overview.fixtures.mapIndexed { idx, old -> if (idx == existingIdx) fixture else old }
        } else {
            overview.fixtures + fixture.copy(matchNumber = (overview.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1)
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
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolvedList),
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun setFixturesPublished(tournamentId: String, published: Boolean) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(fixturesPublished = published)
        tournamentDao.upsertTournament(
            entity.copy(
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun deleteTournamentFixture(tournamentId: String, fixtureId: String) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val remaining = overview.fixtures.filterNot { it.id == fixtureId }
        val resolved = TournamentEngine.resolveFixtureProgression(remaining, overview.teams, overview.registrations)
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentFixtures(tournamentId: String, fixtures: List<TournamentFixture>) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val resolved = TournamentEngine.resolveFixtureProgression(fixtures, overview.teams, overview.registrations)
        tournamentDao.upsertTournament(
            entity.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(resolved),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentTeamsAndRegenerate(tournamentId: String, teams: List<String>) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val fixtures = TournamentEngine.generateFixtures(
            teams = teams,
            format = overview.format,
            oversQuota = entity.oversPerMatch,
            defaultVenue = entity.venue,
            registrations = overview.registrations,
        )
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
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val updatedConfig = if (posterConfig != null) {
            overview.config.copy(posterConfig = posterConfig)
        } else {
            overview.config
        }
        tournamentDao.upsertTournament(
            entity.copy(
                bannerUrl = bannerUrl ?: entity.bannerUrl,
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
                changedByUid = Firebase.auth.currentUser?.uid,
            )
        } else {
            overview.config.formatAuditLog
        }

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
                coOrganizerUids = coOrganizerUids,
            ),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                name = name.trim().ifBlank { entity.name },
                status = status.name,
                visibility = if (status == TournamentStatus.DRAFT) MatchVisibility.PRIVATE.name else MatchVisibility.PUBLIC.name,
                isDraft = status == TournamentStatus.DRAFT,
                playingFormat = nextFormat.code,
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun publishDraftTournament(tournamentId: String) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            registrationOpen = true,
            draftStep = 1,
        )
        tournamentDao.upsertTournament(
            entity.copy(
                status = TournamentStatus.REGISTRATION_OPEN.name,
                visibility = MatchVisibility.PUBLIC.name,
                isDraft = false,
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun updateTournamentAwardsAndComplete(
        tournamentId: String,
        awards: TournamentAwardsConfig,
        prizesDistributed: Boolean,
        markCompleted: Boolean,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            awards = awards,
            prizes = overview.config.prizes.copy(prizesDistributed = prizesDistributed),
        )
        tournamentDao.upsertTournament(
            entity.copy(
                status = if (markCompleted) TournamentStatus.COMPLETED.name else entity.status,
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(updatedConfig),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
    }

    suspend fun saveTournamentAnnouncements(
        tournamentId: String,
        announcements: List<TournamentAnnouncement>,
    ) {
        val entity = tournamentDao.getTournamentById(tournamentId) ?: return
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
        val overview = entity.toOverview()
        val updatedConfig = overview.config.copy(
            organizer = overview.config.organizer.copy(
                coOrganizerUids = coOrganizerUids.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                scorerUids = scorerUids.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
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

    suspend fun deleteTournament(tournamentId: String) {
        deletedTournamentIds.update { it + tournamentId }
        pendingDao.deleteById("TOURNAMENT_$tournamentId")

        val linkedMatches = matchDao.getAllMatches().filter { it.tournamentId == tournamentId }
        for (match in linkedMatches) {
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

        if (Firebase.auth.currentUser != null) {
            val remoteResult = firestoreRepo.deleteTournamentCascade(tournamentId)
            if (remoteResult.isFailure) {
                enqueueSync("DELETE_TOURNAMENT", tournamentId)
            }
        }
    }

    suspend fun startTournamentFixtureMatch(tournamentId: String, fixtureId: String): String {
        val t = tournamentDao.getTournamentById(tournamentId) ?: error("Tournament not found")
        val overview = t.toOverview()
        val fx = overview.fixtures.firstOrNull { it.id == fixtureId } ?: error("Fixture not found")
        if (!fx.linkedMatchId.isNullOrBlank()) return fx.linkedMatchId
        require(fx.isTeamsResolved) {
            "Participants for ${fx.roundName} are not decided yet."
        }

        val allSavedTeams = teamDao.observeAllTeams().first()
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
        val squadA = regA?.squadNames?.filter { it.isNotBlank() }?.take(ppt)?.takeIf { it.isNotEmpty() }
            ?: libTeamA?.let { CricHubJson.decodePlayers(it.playersJson).map { p -> p.name } }?.take(ppt).orEmpty()
        val squadB = regB?.squadNames?.filter { it.isNotBlank() }?.take(ppt)?.takeIf { it.isNotEmpty() }
            ?: libTeamB?.let { CricHubJson.decodePlayers(it.playersJson).map { p -> p.name } }?.take(ppt).orEmpty()

        val matchId = createMatch(
            title = "${t.name} • ${fx.roundName}",
            matchType = MatchType.TOURNAMENT,
            ballType = overview.ballType,
            overs = t.oversPerMatch,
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
            tossWinner = fx.teamAName,
            battingFirstTeam = fx.teamAName,
            tournamentId = tournamentId,
            fixtureId = fx.id,
            startImmediately = true,
            visibility = MatchVisibility.PUBLIC,
            rules = overview.config.matchRules,
            playingFormat = overview.playingFormat,
            playingConditions = overview.playingConditions,
        )
        val updatedFixtures = overview.fixtures.map {
            if (it.id == fixtureId) it.copy(linkedMatchId = matchId) else it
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

    private suspend fun syncCompletedMatchIntoTournament(
        tournamentId: String,
        matchId: String,
        state: MatchScoreState,
    ) {
        val t = tournamentDao.getTournamentById(tournamentId) ?: return
        val overview = t.toOverview()
        val inn1 = state.innings1
        val inn2 = state.innings2 ?: return
        val updated = overview.fixtures.map { fx ->
            if (fx.linkedMatchId == matchId) {
                val teamAIsInn1 = inn1.battingTeamName == fx.teamAName
                val aRuns = if (teamAIsInn1) inn1.totalRuns else inn2.totalRuns
                val aBalls = if (teamAIsInn1) {
                    if (inn1.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * 6 else inn1.legalBalls
                } else {
                    if (inn2.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * 6 else inn2.legalBalls
                }
                val bRuns = if (teamAIsInn1) inn2.totalRuns else inn1.totalRuns
                val bBalls = if (teamAIsInn1) {
                    if (inn2.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * 6 else inn2.legalBalls
                } else {
                    if (inn1.wickets >= state.setup.playersPerTeam - 1) state.setup.overs * 6 else inn1.legalBalls
                }
                fx.copy(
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
        )
        tournamentDao.upsertTournament(
            t.copy(
                fixturesJson = CricHubJson.encodeTournamentFixtures(progressed),
                syncState = LocalSyncState.PENDING_SYNC.name,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        enqueueSync("TOURNAMENT", tournamentId)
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
        if (Firebase.auth.currentUser != null) {
            firestoreRepo.upsertUserProfile(displayName, region, preferredLanguage, photoUrl, latitude, longitude)
        }
    }

    fun triggerSyncNow() {
        if (Firebase.auth.currentUser != null) {
            SyncWorker.schedule(context)
        }
    }

    suspend fun renameMatchPlayer(
        matchId: String,
        matchPlayerId: String,
        newName: String,
    ) {
        val cleanNew = newName.trim()
        if (cleanNew.isBlank()) return
        val mp = matchPlayerDao.getMatchPlayerById(matchPlayerId) ?: return
        val cleanOld = mp.displayName
        if (cleanOld == cleanNew) return

        matchPlayerDao.renameMatchPlayerById(matchPlayerId, cleanNew)
        val match = matchDao.getMatchById(matchId) ?: return

        val teamASquad = if (mp.teamName == match.teamAName) {
            CricHubJson.decodeStringList(match.teamASquadJson).mapIndexed { idx, s ->
                if (idx == mp.squadIndex || s == cleanOld) cleanNew else s
            }
        } else {
            CricHubJson.decodeStringList(match.teamASquadJson)
        }
        val teamBSquad = if (mp.teamName == match.teamBName) {
            CricHubJson.decodeStringList(match.teamBSquadJson).mapIndexed { idx, s ->
                if (idx == mp.squadIndex || s == cleanOld) cleanNew else s
            }
        } else {
            CricHubJson.decodeStringList(match.teamBSquadJson)
        }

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
            val matchBat = d.batterMatchPlayerId == matchPlayerId || (d.batterMatchPlayerId == null && d.batterName == cleanOld)
            val matchNon = d.nonStrikerMatchPlayerId == matchPlayerId || (d.nonStrikerMatchPlayerId == null && d.nonStrikerName == cleanOld)
            val matchBowl = d.bowlerMatchPlayerId == matchPlayerId || (d.bowlerMatchPlayerId == null && d.bowlerName == cleanOld)
            val matchDis = d.dismissedMatchPlayerId == matchPlayerId || (d.dismissedMatchPlayerId == null && d.dismissedBatterName == cleanOld)
            val matchFld = d.fielderMatchPlayerId == matchPlayerId || (d.fielderMatchPlayerId == null && d.fielderName == cleanOld)

            val newBatter = if (matchBat) { changed = true; cleanNew } else d.batterName
            val newBatId = if (matchBat && d.batterMatchPlayerId == null) { changed = true; matchPlayerId } else d.batterMatchPlayerId
            val newNonStriker = if (matchNon) { changed = true; cleanNew } else d.nonStrikerName
            val newNonId = if (matchNon && d.nonStrikerMatchPlayerId == null) { changed = true; matchPlayerId } else d.nonStrikerMatchPlayerId
            val newBowler = if (matchBowl) { changed = true; cleanNew } else d.bowlerName
            val newBowlId = if (matchBowl && d.bowlerMatchPlayerId == null) { changed = true; matchPlayerId } else d.bowlerMatchPlayerId
            val newDismissed = if (matchDis) { changed = true; cleanNew } else d.dismissedBatterName
            val newDisId = if (matchDis && d.dismissedMatchPlayerId == null) { changed = true; matchPlayerId } else d.dismissedMatchPlayerId
            val newFielder = if (matchFld) { changed = true; cleanNew } else d.fielderName
            val newFldId = if (matchFld && d.fielderMatchPlayerId == null) { changed = true; matchPlayerId } else d.fielderMatchPlayerId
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
                    batterMatchPlayerId = newBatId,
                    nonStrikerMatchPlayerId = newNonId,
                    bowlerMatchPlayerId = newBowlId,
                    dismissedMatchPlayerId = newDisId,
                    fielderMatchPlayerId = newFldId,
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

    suspend fun linkMatchPlayerToPermanentProfile(
        matchId: String,
        matchPlayerId: String,
        permanentPlayerId: String,
    ): Result<Unit> {
        val allInMatch = matchPlayerDao.getPlayersForMatch(matchId)
        val duplicate = allInMatch.firstOrNull { it.id != matchPlayerId && it.permanentPlayerId == permanentPlayerId }
        if (duplicate != null) {
            return Result.failure(IllegalStateException("${duplicate.displayName} is already linked to that CricHub ID in this match."))
        }
        val targetMp = allInMatch.firstOrNull { it.id == matchPlayerId }
            ?: return Result.failure(IllegalStateException("Match player record not found."))
        matchPlayerDao.linkPermanentPlayer(matchPlayerId, permanentPlayerId)

        // Backfill missing *MatchPlayerId on deliveries in this match matching targetMp.displayName
        val deliveries = deliveryDao.getDeliveriesForMatch(matchId)
        val backfilled = deliveries.mapNotNull { d ->
            var changed = false
            val batId = if (d.batterMatchPlayerId == null && d.batterName == targetMp.displayName) { changed = true; matchPlayerId } else d.batterMatchPlayerId
            val nonId = if (d.nonStrikerMatchPlayerId == null && d.nonStrikerName == targetMp.displayName) { changed = true; matchPlayerId } else d.nonStrikerMatchPlayerId
            val bowlId = if (d.bowlerMatchPlayerId == null && d.bowlerName == targetMp.displayName) { changed = true; matchPlayerId } else d.bowlerMatchPlayerId
            val disId = if (d.dismissedMatchPlayerId == null && d.dismissedBatterName == targetMp.displayName) { changed = true; matchPlayerId } else d.dismissedMatchPlayerId
            val fldId = if (d.fielderMatchPlayerId == null && d.fielderName == targetMp.displayName) { changed = true; matchPlayerId } else d.fielderMatchPlayerId
            if (changed) d.copy(batterMatchPlayerId = batId, nonStrikerMatchPlayerId = nonId, bowlerMatchPlayerId = bowlId, dismissedMatchPlayerId = disId, fielderMatchPlayerId = fldId) else null
        }
        if (backfilled.isNotEmpty()) {
            deliveryDao.upsertDeliveries(backfilled)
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
        val uid = Firebase.auth.currentUser?.uid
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
        val entity = if (existing != null) {
            existing.copy(
                fullName = fullName.trim().ifBlank { existing.fullName },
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
                fullName = fullName.trim().ifBlank { "CricHub Player" },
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
        enqueueSync("PLAYER", entity.id)
        return entity.toDomain()
    }

    suspend fun getPlayerProfileById(playerId: String): PlayerProfile? {
        return playerDao.getPlayerById(playerId)?.toDomain()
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
        val allDeliveries = deliveryDao.getAllActiveDeliveries().map { it.toDomain() }
        val memberships = teamMembershipDao.getMembershipsForPlayers(allPlayerIds.toList())
        val teamsById = teamDao.observeAllTeams().first().associateBy { it.id }

        val matchRecords = allMatches.map { m ->
            MatchRecordForStats(
                setup = m.toMatchSetup(),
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
        val userUid = Firebase.auth.currentUser?.uid ?: "guest"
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
        return Result.success(updatedProfile.toDomain())
    }

    suspend fun submitPlayerMerge(canonicalPlayerId: String, duplicatePublicId: String): Result<String> {
        val userUid = Firebase.auth.currentUser?.uid ?: "guest"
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
        pendingDao.enqueue(
            PendingSyncOpEntity(
                id = "${entityType}_$entityId",
                entityType = entityType,
                entityId = entityId,
                parentId = parentId,
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        if (Firebase.auth.currentUser != null) {
            SyncWorker.schedule(context)
        }
    }

    private fun buildScoreState(entity: MatchEntity, deliveries: List<DeliveryEvent>): MatchScoreState {
        return CricketScoringEngine.computeMatchState(
            setup = entity.toMatchSetup(),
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
            bannerUrl = bannerUrl,
            status = parsedStatus.name,
            visibility = visibility,
            rulesSummary = rulesSummary,
            teamsJson = CricHubJson.encodeStringList(teamNames),
            fixturesJson = CricHubJson.encodeTournamentFixtures(if (config.fixturesPublished) snap?.fixtures.orEmpty() else emptyList()),
            expensesJson = "[]",
            extendedConfigJson = "",
            playingFormat = resolvedPlayingFormat.code,
            ownerUid = userId,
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
}


