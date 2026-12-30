package com.deepwork.blocker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockedAppEntity::class,
        AccountabilityEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DeepWorkDatabase : RoomDatabase() {
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun accountabilityDao(): AccountabilityDao

    companion object {
        @Volatile
        private var INSTANCE: DeepWorkDatabase? = null

        val DEFAULT_BLOCKED_APPS = listOf(
            BlockedAppEntity(
                packageName = "com.dts.freefireth",
                appName = "Garena Free Fire",
                isEnabled = true
            ),
            BlockedAppEntity(
                packageName = "com.dts.freefiremax",
                appName = "Free Fire MAX",
                isEnabled = true
            ),
            BlockedAppEntity(
                packageName = "com.snapchat.android",
                appName = "Snapchat",
                isEnabled = true
            )
        )

        fun getInstance(context: Context): DeepWorkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeepWorkDatabase::class.java,
                    "deepwork_blocker.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
