package com.deepwork.blocker.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deepwork.blocker.DeepWorkApplication
import com.deepwork.blocker.data.db.AccountabilityEventEntity
import com.deepwork.blocker.data.db.AccountabilityEventType
import com.deepwork.blocker.data.db.BlockedAppEntity
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.data.prefs.FocusSettingsState
import com.deepwork.blocker.domain.DailyQuotaSnapshot
import com.deepwork.blocker.domain.UsageQuotaManager
import com.deepwork.blocker.util.PermissionStatus
import com.deepwork.blocker.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppItem(
    val packageName: String,
    val appName: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DeepWorkApplication
    private val db = app.database
    private val prefs = app.preferences

    val settings: StateFlow<FocusSettingsState> = prefs.state

    val blockedApps: StateFlow<List<BlockedAppEntity>> = db.blockedAppDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentLogs: StateFlow<List<AccountabilityEventEntity>> = db.accountabilityDao()
        .observeRecent(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allLogs: StateFlow<List<AccountabilityEventEntity>> = db.accountabilityDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _permissionStatus = MutableStateFlow(PermissionUtils.getStatus(application))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _quotaSnapshot = MutableStateFlow(
        DailyQuotaSnapshot(
            dailyLimitMillis = FocusPreferences.DEFAULT_DAILY_LIMIT_MINUTES * 60_000L,
            usedMillis = 0L,
            remainingMillis = FocusPreferences.DEFAULT_DAILY_LIMIT_MINUTES * 60_000L,
            isLimitReached = false,
            perAppUsageMillis = emptyMap(),
            hasUsagePermission = false
        )
    )
    val quotaSnapshot: StateFlow<DailyQuotaSnapshot> = _quotaSnapshot.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _antiBypassBlockedMessage = MutableStateFlow<String?>(null)
    val antiBypassBlockedMessage: StateFlow<String?> = _antiBypassBlockedMessage.asStateFlow()

    init {
        startLiveTicker()
        loadInstalledApps()
    }

    private fun startLiveTicker() {
        viewModelScope.launch {
            while (isActive) {
                _nowMillis.value = System.currentTimeMillis()
                refreshQuotaSnapshot()
                delay(2_000L)
            }
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionUtils.getStatus(app)
        refreshQuotaSnapshot()
    }

    fun refreshQuotaSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.ensureDayRollover()
            prefs.pruneExpiredPasses()
            val currentSettings = prefs.state.value
            val enabledPackages = db.blockedAppDao()
                .getEnabledApps()
                .map { it.packageName }
                .toSet()

            val snapshot = UsageQuotaManager.computeSnapshot(
                context = app,
                restrictedPackages = enabledPackages,
                dailyLimitMinutes = currentSettings.dailyLimitMinutes,
                shortFormUsageSecondsToday = currentSettings.shortFormUsageSecondsToday
            )
            _quotaSnapshot.value = snapshot
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(launchIntent, PackageManager.MATCH_ALL)
            val ownPackage = app.packageName
            val items = resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ownPackage) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    InstalledAppItem(packageName = pkg, appName = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }

            withContext(Dispatchers.Main) {
                _installedApps.value = items
            }
        }
    }

    fun dismissAntiBypassDialog() {
        _antiBypassBlockedMessage.value = null
    }

    fun start24HourCooldown() {
        prefs.start24HourSettingsCooldown()
        _antiBypassBlockedMessage.value = null
    }

    /**
     * Increasing the daily limit requires settings to be unlocked (24h cooldown or proof override).
     * Decreasing the daily limit (making it stricter) is always allowed immediately.
     */
    fun updateDailyLimitMinutes(newMinutes: Int) {
        val current = prefs.state.value
        val isWeakening = newMinutes > current.dailyLimitMinutes
        if (isWeakening && !current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Increasing your daily time allowance")
            return
        }
        prefs.setDailyLimitMinutes(newMinutes)
        refreshQuotaSnapshot()
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        val current = prefs.state.value
        if (!enabled && !current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Disabling Instagram Reels blocking")
            return
        }
        prefs.setBlockInstagramReels(enabled)
    }

    fun setBlockYouTubeShorts(enabled: Boolean) {
        val current = prefs.state.value
        if (!enabled && !current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Disabling YouTube Shorts blocking")
            return
        }
        prefs.setBlockYouTubeShorts(enabled)
    }

    fun setStrictLockProtection(enabled: Boolean) {
        val current = prefs.state.value
        if (!enabled && !current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Disabling Strict Anti-Bypass Protection")
            return
        }
        prefs.setStrictLockProtection(enabled)
    }

    fun addBlockedApp(item: InstalledAppItem) {
        viewModelScope.launch(Dispatchers.IO) {
            db.blockedAppDao().upsert(
                BlockedAppEntity(
                    packageName = item.packageName,
                    appName = item.appName,
                    isEnabled = true
                )
            )
            refreshQuotaSnapshot()
        }
    }

    fun toggleBlockedApp(appEntity: BlockedAppEntity, enabled: Boolean) {
        val current = prefs.state.value
        if (!enabled && !current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Unblocking ${appEntity.appName}")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.blockedAppDao().setEnabled(appEntity.packageName, enabled)
            refreshQuotaSnapshot()
        }
    }

    fun removeBlockedApp(appEntity: BlockedAppEntity) {
        val current = prefs.state.value
        if (!current.canModifyProtectedSettings()) {
            triggerAntiBypassLock("Deleting ${appEntity.appName} from your blocklist")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.blockedAppDao().deleteByPackage(appEntity.packageName)
            refreshQuotaSnapshot()
        }
    }

    private fun triggerAntiBypassLock(actionDescription: String) {
        _antiBypassBlockedMessage.value =
            "$actionDescription is locked while Strict Anti-Bypass Protection is active. " +
                "Start a 24-hour cooldown or complete a proof-verified Urgent Override to modify protected rules."
        viewModelScope.launch(Dispatchers.IO) {
            db.accountabilityDao().insert(
                AccountabilityEventEntity(
                    eventType = AccountabilityEventType.SETTINGS_LOCK_BLOCKED,
                    targetId = FocusPreferences.TARGET_SETTINGS_LOCK,
                    targetLabel = actionDescription
                )
            )
        }
    }
}
