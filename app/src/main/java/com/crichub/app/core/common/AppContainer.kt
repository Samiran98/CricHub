package com.crichub.app.core.common

import android.content.Context
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.sync.CricHubRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferencesRepository(appContext)
    val localDatabase = CricHubDatabase.getInstance(appContext)
    val firestoreRepository = CricHubFirestoreRepository(appContext)
    val cloudinaryMedia = CloudinaryMediaRepository(appContext)
    val repository = CricHubRepository(
        context = appContext,
        localDb = localDatabase,
        firestoreRepo = firestoreRepository,
    )
}

