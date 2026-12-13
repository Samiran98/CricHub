package com.crichub.app.core.network

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val region: String = "",
    val preferredLanguage: String = "en",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestorePublicUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val displayNameLower: String = "",
    val photoUrl: String? = null,
    val locality: String? = null,
    val region: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreMatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val matchType: String = "QUICK",
    val ballType: String = "TENNIS_HARD",
    val overs: Long = 8L,
    val playersPerTeam: Long = 11L,
    val venue: String? = null,
    val bannerUrl: String? = null,
    val teamAName: String = "",
    val teamBName: String = "",
    val teamAId: String? = null,
    val teamBId: String? = null,
    val tournamentId: String? = null,
    val status: String = "LIVE",
    val visibility: String = "PRIVATE",
    val battingTeamName: String = "",
    val inningsSummary: String = "0/0 (0.0 ov)",
    val targetRuns: Long = 0L,
    val currentStriker: String = "",
    val currentNonStriker: String = "",
    val currentBowler: String = "",
    val recentBalls: List<String> = emptyList(),
    val resultText: String? = null,
    val playerOfMatch: String? = null,
    val rules: Map<String, Any> = emptyMap(),
    val playingFormat: String = "NOT_SPECIFIED",
    val playingConditionsJson: String? = null,
    val creatorName: String = "",
    val fixtureId: String? = null,
    val setupCompleted: Boolean = true,
    val physicalToss: Boolean = false,
    val activeScorerUid: String? = null,
    val activeScorerName: String? = null,
    val activeSessionId: String? = null,
    val activeDeviceLabel: String? = null,
    val matchPlayersJson: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreDelivery(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visibility: String = "PRIVATE",
    val inningsNumber: Long = 1L,
    val sequence: Long = 1L,
    val overNumber: Long = 0L,
    val ballInOver: Long = 1L,
    val batterName: String = "",
    val nonStrikerName: String = "",
    val bowlerName: String = "",
    val runsOffBat: Long = 0L,
    val extraType: String = "NONE",
    val extraRuns: Long = 0L,
    val legalDelivery: Boolean = true,
    val boundaryFour: Boolean = false,
    val boundarySix: Boolean = false,
    val wicketKind: String? = null,
    val dismissedBatter: String? = null,
    val fielderName: String? = null,
    val commentary: String = "",
    val undone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTournament(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val format: String = "LEAGUE",
    val ballType: String = "TENNIS_HARD",
    val oversPerMatch: Long = 8L,
    val cityRegion: String = "",
    val venue: String? = null,
    val startDateLabel: String = "",
    val endDateLabel: String = "",
    val category: String = "VILLAGE",
    val entryFeeInr: Long = 0L,
    val prizePoolInr: Long = 0L,
    val maxTeams: Long = 16L,
    val playersPerTeam: Long = 11L,
    val registrationOpen: Boolean = true,
    val fixturesPublished: Boolean = false,
    val bannerUrl: String? = null,
    val status: String = "REGISTRATION_OPEN",
    val visibility: String = "PUBLIC",
    val teamCount: Long = 0L,
    val teamNames: List<String> = emptyList(),
    val rulesSummary: String = "",
    val publicConfigJson: String? = null,
    val playingFormat: String = "NOT_SPECIFIED",
    val playingConditionsJson: String? = null,
    val creatorName: String = "",
    val coOrganizerUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreOrganizerInvitation(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentName: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val inviteeUid: String = "",
    val inviteeName: String = "",
    val inviteeCity: String? = null,
    val role: String = "SCORER",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreOrganizerAuditEntry(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val action: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val role: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTournamentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tournamentId: String = "",
    val teamName: String = "",
    val teamId: String? = null,
    val captainName: String = "",
    val captainMobile: String = "",
    val playerCount: Long = 11L,
    val note: String? = null,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTournamentLedger(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ledgerJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTeam(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val shortName: String = "",
    val city: String = "",
    val captainName: String = "",
    val logoUrl: String? = null,
    val playerCount: Long = 0L,
    val playerNames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val eventType: String = "",
    val titleKey: String = "",
    val titleArgsJson: String = "[]",
    val fallbackTitle: String = "",
    val bodyKey: String = "",
    val bodyArgsJson: String = "[]",
    val fallbackBody: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val secondaryEntityId: String? = null,
    val destinationType: String = "",
    val destinationId: String = "",
    val destinationTab: String? = null,
    val priority: String = "NORMAL",
    val dedupKey: String = "",
    val requiresOrganizerAccess: Boolean = false,
    val createdAtMillis: Long = 0L,
    val readAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreNotificationSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nearbyTournamentsEnabled: Boolean = true,
    val nearbyDistanceKm: Long = 25L,
    val preferredFormat: String? = null,
    val preferredBallType: String? = null,
    val matchRemindersEnabled: Boolean = true,
    val liveMatchAndResultEnabled: Boolean = true,
    val teamActivityEnabled: Boolean = true,
    val tournamentManagementEnabled: Boolean = true,
    val personalAchievementsEnabled: Boolean = true,
    val systemUpdatesEnabled: Boolean = true,
    val pushNearbyTournaments: Boolean = true,
    val pushMatchReminders: Boolean = true,
    val pushLiveMatchAndResults: Boolean = true,
    val pushTeamActivity: Boolean = true,
    val pushTournamentManagement: Boolean = true,
    val pushPersonalAchievements: Boolean = true,
    val pushSystemUpdates: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreFcmToken(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val platform: String = "android",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTournamentPoster(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tournamentId: String = "",
    val imageUrl: String = "",
    val cloudinaryPublicId: String? = null,
    val aiProvider: String = "FIREBASE_AI_LOGIC",
    val aiModel: String = "gemini-nano-banana-2.1",
    val designStyle: String = "SURPRISE_ME",
    val language: String = "bn_en",
    val aspectRatio: String = "PORTRAIT_3_4",
    val tournamentDataRevision: String = "",
    val verificationStatus: String = "PENDING",
    val verificationSummaryJson: String? = null,
    val approved: Boolean = false,
    val customPromptNote: String? = null,
    val createdBy: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreTournamentPosterQuota(
    @DocumentId val id: String = "",
    val userId: String = "",
    val generationsUsed: Long = 0L,
    val regenerationsUsed: Long = 0L,
    val freeGenerationLimit: Long = 1L,
    val freeRegenerationLimit: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreDailyPosterQuota(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayKey: String = "",
    val generationsCount: Long = 0L,
    val dailyGlobalCap: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)


