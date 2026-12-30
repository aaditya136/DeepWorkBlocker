package com.deepwork.blocker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE isEnabled = 1")
    suspend fun getEnabledApps(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_apps")
    suspend fun getAllApps(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: BlockedAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(apps: List<BlockedAppEntity>)

    @Query("UPDATE blocked_apps SET isEnabled = :enabled WHERE packageName = :packageName")
    suspend fun setEnabled(packageName: String, enabled: Boolean)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface AccountabilityDao {
    @Query("SELECT * FROM accountability_events ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AccountabilityEventEntity>>

    @Query("SELECT * FROM accountability_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AccountabilityEventEntity>>

    @Query("SELECT COUNT(*) FROM accountability_events WHERE eventType = :eventType AND timestamp >= :sinceMillis")
    fun observeCountSince(eventType: String, sinceMillis: Long): Flow<Int>

    @Insert
    suspend fun insert(event: AccountabilityEventEntity): Long
}
