package com.focusguard.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    /** 0 = always blocked, positive = daily max minutes */
    val dailyLimitMinutes: Int,
    val isEnabled: Boolean = true,
    val warningNotifiedDate: String? = null,
    val bonusMinutes: Int = 0,
    val bonusDate: String? = null,
    /** 0 = unlimited opens per day */
    val maxOpensPerDay: Int = 0,
    val bonusOpens: Int = 0,
    /** 0 = no mindful delay, otherwise 5/10/15s breathing gate before entering */
    val delayToOpenSeconds: Int = 0,
    /** Prompt "Why are you opening this?" once per visit */
    val intentPromptEnabled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_groups")
data class AppGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Combined daily allowance across all apps in the group (minutes). 0 = always blocked. */
    val dailyLimitMinutes: Int,
    val packagesCsv: String = "",
    val isEnabled: Boolean = true,
    val bonusMinutes: Int = 0,
    val bonusDate: String? = null
) {
    val packages: Set<String>
        get() = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "intent_logs")
data class IntentLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    /** WORK, MESSAGE, BREAK, BORED, HABIT, OTHER */
    val reason: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Bitmask: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64 */
    val daysMask: Int = 0b0011111,
    /** Minutes since midnight (0..1439) */
    val startMinute: Int = 9 * 60,
    /** Minutes since midnight (0..1439). If < startMinute, schedule spans overnight. */
    val endMinute: Int = 17 * 60,
    val packagesCsv: String = "",
    val isEnabled: Boolean = true,
    val strictMode: Boolean = false
) {
    val packages: Set<String>
        get() = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationMinutes: Int,
    val startedAt: Long,
    val endsAt: Long,
    val packagesCsv: String,
    val isActive: Boolean = true,
    val completed: Boolean = false
) {
    val packages: Set<String>
        get() = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "block_events")
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val reason: String,
    val blockedAt: Long = System.currentTimeMillis()
)
