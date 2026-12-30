package com.deepwork.blocker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.deepwork.blocker.DeepWorkApplication
import com.deepwork.blocker.MainActivity
import com.deepwork.blocker.R
import com.deepwork.blocker.domain.UsageQuotaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that continuously refreshes daily usage quota,
 * prunes expired 10-minute emergency passes, and shows live remaining quota.
 */
class QuotaMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring daily Deep Work quota..."))

        scope.launch {
            val app = application as DeepWorkApplication
            while (isActive) {
                app.preferences.ensureDayRollover()
                app.preferences.pruneExpiredPasses()

                val settings = app.preferences.state.value
                val enabledPackages = app.database.blockedAppDao()
                    .getEnabledApps()
                    .map { it.packageName }
                    .toSet()

                val snapshot = UsageQuotaManager.computeSnapshot(
                    context = this@QuotaMonitorService,
                    restrictedPackages = enabledPackages,
                    dailyLimitMinutes = settings.dailyLimitMinutes,
                    shortFormUsageSecondsToday = settings.shortFormUsageSecondsToday
                )

                val statusText = if (snapshot.isLimitReached) {
                    "Daily limit reached. Back to Deep Work."
                } else {
                    "Remaining today: ${UsageQuotaManager.formatDurationHMS(snapshot.remainingMillis)}"
                }

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(statusText))

                delay(15_000L)
            }
        }

        return START_STICKY
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("DeepWork Blocker Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Deep Work Quota Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows your remaining daily distraction allowance."
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "deepwork_quota_monitor"
        private const val NOTIFICATION_ID = 4001

        fun start(context: Context) {
            val intent = Intent(context, QuotaMonitorService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
