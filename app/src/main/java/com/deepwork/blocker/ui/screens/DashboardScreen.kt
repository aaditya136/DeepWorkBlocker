package com.deepwork.blocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepwork.blocker.data.db.AccountabilityEventEntity
import com.deepwork.blocker.data.db.AccountabilityEventType
import com.deepwork.blocker.data.db.BlockedAppEntity
import com.deepwork.blocker.data.prefs.FocusSettingsState
import com.deepwork.blocker.domain.DailyQuotaSnapshot
import com.deepwork.blocker.domain.UsageQuotaManager
import com.deepwork.blocker.ui.theme.DangerContainer
import com.deepwork.blocker.ui.theme.DangerRed
import com.deepwork.blocker.ui.theme.GoldAccent
import com.deepwork.blocker.ui.theme.GoldContainer
import com.deepwork.blocker.ui.theme.GoldSoft
import com.deepwork.blocker.ui.theme.Slate700
import com.deepwork.blocker.ui.theme.Slate800
import com.deepwork.blocker.ui.theme.Slate950
import com.deepwork.blocker.ui.theme.SuccessContainer
import com.deepwork.blocker.ui.theme.SuccessEmerald
import com.deepwork.blocker.ui.theme.TextMuted
import com.deepwork.blocker.ui.theme.TextPrimary
import com.deepwork.blocker.util.PermissionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    settings: FocusSettingsState,
    quota: DailyQuotaSnapshot,
    blockedApps: List<BlockedAppEntity>,
    recentLogs: List<AccountabilityEventEntity>,
    permissionStatus: PermissionStatus,
    nowMillis: Long,
    onToggleReels: (Boolean) -> Unit,
    onToggleShorts: (Boolean) -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToSetup: () -> Unit
) {
    val activePasses = settings.activeEmergencyPasses.filterValues { it > nowMillis }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate950)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DeepWork Blocker",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Resets automatically at 12:00 AM",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (permissionStatus.allGranted) SuccessContainer else DangerContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (permissionStatus.allGranted) "GUARD ACTIVE" else "SETUP NEEDED",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (permissionStatus.allGranted) SuccessEmerald else DangerRed
                )
            }
        }

        // Permission warning banner if incomplete
        if (!permissionStatus.allGranted) {
            Card(
                onClick = onNavigateToSetup,
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DangerContainer),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = DangerRed
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Permissions Incomplete",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap to finish enabling Usage Access, Overlay, and Accessibility Service.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = TextMuted
                    )
                }
            }
        }

        // Large Daily Quota Countdown Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(
                1.dp,
                if (quota.isLimitReached) DangerRed.copy(alpha = 0.6f) else Slate700
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (quota.isLimitReached) "DAILY LIMIT REACHED" else "REMAINING DAILY QUOTA",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (quota.isLimitReached) DangerRed else GoldSoft
                )

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier.size(196.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val arcColor = if (quota.isLimitReached) DangerRed else GoldAccent
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 12.dp.toPx()
                        val pad = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        drawArc(
                            color = Slate700,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * quota.progressFraction,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = UsageQuotaManager.formatDurationHMS(quota.remainingMillis),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (quota.isLimitReached) DangerRed else TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (quota.isLimitReached) {
                                "Back to Deep Work"
                            } else {
                                "of ${UsageQuotaManager.formatDurationShort(quota.dailyLimitMillis)} allowance"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricPill(
                        label = "Used Today",
                        value = UsageQuotaManager.formatDurationShort(quota.usedMillis)
                    )
                    MetricPill(
                        label = "Blocked Apps",
                        value = "${blockedApps.count { it.isEnabled }} Active"
                    )
                    MetricPill(
                        label = "Anti-Bypass",
                        value = if (settings.strictLockProtection) "Locked" else "Open"
                    )
                }
            }
        }

        // Active 10-Minute Emergency Pass Banner (if any)
        if (activePasses.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = GoldContainer),
                border = BorderStroke(1.dp, GoldAccent)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LockClock,
                            contentDescription = null,
                            tint = GoldAccent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Active 10-Minute Emergency Pass",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldSoft
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    activePasses.forEach { (targetId, expiry) ->
                        val rem = (expiry - nowMillis).coerceAtLeast(0L)
                        Text(
                            text = "$targetId · Re-locks in ${UsageQuotaManager.formatDurationHMS(rem)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Short-Form Feed Switches
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PlayDisabled,
                        contentDescription = null,
                        tint = GoldAccent
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Short-Form In-App Blocker",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Kicks you back from Reels & Shorts while keeping DMs and long-form videos open.",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }

                QuickToggleRow(
                    title = "Block Instagram Reels",
                    subtitle = "Allows DMs, Profile & Posts",
                    checked = settings.blockInstagramReels,
                    onCheckedChange = onToggleReels
                )

                QuickToggleRow(
                    title = "Block YouTube Shorts",
                    subtitle = "Allows Long-Form Study Videos",
                    checked = settings.blockYouTubeShorts,
                    onCheckedChange = onToggleShorts
                )
            }
        }

        // Blocked Apps Preview Card
        Card(
            onClick = onNavigateToApps,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = GoldAccent
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Blocked Apps & Daily Quota",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    val names = blockedApps.filter { it.isEnabled }.take(3).joinToString(", ") { it.appName }
                    Text(
                        text = names.ifEmpty { "No full-blocked apps selected yet" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TextMuted
                )
            }
        }

        // Recent Accountability Log Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Accountability Log",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            TextButton(onClick = onNavigateToLogs) {
                Text("View All", color = GoldSoft)
            }
        }

        if (recentLogs.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Slate800),
                border = BorderStroke(1.dp, Slate700)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = SuccessEmerald
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Clean focus streak. Blocked attempts and urgent unlocks will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        } else {
            recentLogs.forEach { event ->
                CompactLogRow(event = event)
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextMuted)
    }
}

@Composable
private fun QuickToggleRow(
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
private fun CompactLogRow(event: AccountabilityEventEntity) {
    val isUnlock = event.eventType == AccountabilityEventType.URGENT_UNLOCK ||
        event.eventType == AccountabilityEventType.SETTINGS_UNLOCK_OVERRIDE
    val timeText = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(event.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        border = BorderStroke(1.dp, Slate700)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.targetLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = buildString {
                        append(timeText)
                        if (!event.category.isNullOrBlank()) {
                            append(" · ")
                            append(event.category)
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isUnlock) GoldContainer else DangerContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isUnlock) "URGENT PASS" else "BLOCKED",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUnlock) GoldSoft else DangerRed
                )
            }
        }
    }
}
