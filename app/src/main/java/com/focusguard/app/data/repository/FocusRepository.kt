package com.focusguard.app.data.repository

import com.focusguard.app.data.backup.FocusBackup
import com.focusguard.app.data.backup.FocusBackupManager
import com.focusguard.app.data.backup.RestoreSummary
import com.focusguard.app.data.local.AppGroupDao
import com.focusguard.app.data.local.AppGroupEntity
import com.focusguard.app.data.local.AppLimitDao
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.BlockEventDao
import com.focusguard.app.data.local.BlockEventEntity
import com.focusguard.app.data.local.FocusSessionDao
import com.focusguard.app.data.local.FocusSessionEntity
import com.focusguard.app.data.local.IntentLogDao
import com.focusguard.app.data.local.IntentLogEntity
import com.focusguard.app.data.local.IntentReasonCount
import com.focusguard.app.data.local.ScheduleDao
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class FocusRepository(
    private val limitDao: AppLimitDao,
    private val groupDao: AppGroupDao,
    private val intentDao: IntentLogDao,
    private val scheduleDao: ScheduleDao,
    private val sessionDao: FocusSessionDao,
    private val eventDao: BlockEventDao
) {
    fun observeLimits(): Flow<List<AppLimitEntity>> = limitDao.observeAll()
    fun observeGroups(): Flow<List<AppGroupEntity>> = groupDao.observeAll()
    fun observeSchedules(): Flow<List<ScheduleEntity>> = scheduleDao.observeAll()
    fun observeActiveSession(): Flow<FocusSessionEntity?> = sessionDao.observeActive()
    fun observeRecentSessions(): Flow<List<FocusSessionEntity>> = sessionDao.observeRecent()
    fun observeBlockedTodayCount(): Flow<Int> = eventDao.observeCountSince(UsageTracker.startOfTodayMillis())
    fun observeIntentCountsSince(since: Long): Flow<List<IntentReasonCount>> = intentDao.observeCountsSince(since)
    fun observeCompletedFocusMinutesSince(since: Long): Flow<Int> = sessionDao.observeCompletedMinutesSince(since)

    suspend fun getEnabledLimitsOnce(): List<AppLimitEntity> = limitDao.getEnabledOnce()
    suspend fun getLimitForPackage(pkg: String): AppLimitEntity? = limitDao.getByPackage(pkg)
    suspend fun getEnabledGroupsOnce(): List<AppGroupEntity> = groupDao.getEnabledOnce()
    suspend fun getEnabledSchedulesOnce(): List<ScheduleEntity> = scheduleDao.getEnabledOnce()
    suspend fun getActiveSessionOnce(): FocusSessionEntity? = sessionDao.getActiveOnce()

    suspend fun saveLimit(
        pkg: String,
        label: String,
        dailyLimitMinutes: Int,
        enabled: Boolean = true,
        maxOpensPerDay: Int? = null,
        delayToOpenSeconds: Int? = null,
        intentPromptEnabled: Boolean? = null
    ) {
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
                maxOpensPerDay = (maxOpensPerDay ?: existing?.maxOpensPerDay ?: 0).coerceAtLeast(0),
                bonusOpens = existing?.bonusOpens ?: 0,
                delayToOpenSeconds = (delayToOpenSeconds ?: existing?.delayToOpenSeconds ?: 0).coerceIn(0, 30),
                intentPromptEnabled = intentPromptEnabled ?: existing?.intentPromptEnabled ?: false,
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

    suspend fun grantBonusOpen(pkg: String, addOpens: Int = 1) {
        val today = LocalDate.now().toString()
        val existing = limitDao.getByPackage(pkg) ?: return
        val currentBonus = if (existing.bonusDate == today) existing.bonusOpens else 0
        limitDao.setBonusOpens(pkg, currentBonus + addOpens, today)
    }

    // Shared App Groups
    suspend fun saveGroup(group: AppGroupEntity): Long = groupDao.upsert(group)
    suspend fun toggleGroup(group: AppGroupEntity, enabled: Boolean) {
        groupDao.update(group.copy(isEnabled = enabled))
    }
    suspend fun deleteGroup(group: AppGroupEntity) = groupDao.delete(group)
    suspend fun grantGroupBonusMinutes(groupId: Long, addMinutes: Int) {
        val today = LocalDate.now().toString()
        val existing = groupDao.getById(groupId) ?: return
        val currentBonus = if (existing.bonusDate == today) existing.bonusMinutes else 0
        groupDao.setBonus(groupId, currentBonus + addMinutes, today)
    }

    // Intent logs
    suspend fun logIntent(pkg: String, label: String, reason: String) {
        intentDao.insert(IntentLogEntity(packageName = pkg, appLabel = label, reason = reason))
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

    // Local JSON Backup & Restore
    suspend fun exportBackupJson(prefs: FocusPreferences): String {
        val limits = limitDao.observeAll().first()
        val groups = groupDao.getAllOnce()
        val schedules = scheduleDao.getAllOnce()
        return FocusBackupManager.exportToJson(limits, groups, schedules, prefs)
    }

    suspend fun restoreBackup(backup: FocusBackup, replaceExisting: Boolean): RestoreSummary {
        if (replaceExisting) {
            limitDao.deleteAll()
            groupDao.deleteAll()
            scheduleDao.deleteAll()
        }
        backup.limits.forEach { l ->
            limitDao.upsert(
                AppLimitEntity(
                    packageName = l.packageName,
                    appLabel = l.appLabel,
                    dailyLimitMinutes = l.dailyLimitMinutes.coerceAtLeast(0),
                    isEnabled = l.isEnabled,
                    maxOpensPerDay = l.maxOpensPerDay.coerceAtLeast(0),
                    delayToOpenSeconds = l.delayToOpenSeconds.coerceIn(0, 30),
                    intentPromptEnabled = l.intentPromptEnabled
                )
            )
        }
        backup.groups.forEach { g ->
            groupDao.upsert(
                AppGroupEntity(
                    name = g.name,
                    dailyLimitMinutes = g.dailyLimitMinutes.coerceAtLeast(0),
                    packagesCsv = g.packagesCsv,
                    isEnabled = g.isEnabled
                )
            )
        }
        backup.schedules.forEach { s ->
            scheduleDao.upsert(
                ScheduleEntity(
                    name = s.name,
                    daysMask = s.daysMask,
                    startMinute = s.startMinute,
                    endMinute = s.endMinute,
                    packagesCsv = s.packagesCsv,
                    isEnabled = s.isEnabled,
                    strictMode = s.strictMode
                )
            )
        }
        return RestoreSummary(
            limitsRestored = backup.limits.size,
            groupsRestored = backup.groups.size,
            schedulesRestored = backup.schedules.size
        )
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

    suspend fun seedDefaultGroupsIfEmpty() {
        val existing = groupDao.getAllOnce()
        if (existing.isNotEmpty()) return
        groupDao.upsert(
            AppGroupEntity(
                name = "Social Media",
                dailyLimitMinutes = 45,
                packagesCsv = "",
                isEnabled = false
            )
        )
        groupDao.upsert(
            AppGroupEntity(
                name = "Video & Streams",
                dailyLimitMinutes = 60,
                packagesCsv = "",
                isEnabled = false
            )
        )
    }
}
