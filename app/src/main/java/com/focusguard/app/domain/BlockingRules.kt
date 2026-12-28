package com.focusguard.app.domain

import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.FocusSessionEntity
import com.focusguard.app.data.local.ScheduleEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

enum class BlockReason(val key: String, val title: String) {
    FOCUS_SESSION("FOCUS_SESSION", "Focus session active"),
    SCHEDULE("SCHEDULE", "Scheduled block"),
    DAILY_LIMIT("DAILY_LIMIT", "Daily limit reached")
}

data class BlockDecision(
    val packageName: String,
    val reason: BlockReason,
    val label: String,
    val detail: String,
    val strictMode: Boolean = false,
    val remainingMillis: Long = 0L
)

object BlockingRules {
    /** Bitmask value for Java DayOfWeek (Mon=1 .. Sun=64). */
    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun isDaySelected(daysMask: Int, dayOfWeek: DayOfWeek): Boolean =
        (daysMask and dayBit(dayOfWeek)) != 0

    fun toggleDay(daysMask: Int, dayOfWeek: DayOfWeek): Int =
        daysMask xor dayBit(dayOfWeek)

    fun formatDays(daysMask: Int): String {
        return when (daysMask) {
            0b1111111 -> "Every day"
            0b0011111 -> "Weekdays"
            0b1100000 -> "Weekends"
            0 -> "No days"
            else -> {
                val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                labels.filterIndexed { i, _ -> (daysMask and (1 shl i)) != 0 }.joinToString(", ")
            }
        }
    }

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val clamped = ((minuteOfDay % 1440) + 1440) % 1440
        val h24 = clamped / 60
        val m = clamped % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%d:%02d %s".format(h12, m, amPm)
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            totalMinutes == 0L && millis > 1000L -> "<1m"
            else -> "${mins}m"
        }
    }

    fun formatDurationMinutes(minutes: Int): String {
        if (minutes <= 0) return "Always blocked"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    /**
     * Checks whether [schedule] is active at [dateTime], correctly handling
     * overnight spans (e.g. 22:30 to 07:00) by checking yesterday's day bit after midnight.
     */
    fun isScheduleActiveAt(schedule: ScheduleEntity, dateTime: LocalDateTime): Boolean {
        if (!schedule.isEnabled) return false
        val currentMinute = dateTime.hour * 60 + dateTime.minute
        val today = dateTime.dayOfWeek
        val yesterday = today.minus(1)

        return if (schedule.startMinute <= schedule.endMinute) {
            if (schedule.startMinute == schedule.endMinute) return false
            isDaySelected(schedule.daysMask, today) &&
                currentMinute >= schedule.startMinute &&
                currentMinute < schedule.endMinute
        } else {
            // Overnight: active either from startMinute..23:59 on start day,
            // OR 00:00..endMinute on the following morning.
            (isDaySelected(schedule.daysMask, today) && currentMinute >= schedule.startMinute) ||
                (isDaySelected(schedule.daysMask, yesterday) && currentMinute < schedule.endMinute)
        }
    }

    /** Returns minutes remaining until the active schedule ends (approx). */
    fun minutesUntilScheduleEnds(schedule: ScheduleEntity, dateTime: LocalDateTime): Int {
        val nowMin = dateTime.hour * 60 + dateTime.minute
        return if (schedule.endMinute > nowMin) {
            schedule.endMinute - nowMin
        } else {
            (1440 - nowMin) + schedule.endMinute
        }
    }

    /** Computes effective allowed minutes for today including any same-day bonus snooze. */
    fun effectiveLimitMinutes(limit: AppLimitEntity, todayKey: String): Int {
        val bonus = if (limit.bonusDate == todayKey) limit.bonusMinutes else 0
        return limit.dailyLimitMinutes + bonus
    }

    /**
     * Evaluates whether [packageName] should be blocked right now.
     * Priority: Focus Session > Schedule > Daily Limit.
     */
    fun evaluateBlock(
        packageName: String,
        selfPackageName: String,
        essentialPackages: Set<String>,
        usedTodayMillis: Long,
        activeSession: FocusSessionEntity?,
        schedules: List<ScheduleEntity>,
        limit: AppLimitEntity?,
        nowMillis: Long,
        nowDateTime: LocalDateTime,
        todayKey: String = LocalDate.now().toString()
    ): BlockDecision? {
        if (packageName.isBlank() || packageName == selfPackageName || packageName in essentialPackages) {
            return null
        }

        // 1. Active Focus Session
        if (activeSession != null && activeSession.isActive && activeSession.endsAt > nowMillis) {
            if (packageName in activeSession.packages) {
                val remaining = activeSession.endsAt - nowMillis
                return BlockDecision(
                    packageName = packageName,
                    reason = BlockReason.FOCUS_SESSION,
                    label = activeSession.label,
                    detail = "${formatDuration(remaining)} remaining in focus session",
                    strictMode = false,
                    remainingMillis = remaining
                )
            }
        }

        // 2. Active Schedule
        for (schedule in schedules) {
            if (packageName in schedule.packages && isScheduleActiveAt(schedule, nowDateTime)) {
                val minsLeft = minutesUntilScheduleEnds(schedule, nowDateTime)
                return BlockDecision(
                    packageName = packageName,
                    reason = BlockReason.SCHEDULE,
                    label = schedule.name,
                    detail = "Blocked until ${formatMinutesOfDay(schedule.endMinute)} (${formatDurationMinutes(minsLeft)} left)",
                    strictMode = schedule.strictMode,
                    remainingMillis = minsLeft * 60_000L
                )
            }
        }

        // 3. Daily Usage Limit
        if (limit != null && limit.isEnabled) {
            val allowedMinutes = effectiveLimitMinutes(limit, todayKey)
            if (allowedMinutes <= 0) {
                return BlockDecision(
                    packageName = packageName,
                    reason = BlockReason.DAILY_LIMIT,
                    label = "Blocked all day",
                    detail = "You set ${limit.appLabel} as blocked for today",
                    strictMode = false
                )
            }
            val allowedMillis = allowedMinutes * 60_000L
            if (usedTodayMillis >= allowedMillis) {
                return BlockDecision(
                    packageName = packageName,
                    reason = BlockReason.DAILY_LIMIT,
                    label = "Daily limit reached",
                    detail = "Used ${formatDuration(usedTodayMillis)} of your ${formatDurationMinutes(allowedMinutes)} daily limit",
                    strictMode = false
                )
            }
        }

        return null
    }

    /** Returns true if a "5 minutes left" warning notification should fire now. */
    fun shouldSendWarning(
        limit: AppLimitEntity,
        usedTodayMillis: Long,
        todayKey: String,
        warningThresholdMinutes: Int = 5
    ): Boolean {
        if (!limit.isEnabled) return false
        if (limit.warningNotifiedDate == todayKey) return false
        val allowedMinutes = effectiveLimitMinutes(limit, todayKey)
        if (allowedMinutes <= warningThresholdMinutes) return false
        val allowedMillis = allowedMinutes * 60_000L
        val warnAtMillis = allowedMillis - warningThresholdMinutes * 60_000L
        return usedTodayMillis in warnAtMillis until allowedMillis
    }
}
