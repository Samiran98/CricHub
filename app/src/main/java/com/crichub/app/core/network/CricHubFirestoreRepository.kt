package com.crichub.app.core.network

import android.content.Context
import android.util.Log
import com.crichub.app.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class PublicTournamentsFeedState(
    val items: List<FirestoreTournament> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasMore: Boolean = false,
)

class CricHubFirestoreRepository(
    private val primaryDb: FirebaseFirestore,
    private val fallbackDb: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private var useFallback = false

    private val db: FirebaseFirestore
        get() = if (useFallback) fallbackDb else primaryDb

    constructor(context: Context) : this(
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            if (dbId.isNotBlank() && dbId != "(default)") {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (_: Exception) {
            FirebaseFirestore.getInstance()
        },
        FirebaseFirestore.getInstance()
    )

    private fun isDatabaseNotFoundError(e: Throwable): Boolean {
        val causes = generateSequence(e) { it.cause }
        return causes.any { cause ->
            val m = cause.message ?: ""
            m.contains("NOT_FOUND", ignoreCase = true) ||
            m.contains("database", ignoreCase = true) ||
            m.contains("not found", ignoreCase = true) ||
            (cause is FirebaseFirestoreException && (cause.code == FirebaseFirestoreException.Code.NOT_FOUND || cause.code == FirebaseFirestoreException.Code.INVALID_ARGUMENT))
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun upsertUserProfile(
        displayName: String,
        region: String,
        preferredLanguage: String,
        photoUrl: String?,
        latitude: Double? = null,
        longitude: Double? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val currentDb = db
            val ref = currentDb.collection("users").document(uid)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "Primary database failed on upsertUserProfile get, switching to default database", e)
                    useFallback = true
                    fallbackDb.collection("users").document(uid).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeRef = activeDb.collection("users").document(uid)

            val safeName = displayName.trim().take(60).ifBlank { "CricHub Player" }
            val safeRegion = region.trim().take(60)
            val safeLang = if (preferredLanguage in setOf("en", "bn", "hi")) preferredLanguage else "en"
            val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() }

            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "region" to safeRegion,
                    "preferredLanguage" to safeLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                safePhoto?.let { payload["photoUrl"] = it }
                if (latitude != null && longitude != null) {
                    payload["latitude"] = latitude
                    payload["longitude"] = longitude
                    payload["locationUpdatedAt"] = FieldValue.serverTimestamp()
                }
                activeRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "region" to safeRegion,
                    "preferredLanguage" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                safePhoto?.let { updateMap["photoUrl"] = it }
                if (latitude != null && longitude != null) {
                    updateMap["latitude"] = latitude
                    updateMap["longitude"] = longitude
                    updateMap["locationUpdatedAt"] = FieldValue.serverTimestamp()
                }
                activeRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMatch(
        matchId: String,
        title: String,
        matchType: String,
        ballType: String,
        overs: Int,
        playersPerTeam: Int,
        venue: String?,
        bannerUrl: String?,
        teamAName: String,
        teamBName: String,
        teamAId: String?,
        teamBId: String?,
        tournamentId: String?,
        status: String,
        visibility: String,
        battingTeamName: String,
        inningsSummary: String,
        targetRuns: Int,
        currentStriker: String,
        currentNonStriker: String,
        currentBowler: String,
        recentBalls: List<String>,
        resultText: String?,
        playerOfMatch: String?,
        rulesMap: Map<String, Any>,
        playingFormat: String = "NOT_SPECIFIED",
        playingConditionsJson: String? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "matches/$matchId"
        return try {
            val currentDb = db
            val ref = currentDb.collection("matches").document(matchId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "Primary database failed on upsertMatch get, switching to default database", e)
                    useFallback = true
                    fallbackDb.collection("matches").document(matchId).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeRef = activeDb.collection("matches").document(matchId)
            val safeBalls = recentBalls.takeLast(12)
            val safePlayingFormat = playingFormat.take(40).ifBlank { "NOT_SPECIFIED" }
            val safeConditions = playingConditionsJson?.take(4000)?.takeIf { it.isNotBlank() }

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(100).ifBlank { "$teamAName vs $teamBName" },
                    "matchType" to matchType,
                    "ballType" to ballType,
                    "overs" to overs.coerceIn(1, 100),
                    "playersPerTeam" to playersPerTeam.coerceIn(2, 15),
                    "venue" to venue?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                    "bannerUrl" to bannerUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                    "teamAName" to teamAName.trim().take(60).ifBlank { "Team A" },
                    "teamBName" to teamBName.trim().take(60).ifBlank { "Team B" },
                    "teamAId" to teamAId?.take(128)?.takeIf { it.isNotBlank() },
                    "teamBId" to teamBId?.take(128)?.takeIf { it.isNotBlank() },
                    "tournamentId" to tournamentId?.take(128)?.takeIf { it.isNotBlank() },
                    "status" to status,
                    "visibility" to visibility,
                    "battingTeamName" to battingTeamName.trim().take(60),
                    "inningsSummary" to inningsSummary.take(250),
                    "targetRuns" to targetRuns.coerceIn(0, 2000),
                    "currentStriker" to currentStriker.take(60),
                    "currentNonStriker" to currentNonStriker.take(60),
                    "currentBowler" to currentBowler.take(60),
                    "recentBalls" to safeBalls,
                    "resultText" to resultText?.take(200)?.takeIf { it.isNotBlank() },
                    "playerOfMatch" to playerOfMatch?.take(80)?.takeIf { it.isNotBlank() },
                    "rules" to rulesMap,
                    "playingFormat" to safePlayingFormat,
                    "playingConditionsJson" to safeConditions,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                activeRef.set(payload).await()
            } else {
                val remoteStatus = snap.getString("status") ?: "LIVE"
                if (remoteStatus == "COMPLETED" || remoteStatus == "ABANDONED") {
                    val update = buildMap<String, Any> {
                        playerOfMatch?.take(80)?.takeIf { it.isNotBlank() }?.let { put("playerOfMatch", it) }
                        put("currentStriker", currentStriker.take(60))
                        put("currentNonStriker", currentNonStriker.take(60))
                        put("currentBowler", currentBowler.take(60))
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    activeRef.update(update).await()
                } else {
                    val update = mapOf(
                        "title" to title.trim().take(100).ifBlank { "$teamAName vs $teamBName" },
                        "venue" to venue?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                        "bannerUrl" to bannerUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                        "status" to status,
                        "visibility" to visibility,
                        "battingTeamName" to battingTeamName.trim().take(60),
                        "inningsSummary" to inningsSummary.take(250),
                        "targetRuns" to targetRuns.coerceIn(0, 2000),
                        "currentStriker" to currentStriker.take(60),
                        "currentNonStriker" to currentNonStriker.take(60),
                        "currentBowler" to currentBowler.take(60),
                        "recentBalls" to safeBalls,
                        "resultText" to resultText?.take(200)?.takeIf { it.isNotBlank() },
                        "playerOfMatch" to playerOfMatch?.take(80)?.takeIf { it.isNotBlank() },
                        "rules" to rulesMap,
                        "playingFormat" to safePlayingFormat,
                        "playingConditionsJson" to safeConditions,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    activeRef.update(update).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDelivery(
        matchId: String,
        deliveryId: String,
        visibility: String,
        inningsNumber: Int,
        sequence: Int,
        overNumber: Int,
        ballInOver: Int,
        batterName: String,
        nonStrikerName: String,
        bowlerName: String,
        runsOffBat: Int,
        extraType: String,
        extraRuns: Int,
        legalDelivery: Boolean,
        boundaryFour: Boolean,
        boundarySix: Boolean,
        wicketKind: String?,
        dismissedBatter: String?,
        fielderName: String?,
        commentary: String,
        undone: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "matches/$matchId/deliveries/$deliveryId"
        return try {
            val currentDb = db
            val ref = currentDb.collection("matches").document(matchId).collection("deliveries").document(deliveryId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "Primary database failed on upsertDelivery get, switching to default database", e)
                    useFallback = true
                    fallbackDb.collection("matches").document(matchId).collection("deliveries").document(deliveryId).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeRef = activeDb.collection("matches").document(matchId).collection("deliveries").document(deliveryId)

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "visibility" to visibility,
                    "inningsNumber" to inningsNumber.coerceIn(1, 2),
                    "sequence" to sequence.coerceIn(1, 2000),
                    "overNumber" to overNumber.coerceIn(0, 200),
                    "ballInOver" to ballInOver.coerceIn(0, 30),
                    "batterName" to batterName.take(60).ifBlank { "Batter" },
                    "nonStrikerName" to nonStrikerName.take(60).ifBlank { "Non-Striker" },
                    "bowlerName" to bowlerName.take(60).ifBlank { "Bowler" },
                    "runsOffBat" to runsOffBat.coerceIn(0, 10),
                    "extraType" to extraType,
                    "extraRuns" to extraRuns.coerceIn(0, 20),
                    "legalDelivery" to legalDelivery,
                    "boundaryFour" to boundaryFour,
                    "boundarySix" to boundarySix,
                    "wicketKind" to wicketKind?.takeIf { it.isNotBlank() },
                    "dismissedBatter" to dismissedBatter?.take(60)?.takeIf { it.isNotBlank() },
                    "fielderName" to fielderName?.take(60)?.takeIf { it.isNotBlank() },
                    "commentary" to commentary.take(300),
                    "undone" to undone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                activeRef.set(payload).await()
            } else {
                val updateMap = buildMap<String, Any> {
                    put("batterName", batterName.take(60).ifBlank { "Batter" })
                    put("nonStrikerName", nonStrikerName.take(60).ifBlank { "Non-Striker" })
                    put("bowlerName", bowlerName.take(60).ifBlank { "Bowler" })
                    dismissedBatter?.take(60)?.takeIf { it.isNotBlank() }?.let { put("dismissedBatter", it) }
                    fielderName?.take(60)?.takeIf { it.isNotBlank() }?.let { put("fielderName", it) }
                    put("undone", undone)
                    put("visibility", visibility)
                    put("commentary", commentary.take(300))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                activeRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTournament(
        tournamentId: String,
        name: String,
        format: String,
        ballType: String,
        oversPerMatch: Int,
        cityRegion: String,
        venue: String?,
        startDateLabel: String,
        endDateLabel: String = "",
        category: String = "VILLAGE",
        entryFeeInr: Int,
        prizePoolInr: Int,
        maxTeams: Int = 16,
        playersPerTeam: Int = 11,
        registrationOpen: Boolean = true,
        fixturesPublished: Boolean = false,
        bannerUrl: String?,
        status: String,
        visibility: String,
        teamNames: List<String>,
        rulesSummary: String,
        publicConfigJson: String? = null,
        playingFormat: String = "NOT_SPECIFIED",
        playingConditionsJson: String? = null,
        creatorName: String = "",
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "tournaments/$tournamentId"
        return try {
            val currentDb = db
            val ref = currentDb.collection("tournaments").document(tournamentId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "Primary database failed on upsertTournament get, switching to default database", e)
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tournamentId).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeRef = activeDb.collection("tournaments").document(tournamentId)
            val safeTeams = teamNames.take(128).map { it.take(60) }
            val safeVisibility = if (status == "DRAFT") "PRIVATE" else visibility
            val safePublicJson = publicConfigJson?.takeIf { it.isNotBlank() && it.length <= 40000 }
            val safePlayingFormat = playingFormat.take(40).ifBlank { "NOT_SPECIFIED" }
            val safeConditions = playingConditionsJson?.take(4000)?.takeIf { it.isNotBlank() }
            val safeCreatorName = creatorName.trim().take(80).takeIf { it.isNotBlank() }

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(80).ifBlank { "Local Cup" },
                    "format" to format,
                    "ballType" to ballType,
                    "oversPerMatch" to oversPerMatch.coerceIn(1, 50),
                    "cityRegion" to cityRegion.trim().take(80).ifBlank { "India" },
                    "venue" to venue?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                    "startDateLabel" to startDateLabel.trim().take(40).ifBlank { "Upcoming" },
                    "endDateLabel" to endDateLabel.trim().take(40).takeIf { it.isNotBlank() },
                    "category" to category,
                    "entryFeeInr" to entryFeeInr.coerceIn(0, 1000000),
                    "prizePoolInr" to prizePoolInr.coerceIn(0, 10000000),
                    "maxTeams" to maxTeams.coerceIn(2, 128),
                    "playersPerTeam" to playersPerTeam.coerceIn(2, 15),
                    "registrationOpen" to registrationOpen,
                    "fixturesPublished" to fixturesPublished,
                    "bannerUrl" to bannerUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                    "status" to status,
                    "visibility" to safeVisibility,
                    "teamCount" to safeTeams.size,
                    "teamNames" to safeTeams,
                    "rulesSummary" to rulesSummary.take(500),
                    "publicConfigJson" to safePublicJson,
                    "playingFormat" to safePlayingFormat,
                    "playingConditionsJson" to safeConditions,
                    "creatorName" to safeCreatorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                activeRef.set(payload).await()
            } else {
                val existingStatus = snap.getString("status") ?: "REGISTRATION_OPEN"
                val sanitizedBanner = bannerUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() }
                if (existingStatus == "COMPLETED") {
                    val update = mapOf(
                        "status" to status,
                        "bannerUrl" to (sanitizedBanner ?: FieldValue.delete()),
                        "publicConfigJson" to safePublicJson,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    activeRef.update(update).await()
                } else {
                    val update = mapOf(
                        "name" to name.trim().take(80).ifBlank { "Local Cup" },
                        "format" to format,
                        "ballType" to ballType,
                        "oversPerMatch" to oversPerMatch.coerceIn(1, 50),
                        "cityRegion" to cityRegion.trim().take(80).ifBlank { "India" },
                        "venue" to venue?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                        "startDateLabel" to startDateLabel.trim().take(40).ifBlank { "Upcoming" },
                        "endDateLabel" to endDateLabel.trim().take(40).takeIf { it.isNotBlank() },
                        "category" to category,
                        "entryFeeInr" to entryFeeInr.coerceIn(0, 1000000),
                        "prizePoolInr" to prizePoolInr.coerceIn(0, 10000000),
                        "maxTeams" to maxTeams.coerceIn(2, 128),
                        "playersPerTeam" to playersPerTeam.coerceIn(2, 15),
                        "registrationOpen" to registrationOpen,
                        "fixturesPublished" to fixturesPublished,
                        "bannerUrl" to (sanitizedBanner ?: FieldValue.delete()),
                        "status" to status,
                        "visibility" to safeVisibility,
                        "teamCount" to safeTeams.size,
                        "teamNames" to safeTeams,
                        "rulesSummary" to rulesSummary.take(500),
                        "publicConfigJson" to safePublicJson,
                        "playingFormat" to safePlayingFormat,
                        "playingConditionsJson" to safeConditions,
                        "creatorName" to safeCreatorName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    activeRef.update(update).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTournamentOrganizerLedger(
        tournamentId: String,
        ledgerJson: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "tournaments/$tournamentId/organizerPrivate/ledger"
        return try {
            val activeRef = db.collection("tournaments").document(tournamentId)
                .collection("organizerPrivate").document("ledger")
            val snap = activeRef.get().await()
            val safeJson = ledgerJson.take(180000)
            if (!snap.exists()) {
                activeRef.set(
                    mapOf(
                        "userId" to uid,
                        "ledgerJson" to safeJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                activeRef.update(
                    mapOf(
                        "ledgerJson" to safeJson,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTournamentParticipationRequest(
        tournamentId: String,
        requestId: String,
        teamName: String,
        teamId: String?,
        captainName: String,
        captainMobile: String,
        playerCount: Int,
        note: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in with Google to request participation."))
        val path = "tournaments/$tournamentId/requests/$requestId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "tournamentId" to tournamentId,
                "teamName" to teamName.trim().take(60),
                "teamId" to teamId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
                "captainName" to captainName.trim().take(60),
                "captainMobile" to captainMobile.trim().take(24),
                "playerCount" to playerCount.coerceIn(2, 25),
                "note" to note.trim().take(300).takeIf { it.isNotBlank() },
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            val currentDb = db
            val ref = currentDb.collection("tournaments").document(tournamentId)
                .collection("requests").document(requestId)
            try {
                ref.set(payload).await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tournamentId)
                        .collection("requests").document(requestId)
                        .set(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentRequestStatus(
        tournamentId: String,
        requestId: String,
        status: String,
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "tournaments/$tournamentId/requests/$requestId"
        return try {
            val payload = mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val currentDb = db
            val ref = currentDb.collection("tournaments").document(tournamentId)
                .collection("requests").document(requestId)
            try {
                ref.update(payload).await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tournamentId)
                        .collection("requests").document(requestId)
                        .update(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTeam(
        teamId: String,
        name: String,
        shortName: String,
        city: String,
        captainName: String,
        logoUrl: String?,
        playerNames: List<String>,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "teams/$teamId"
        return try {
            val currentDb = db
            val ref = currentDb.collection("teams").document(teamId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "Primary database failed on upsertTeam get, switching to default database", e)
                    useFallback = true
                    fallbackDb.collection("teams").document(teamId).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeRef = activeDb.collection("teams").document(teamId)
            val safePlayers = playerNames.take(30).map { it.take(60) }

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(60).ifBlank { "Local XI" },
                    "shortName" to shortName.trim().take(8).ifBlank { "XI" },
                    "city" to city.trim().take(60),
                    "captainName" to captainName.trim().take(60),
                    "logoUrl" to logoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                    "playerCount" to safePlayers.size,
                    "playerNames" to safePlayers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                activeRef.set(payload).await()
            } else {
                val update = mapOf(
                    "name" to name.trim().take(60).ifBlank { "Local XI" },
                    "shortName" to shortName.trim().take(8).ifBlank { "XI" },
                    "city" to city.trim().take(60),
                    "captainName" to captainName.trim().take(60),
                    "logoUrl" to logoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                    "playerCount" to safePlayers.size,
                    "playerNames" to safePlayers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                activeRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublicMatches(): Flow<List<FirestoreMatch>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("matches")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observePublicMatches hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("matches")
                                .whereEqualTo("visibility", "PUBLIC")
                                .limit(25)
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                                }
                                .catch { emit(emptyList()) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "matches")
                        emit(emptyList())
                    }
                }
        )
    }

    fun observePublicTournaments(): Flow<List<FirestoreTournament>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("tournaments")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observePublicTournaments hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("tournaments")
                                .whereEqualTo("visibility", "PUBLIC")
                                .limit(25)
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                                }
                                .catch { emit(emptyList()) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "tournaments")
                        emit(emptyList())
                    }
                }
        )
    }

    fun observePublicTournamentsFeed(limit: Int = 20): Flow<PublicTournamentsFeedState> = flow {
        if (auth.currentUser == null) {
            emit(PublicTournamentsFeedState(items = emptyList(), isLoading = false, errorMessage = null, hasMore = false))
            return@flow
        }
        emit(PublicTournamentsFeedState(isLoading = true))
        val safeLimit = limit.coerceIn(5, 100).toLong()
        val activeDb = db
        emitAll(
            activeDb.collection("tournaments")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(safeLimit)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    PublicTournamentsFeedState(
                        items = list,
                        isLoading = false,
                        errorMessage = null,
                        hasMore = list.size >= safeLimit.toInt(),
                    )
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observePublicTournamentsFeed hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("tournaments")
                                .whereEqualTo("visibility", "PUBLIC")
                                .limit(safeLimit)
                                .snapshots()
                                .map { snap ->
                                    val list = snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                                    PublicTournamentsFeedState(
                                        items = list,
                                        isLoading = false,
                                        errorMessage = null,
                                        hasMore = list.size >= safeLimit.toInt(),
                                    )
                                }
                                .catch { fallbackErr ->
                                    emit(
                                        PublicTournamentsFeedState(
                                            items = emptyList(),
                                            isLoading = false,
                                            errorMessage = fallbackErr.localizedMessage ?: "Unable to load public tournaments.",
                                            hasMore = false,
                                        )
                                    )
                                }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "tournaments")
                        emit(
                            PublicTournamentsFeedState(
                                items = emptyList(),
                                isLoading = false,
                                errorMessage = (fsErr ?: error).localizedMessage ?: "Unable to load public tournaments.",
                                hasMore = false,
                            )
                        )
                    }
                }
        )
    }.distinctUntilChanged()

    suspend fun fetchPublicTournamentsPage(limit: Int = 20): Result<List<FirestoreTournament>> {
        if (auth.currentUser == null) return Result.success(emptyList())
        val safeLimit = limit.coerceIn(5, 100).toLong()
        return try {
            val snap = db.collection("tournaments")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(safeLimit)
                .get()
                .await()
            val list = snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(list)
        } catch (error: Exception) {
            if (!useFallback && isDatabaseNotFoundError(error)) {
                useFallback = true
                return try {
                    val snap = fallbackDb.collection("tournaments")
                        .whereEqualTo("visibility", "PUBLIC")
                        .limit(safeLimit)
                        .get()
                        .await()
                    val list = snap.toObjects(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    Result.success(list)
                } catch (fallbackErr: Exception) {
                    Result.failure(fallbackErr)
                }
            }
            if (error is CancellationException) throw error
            Result.failure(error)
        }
    }

    fun observeMyMatches(uid: String): Flow<List<FirestoreMatch>> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid == null || activeUid != uid) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("matches")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { it.toObjects(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observeMyMatches hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("matches")
                                .whereEqualTo("userId", uid)
                                .snapshots()
                                .map { it.toObjects(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                                .catch { emit(emptyList()) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == uid) {
                            handleFirestoreError(fsErr ?: error, OperationType.LIST, "matches")
                        }
                        emit(emptyList())
                    }
                }
        )
    }

    fun observeRemoteTournament(tournamentId: String): Flow<FirestoreTournament?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("tournaments")
                .document(tournamentId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("tournaments")
                                .document(tournamentId)
                                .snapshots()
                                .map { snap ->
                                    if (!snap.exists()) null
                                    else snap.toObject(FirestoreTournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                }
                                .catch { emit(null) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "tournaments/$tournamentId")
                        emit(null)
                    }
                }
        )
    }

    fun observeTournamentRequests(tournamentId: String): Flow<List<FirestoreTournamentRequest>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("tournaments")
                .document(tournamentId)
                .collection("requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreTournamentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observeTournamentRequests hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("tournaments")
                                .document(tournamentId)
                                .collection("requests")
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(FirestoreTournamentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                                }
                                .catch { inner ->
                                    val fsErr = generateSequence(inner) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                                    if (fsErr == null && inner is CancellationException) throw inner
                                    emit(emptyList())
                                }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
                }
        )
    }

    fun observeRemoteMatch(matchId: String): Flow<FirestoreMatch?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("matches")
                .document(matchId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observeRemoteMatch hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("matches")
                                .document(matchId)
                                .snapshots()
                                .map { snap ->
                                    if (!snap.exists()) null
                                    else snap.toObject(FirestoreMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                }
                                .catch { emit(null) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "matches/$matchId")
                        emit(null)
                    }
                }
        )
    }

    fun observeRemoteDeliveries(matchId: String): Flow<List<FirestoreDelivery>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("matches")
                .document(matchId)
                .collection("deliveries")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreDelivery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sequence }
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        Log.w("CricHubFirestore", "observeRemoteDeliveries hit db not found, switching to fallback", error)
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("matches")
                                .document(matchId)
                                .collection("deliveries")
                                .whereEqualTo("visibility", "PUBLIC")
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(FirestoreDelivery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedBy { it.sequence }
                                }
                                .catch { emit(emptyList()) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "matches/$matchId/deliveries")
                        emit(emptyList())
                    }
                }
        )
    }

    suspend fun upsertPlayerProfile(
        playerId: String,
        publicPlayerId: String,
        fullName: String,
        nickname: String?,
        photoUrl: String?,
        city: String?,
        district: String?,
        state: String?,
        country: String?,
        playingRole: String,
        battingStyle: String,
        bowlingArm: String?,
        bowlingStyle: String?,
        preferredFormat: String?,
        preferredBallType: String?,
        ownershipStatus: String,
        associatedUserUid: String?,
        verifiedMobile: String?,
        verifiedEmail: String?,
        dateOfBirth: String?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "players/$playerId"
        return try {
            val activeRef = db.collection("players").document(playerId)
            val snap = try {
                activeRef.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("players").document(playerId).get().await()
                } else {
                    throw e
                }
            }
            val targetRef = db.collection("players").document(playerId)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "publicPlayerId" to publicPlayerId,
                "fullName" to fullName.trim().take(80).ifBlank { "CricHub Player" },
                "playingRole" to playingRole,
                "battingStyle" to battingStyle,
                "ownershipStatus" to ownershipStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            nickname?.takeIf { it.isNotBlank() }?.let { payload["nickname"] = it.take(40) }
            photoUrl?.takeIf { it.isNotBlank() }?.let { payload["photoUrl"] = it.take(500) }
            city?.takeIf { it.isNotBlank() }?.let { payload["city"] = it.take(60) }
            district?.takeIf { it.isNotBlank() }?.let { payload["district"] = it.take(60) }
            state?.takeIf { it.isNotBlank() }?.let { payload["state"] = it.take(60) }
            country?.takeIf { it.isNotBlank() }?.let { payload["country"] = it.take(60) }
            bowlingArm?.takeIf { it.isNotBlank() }?.let { payload["bowlingArm"] = it.take(40) }
            bowlingStyle?.takeIf { it.isNotBlank() }?.let { payload["bowlingStyle"] = it.take(40) }
            preferredFormat?.takeIf { it.isNotBlank() }?.let { payload["preferredFormat"] = it.take(40) }
            preferredBallType?.takeIf { it.isNotBlank() }?.let { payload["preferredBallType"] = it.take(40) }
            associatedUserUid?.takeIf { it.isNotBlank() }?.let { payload["associatedUserUid"] = it }
            verifiedMobile?.takeIf { it.isNotBlank() }?.let { payload["verifiedMobile"] = it.take(30) }
            verifiedEmail?.takeIf { it.isNotBlank() }?.let { payload["verifiedEmail"] = it.take(100) }
            dateOfBirth?.takeIf { it.isNotBlank() }?.let { payload["dateOfBirth"] = it.take(20) }

            if (!snap.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                targetRef.set(payload).await()
            } else {
                targetRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTeamMembership(
        membershipId: String,
        teamId: String,
        playerId: String,
        teamRole: String,
        status: String,
        joinedDateMillis: Long,
        leftDateMillis: Long?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "teamMemberships/$membershipId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "teamId" to teamId,
                "playerId" to playerId,
                "teamRole" to teamRole,
                "status" to status,
                "joinedDateMillis" to joinedDateMillis,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (leftDateMillis != null) {
                payload["leftDateMillis"] = leftDateMillis
            }
            db.collection("teamMemberships").document(membershipId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun searchUsersAndProfiles(query: String): List<com.crichub.app.domain.scoring.UserSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        return try {
            val snap = db.collection("players")
                .limit(20)
                .get()
                .await()

            val list = mutableListOf<com.crichub.app.domain.scoring.UserSearchResult>()
            for (doc in snap.documents) {
                val uid = doc.getString("userId") ?: doc.getString("associatedUserUid") ?: doc.id
                val name = doc.getString("fullName") ?: doc.getString("name") ?: "CricHub User"
                val photo = doc.getString("photoUrl") ?: doc.getString("profileImageUrl")
                val city = doc.getString("city") ?: ""
                if (name.contains(clean, ignoreCase = true) || uid.contains(clean, ignoreCase = true)) {
                    list.add(
                        com.crichub.app.domain.scoring.UserSearchResult(
                            userUid = uid,
                            fullName = name,
                            profileImageUrl = photo,
                            city = city,
                        )
                    )
                }
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun submitClaimRequest(
        claimId: String,
        playerId: String,
        requesterUserUid: String,
        requesterContact: String,
        status: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "playerClaimRequests/$claimId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "playerId" to playerId,
                "requesterUserUid" to requesterUserUid,
                "requesterContact" to requesterContact.take(100),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("playerClaimRequests").document(claimId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMergeRequest(
        mergeId: String,
        canonicalPlayerId: String,
        duplicatePlayerId: String,
        requesterUserUid: String,
        status: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "playerMergeRequests/$mergeId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "canonicalPlayerId" to canonicalPlayerId,
                "duplicatePlayerId" to duplicatePlayerId,
                "requesterUserUid" to requesterUserUid,
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("playerMergeRequests").document(mergeId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTournamentCascade(tournamentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "tournaments/$tournamentId"
        return try {
            val tournamentRef = db.collection("tournaments").document(tournamentId)
            val tournamentSnap = try {
                tournamentRef.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "deleteTournamentCascade hit db not found, switching to fallback", e)
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tournamentId).get().await()
                } else {
                    throw e
                }
            }
            val activeDb = db
            val activeTournamentRef = activeDb.collection("tournaments").document(tournamentId)

            if (tournamentSnap.exists()) {
                val ownerUid = tournamentSnap.getString("userId")
                if (ownerUid != null && ownerUid != uid) {
                    return Result.failure(IllegalStateException("Only the tournament creator can delete this tournament."))
                }

                // 1. Delete requests subcollection while parent tournament doc still exists for rules evaluation
                val requestsSnap = activeTournamentRef.collection("requests").get().await()
                for (reqDoc in requestsSnap.documents) {
                    reqDoc.reference.delete().await()
                }

                // 2. Delete private organizer ledger, poster quota & posters while parent tournament doc still exists
                runCatching {
                    activeTournamentRef.collection("organizerPrivate").document("ledger").delete().await()
                }
                runCatching {
                    activeTournamentRef.collection("organizerPrivate").document("posterQuota").delete().await()
                }
                runCatching {
                    val postersSnap = activeTournamentRef.collection("posters").get().await()
                    for (posterDoc in postersSnap.documents) {
                        posterDoc.reference.delete().await()
                    }
                }
            }

            // 3. Delete owned matches linked to this tournament and their deliveries
            val ownedMatchesSnap = activeDb.collection("matches")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (matchDoc in ownedMatchesSnap.documents) {
                if (matchDoc.getString("tournamentId") == tournamentId) {
                    val deliveriesSnap = matchDoc.reference
                        .collection("deliveries")
                        .whereEqualTo("userId", uid)
                        .get()
                        .await()
                    for (deliveryDoc in deliveriesSnap.documents) {
                        deliveryDoc.reference.delete().await()
                    }
                    matchDoc.reference.delete().await()
                }
            }

            // 4. Delete the tournament document itself last
            if (tournamentSnap.exists()) {
                activeTournamentRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMatchCascade(matchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "matches/$matchId"
        return try {
            val matchRef = db.collection("matches").document(matchId)
            val matchSnap = try {
                matchRef.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    Log.w("CricHubFirestore", "deleteMatchCascade hit db not found, switching to fallback", e)
                    useFallback = true
                    fallbackDb.collection("matches").document(matchId).get().await()
                } else {
                    throw e
                }
            }
            val activeRef = db.collection("matches").document(matchId)
            if (matchSnap.exists()) {
                val ownerUid = matchSnap.getString("userId")
                if (ownerUid != null && ownerUid != uid) {
                    return Result.failure(IllegalStateException("Only the match creator can delete this match."))
                }
                val deliveriesSnap = activeRef.collection("deliveries")
                    .whereEqualTo("userId", uid)
                    .get()
                    .await()
                for (deliveryDoc in deliveriesSnap.documents) {
                    deliveryDoc.reference.delete().await()
                }
                activeRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserNotification(
        notificationId: String,
        category: String,
        eventType: String,
        titleKey: String,
        titleArgsJson: String,
        fallbackTitle: String,
        bodyKey: String,
        bodyArgsJson: String,
        fallbackBody: String,
        entityType: String,
        entityId: String,
        secondaryEntityId: String?,
        destinationType: String,
        destinationId: String,
        destinationTab: String?,
        priority: String,
        dedupKey: String,
        requiresOrganizerAccess: Boolean,
        createdAtMillis: Long,
        readAtMillis: Long?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDocId = toSafeDocId(notificationId)
        val path = "users/$uid/notifications/$safeDocId"
        return try {
            val ref = db.collection("users").document(uid)
                .collection("notifications").document(safeDocId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("notifications").document(safeDocId).get().await()
                } else {
                    throw e
                }
            }
            val activeRef = db.collection("users").document(uid)
                .collection("notifications").document(safeDocId)

            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "category" to category.take(40),
                    "eventType" to eventType.take(80),
                    "titleKey" to titleKey.take(100),
                    "titleArgsJson" to titleArgsJson.take(1000),
                    "fallbackTitle" to fallbackTitle.take(160),
                    "bodyKey" to bodyKey.take(100),
                    "bodyArgsJson" to bodyArgsJson.take(1000),
                    "fallbackBody" to fallbackBody.take(400),
                    "entityType" to entityType.take(40),
                    "entityId" to entityId.take(128),
                    "destinationType" to destinationType.take(60),
                    "destinationId" to destinationId.take(128),
                    "priority" to priority.take(20),
                    "dedupKey" to dedupKey.take(180),
                    "requiresOrganizerAccess" to requiresOrganizerAccess,
                    "createdAtMillis" to createdAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                secondaryEntityId?.takeIf { it.isNotBlank() }?.let { payload["secondaryEntityId"] = it.take(128) }
                destinationTab?.takeIf { it.isNotBlank() }?.let { payload["destinationTab"] = it.take(40) }
                if (readAtMillis != null) {
                    payload["readAtMillis"] = readAtMillis
                }
                activeRef.set(payload).await()
            } else if (readAtMillis != null && snap.getLong("readAtMillis") == null) {
                activeRef.update(
                    mapOf(
                        "readAtMillis" to readAtMillis,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markUserNotificationRead(
        notificationId: String,
        readAtMillis: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDocId = toSafeDocId(notificationId)
        val path = "users/$uid/notifications/$safeDocId"
        return try {
            val activeRef = db.collection("users").document(uid)
                .collection("notifications").document(safeDocId)
            val snap = try {
                activeRef.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("notifications").document(safeDocId).get().await()
                } else {
                    throw e
                }
            }
            if (snap.exists()) {
                db.collection("users").document(uid)
                    .collection("notifications").document(safeDocId)
                    .update(
                        mapOf(
                            "readAtMillis" to readAtMillis,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserNotifications(limitCount: Int = 150): Flow<List<FirestoreNotification>> = flow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val activeDb = db
        emitAll(
            activeDb.collection("users").document(uid)
                .collection("notifications")
                .limit(limitCount.toLong().coerceIn(20L, 300L))
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    if (!useFallback && isDatabaseNotFoundError(error)) {
                        useFallback = true
                        emitAll(
                            fallbackDb.collection("users").document(uid)
                                .collection("notifications")
                                .limit(limitCount.toLong().coerceIn(20L, 300L))
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(FirestoreNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                        .sortedByDescending { it.createdAtMillis }
                                }
                                .catch { emit(emptyList()) }
                        )
                    } else {
                        val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/notifications")
                        emit(emptyList())
                    }
                }
        )
    }

    suspend fun upsertFcmToken(tokenHashId: String, token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDocId = toSafeDocId(tokenHashId)
        val path = "users/$uid/fcmTokens/$safeDocId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "token" to token.take(512),
                "platform" to "android",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val currentDb = db
            try {
                currentDb.collection("users").document(uid)
                    .collection("fcmTokens").document(safeDocId)
                    .set(payload).await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("fcmTokens").document(safeDocId)
                        .set(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFcmToken(uidOverride: String? = null, tokenHashId: String): Result<Unit> {
        val uid = uidOverride ?: auth.currentUser?.uid ?: return Result.success(Unit)
        val safeDocId = toSafeDocId(tokenHashId)
        val path = "users/$uid/fcmTokens/$safeDocId"
        return try {
            val currentDb = db
            try {
                currentDb.collection("users").document(uid)
                    .collection("fcmTokens").document(safeDocId)
                    .delete().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("fcmTokens").document(safeDocId)
                        .delete().await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertNotificationSettings(settings: com.crichub.app.domain.notifications.NotificationPreferences): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notificationSettings/preferences"
        return try {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "nearbyTournamentsEnabled" to settings.nearbyTournamentsEnabled,
                "nearbyDistanceKm" to settings.nearbyDistanceKm.toLong(),
                "matchRemindersEnabled" to settings.matchRemindersEnabled,
                "liveMatchAndResultEnabled" to settings.liveMatchAndResultEnabled,
                "teamActivityEnabled" to settings.teamActivityEnabled,
                "tournamentManagementEnabled" to settings.tournamentManagementEnabled,
                "personalAchievementsEnabled" to settings.personalAchievementsEnabled,
                "systemUpdatesEnabled" to settings.systemUpdatesEnabled,
                "pushNearbyTournaments" to settings.pushNearbyTournaments,
                "pushMatchReminders" to settings.pushMatchReminders,
                "pushLiveMatchAndResults" to settings.pushLiveMatchAndResults,
                "pushTeamActivity" to settings.pushTeamActivity,
                "pushTournamentManagement" to settings.pushTournamentManagement,
                "pushPersonalAchievements" to settings.pushPersonalAchievements,
                "pushSystemUpdates" to settings.pushSystemUpdates,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            settings.preferredFormat?.let { payload["preferredFormat"] = it.code }
            settings.preferredBallType?.let { payload["preferredBallType"] = it.name }

            val currentDb = db
            try {
                currentDb.collection("users").document(uid)
                    .collection("notificationSettings").document("preferences")
                    .set(payload).await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("notificationSettings").document("preferences")
                        .set(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchNotificationSettings(): Result<FirestoreNotificationSettings?> {
        val uid = auth.currentUser?.uid ?: return Result.success(null)
        val path = "users/$uid/notificationSettings/preferences"
        return try {
            val snap = try {
                db.collection("users").document(uid)
                    .collection("notificationSettings").document("preferences")
                    .get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("notificationSettings").document("preferences")
                        .get().await()
                } else {
                    throw e
                }
            }
            Result.success(snap.toObject(FirestoreNotificationSettings::class.java))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMyRequestsForTournament(tournamentId: String): Result<List<FirestoreTournamentRequest>> {
        val uid = auth.currentUser?.uid ?: return Result.success(emptyList())
        val path = "tournaments/$tournamentId/requests"
        return try {
            val snap = try {
                db.collection("tournaments").document(tournamentId)
                    .collection("requests")
                    .whereEqualTo("userId", uid)
                    .get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tournamentId)
                        .collection("requests")
                        .whereEqualTo("userId", uid)
                        .get().await()
                } else {
                    throw e
                }
            }
            Result.success(
                snap.toObjects(FirestoreTournamentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTournamentPoster(
        poster: FirestoreTournamentPoster,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tid = toSafeDocId(poster.tournamentId)
        val pid = toSafeDocId(poster.id)
        val path = "tournaments/$tid/posters/$pid"
        return try {
            val docRef = db.collection("tournaments").document(tid)
                .collection("posters").document(pid)
            val snap = try {
                docRef.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tid)
                        .collection("posters").document(pid).get().await()
                } else {
                    throw e
                }
            }
            val activeRef = db.collection("tournaments").document(tid)
                .collection("posters").document(pid)

            val payload = mutableMapOf<String, Any>(
                "imageUrl" to poster.imageUrl.trim().take(600),
                "aiProvider" to poster.aiProvider.take(40),
                "aiModel" to poster.aiModel.take(80),
                "designStyle" to poster.designStyle.take(40),
                "language" to poster.language.take(10),
                "aspectRatio" to poster.aspectRatio.take(32),
                "tournamentDataRevision" to poster.tournamentDataRevision.take(80),
                "verificationStatus" to poster.verificationStatus.take(40),
                "approved" to poster.approved,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            poster.cloudinaryPublicId?.trim()?.take(256)?.takeIf { it.isNotBlank() }?.let {
                payload["cloudinaryPublicId"] = it
            }
            poster.verificationSummaryJson?.trim()?.take(8000)?.takeIf { it.isNotBlank() }?.let {
                payload["verificationSummaryJson"] = it
            }
            poster.customPromptNote?.trim()?.take(500)?.takeIf { it.isNotBlank() }?.let {
                payload["customPromptNote"] = it
            }

            if (!snap.exists()) {
                payload["userId"] = uid
                payload["tournamentId"] = tid
                payload["createdBy"] = poster.createdBy.ifBlank { uid }.take(128)
                payload["createdAtMillis"] = poster.createdAtMillis.coerceAtLeast(0L)
                payload["createdAt"] = FieldValue.serverTimestamp()
                activeRef.set(payload).await()
            } else {
                activeRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchTournamentPosters(tournamentId: String): Result<List<FirestoreTournamentPoster>> {
        val tid = toSafeDocId(tournamentId)
        val path = "tournaments/$tid/posters"
        return try {
            val uid = auth.currentUser?.uid
            val snap = try {
                val col = db.collection("tournaments").document(tid).collection("posters")
                if (uid != null) col.get().await() else col.whereEqualTo("approved", true).get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    val col = fallbackDb.collection("tournaments").document(tid).collection("posters")
                    if (uid != null) col.get().await() else col.whereEqualTo("approved", true).get().await()
                } else {
                    throw e
                }
            }
            val items = snap.toObjects(
                FirestoreTournamentPoster::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ).sortedByDescending { it.createdAtMillis }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTournamentPoster(tournamentId: String, posterId: String): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tid = toSafeDocId(tournamentId)
        val pid = toSafeDocId(posterId)
        val path = "tournaments/$tid/posters/$pid"
        return try {
            try {
                db.collection("tournaments").document(tid)
                    .collection("posters").document(pid).delete().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tid)
                        .collection("posters").document(pid).delete().await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchTournamentPosterQuota(tournamentId: String): Result<FirestoreTournamentPosterQuota?> {
        auth.currentUser?.uid ?: return Result.success(null)
        val tid = toSafeDocId(tournamentId)
        val path = "tournaments/$tid/organizerPrivate/posterQuota"
        return try {
            val snap = try {
                db.collection("tournaments").document(tid)
                    .collection("organizerPrivate").document("posterQuota").get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tid)
                        .collection("organizerPrivate").document("posterQuota").get().await()
                } else {
                    throw e
                }
            }
            Result.success(
                if (snap.exists()) snap.toObject(FirestoreTournamentPosterQuota::class.java) else null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTournamentPosterQuota(
        tournamentId: String,
        generationsUsed: Long,
        regenerationsUsed: Long,
        freeGenerationLimit: Long,
        freeRegenerationLimit: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tid = toSafeDocId(tournamentId)
        val path = "tournaments/$tid/organizerPrivate/posterQuota"
        return try {
            val ref = db.collection("tournaments").document(tid)
                .collection("organizerPrivate").document("posterQuota")
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("tournaments").document(tid)
                        .collection("organizerPrivate").document("posterQuota").get().await()
                } else {
                    throw e
                }
            }
            val activeRef = db.collection("tournaments").document(tid)
                .collection("organizerPrivate").document("posterQuota")
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "generationsUsed" to generationsUsed.coerceIn(0L, 50L),
                    "regenerationsUsed" to regenerationsUsed.coerceIn(0L, 50L),
                    "freeGenerationLimit" to freeGenerationLimit.coerceIn(0L, 50L),
                    "freeRegenerationLimit" to freeRegenerationLimit.coerceIn(0L, 50L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                activeRef.set(payload).await()
            } else {
                val prevGen = snap.getLong("generationsUsed") ?: 0L
                val prevRegen = snap.getLong("regenerationsUsed") ?: 0L
                val payload = mapOf(
                    "generationsUsed" to maxOf(prevGen, generationsUsed).coerceIn(0L, 50L),
                    "regenerationsUsed" to maxOf(prevRegen, regenerationsUsed).coerceIn(0L, 50L),
                    "freeGenerationLimit" to freeGenerationLimit.coerceIn(0L, 50L),
                    "freeRegenerationLimit" to freeRegenerationLimit.coerceIn(0L, 50L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                activeRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchUserDailyPosterQuota(dayKey: String): Result<FirestoreDailyPosterQuota?> {
        val uid = auth.currentUser?.uid ?: return Result.success(null)
        val safeDay = toSafeDocId(dayKey)
        val path = "users/$uid/posterQuota/$safeDay"
        return try {
            val snap = try {
                db.collection("users").document(uid)
                    .collection("posterQuota").document(safeDay).get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("posterQuota").document(safeDay).get().await()
                } else {
                    throw e
                }
            }
            Result.success(
                if (snap.exists()) snap.toObject(FirestoreDailyPosterQuota::class.java) else null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserDailyPosterQuota(
        dayKey: String,
        generationsCount: Long,
        dailyGlobalCap: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeDay = toSafeDocId(dayKey)
        val path = "users/$uid/posterQuota/$safeDay"
        return try {
            val ref = db.collection("users").document(uid)
                .collection("posterQuota").document(safeDay)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                if (!useFallback && isDatabaseNotFoundError(e)) {
                    useFallback = true
                    fallbackDb.collection("users").document(uid)
                        .collection("posterQuota").document(safeDay).get().await()
                } else {
                    throw e
                }
            }
            val activeRef = db.collection("users").document(uid)
                .collection("posterQuota").document(safeDay)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "dayKey" to safeDay,
                    "generationsCount" to generationsCount.coerceIn(0L, 100L),
                    "dailyGlobalCap" to dailyGlobalCap.coerceIn(1L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                activeRef.set(payload).await()
            } else {
                val prev = snap.getLong("generationsCount") ?: 0L
                val payload = mapOf(
                    "generationsCount" to maxOf(prev, generationsCount).coerceIn(0L, 100L),
                    "dailyGlobalCap" to dailyGlobalCap.coerceIn(1L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                activeRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun toSafeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(128).ifBlank { "id_${System.currentTimeMillis()}" }
    }
}

