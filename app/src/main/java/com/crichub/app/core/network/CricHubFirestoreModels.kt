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
    val region: String = "Kolkata, WB",
    val preferredLanguage: String = "en",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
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

