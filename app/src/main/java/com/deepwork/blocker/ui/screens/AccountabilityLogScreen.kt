package com.deepwork.blocker.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepwork.blocker.data.db.AccountabilityEventEntity
import com.deepwork.blocker.data.db.AccountabilityEventType
import com.deepwork.blocker.ui.theme.DangerContainer
import com.deepwork.blocker.ui.theme.DangerRed
import com.deepwork.blocker.ui.theme.GoldAccent
import com.deepwork.blocker.ui.theme.GoldContainer
import com.deepwork.blocker.ui.theme.GoldSoft
import com.deepwork.blocker.ui.theme.Slate700
import com.deepwork.blocker.ui.theme.Slate800
import com.deepwork.blocker.ui.theme.Slate950
import com.deepwork.blocker.ui.theme.SuccessEmerald
import com.deepwork.blocker.ui.theme.TextMuted
import com.deepwork.blocker.ui.theme.TextPrimary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    UNLOCKS("Urgent Unlocks")
}

@Composable
fun AccountabilityLogScreen(
    events: List<AccountabilityEventEntity>
) {
    var filter by remember { mutableStateOf(LogFilter.ALL) }

    val filteredEvents = remember(events, filter) {
        when (filter) {
            LogFilter.ALL -> events
            LogFilter.BLOCKED -> events.filter {
                it.eventType == AccountabilityEventType.BLOCKED_ATTEMPT ||
                    it.eventType == AccountabilityEventType.SETTINGS_LOCK_BLOCKED
            }
            LogFilter.UNLOCKS -> events.filter {
                it.eventType == AccountabilityEventType.URGENT_UNLOCK ||
                    it.eventType == AccountabilityEventType.SETTINGS_UNLOCK_OVERRIDE
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate950)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Accountability Log",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )
        Text(
            text = "Permanent Room Database audit trail of blocked attempts and proof-verified unlocks.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted
        )

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = { Text(option.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldContainer,
                        selectedLabelColor = GoldSoft,
                        containerColor = Slate800,
                        labelColor = TextMuted
                    )
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filteredEvents.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = SuccessEmerald,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "No events recorded for this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredEvents, key = { it.id }) { event ->
                    AccountabilityEventCard(event = event)
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun AccountabilityEventCard(event: AccountabilityEventEntity) {
    val isUnlock = event.eventType == AccountabilityEventType.URGENT_UNLOCK ||
        event.eventType == AccountabilityEventType.SETTINGS_UNLOCK_OVERRIDE
    val formattedTime = remember(event.timestamp) {
        SimpleDateFormat("EEE, MMM dd · hh:mm:ss a", Locale.getDefault()).format(Date(event.timestamp))
    }
    val thumbnail: ImageBitmap? = remember(event.proofImagePath) {
        decodeThumbnail(event.proofImagePath)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Slate800),
        border = BorderStroke(1.dp, if (isUnlock) GoldAccent.copy(alpha = 0.5f) else Slate700)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.targetLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = formattedTime,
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
                        text = when (event.eventType) {
                            AccountabilityEventType.URGENT_UNLOCK -> "10-MIN PASS"
                            AccountabilityEventType.SETTINGS_UNLOCK_OVERRIDE -> "SETTINGS OVERRIDE"
                            AccountabilityEventType.SETTINGS_LOCK_BLOCKED -> "LOCK ENFORCED"
                            else -> "BLOCKED"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUnlock) GoldSoft else DangerRed
                    )
                }
            }

            if (!event.category.isNullOrBlank()) {
                Text(
                    text = "Category: ${event.category}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldSoft
                )
            }

            if (!event.explanation.isNullOrBlank()) {
                Text(
                    text = event.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }

            if (!event.proofReference.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = GoldSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = event.proofReference,
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldSoft
                    )
                }
            }

            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = "Proof image thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

private fun decodeThumbnail(path: String?): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 512 || bounds.outHeight / sampleSize > 512) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()
}
