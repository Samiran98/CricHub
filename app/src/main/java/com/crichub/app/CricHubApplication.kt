package com.crichub.app

import android.app.Application
import com.crichub.app.core.common.AppContainer
import com.crichub.app.core.notifications.NotificationChannelManager
import com.google.firebase.FirebaseApp

class CricHubApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
        com.crichub.app.core.network.configureAppCheck(this)
        NotificationChannelManager.ensureChannels(this)
        container = AppContainer(this)
    }
}


