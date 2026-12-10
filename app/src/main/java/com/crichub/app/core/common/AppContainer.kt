package com.crichub.app.core.common

import android.content.Context
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.notifications.FcmTokenManager
import com.crichub.app.core.notifications.NotificationNavigationValidator
import com.crichub.app.core.notifications.NotificationService
import com.crichub.app.core.sync.CricHubRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferencesRepository(appContext)
    val localDatabase = CricHubDatabase.getInstance(appContext)
    val firestoreRepository = CricHubFirestoreRepository(appContext)
    val cloudinaryMedia = CloudinaryMediaRepository(appContext)
    val notificationService = NotificationService(
        context = appContext,
        localDb = localDatabase,
        preferences = preferences,
        firestoreRepo = firestoreRepository,
    )
    val fcmTokenManager = FcmTokenManager(
        preferences = preferences,
        firestoreRepo = firestoreRepository,
    )
    val repository = CricHubRepository(
        context = appContext,
        localDb = localDatabase,
        firestoreRepo = firestoreRepository,
        notificationService = notificationService,
    )
    val notificationNavigationValidator = NotificationNavigationValidator(
        localDb = localDatabase,
        firestoreRepo = firestoreRepository,
        deletedTournamentIdsProvider = { repository.deletedTournaments.value },
    )
    val locationManager = CricHubLocationManager(
        context = appContext,
        preferences = preferences,
        repository = repository,
    )
    val posterProviderRouter by lazy {
        com.crichub.app.feature.tournaments.poster.PosterProviderRouter(
            firebaseAiLogicProvider = com.crichub.app.feature.tournaments.poster.FirebaseAiLogicPosterProvider(),
            cloudinaryBackendProxyProvider = com.crichub.app.feature.tournaments.poster.CloudinaryBackendProxyProvider(),
        )
    }
    val posterVerificationService by lazy {
        com.crichub.app.feature.tournaments.poster.PosterVerificationService()
    }
}


