package com.deepwork.blocker.data.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FocusSettingsState(
    val dailyLimitMinutes: Int = FocusPreferences.DEFAULT_DAILY_LIMIT_MINUTES,
    val blockInstagramReels: Boolean = true,
    val blockYouTubeShorts: Boolean = true,
    val strictLockProtection: Boolean = true,
    val settingsCooldownTargetMillis: Long = 0L,
    val settingsOverrideUntilMillis: Long = 0L,
    val activeEmergencyPasses: Map<String, Long> = emptyMap(),
    val shortFormUsageSecondsToday: Long = 0L,
    val trackedDayKey: String = FocusPreferences.currentDayKey()
) {
    /**
     * Settings are unlocked if:
     * 1. Strict lock protection is OFF, OR
     * 2. User has an active 10-minute proof-verified settings override, OR
     * 3. User completed a 24-hour cooldown window (grants a 15-minute editing window).
     */
    fun canModifyProtectedSettings(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!strictLockProtection) return true
        if (settingsOverrideUntilMillis > nowMillis) return true
        if (settingsCooldownTargetMillis in 1..nowMillis &&
            nowMillis <= settingsCooldownTargetMillis + FocusPreferences.COOLDOWN_UNLOCK_WINDOW_MS
        ) {
            return true
        }
        return false
    }

    fun cooldownRemainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return if (settingsCooldownTargetMillis > nowMillis) {
            settingsCooldownTargetMillis - nowMillis
        } else {
            0L
        }
    }

    fun hasActivePass(targetId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val expiry = activeEmergencyPasses[targetId] ?: return false
        return expiry > nowMillis
    }

    fun remainingPassMillis(targetId: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val expiry = activeEmergencyPasses[targetId] ?: return 0L
        return (expiry - nowMillis).coerceAtLeast(0L)
    }
}

class FocusPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<FocusSettingsState> = _state.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _state.value = readState()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        ensureDayRollover()
    }

    private fun readState(): FocusSettingsState {
        val rawPasses = prefs.getString(KEY_ACTIVE_PASSES, "{}") ?: "{}"
        val now = System.currentTimeMillis()
        val passes = mutableMapOf<String, Long>()
        runCatching {
            val json = JSONObject(rawPasses)
            val keys = json.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val exp = json.optLong(k, 0L)
                if (exp > now) {
                    passes[k] = exp
                }
            }
        }
        return FocusSettingsState(
            dailyLimitMinutes = prefs.getInt(KEY_DAILY_LIMIT_MINUTES, DEFAULT_DAILY_LIMIT_MINUTES)
                .coerceIn(MIN_DAILY_LIMIT_MINUTES, MAX_DAILY_LIMIT_MINUTES),
            blockInstagramReels = prefs.getBoolean(KEY_BLOCK_REELS, true),
            blockYouTubeShorts = prefs.getBoolean(KEY_BLOCK_SHORTS, true),
            strictLockProtection = prefs.getBoolean(KEY_STRICT_LOCK, true),
            settingsCooldownTargetMillis = prefs.getLong(KEY_COOLDOWN_TARGET_MS, 0L),
            settingsOverrideUntilMillis = prefs.getLong(KEY_SETTINGS_OVERRIDE_UNTIL_MS, 0L),
            activeEmergencyPasses = passes,
            shortFormUsageSecondsToday = prefs.getLong(KEY_SHORT_FORM_SECONDS, 0L),
            trackedDayKey = prefs.getString(KEY_TRACKED_DAY, currentDayKey()) ?: currentDayKey()
        )
    }

    fun setDailyLimitMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_DAILY_LIMIT_MINUTES, MAX_DAILY_LIMIT_MINUTES)
        prefs.edit().putInt(KEY_DAILY_LIMIT_MINUTES, clamped).apply()
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_REELS, enabled).apply()
    }

    fun setBlockYouTubeShorts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SHORTS, enabled).apply()
    }

    fun setStrictLockProtection(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STRICT_LOCK, enabled).apply()
    }

    fun start24HourSettingsCooldown(nowMillis: Long = System.currentTimeMillis()) {
        val target = nowMillis + COOLDOWN_DURATION_MS
        prefs.edit().putLong(KEY_COOLDOWN_TARGET_MS, target).apply()
    }

    fun cancelSettingsCooldown() {
        prefs.edit().putLong(KEY_COOLDOWN_TARGET_MS, 0L).apply()
    }

    fun grantSettingsOverridePass(nowMillis: Long = System.currentTimeMillis()): Long {
        val expiry = nowMillis + EMERGENCY_PASS_DURATION_MS
        prefs.edit().putLong(KEY_SETTINGS_OVERRIDE_UNTIL_MS, expiry).apply()
        return expiry
    }

    fun grantEmergencyPass(targetId: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val expiry = nowMillis + EMERGENCY_PASS_DURATION_MS
        val current = readState().activeEmergencyPasses.toMutableMap()
        current[targetId] = expiry
        val json = JSONObject()
        current.forEach { (k, v) -> json.put(k, v) }
        prefs.edit().putString(KEY_ACTIVE_PASSES, json.toString()).apply()
        return expiry
    }

    fun pruneExpiredPasses(nowMillis: Long = System.currentTimeMillis()) {
        val current = readState().activeEmergencyPasses.filterValues { it > nowMillis }
        val json = JSONObject()
        current.forEach { (k, v) -> json.put(k, v) }
        prefs.edit().putString(KEY_ACTIVE_PASSES, json.toString()).apply()
    }

    fun addShortFormUsageSeconds(deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        ensureDayRollover()
        val updated = prefs.getLong(KEY_SHORT_FORM_SECONDS, 0L) + deltaSeconds
        prefs.edit().putLong(KEY_SHORT_FORM_SECONDS, updated).apply()
    }

    fun resetDailyCountersForMidnight() {
        prefs.edit()
            .putString(KEY_TRACKED_DAY, currentDayKey())
            .putLong(KEY_SHORT_FORM_SECONDS, 0L)
            .apply()
    }

    fun ensureDayRollover(): Boolean {
        val today = currentDayKey()
        val stored = prefs.getString(KEY_TRACKED_DAY, null)
        if (stored != today) {
            prefs.edit()
                .putString(KEY_TRACKED_DAY, today)
                .putLong(KEY_SHORT_FORM_SECONDS, 0L)
                .apply()
            return true
        }
        return false
    }

    companion object {
        private const val PREFS_NAME = "deepwork_focus_prefs"
        private const val KEY_DAILY_LIMIT_MINUTES = "daily_limit_minutes"
        private const val KEY_BLOCK_REELS = "block_instagram_reels"
        private const val KEY_BLOCK_SHORTS = "block_youtube_shorts"
        private const val KEY_STRICT_LOCK = "strict_lock_protection"
        private const val KEY_COOLDOWN_TARGET_MS = "settings_cooldown_target_ms"
        private const val KEY_SETTINGS_OVERRIDE_UNTIL_MS = "settings_override_until_ms"
        private const val KEY_ACTIVE_PASSES = "active_emergency_passes"
        private const val KEY_SHORT_FORM_SECONDS = "short_form_usage_seconds_today"
        private const val KEY_TRACKED_DAY = "tracked_day_key"

        const val MIN_DAILY_LIMIT_MINUTES = 15
        const val DEFAULT_DAILY_LIMIT_MINUTES = 120 // 2 hours/day
        const val MAX_DAILY_LIMIT_MINUTES = 180     // 3 hours/day

        const val EMERGENCY_PASS_DURATION_MS = 10 * 60 * 1000L // 10 minutes
        const val COOLDOWN_DURATION_MS = 24 * 60 * 60 * 1000L  // 24 hours
        const val COOLDOWN_UNLOCK_WINDOW_MS = 15 * 60 * 1000L  // 15 minutes editing window after 24h

        const val TARGET_INSTAGRAM_REELS = "feature:instagram_reels"
        const val TARGET_YOUTUBE_SHORTS = "feature:youtube_shorts"
        const val TARGET_SETTINGS_LOCK = "settings:protection"

        fun currentDayKey(nowMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        }
    }
}
