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

    @Query("UPDATE app_limits SET bonusOpens = :opens, bonusDate = :date WHERE packageName = :pkg")
    suspend fun setBonusOpens(pkg: String, opens: Int, date: String)

    @Query("DELETE FROM app_limits")
    suspend fun deleteAll()
}

@Dao
interface AppGroupDao {
    @Query("SELECT * FROM app_groups ORDER BY id ASC")
    fun observeAll(): Flow<List<AppGroupEntity>>

    @Query("SELECT * FROM app_groups WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<AppGroupEntity>

    @Query("SELECT * FROM app_groups ORDER BY id ASC")
    suspend fun getAllOnce(): List<AppGroupEntity>

    @Query("SELECT * FROM app_groups WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AppGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(group: AppGroupEntity): Long

    @Update
    suspend fun update(group: AppGroupEntity)

    @Delete
    suspend fun delete(group: AppGroupEntity)

    @Query("UPDATE app_groups SET bonusMinutes = :minutes, bonusDate = :date WHERE id = :id")
    suspend fun setBonus(id: Long, minutes: Int, date: String)

    @Query("DELETE FROM app_groups")
    suspend fun deleteAll()
}

data class IntentReasonCount(
    val reason: String,
    val count: Int
)

@Dao
interface IntentLogDao {
    @Query("SELECT * FROM intent_logs WHERE createdAt >= :since ORDER BY createdAt DESC LIMIT 100")
    fun observeSince(since: Long): Flow<List<IntentLogEntity>>

    @Query("SELECT reason, COUNT(*) as count FROM intent_logs WHERE createdAt >= :since GROUP BY reason ORDER BY count DESC")
    fun observeCountsSince(since: Long): Flow<List<IntentReasonCount>>

    @Insert
    suspend fun insert(entry: IntentLogEntity)

    @Query("DELETE FROM intent_logs")
    suspend fun deleteAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY id ASC")
    suspend fun getAllOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY endsAt DESC LIMIT 1")
    fun observeActive(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE isActive = 1 ORDER BY endsAt DESC LIMIT 1")
    suspend fun getActiveOnce(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM focus_sessions WHERE completed = 1 AND startedAt >= :since")
    fun observeCompletedMinutesSince(since: Long): Flow<Int>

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
