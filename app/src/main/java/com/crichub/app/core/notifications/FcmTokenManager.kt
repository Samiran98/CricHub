package com.crichub.app.core.notifications

import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class FcmTokenManager(
    private val preferences: AppPreferencesRepository,
    private val firestoreRepo: CricHubFirestoreRepository,
) {
    suspend fun syncTokenForCurrentUser() {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val token = fetchCurrentToken() ?: return
        preferences.setLastFcmToken(token)
        runCatching {
            firestoreRepo.upsertFcmToken(hashTokenId(token), token)
        }
    }

    suspend fun onNewToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) return
        val previous = runCatching { preferences.preferencesFlow.first().lastFcmToken }.getOrNull()
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid != null && !previous.isNullOrBlank() && previous != clean) {
            runCatching {
                firestoreRepo.deleteFcmToken(uidOverride = uid, tokenHashId = hashTokenId(previous))
            }
        }
        preferences.setLastFcmToken(clean)
        if (uid != null) {
            runCatching {
                firestoreRepo.upsertFcmToken(hashTokenId(clean), clean)
            }
        }
    }

    suspend fun removeTokenOnSignOut(signingOutUid: String?) {
        val token = runCatching { preferences.preferencesFlow.first().lastFcmToken }.getOrNull()
            ?: fetchCurrentToken()
        if (!signingOutUid.isNullOrBlank() && !token.isNullOrBlank()) {
            runCatching {
                firestoreRepo.deleteFcmToken(
                    uidOverride = signingOutUid,
                    tokenHashId = hashTokenId(token),
                )
            }
        }
        preferences.setLastFcmToken(null)
    }

    private suspend fun fetchCurrentToken(): String? {
        return try {
            FirebaseMessaging.getInstance().token.await().trim().takeIf { it.isNotBlank() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun hashTokenId(token: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(token.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }.take(64)
        }
    }
}
