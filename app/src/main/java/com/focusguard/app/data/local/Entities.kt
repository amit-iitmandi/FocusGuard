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
    val updatedAt: Long = System.currentTimeMillis()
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
