package com.focusguard.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val database: FocusGuardDatabase = FocusGuardDatabase.getInstance(app)
    val preferences: PreferencesManager = PreferencesManager(app)
    val usageTracker: UsageTracker = UsageTracker(app)
    val repository: FocusRepository = FocusRepository(
        limitDao = database.appLimitDao(),
        groupDao = database.appGroupDao(),
        intentDao = database.intentLogDao(),
        scheduleDao = database.scheduleDao(),
        sessionDao = database.focusSessionDao(),
        eventDao = database.blockEventDao()
    )
}

class FocusGuardApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()

        appScope.launch {
            val prefs = container.preferences.getOnce()
            if (!prefs.hasSeeded) {
                container.repository.seedDefaultSchedulesIfEmpty()
                container.preferences.setHasSeeded(true)
            }
            container.repository.seedDefaultGroupsIfEmpty()
        }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                MONITOR_CHANNEL_ID,
                getString(R.string.monitor_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.monitor_channel_desc)
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                ALERTS_CHANNEL_ID,
                getString(R.string.alerts_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alerts_channel_desc)
            }
        )
    }

    companion object {
        const val MONITOR_CHANNEL_ID = "focus_guard_monitor"
        const val ALERTS_CHANNEL_ID = "focus_guard_alerts"
    }
}
