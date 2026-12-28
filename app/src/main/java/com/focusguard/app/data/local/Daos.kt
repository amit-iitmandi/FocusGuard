package com.focusguard.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLimitDao {
    @Query("SELECT * FROM app_limits ORDER BY appLabel COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<AppLimitEntity>

    @Query("SELECT * FROM app_limits WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): AppLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppLimitEntity)

    @Delete
    suspend fun delete(entity: AppLimitEntity)

    @Query("DELETE FROM app_limits WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)

    @Query("UPDATE app_limits SET warningNotifiedDate = :date WHERE packageName = :pkg")
    suspend fun markWarned(pkg: String, date: String)

    @Query("UPDATE app_limits SET bonusMinutes = :minutes, bonusDate = :date WHERE packageName = :pkg")
    suspend fun setBonus(pkg: String, minutes: Int, date: String)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY endsAt DESC LIMIT 1")
    fun observeActive(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY endsAt DESC LIMIT 1")
    suspend fun getActiveOnce(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("UPDATE focus_sessions SET isActive = 0, completed = :completed WHERE id = :id")
    suspend fun finishSession(id: Long, completed: Boolean)

    @Query("UPDATE focus_sessions SET isActive = 0, completed = 0 WHERE isActive = 1")
    suspend fun cancelAllActive()
}

@Dao
interface BlockEventDao {
    @Query("SELECT COUNT(*) FROM block_events WHERE blockedAt >= :since")
    fun observeCountSince(since: Long): Flow<Int>

    @Query("SELECT * FROM block_events WHERE blockedAt >= :since ORDER BY blockedAt DESC LIMIT 30")
    fun observeRecentSince(since: Long): Flow<List<BlockEventEntity>>

    @Insert
    suspend fun insert(event: BlockEventEntity)
}
