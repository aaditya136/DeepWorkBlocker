package com.deepwork.blocker.domain

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.deepwork.blocker.data.prefs.FocusPreferences
import java.util.Calendar

data class DailyQuotaSnapshot(
    val dailyLimitMillis: Long,
    val usedMillis: Long,
    val remainingMillis: Long,
    val isLimitReached: Boolean,
    val perAppUsageMillis: Map<String, Long>,
    val hasUsagePermission: Boolean
) {
    val progressFraction: Float
        get() = if (dailyLimitMillis <= 0L) 1f
        else (remainingMillis.toFloat() / dailyLimitMillis.toFloat()).coerceIn(0f, 1f)
}

object UsageQuotaManager {

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextMidnightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Computes combined daily usage across all restricted packages (via UsageEvents from midnight)
     * plus locally tracked short-form (Reels/Shorts) seconds today.
     */
    fun computeSnapshot(
        context: Context,
        restrictedPackages: Set<String>,
        dailyLimitMinutes: Int,
        shortFormUsageSecondsToday: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyQuotaSnapshot {
        val limitMillis = dailyLimitMinutes.coerceIn(
            FocusPreferences.MIN_DAILY_LIMIT_MINUTES,
            FocusPreferences.MAX_DAILY_LIMIT_MINUTES
        ) * 60_000L

        val hasPerm = hasUsageStatsPermission(context)
        val perApp = if (hasPerm && restrictedPackages.isNotEmpty()) {
            queryForegroundDurationSinceMidnight(context, restrictedPackages, nowMillis)
        } else {
            emptyMap()
        }

        val appsUsageMillis = perApp.values.sum()
        val shortFormMillis = (shortFormUsageSecondsToday.coerceAtLeast(0L)) * 1_000L
        val totalUsedMillis = appsUsageMillis + shortFormMillis
        val remainingMillis = (limitMillis - totalUsedMillis).coerceAtLeast(0L)

        return DailyQuotaSnapshot(
            dailyLimitMillis = limitMillis,
            usedMillis = totalUsedMillis,
            remainingMillis = remainingMillis,
            isLimitReached = remainingMillis <= 0L,
            perAppUsageMillis = perApp,
            hasUsagePermission = hasPerm
        )
    }

    private fun queryForegroundDurationSinceMidnight(
        context: Context,
        targetPackages: Set<String>,
        nowMillis: Long
    ): Map<String, Long> {
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyMap()

        val startMillis = startOfTodayMillis(nowMillis)
        val events = usageStatsManager.queryEvents(startMillis, nowMillis) ?: return emptyMap()

        val activeStartByPackage = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg !in targetPackages) continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStartByPackage.containsKey(pkg)) {
                        activeStartByPackage[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val startedAt = activeStartByPackage.remove(pkg)
                    if (startedAt != null && event.timeStamp > startedAt) {
                        totals[pkg] = (totals[pkg] ?: 0L) + (event.timeStamp - startedAt)
                    }
                }
            }
        }

        // Include any currently open restricted app session up to nowMillis
        for ((pkg, startedAt) in activeStartByPackage) {
            if (nowMillis > startedAt) {
                totals[pkg] = (totals[pkg] ?: 0L) + (nowMillis - startedAt)
            }
        }

        return totals
    }

    fun formatDurationHMS(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatDurationShort(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L)) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }
}
