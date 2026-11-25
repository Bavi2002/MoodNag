package com.moodnag.app

import android.app.Application
import android.content.Context
import com.moodnag.app.data.MoodNagRepository
import com.moodnag.app.data.local.MoodNagDatabase
import com.moodnag.app.data.local.PreferencesManager
import com.moodnag.app.notification.NotificationHelper
import com.moodnag.app.scheduler.EscalationScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: MoodNagDatabase = MoodNagDatabase.getInstance(appContext)
    val preferencesManager: PreferencesManager = PreferencesManager(appContext)
    val notificationHelper: NotificationHelper = NotificationHelper(appContext)
    val scheduler: EscalationScheduler = EscalationScheduler(appContext)
    val repository: MoodNagRepository = MoodNagRepository(
        appContext = appContext,
        database = database,
        preferencesManager = preferencesManager,
        scheduler = scheduler,
        notificationHelper = notificationHelper
    )
}

class MoodNagApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.notificationHelper.ensureChannels()
    }

    companion object {
        fun container(context: Context): AppContainer {
            return (context.applicationContext as MoodNagApp).container
        }
    }
}
