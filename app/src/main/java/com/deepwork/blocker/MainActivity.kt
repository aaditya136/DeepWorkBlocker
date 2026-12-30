package com.deepwork.blocker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.service.QuotaMonitorService
import com.deepwork.blocker.ui.MainViewModel
import com.deepwork.blocker.ui.override.UrgentOverrideActivity
import com.deepwork.blocker.ui.screens.AccountabilityLogScreen
import com.deepwork.blocker.ui.screens.AppsRulesScreen
import com.deepwork.blocker.ui.screens.DashboardScreen
import com.deepwork.blocker.ui.screens.OnboardingScreen
import com.deepwork.blocker.ui.theme.DeepWorkTheme
import com.deepwork.blocker.ui.theme.GoldAccent
import com.deepwork.blocker.ui.theme.GoldContainer
import com.deepwork.blocker.ui.theme.GoldSoft
import com.deepwork.blocker.ui.theme.Slate900
import com.deepwork.blocker.ui.theme.Slate950
import com.deepwork.blocker.ui.theme.TextMuted
import com.deepwork.blocker.ui.theme.TextPrimary

private enum class NavTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Rounded.Timer),
    APPS("Apps & Rules", Icons.Rounded.Apps),
    LOG("Log", Icons.Rounded.History),
    SETUP("Permissions", Icons.Rounded.Security)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        QuotaMonitorService.start(this)

        setContent {
            DeepWorkTheme {
                DeepWorkAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun DeepWorkAppRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsState()
    val blockedApps by viewModel.blockedApps.collectAsState()
    val recentLogs by viewModel.recentLogs.collectAsState()
    val allLogs by viewModel.allLogs.collectAsState()
    val quota by viewModel.quotaSnapshot.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val nowMillis by viewModel.nowMillis.collectAsState()
    val antiBypassMessage by viewModel.antiBypassBlockedMessage.collectAsState()

    var dismissedOnboarding by rememberSaveable { mutableStateOf(false) }
    var currentTab by rememberSaveable { mutableStateOf(NavTab.DASHBOARD) }

    // Refresh permissions automatically whenever user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!permissionStatus.allGranted && !dismissedOnboarding) {
        OnboardingScreen(
            permissionStatus = permissionStatus,
            onContinueToDashboard = { dismissedOnboarding = true },
            isStandaloneTab = false
        )
        return
    }

    Scaffold(
        containerColor = Slate950,
        bottomBar = {
            NavigationBar(containerColor = Slate900) {
                NavTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GoldAccent,
                            selectedTextColor = GoldSoft,
                            indicatorColor = GoldContainer,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                NavTab.DASHBOARD -> DashboardScreen(
                    settings = settings,
                    quota = quota,
                    blockedApps = blockedApps,
                    recentLogs = recentLogs,
                    permissionStatus = permissionStatus,
                    nowMillis = nowMillis,
                    onToggleReels = viewModel::setBlockInstagramReels,
                    onToggleShorts = viewModel::setBlockYouTubeShorts,
                    onNavigateToApps = { currentTab = NavTab.APPS },
                    onNavigateToLogs = { currentTab = NavTab.LOG },
                    onNavigateToSetup = { currentTab = NavTab.SETUP }
                )

                NavTab.APPS -> AppsRulesScreen(
                    settings = settings,
                    blockedApps = blockedApps,
                    installedApps = installedApps,
                    nowMillis = nowMillis,
                    onUpdateDailyLimit = viewModel::updateDailyLimitMinutes,
                    onToggleStrictLock = viewModel::setStrictLockProtection,
                    onToggleReels = viewModel::setBlockInstagramReels,
                    onToggleShorts = viewModel::setBlockYouTubeShorts,
                    onToggleBlockedApp = viewModel::toggleBlockedApp,
                    onRemoveBlockedApp = viewModel::removeBlockedApp,
                    onAddBlockedApp = viewModel::addBlockedApp,
                    onStart24hCooldown = viewModel::start24HourCooldown,
                    onRequestSettingsProofOverride = {
                        context.startActivity(
                            UrgentOverrideActivity.createIntent(
                                context = context,
                                targetId = FocusPreferences.TARGET_SETTINGS_LOCK,
                                targetLabel = "Protected Focus Settings"
                            )
                        )
                    }
                )

                NavTab.LOG -> AccountabilityLogScreen(events = allLogs)

                NavTab.SETUP -> OnboardingScreen(
                    permissionStatus = permissionStatus,
                    onContinueToDashboard = { currentTab = NavTab.DASHBOARD },
                    isStandaloneTab = true
                )
            }
        }
    }

    if (antiBypassMessage != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAntiBypassDialog,
            containerColor = Slate900,
            title = { Text("Anti-Bypass Protection Active", color = GoldSoft) },
            text = { Text(antiBypassMessage.orEmpty(), color = TextPrimary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissAntiBypassDialog()
                        context.startActivity(
                            UrgentOverrideActivity.createIntent(
                                context = context,
                                targetId = FocusPreferences.TARGET_SETTINGS_LOCK,
                                targetLabel = "Protected Focus Settings"
                            )
                        )
                    }
                ) {
                    Text("Proof Override", color = GoldAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::start24HourCooldown) {
                    Text("Start 24h Cooldown", color = TextMuted)
                }
            }
        )
    }
}
