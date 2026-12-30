package com.deepwork.blocker.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.deepwork.blocker.DeepWorkApplication
import com.deepwork.blocker.data.db.AccountabilityEventEntity
import com.deepwork.blocker.data.db.AccountabilityEventType
import com.deepwork.blocker.data.db.BlockedAppEntity
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.domain.UsageQuotaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * AccessibilityService that enforces:
 * 1. Full App Blocking for user-selected apps/games (Free Fire, Snapchat, etc.)
 * 2. Partial In-App Blocking for Instagram Reels and YouTube Shorts while keeping
 *    regular Instagram (DMs/posts/profile) and YouTube (long-form videos) accessible.
 * 3. Daily quota lock when remaining daily allowance hits 00:00:00.
 */
class DeepWorkAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var overlayManager: BlockingOverlayManager
    private lateinit var preferences: FocusPreferences

    @Volatile
    private var enabledBlockedApps: Map<String, BlockedAppEntity> = emptyMap()

    @Volatile
    private var lastBlockTimestamp: Long = 0L

    @Volatile
    private var lastBlockedTargetId: String? = null

    @Volatile
    private var lastShortFormTickMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as DeepWorkApplication
        preferences = app.preferences
        overlayManager = BlockingOverlayManager(this)

        // Keep an in-memory map of enabled blocked apps for zero-latency event checks
        serviceScope.launch {
            app.database.blockedAppDao().observeAll().collectLatest { apps ->
                enabledBlockedApps = apps
                    .filter { it.isEnabled }
                    .associateBy { it.packageName }
            }
        }

        // Ensure foreground quota monitor is active
        QuotaMonitorService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        // Never block our own app or Android system UI
        if (pkg == packageName || pkg == "com.android.systemui") return

        preferences.ensureDayRollover()
        val settings = preferences.state.value
        val now = System.currentTimeMillis()

        val quota = UsageQuotaManager.computeSnapshot(
            context = this,
            restrictedPackages = enabledBlockedApps.keys,
            dailyLimitMinutes = settings.dailyLimitMinutes,
            shortFormUsageSecondsToday = settings.shortFormUsageSecondsToday,
            nowMillis = now
        )

        // 1. Check Full App Blocking
        val blockedApp = enabledBlockedApps[pkg]
        if (blockedApp != null) {
            if (settings.hasActivePass(pkg, now)) {
                // Active 10-minute emergency pass granted with proof
                return
            }
            enforceFullAppBlock(
                targetId = pkg,
                targetLabel = blockedApp.appName,
                isDailyLimitReached = quota.isLimitReached,
                remainingFormatted = UsageQuotaManager.formatDurationHMS(quota.remainingMillis),
                now = now
            )
            return
        }

        // 2. Check Partial In-App Blocking: Instagram Reels
        if (pkg == ShortFormDetector.PKG_INSTAGRAM && settings.blockInstagramReels) {
            val root = rootInActiveWindow
            if (ShortFormDetector.isInstagramReelsOpen(root)) {
                if (settings.hasActivePass(FocusPreferences.TARGET_INSTAGRAM_REELS, now)) {
                    recordShortFormActiveSecond(now)
                    return
                }
                enforceShortFormBlock(
                    targetId = FocusPreferences.TARGET_INSTAGRAM_REELS,
                    targetLabel = "Instagram Reels",
                    isDailyLimitReached = quota.isLimitReached,
                    remainingFormatted = UsageQuotaManager.formatDurationHMS(quota.remainingMillis),
                    now = now
                )
            }
            return
        }

        // 3. Check Partial In-App Blocking: YouTube Shorts
        if (pkg == ShortFormDetector.PKG_YOUTUBE && settings.blockYouTubeShorts) {
            val root = rootInActiveWindow
            if (ShortFormDetector.isYouTubeShortsOpen(root)) {
                if (settings.hasActivePass(FocusPreferences.TARGET_YOUTUBE_SHORTS, now)) {
                    recordShortFormActiveSecond(now)
                    return
                }
                enforceShortFormBlock(
                    targetId = FocusPreferences.TARGET_YOUTUBE_SHORTS,
                    targetLabel = "YouTube Shorts",
                    isDailyLimitReached = quota.isLimitReached,
                    remainingFormatted = UsageQuotaManager.formatDurationHMS(quota.remainingMillis),
                    now = now
                )
            }
        }
    }

    private fun enforceFullAppBlock(
        targetId: String,
        targetLabel: String,
        isDailyLimitReached: Boolean,
        remainingFormatted: String,
        now: Long
    ) {
        if (!shouldTriggerBlock(targetId, now)) return

        performGlobalAction(GLOBAL_ACTION_HOME)
        overlayManager.show(
            targetId = targetId,
            targetLabel = targetLabel,
            isDailyLimitReached = isDailyLimitReached,
            remainingQuotaFormatted = remainingFormatted,
            onReturnToDeepWork = { performGlobalAction(GLOBAL_ACTION_HOME) }
        )
        logBlockedAttempt(targetId, targetLabel)
    }

    private fun enforceShortFormBlock(
        targetId: String,
        targetLabel: String,
        isDailyLimitReached: Boolean,
        remainingFormatted: String,
        now: Long
    ) {
        if (!shouldTriggerBlock(targetId, now)) return

        // Kick the user immediately back to regular feed / home tab
        performGlobalAction(GLOBAL_ACTION_BACK)
        overlayManager.show(
            targetId = targetId,
            targetLabel = targetLabel,
            isDailyLimitReached = isDailyLimitReached,
            remainingQuotaFormatted = remainingFormatted,
            onReturnToDeepWork = { performGlobalAction(GLOBAL_ACTION_BACK) }
        )
        logBlockedAttempt(targetId, targetLabel)
    }

    private fun shouldTriggerBlock(targetId: String, now: Long): Boolean {
        val elapsed = now - lastBlockTimestamp
        if (targetId == lastBlockedTargetId && elapsed < BLOCK_DEBOUNCE_MS) {
            return false
        }
        lastBlockTimestamp = now
        lastBlockedTargetId = targetId
        return true
    }

    private fun recordShortFormActiveSecond(now: Long) {
        val prev = lastShortFormTickMillis
        if (prev > 0L && now - prev in 1000L..10_000L) {
            preferences.addShortFormUsageSeconds((now - prev) / 1000L)
        }
        lastShortFormTickMillis = now
    }

    private fun logBlockedAttempt(targetId: String, targetLabel: String) {
        val app = application as DeepWorkApplication
        serviceScope.launch {
            app.database.accountabilityDao().insert(
                AccountabilityEventEntity(
                    eventType = AccountabilityEventType.BLOCKED_ATTEMPT,
                    targetId = targetId,
                    targetLabel = targetLabel
                )
            )
        }
    }

    override fun onInterrupt() {
        overlayManager.dismiss()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        overlayManager.dismiss()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        overlayManager.dismiss()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val BLOCK_DEBOUNCE_MS = 1200L
    }
}
