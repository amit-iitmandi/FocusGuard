package com.focusguard.app.data.repository

import com.focusguard.app.data.local.AppLimitDao
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.BlockEventDao
import com.focusguard.app.data.local.BlockEventEntity
import com.focusguard.app.data.local.FocusSessionDao
import com.focusguard.app.data.local.FocusSessionEntity
import com.focusguard.app.data.local.ScheduleDao
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class FocusRepository(
    private val limitDao: AppLimitDao,
    private val scheduleDao: ScheduleDao,
    private val sessionDao: FocusSessionDao,
    private val eventDao: BlockEventDao
) {
    fun observeLimits(): Flow<List<AppLimitEntity>> = limitDao.observeAll()
    fun observeSchedules(): Flow<List<ScheduleEntity>> = scheduleDao.observeAll()
    fun observeActiveSession(): Flow<FocusSessionEntity?> = sessionDao.observeActive()
    fun observeRecentSessions(): Flow<List<FocusSessionEntity>> = sessionDao.observeRecent()
    fun observeBlockedTodayCount(): Flow<Int> = eventDao.observeCountSince(UsageTracker.startOfTodayMillis())

    suspend fun getEnabledLimitsOnce(): List<AppLimitEntity> = limitDao.getEnabledOnce()
    suspend fun getLimitForPackage(pkg: String): AppLimitEntity? = limitDao.getByPackage(pkg)
    suspend fun getEnabledSchedulesOnce(): List<ScheduleEntity> = scheduleDao.getEnabledOnce()
    suspend fun getActiveSessionOnce(): FocusSessionEntity? = sessionDao.getActiveOnce()

    suspend fun saveLimit(pkg: String, label: String, dailyLimitMinutes: Int, enabled: Boolean = true) {
        val existing = limitDao.getByPackage(pkg)
        limitDao.upsert(
            AppLimitEntity(
                packageName = pkg,
                appLabel = label,
                dailyLimitMinutes = dailyLimitMinutes.coerceAtLeast(0),
                isEnabled = enabled,
                warningNotifiedDate = existing?.warningNotifiedDate,
                bonusMinutes = existing?.bonusMinutes ?: 0,
                bonusDate = existing?.bonusDate,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleLimitEnabled(limit: AppLimitEntity, enabled: Boolean) {
        limitDao.upsert(limit.copy(isEnabled = enabled, updatedAt = System.currentTimeMillis()))
    }

    suspend fun removeLimit(pkg: String) = limitDao.deleteByPackage(pkg)

    suspend fun markWarningNotified(pkg: String, dateKey: String) = limitDao.markWarned(pkg, dateKey)

    suspend fun grantBonusMinutes(pkg: String, addMinutes: Int) {
        val today = LocalDate.now().toString()
        val existing = limitDao.getByPackage(pkg) ?: return
        val currentBonus = if (existing.bonusDate == today) existing.bonusMinutes else 0
        limitDao.setBonus(pkg, currentBonus + addMinutes, today)
    }

    // Schedules
    suspend fun saveSchedule(schedule: ScheduleEntity): Long = scheduleDao.upsert(schedule)
    suspend fun toggleSchedule(schedule: ScheduleEntity, enabled: Boolean) {
        scheduleDao.update(schedule.copy(isEnabled = enabled))
    }
    suspend fun deleteSchedule(schedule: ScheduleEntity) = scheduleDao.delete(schedule)

    // Focus sessions
    suspend fun startFocusSession(label: String, durationMinutes: Int, packages: Set<String>): Long {
        sessionDao.cancelAllActive()
        val now = System.currentTimeMillis()
        return sessionDao.insert(
            FocusSessionEntity(
                label = label.ifBlank { "Focus Session" },
                durationMinutes = durationMinutes.coerceAtLeast(1),
                startedAt = now,
                endsAt = now + durationMinutes * 60_000L,
                packagesCsv = packages.joinToString(","),
                isActive = true,
                completed = false
            )
        )
    }

    suspend fun finishSession(id: Long, completed: Boolean) = sessionDao.finishSession(id, completed)
    suspend fun stopAllSessions() = sessionDao.cancelAllActive()

    // Block events
    suspend fun logBlockEvent(pkg: String, label: String, reason: String) {
        eventDao.insert(BlockEventEntity(packageName = pkg, appLabel = label, reason = reason))
    }

    suspend fun seedDefaultSchedulesIfEmpty() {
        val existing = scheduleDao.getEnabledOnce()
        if (existing.isNotEmpty()) return
        scheduleDao.upsert(
            ScheduleEntity(
                name = "Work Hours",
                daysMask = 0b0011111, // Mon-Fri
                startMinute = 9 * 60,
                endMinute = 17 * 60,
                packagesCsv = "",
                isEnabled = false,
                strictMode = false
            )
        )
        scheduleDao.upsert(
            ScheduleEntity(
                name = "Bedtime Wind-Down",
                daysMask = 0b1111111, // Every day
                startMinute = 22 * 60 + 30,
                endMinute = 7 * 60,
                packagesCsv = "",
                isEnabled = false,
                strictMode = true
            )
        )
    }
}
