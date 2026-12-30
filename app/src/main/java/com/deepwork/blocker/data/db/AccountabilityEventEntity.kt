package com.deepwork.blocker.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

object AccountabilityEventType {
    const val BLOCKED_ATTEMPT = "BLOCKED_ATTEMPT"
    const val URGENT_UNLOCK = "URGENT_UNLOCK"
    const val SETTINGS_LOCK_BLOCKED = "SETTINGS_LOCK_BLOCKED"
    const val SETTINGS_UNLOCK_OVERRIDE = "SETTINGS_UNLOCK_OVERRIDE"
}

@Entity(tableName = "accountability_events")
data class AccountabilityEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String,
    val targetId: String,
    val targetLabel: String,
    val category: String? = null,
    val explanation: String? = null,
    val proofImagePath: String? = null,
    val proofReference: String? = null,
    val passExpiresAt: Long? = null
)
