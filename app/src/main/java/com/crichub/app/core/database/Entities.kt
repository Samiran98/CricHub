package com.crichub.app.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LocalSyncState {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCING,
    SYNCED,
    FAILED,
}

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val title: String,
    val matchType: String,
    val ballType: String,
    val overs: Int,
    val playersPerTeam: Int,
    val venue: String,
    val scheduledTimeLabel: String,
    val bannerUrl: String?,
    val teamAName: String,
    val teamBName: String,
    val teamAId: String?,
    val teamBId: String?,
    val teamASquadJson: String,
    val teamBSquadJson: String,
    val tossWinner: String,
    val tossDecision: String,
    val battingFirstTeam: String,
    val tournamentId: String?,
    val fixtureId: String? = null,
    val status: String,
    val visibility: String,
    val rulesJson: String,
    val innings1Declared: Boolean = false,
    val innings2Declared: Boolean = false,
    val initialStrikerInnings1: String = "",
    val initialNonStrikerInnings1: String = "",
    val initialBowlerInnings1: String = "",
    val initialStrikerInnings2: String = "",
    val initialNonStrikerInnings2: String = "",
    val initialBowlerInnings2: String = "",
    val playerOfMatchOverride: String? = null,
    val initialStrikerInnings1MatchPlayerId: String? = null,
    val initialNonStrikerInnings1MatchPlayerId: String? = null,
    val initialBowlerInnings1MatchPlayerId: String? = null,
    val initialStrikerInnings2MatchPlayerId: String? = null,
    val initialNonStrikerInnings2MatchPlayerId: String? = null,
    val initialBowlerInnings2MatchPlayerId: String? = null,
    val playerOfMatchMatchPlayerId: String? = null,
    val playerOfMatchPermanentPlayerId: String? = null,
    val playingFormat: String = "NOT_SPECIFIED",
    val playingConditionsJson: String = "",
    val ownerUid: String? = null,
    val setupCompleted: Boolean = true,
    val physicalToss: Boolean = false,
    val activeScorerUid: String? = null,
    val activeScorerName: String? = null,
    val activeSessionId: String? = null,
    val activeDeviceLabel: String? = null,
    val lockAcquiredAtMillis: Long? = null,
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "deliveries",
    indices = [Index(value = ["matchId", "inningsNumber", "sequence"])],
)
data class DeliveryEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val inningsNumber: Int,
    val sequence: Int,
    val batterName: String,
    val nonStrikerName: String,
    val bowlerName: String,
    val runsOffBat: Int,
    val extraType: String,
    val extraRuns: Int,
    val wicketKind: String?,
    val dismissedBatterName: String?,
    val fielderName: String?,
    val manualStrikerAfter: String?,
    val manualNonStrikerAfter: String?,
    val manualBowlerAfter: String?,
    val commentaryOverride: String?,
    val undone: Boolean = false,
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val batterMatchPlayerId: String? = null,
    val nonStrikerMatchPlayerId: String? = null,
    val bowlerMatchPlayerId: String? = null,
    val dismissedMatchPlayerId: String? = null,
    val fielderMatchPlayerId: String? = null,
    val manualStrikerAfterMatchPlayerId: String? = null,
    val manualNonStrikerAfterMatchPlayerId: String? = null,
    val manualBowlerAfterMatchPlayerId: String? = null,
)

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortName: String,
    val city: String,
    val captainName: String,
    val logoUrl: String?,
    val playersJson: String,
    val ownerUid: String? = null,
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tournaments")
data class TournamentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val format: String,
    val ballType: String,
    val oversPerMatch: Int,
    val cityRegion: String,
    val venue: String,
    val startDateLabel: String,
    val entryFeeInr: Int,
    val prizePoolInr: Int,
    val bannerUrl: String?,
    val status: String,
    val visibility: String,
    val rulesSummary: String,
    val teamsJson: String,
    val fixturesJson: String,
    val expensesJson: String,
    val category: String = "VILLAGE",
    val endDateLabel: String = "",
    val extendedConfigJson: String = "",
    val isDraft: Boolean = false,
    val isSavedBookmark: Boolean = false,
    val playingFormat: String = "NOT_SPECIFIED",
    val ownerUid: String? = null,
    val creatorName: String = "",
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pending_sync_ops")
data class PendingSyncOpEntity(
    @PrimaryKey val id: String,
    val entityType: String, // MATCH, DELIVERY, TEAM, TOURNAMENT, PLAYER, MEMBERSHIP, MATCH_PLAYER
    val entityId: String,
    val parentId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null,
)

@Entity(
    tableName = "players",
    indices = [Index(value = ["publicPlayerId"], unique = true)],
)
data class PlayerProfileEntity(
    @PrimaryKey val id: String, // Internal UUID
    val publicPlayerId: String, // CH-8K29F4
    val fullName: String,
    val nickname: String? = null,
    val photoUrl: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val country: String? = "India",
    val playingRole: String = "ALL_ROUNDER", // BATTER, BOWLER, ALL_ROUNDER, WICKETKEEPER
    val battingStyle: String = "RIGHT_HAND", // RIGHT_HAND, LEFT_HAND
    val bowlingArm: String? = "RIGHT_ARM",
    val bowlingStyle: String? = "MEDIUM",
    val preferredFormat: String? = "TENNIS",
    val preferredBallType: String? = "TENNIS_HARD",
    val verifiedMobile: String? = null,
    val verifiedEmail: String? = null,
    val associatedUserUid: String? = null,
    val ownershipStatus: String = "UNCLAIMED", // TEMPORARY, UNCLAIMED, CLAIMED
    val createdByUid: String? = null,
    val dateOfBirth: String? = null,
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "team_memberships",
    indices = [
        Index(value = ["teamId", "playerId"], unique = true),
        Index(value = ["playerId"]),
    ],
)
data class TeamMembershipEntity(
    @PrimaryKey val id: String, // UUID
    val teamId: String,
    val playerId: String,
    val teamRole: String = "PLAYER", // CAPTAIN, VICE_CAPTAIN, PLAYER, WICKETKEEPER
    val status: String = "ACTIVE", // ACTIVE, INACTIVE
    val joinedDateMillis: Long = System.currentTimeMillis(),
    val leftDateMillis: Long? = null,
)

@Entity(
    tableName = "match_players",
    indices = [
        Index(value = ["matchId", "teamName", "displayName"]),
        Index(value = ["matchId", "teamName"]),
        Index(value = ["permanentPlayerId"]),
        Index(value = ["teamPlayerId"]),
    ],
)
data class MatchPlayerEntity(
    @PrimaryKey val id: String, // Match-player UUID
    val matchId: String,
    val teamId: String? = null,
    val teamName: String,
    val teamPlayerId: String? = null, // Links to TeamPlayerItem.id even when permanentPlayerId is null
    val permanentPlayerId: String? = null, // null for temporary players
    val displayName: String,
    val playingRole: String = "ALL_ROUNDER",
    val isCaptain: Boolean = false,
    val isWicketKeeper: Boolean = false,
    val squadIndex: Int = 0,
    val originType: String = "TEMPORARY", // REGISTERED, TEMPORARY, DEFAULT
    val nameUpdatedAtMillis: Long = 0L,
    val lastUpdatedByUid: String? = null,
)

@Entity(tableName = "player_claim_requests")
data class PlayerClaimRequestEntity(
    @PrimaryKey val id: String,
    val playerId: String,
    val requesterUserUid: String,
    val requesterContact: String,
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "player_merge_requests")
data class PlayerMergeRequestEntity(
    @PrimaryKey val id: String,
    val canonicalPlayerId: String,
    val duplicatePlayerId: String,
    val requesterUserUid: String,
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED, CONFLICT_REVIEW
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "player_aliases",
    indices = [
        Index(value = ["oldPublicPlayerId"], unique = true),
        Index(value = ["canonicalPlayerId"]),
    ],
)
data class PlayerAliasEntity(
    @PrimaryKey val id: String,
    val canonicalPlayerId: String,
    val oldPlayerId: String,
    val oldPublicPlayerId: String,
    val mergedByUid: String? = null,
    val mergedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "player_edit_audits",
    indices = [
        Index(value = ["matchId"]),
        Index(value = ["permanentPlayerId"]),
        Index(value = ["teamId"]),
    ],
)
data class PlayerEditAuditEntity(
    @PrimaryKey val id: String,
    val actionType: String, // RENAME, REPLACE, LINK
    val scopeType: String, // PERMANENT, TEAM_SLOT, MATCH_PARTICIPANT, TOURNAMENT_SLOT
    val targetEntityId: String,
    val matchId: String? = null,
    val teamId: String? = null,
    val tournamentId: String? = null,
    val permanentPlayerId: String? = null,
    val oldDisplayName: String,
    val newDisplayName: String,
    val actorUid: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val notes: String? = null,
)

@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["recipientUid", "dedupKey"], unique = true),
        Index(value = ["recipientUid", "createdAtMillis"]),
    ],
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val recipientUid: String,
    val category: String,
    val eventType: String,
    val titleKey: String,
    val titleArgsJson: String = "[]",
    val fallbackTitle: String,
    val bodyKey: String,
    val bodyArgsJson: String = "[]",
    val fallbackBody: String,
    val entityType: String,
    val entityId: String,
    val secondaryEntityId: String? = null,
    val destinationType: String,
    val destinationId: String,
    val destinationTab: String? = null,
    val priority: String = "NORMAL",
    val dedupKey: String,
    val requiresOrganizerAccess: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val readAtMillis: Long? = null,
    val syncedToCloud: Boolean = false,
)

@Entity(
    tableName = "tournament_posters",
    indices = [
        Index(value = ["tournamentId", "createdAtMillis"]),
    ],
)
data class TournamentPosterEntity(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val imageUrl: String,
    val localFilePath: String? = null,
    val cloudinaryPublicId: String? = null,
    val aiProvider: String,
    val aiModel: String,
    val designStyle: String,
    val language: String,
    val aspectRatio: String,
    val tournamentDataRevision: String,
    val verificationStatus: String,
    val verificationSummaryJson: String = "{}",
    val approved: Boolean = false,
    val customPromptNote: String = "",
    val createdBy: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncState: String = LocalSyncState.LOCAL_ONLY.name,
)

@Entity(
    tableName = "organizer_invitations",
    indices = [
        Index(value = ["tournamentId"]),
        Index(value = ["inviteeUid", "status"]),
    ],
)
data class OrganizerInvitationEntity(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val tournamentName: String,
    val ownerUid: String,
    val ownerName: String,
    val inviteeUid: String,
    val inviteeName: String,
    val inviteeCity: String = "",
    val role: String = "SCORER",
    val status: String = "PENDING",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

