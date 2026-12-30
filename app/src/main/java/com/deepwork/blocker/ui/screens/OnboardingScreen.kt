package com.deepwork.blocker.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.deepwork.blocker.util.PermissionUtils

@Composable
fun OnboardingScreen(
    permissionStatus: PermissionStatus,
    onContinueToDashboard: () -> Unit,
    isStandaloneTab: Boolean = false
) {
    val context = LocalContext.current
    val grantedCount = listOf(
        permissionStatus.usageAccessGranted,
        permissionStatus.overlayGranted,
        permissionStatus.accessibilityGranted
    ).count { it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate950)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(GoldContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "System Permissions Setup",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "$grantedCount of 3 core permissions enabled",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (permissionStatus.allGranted) SuccessEmerald else GoldSoft
                )
            }
        }

        Text(
            text = "Grant these three Android permissions so DeepWork Blocker can track your daily allowance, block Reels/Shorts inside apps, and lock distractions with zero loopholes.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )

        PermissionStepCard(
            stepNumber = 1,
            title = "Usage Access",
            permissionCode = "PACKAGE_USAGE_STATS",
            description = "Measures daily screen time across restricted apps so your combined quota resets at midnight and locks at 00:00.",
            icon = Icons.Rounded.QueryStats,
            isGranted = permissionStatus.usageAccessGranted,
            onActionClick = { PermissionUtils.openUsageAccessSettings(context) }
        )

        PermissionStepCard(
            stepNumber = 2,
            title = "Display Over Other Apps",
            permissionCode = "SYSTEM_ALERT_WINDOW",
            description = "Shows the full-screen Deep Work blocking screen and the Urgent Unlock (With Proof) gate over blocked apps.",
            icon = Icons.Rounded.Layers,
            isGranted = permissionStatus.overlayGranted,
            onActionClick = { PermissionUtils.openOverlaySettings(context) }
        )

        PermissionStepCard(
            stepNumber = 3,
            title = "Accessibility Service",
            permissionCode = "DeepWork Focus Guard",
            description = "Detects Instagram Reels and YouTube Shorts tabs/players to kick you back instantly while keeping DMs, posts, and long-form videos open.",
            icon = Icons.Rounded.AccessibilityNew,
            isGranted = permissionStatus.accessibilityGranted,
            onActionClick = { PermissionUtils.openAccessibilitySettings(context) }
        )

        if (!isStandaloneTab) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onContinueToDashboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (permissionStatus.allGranted) GoldAccent else Slate800,
                    contentColor = if (permissionStatus.allGranted) Slate950 else TextPrimary
                )
            ) {
                Text(
                    text = if (permissionStatus.allGranted) {
                        "Enter Deep Work Dashboard"
                    } else {
                        "Continue to Dashboard ($grantedCount/3 Ready)"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    stepNumber: Int,
    title: String,
    permissionCode: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    onActionClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        border = BorderStroke(
            width = 1.dp,
            color = if (isGranted) SuccessEmerald.copy(alpha = 0.5f) else Slate700
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isGranted) SuccessContainer else GoldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isGranted) Icons.Rounded.CheckCircle else icon,
                            contentDescription = null,
                            tint = if (isGranted) SuccessEmerald else GoldAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Step $stepNumber · $title",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = permissionCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isGranted) SuccessContainer else GoldContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isGranted) "ACTIVE" else "REQUIRED",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isGranted) SuccessEmerald else GoldSoft
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )

            if (!isGranted) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onActionClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldAccent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldSoft)
                ) {
                    Text("Open Android Settings", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
