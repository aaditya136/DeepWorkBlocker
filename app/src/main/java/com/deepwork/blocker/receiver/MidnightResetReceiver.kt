package com.deepwork.blocker.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.domain.UsageQuotaManager
import java.util.concurrent.TimeUnit

class MidnightResetReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = FocusPreferences(context)
        when (intent?.action) {
            ACTION_MIDNIGHT_RESET,
            Intent.ACTION_DATE_CHANGED -> {
                prefs.resetDailyCountersForMidnight()
                prefs.pruneExpiredPasses()
                MidnightResetScheduler.scheduleNextMidnight(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                prefs.ensureDayRollover()
                MidnightResetScheduler.scheduleNextMidnight(context)
            }
        }
    }

    companion object {
        const val ACTION_MIDNIGHT_RESET = "com.deepwork.blocker.ACTION_MIDNIGHT_RESET"
    }
}

class MidnightRolloverWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = FocusPreferences(applicationContext)
        prefs.ensureDayRollover()
        prefs.pruneExpiredPasses()
        return Result.success()
    }
}

object MidnightResetScheduler {

    private const val ALARM_REQUEST_CODE = 12001
    private const val PERIODIC_WORK_NAME = "deepwork_midnight_rollover_guard"

    fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val intent = Intent(context, MidnightResetReceiver::class.java).apply {
            action = MidnightResetReceiver.ACTION_MIDNIGHT_RESET
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAtMillis = UsageQuotaManager.nextMidnightMillis()

        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }

        // Periodic WorkManager fallback every 1 hour to guarantee rollover even if OEM kills alarms
        val workRequest = PeriodicWorkRequestBuilder<MidnightRolloverWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
