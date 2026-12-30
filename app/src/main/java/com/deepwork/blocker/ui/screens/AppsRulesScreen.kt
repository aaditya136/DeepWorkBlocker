package com.deepwork.blocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepwork.blocker.data.db.BlockedAppEntity
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.data.prefs.FocusSettingsState
import com.deepwork.blocker.domain.UsageQuotaManager
import com.deepwork.blocker.ui.InstalledAppItem
import com.deepwork.blocker.ui.theme.GoldAccent
import com.deepwork.blocker.ui.theme.GoldContainer
import com.deepwork.blocker.ui.theme.GoldSoft
import com.deepwork.blocker.ui.theme.Slate700
import com.deepwork.blocker.ui.theme.Slate800
import com.deepwork.blocker.ui.theme.Slate900
import com.deepwork.blocker.ui.theme.Slate950
import com.deepwork.blocker.ui.theme.SuccessContainer
import com.deepwork.blocker.ui.theme.SuccessEmerald
import com.deepwork.blocker.ui.theme.TextMuted
import com.deepwork.blocker.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun AppsRulesScreen(
    settings: FocusSettingsState,
    blockedApps: List<BlockedAppEntity>,
    installedApps: List<InstalledAppItem>,
    nowMillis: Long,
    onUpdateDailyLimit: (Int) -> Unit,
    onToggleStrictLock: (Boolean) -> Unit,
    onToggleReels: (Boolean) -> Unit,
    onToggleShorts: (Boolean) -> Unit,
    onToggleBlockedApp: (BlockedAppEntity, Boolean) -> Unit,
    onRemoveBlockedApp: (BlockedAppEntity) -> Unit,
    onAddBlockedApp: (InstalledAppItem) -> Unit,
    onStart24hCooldown: () -> Unit,
    onRequestSettingsProofOverride: () -> Unit
) {
    var showAppPicker by remember { mutableStateOf(false) }
    var sliderMinutes by remember(settings.dailyLimitMinutes) {
        mutableFloatStateOf(settings.dailyLimitMinutes.toFloat())
    }

    val isSettingsUnlocked = settings.canModifyProtectedSettings(nowMillis)
    val cooldownRemaining = settings.cooldownRemainingMillis(nowMillis)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate950)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Apps & Focus Rules",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )

        // Anti-Bypass Lock Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSettingsUnlocked) SuccessContainer else GoldContainer
            ),
            border = BorderStroke(1.dp, if (isSettingsUnlocked) SuccessEmerald else GoldAccent)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isSettingsUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isSettingsUnlocked) SuccessEmerald else GoldAccent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSettingsUnlocked) "Rules Unlocked for Editing" else "Strict Anti-Bypass Lock Active",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Switch(
                        checked = settings.strictLockProtection,
                        onCheckedChange = onToggleStrictLock,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Slate950,
                            checkedTrackColor = GoldAccent
                        )
                    )
                }

                Text(
                    text = when {
                        isSettingsUnlocked -> "You can currently modify your daily limit or remove blocked apps."
                        cooldownRemaining > 0L -> "24-hour cooldown active: unlocks in ${UsageQuotaManager.formatDurationHMS(cooldownRemaining)}."
                        else -> "Increasing the timer or deleting/unblocking apps requires a 24-hour cooldown or a proof-verified override."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )

                if (!isSettingsUnlocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onStart24hCooldown,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GoldAccent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldSoft)
                        ) {
                            Text(
                                text = if (cooldownRemaining > 0L) "Cooldown Running" else "24h Cooldown",
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onRequestSettingsProofOverride,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = Slate950
                            )
                        ) {
                            Text("Proof Override", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Daily Quota Allowance Slider (15m to 180m / 3h, default 2h)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Combined Daily Allowance",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = UsageQuotaManager.formatDurationShort(sliderMinutes.roundToInt() * 60_000L),
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldSoft
                    )
                }
                Text(
                    text = "Default 2h/day, configurable up to 3h/day. Resets at 12:00 AM.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = sliderMinutes,
                    onValueChange = { sliderMinutes = it },
                    onValueChangeFinished = {
                        val snapped = ((sliderMinutes / 15f).roundToInt() * 15)
                            .coerceIn(
                                FocusPreferences.MIN_DAILY_LIMIT_MINUTES,
                                FocusPreferences.MAX_DAILY_LIMIT_MINUTES
                            )
                        sliderMinutes = snapped.toFloat()
                        onUpdateDailyLimit(snapped)
                    },
                    valueRange = FocusPreferences.MIN_DAILY_LIMIT_MINUTES.toFloat()..FocusPreferences.MAX_DAILY_LIMIT_MINUTES.toFloat(),
                    steps = 10,
                    colors = SliderDefaults.colors(
                        thumbColor = GoldAccent,
                        activeTrackColor = GoldAccent,
                        inactiveTrackColor = Slate700
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("15m", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Text("2h (Default)", style = MaterialTheme.typography.labelMedium, color = GoldSoft)
                    Text("3h Max", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                }
            }
        }

        // In-App Short-Form Switches
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Partial In-App Blocking",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                RuleSwitchRow(
                    title = "Instagram Reels",
                    subtitle = "Blocks Reels tab/feed · Keeps DMs, Profile & Posts open",
                    checked = settings.blockInstagramReels,
                    onCheckedChange = onToggleReels
                )
                RuleSwitchRow(
                    title = "YouTube Shorts",
                    subtitle = "Blocks Shorts tab/player · Keeps long-form videos open",
                    checked = settings.blockYouTubeShorts,
                    onCheckedChange = onToggleShorts
                )
            }
        }

        // Full-Blocked Apps Header + Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Full-Blocked Apps & Games",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "${blockedApps.count { it.isEnabled }} of ${blockedApps.size} actively blocked",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
            Button(
                onClick = { showAppPicker = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldAccent,
                    contentColor = Slate950
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add App", fontWeight = FontWeight.Bold)
            }
        }

        blockedApps.forEach { app ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                border = BorderStroke(1.dp, Slate700)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = app.isEnabled,
                        onCheckedChange = { onToggleBlockedApp(app, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Slate950,
                            checkedTrackColor = GoldAccent,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = Slate700
                        )
                    )
                    IconButton(onClick = { onRemoveBlockedApp(app) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove app",
                            tint = TextMuted
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showAppPicker) {
        val alreadyBlockedPackages = remember(blockedApps) {
            blockedApps.map { it.packageName }.toSet()
        }
        InstalledAppPickerDialog(
            installedApps = installedApps.filter { it.packageName !in alreadyBlockedPackages },
            onSelect = {
                onAddBlockedApp(it)
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun RuleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Slate950,
                checkedTrackColor = GoldAccent,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Slate700
            )
        )
    }
}

@Composable
private fun InstalledAppPickerDialog(
    installedApps: List<InstalledAppItem>,
    onSelect: (InstalledAppItem) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        if (query.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Slate900,
        title = { Text("Select App to Block", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching installed apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Slate800)
                                    .clickable { onSelect(item) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = item.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = item.packageName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = GoldSoft)
            }
        }
    )
}
