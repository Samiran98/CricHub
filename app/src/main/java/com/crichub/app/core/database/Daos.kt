package com.crichub.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY updatedAtMillis DESC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: String): MatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Query("UPDATE matches SET syncState = :syncState, ownerUid = :ownerUid WHERE id = :matchId")
    suspend fun updateSyncState(matchId: String, syncState: String, ownerUid: String?)

    @Query("SELECT * FROM matches ORDER BY updatedAtMillis DESC")
    suspend fun getAllMatches(): List<MatchEntity>

    @Query("DELETE FROM matches WHERE id = :matchId")
    suspend fun deleteMatch(matchId: String)
}

@Dao
interface DeliveryDao {
    @Query("SELECT * FROM deliveries WHERE matchId = :matchId ORDER BY sequence ASC")
    fun observeDeliveriesForMatch(matchId: String): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE matchId = :matchId ORDER BY sequence ASC")
    suspend fun getDeliveriesForMatch(matchId: String): List<DeliveryEntity>

    @Query("SELECT * FROM deliveries WHERE id = :deliveryId LIMIT 1")
    suspend fun getDeliveryById(deliveryId: String): DeliveryEntity?

    @Query("SELECT * FROM deliveries WHERE undone = 0")
    fun observeAllActiveDeliveries(): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE undone = 0 ORDER BY sequence ASC")
    suspend fun getAllActiveDeliveries(): List<DeliveryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDelivery(delivery: DeliveryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeliveries(deliveries: List<DeliveryEntity>)

    @Query("UPDATE deliveries SET undone = 1, syncState = :syncState WHERE id = :deliveryId")
    suspend fun markUndone(deliveryId: String, syncState: String)

    @Query("UPDATE deliveries SET syncState = :syncState WHERE id = :deliveryId")
    suspend fun updateSyncState(deliveryId: String, syncState: String)

    @Query("DELETE FROM deliveries WHERE matchId = :matchId")
    suspend fun deleteDeliveriesForMatch(matchId: String)
}

@Dao
interface TeamDao {
    @Query("SELECT * FROM teams ORDER BY updatedAtMillis DESC")
    fun observeAllTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams ORDER BY updatedAtMillis DESC")
    suspend fun getAllTeamsOnce(): List<TeamEntity>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    fun observeTeamById(teamId: String): Flow<TeamEntity?>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    suspend fun getTeamById(teamId: String): TeamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeam(team: TeamEntity)

    @Query("UPDATE teams SET syncState = :syncState, ownerUid = :ownerUid WHERE id = :teamId")
    suspend fun updateSyncState(teamId: String, syncState: String, ownerUid: String?)

    @Query("DELETE FROM teams WHERE id = :teamId")
    suspend fun deleteTeam(teamId: String)
}

@Dao
interface TournamentDao {
    @Query("SELECT * FROM tournaments ORDER BY updatedAtMillis DESC")
    fun observeAllTournaments(): Flow<List<TournamentEntity>>

    @Query("SELECT * FROM tournaments ORDER BY updatedAtMillis DESC")
    suspend fun getAllTournamentsOnce(): List<TournamentEntity>

    @Query("SELECT * FROM tournaments WHERE id = :tournamentId LIMIT 1")
    fun observeTournamentById(tournamentId: String): Flow<TournamentEntity?>

    @Query("SELECT * FROM tournaments WHERE id = :tournamentId LIMIT 1")
    suspend fun getTournamentById(tournamentId: String): TournamentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTournament(tournament: TournamentEntity)

    @Query("UPDATE tournaments SET syncState = :syncState, ownerUid = :ownerUid WHERE id = :tournamentId")
    suspend fun updateSyncState(tournamentId: String, syncState: String, ownerUid: String?)

    @Query("DELETE FROM tournaments WHERE id = :tournamentId")
    suspend fun deleteTournament(tournamentId: String)
}

@Dao
interface PendingSyncDao {
    @Query("SELECT * FROM pending_sync_ops ORDER BY createdAtMillis ASC")
    suspend fun getAllPending(): List<PendingSyncOpEntity>

    @Query("SELECT * FROM pending_sync_ops ORDER BY createdAtMillis DESC")
    fun observeAllPending(): Flow<List<PendingSyncOpEntity>>

    @Query("SELECT COUNT(*) FROM pending_sync_ops")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(op: PendingSyncOpEntity)

    @Query("DELETE FROM pending_sync_ops WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE pending_sync_ops SET retryCount = retryCount + 1, lastError = :error WHERE id = :id")
    suspend fun recordFailure(id: String, error: String?)
}

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY fullName ASC")
    fun observeAllPlayers(): Flow<List<PlayerProfileEntity>>

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    fun observePlayerById(playerId: String): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM players WHERE associatedUserUid = :userUid LIMIT 1")
    fun observePlayerByUserUid(userUid: String): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    suspend fun getPlayerById(playerId: String): PlayerProfileEntity?

    @Query("SELECT * FROM players WHERE publicPlayerId = :publicId LIMIT 1")
    suspend fun getPlayerByPublicId(publicId: String): PlayerProfileEntity?

    @Query("SELECT * FROM players WHERE associatedUserUid = :userUid LIMIT 1")
    suspend fun getPlayerByUserUid(userUid: String): PlayerProfileEntity?

    @Query("SELECT * FROM players WHERE ownershipStatus != 'MERGED' AND (fullName LIKE '%' || :query || '%' OR publicPlayerId LIKE '%' || :query || '%' OR nickname LIKE '%' || :query || '%' OR city LIKE '%' || :query || '%')")
    suspend fun searchPlayers(query: String): List<PlayerProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayers(players: List<PlayerProfileEntity>)

    @Query("DELETE FROM players WHERE id = :playerId")
    suspend fun deletePlayer(playerId: String)
}

@Dao
interface TeamMembershipDao {
    @Query("SELECT * FROM team_memberships WHERE teamId = :teamId AND status = 'ACTIVE'")
    fun observeMembershipsForTeam(teamId: String): Flow<List<TeamMembershipEntity>>

    @Query("SELECT * FROM team_memberships WHERE teamId = :teamId")
    suspend fun getMembershipsForTeam(teamId: String): List<TeamMembershipEntity>

    @Query("SELECT * FROM team_memberships WHERE playerId = :playerId AND status = 'ACTIVE'")
    fun observeMembershipsForPlayer(playerId: String): Flow<List<TeamMembershipEntity>>

    @Query("SELECT * FROM team_memberships WHERE playerId IN (:playerIds)")
    suspend fun getMembershipsForPlayers(playerIds: List<String>): List<TeamMembershipEntity>

    @Query("SELECT * FROM team_memberships WHERE teamId = :teamId AND playerId = :playerId LIMIT 1")
    suspend fun getMembership(teamId: String, playerId: String): TeamMembershipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembership(membership: TeamMembershipEntity)

    @Query("UPDATE team_memberships SET status = 'INACTIVE', leftDateMillis = :leftAt WHERE id = :id")
    suspend fun markInactive(id: String, leftAt: Long)

    @Query("UPDATE team_memberships SET playerId = :canonicalPlayerId WHERE playerId = :oldPlayerId")
    suspend fun reassignPlayer(oldPlayerId: String, canonicalPlayerId: String)

    @Query("DELETE FROM team_memberships WHERE id = :id")
    suspend fun deleteMembership(id: String)
}

@Dao
interface MatchPlayerDao {
    @Query("SELECT * FROM match_players ORDER BY squadIndex ASC")
    fun observeAllMatchPlayers(): Flow<List<MatchPlayerEntity>>

    @Query("SELECT * FROM match_players WHERE matchId = :matchId ORDER BY squadIndex ASC")
    fun observePlayersForMatch(matchId: String): Flow<List<MatchPlayerEntity>>

    @Query("SELECT * FROM match_players WHERE matchId = :matchId ORDER BY squadIndex ASC")
    suspend fun getPlayersForMatch(matchId: String): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE id = :matchPlayerId LIMIT 1")
    suspend fun getMatchPlayerById(matchPlayerId: String): MatchPlayerEntity?

    @Query("SELECT * FROM match_players WHERE permanentPlayerId IN (:permanentPlayerIds)")
    suspend fun getMatchPlayersByPermanentIds(permanentPlayerIds: List<String>): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE teamPlayerId = :teamPlayerId")
    suspend fun getMatchPlayersByTeamPlayerId(teamPlayerId: String): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE teamId = :teamId AND teamPlayerId = :teamPlayerId")
    suspend fun getMatchPlayersByTeamAndTeamPlayerId(teamId: String, teamPlayerId: String): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE matchId IN (:matchIds) ORDER BY squadIndex ASC")
    suspend fun getMatchPlayersForMatches(matchIds: List<String>): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players")
    suspend fun getAllMatchPlayers(): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE matchId = :matchId AND teamName = :teamName ORDER BY squadIndex ASC")
    suspend fun getPlayersForMatchAndTeam(matchId: String, teamName: String): List<MatchPlayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchPlayer(matchPlayer: MatchPlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchPlayers(matchPlayers: List<MatchPlayerEntity>)

    @Query("UPDATE match_players SET displayName = :newDisplayName WHERE matchId = :matchId AND displayName = :oldDisplayName")
    suspend fun renameMatchPlayer(matchId: String, oldDisplayName: String, newDisplayName: String)

    @Query("UPDATE match_players SET displayName = :newDisplayName, nameUpdatedAtMillis = :updatedAtMillis, lastUpdatedByUid = :actorUid WHERE id = :matchPlayerId")
    suspend fun renameMatchPlayerById(
        matchPlayerId: String,
        newDisplayName: String,
        updatedAtMillis: Long = System.currentTimeMillis(),
        actorUid: String? = null,
    )

    @Query("UPDATE match_players SET permanentPlayerId = :permanentPlayerId WHERE id = :matchPlayerId")
    suspend fun linkPermanentPlayer(matchPlayerId: String, permanentPlayerId: String)

    @Query("UPDATE match_players SET permanentPlayerId = :canonicalPlayerId WHERE permanentPlayerId = :oldPlayerId")
    suspend fun reassignPermanentPlayer(oldPlayerId: String, canonicalPlayerId: String)

    @Query("DELETE FROM match_players WHERE matchId = :matchId")
    suspend fun deletePlayersForMatch(matchId: String)
}

@Dao
interface PlayerClaimDao {
    @Query("SELECT * FROM player_claim_requests WHERE id = :claimId LIMIT 1")
    suspend fun getClaimById(claimId: String): PlayerClaimRequestEntity?

    @Query("SELECT * FROM player_claim_requests WHERE playerId = :playerId")
    suspend fun getClaimsForPlayer(playerId: String): List<PlayerClaimRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClaim(claim: PlayerClaimRequestEntity)

    @Query("UPDATE player_claim_requests SET status = :status WHERE id = :claimId")
    suspend fun updateClaimStatus(claimId: String, status: String)
}

@Dao
interface PlayerMergeDao {
    @Query("SELECT * FROM player_merge_requests WHERE id = :mergeId LIMIT 1")
    suspend fun getMergeById(mergeId: String): PlayerMergeRequestEntity?

    @Query("SELECT * FROM player_merge_requests WHERE status = 'PENDING'")
    suspend fun getPendingMergeRequests(): List<PlayerMergeRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMerge(merge: PlayerMergeRequestEntity)

    @Query("UPDATE player_merge_requests SET status = :status WHERE id = :mergeId")
    suspend fun updateMergeStatus(mergeId: String, status: String)
}

@Dao
interface PlayerAliasDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlias(alias: PlayerAliasEntity)

    @Query("SELECT * FROM player_aliases WHERE oldPublicPlayerId = :oldPublicId LIMIT 1")
    suspend fun getByOldPublicId(oldPublicId: String): PlayerAliasEntity?

    @Query("SELECT * FROM player_aliases WHERE canonicalPlayerId = :canonicalId")
    suspend fun getAliasesForCanonical(canonicalId: String): List<PlayerAliasEntity>
}

@Dao
interface PlayerEditAuditDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudit(audit: PlayerEditAuditEntity)

    @Query("SELECT * FROM player_edit_audits WHERE matchId = :matchId ORDER BY timestampMillis DESC")
    suspend fun getAuditsForMatch(matchId: String): List<PlayerEditAuditEntity>

    @Query("SELECT * FROM player_edit_audits WHERE permanentPlayerId = :playerId ORDER BY timestampMillis DESC")
    fun observeAuditsForPlayer(playerId: String): Flow<List<PlayerEditAuditEntity>>

    @Query("SELECT * FROM player_edit_audits ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecentAudits(limit: Int = 100): List<PlayerEditAuditEntity>
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE recipientUid = :recipientUid ORDER BY createdAtMillis DESC")
    fun observeNotificationsForRecipient(recipientUid: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE recipientUid = :recipientUid AND readAtMillis IS NULL")
    fun observeUnreadCount(recipientUid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications WHERE recipientUid = :recipientUid AND readAtMillis IS NULL")
    suspend fun getUnreadCount(recipientUid: String): Int

    @Query("SELECT * FROM notifications WHERE recipientUid = :recipientUid ORDER BY createdAtMillis DESC LIMIT :limit")
    suspend fun getNotificationsForRecipient(recipientUid: String, limit: Int = 200): List<NotificationEntity>

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NotificationEntity?

    @Query("SELECT * FROM notifications WHERE recipientUid = :recipientUid AND dedupKey = :dedupKey LIMIT 1")
    suspend fun getByDedupKey(recipientUid: String, dedupKey: String): NotificationEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(notification: NotificationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(notification: NotificationEntity)

    @Query("UPDATE notifications SET readAtMillis = :readAtMillis WHERE id = :id AND recipientUid = :recipientUid AND readAtMillis IS NULL")
    suspend fun markAsRead(id: String, recipientUid: String, readAtMillis: Long)

    @Query("UPDATE notifications SET readAtMillis = :readAtMillis WHERE recipientUid = :recipientUid AND readAtMillis IS NULL")
    suspend fun markAllAsRead(recipientUid: String, readAtMillis: Long)

    @Query("SELECT * FROM notifications WHERE recipientUid = :recipientUid AND syncedToCloud = 0 ORDER BY createdAtMillis ASC")
    suspend fun getUnsyncedForRecipient(recipientUid: String): List<NotificationEntity>

    @Query("UPDATE notifications SET syncedToCloud = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("UPDATE notifications SET readAtMillis = :readAtMillis, syncedToCloud = 1 WHERE recipientUid = :recipientUid AND dedupKey = :dedupKey AND readAtMillis IS NULL")
    suspend fun markReadFromCloud(recipientUid: String, dedupKey: String, readAtMillis: Long)
}

@Dao
interface TournamentPosterDao {
    @Query("SELECT * FROM tournament_posters WHERE tournamentId = :tournamentId ORDER BY createdAtMillis DESC")
    fun observePostersForTournament(tournamentId: String): Flow<List<TournamentPosterEntity>>

    @Query("SELECT * FROM tournament_posters WHERE tournamentId = :tournamentId ORDER BY createdAtMillis DESC")
    suspend fun getPostersForTournament(tournamentId: String): List<TournamentPosterEntity>

    @Query("SELECT * FROM tournament_posters WHERE id = :posterId LIMIT 1")
    suspend fun getPosterById(posterId: String): TournamentPosterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPoster(poster: TournamentPosterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosters(posters: List<TournamentPosterEntity>)

    @Query("DELETE FROM tournament_posters WHERE id = :posterId")
    suspend fun deletePoster(posterId: String)

    @Query("DELETE FROM tournament_posters WHERE tournamentId = :tournamentId")
    suspend fun deletePostersForTournament(tournamentId: String)
}

@Dao
interface OrganizerInvitationDao {
    @Query("SELECT * FROM organizer_invitations WHERE inviteeUid = :uid ORDER BY updatedAtMillis DESC")
    fun observeIncomingInvitations(uid: String): Flow<List<OrganizerInvitationEntity>>

    @Query("SELECT * FROM organizer_invitations WHERE tournamentId = :tournamentId ORDER BY updatedAtMillis DESC")
    fun observeTournamentInvitations(tournamentId: String): Flow<List<OrganizerInvitationEntity>>

    @Query("SELECT * FROM organizer_invitations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): OrganizerInvitationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(invitation: OrganizerInvitationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(invitations: List<OrganizerInvitationEntity>)

    @Query("DELETE FROM organizer_invitations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM organizer_invitations WHERE tournamentId = :tournamentId")
    suspend fun deleteByTournamentId(tournamentId: String)
}

