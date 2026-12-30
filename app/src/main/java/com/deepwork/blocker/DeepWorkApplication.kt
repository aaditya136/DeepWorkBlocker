package com.deepwork.blocker

import android.app.Application
import com.deepwork.blocker.data.db.DeepWorkDatabase
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.receiver.MidnightResetScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DeepWorkApplication : Application() {

    lateinit var database: DeepWorkDatabase
        private set

    lateinit var preferences: FocusPreferences
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = DeepWorkDatabase.getInstance(this)
        preferences = FocusPreferences(this)

        // Pre-seed default blocked distraction apps (Free Fire, Snapchat) if table is empty
        appScope.launch {
            if (database.blockedAppDao().getAllApps().isEmpty()) {
                database.blockedAppDao().insertAllIgnore(DeepWorkDatabase.DEFAULT_BLOCKED_APPS)
            }
        }

        MidnightResetScheduler.scheduleNextMidnight(this)
    }
}
