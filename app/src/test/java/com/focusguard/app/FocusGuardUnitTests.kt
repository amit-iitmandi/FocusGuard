package com.focusguard.app

import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.FocusSessionEntity
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.domain.BlockReason
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.security.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class FocusGuardUnitTests {

    @Test
    fun overnightSchedule_matchesBeforeAndAfterMidnight() {
        // Mon–Fri, 22:30 -> 07:00
        val bedtime = ScheduleEntity(
            id = 1,
            name = "Bedtime",
            daysMask = 0b0011111,
            startMinute = 22 * 60 + 30,
            endMinute = 7 * 60,
            packagesCsv = "com.instagram.android",
            isEnabled = true
        )

        // Friday 23:15 -> active
        assertTrue(BlockingRules.isScheduleActiveAt(bedtime, LocalDateTime.of(2026, 12, 25, 23, 15)))
        // Saturday 06:30 (spillover from Friday night!) -> active
        assertTrue(BlockingRules.isScheduleActiveAt(bedtime, LocalDateTime.of(2026, 12, 26, 6, 30)))
        // Saturday 07:00 -> ended
        assertFalse(BlockingRules.isScheduleActiveAt(bedtime, LocalDateTime.of(2026, 12, 26, 7, 0)))
        // Saturday 23:15 (Saturday not in Mon-Fri mask) -> inactive
        assertFalse(BlockingRules.isScheduleActiveAt(bedtime, LocalDateTime.of(2026, 12, 26, 23, 15)))
    }

    @Test
    fun dayBitmask_toggleAndFormat() {
        var mask = 0
        mask = BlockingRules.toggleDay(mask, DayOfWeek.MONDAY)
        mask = BlockingRules.toggleDay(mask, DayOfWeek.FRIDAY)
        assertTrue(BlockingRules.isDaySelected(mask, DayOfWeek.MONDAY))
        assertFalse(BlockingRules.isDaySelected(mask, DayOfWeek.TUESDAY))
        assertEquals("Mon, Fri", BlockingRules.formatDays(mask))
        assertEquals("Weekdays", BlockingRules.formatDays(0b0011111))
        assertEquals("Every day", BlockingRules.formatDays(0b1111111))
    }

    @Test
    fun evaluateBlock_prioritizesFocusOverScheduleOverLimit() {
        val nowMs = 1_000_000L
        val nowDt = LocalDateTime.of(2026, 12, 28, 10, 0) // Monday 10:00 AM
        val pkg = "com.google.android.youtube"

        val session = FocusSessionEntity(
            id = 1, label = "Deep Work", durationMinutes = 25,
            startedAt = nowMs - 60_000L, endsAt = nowMs + 24 * 60_000L,
            packagesCsv = pkg, isActive = true
        )
        val schedule = ScheduleEntity(
            id = 1, name = "Work Hours", daysMask = 0b0011111,
            startMinute = 9 * 60, endMinute = 17 * 60,
            packagesCsv = pkg, isEnabled = true, strictMode = true
        )
        val limit = AppLimitEntity(
            packageName = pkg, appLabel = "YouTube", dailyLimitMinutes = 30, isEnabled = true
        )

        // Focus wins over schedule and limit
        val d1 = BlockingRules.evaluateBlock(
            pkg, "com.focusguard.app", emptySet(), 35 * 60_000L,
            session, listOf(schedule), limit, nowMs, nowDt, "2026-12-28"
        )
        assertNotNull(d1)
        assertEquals(BlockReason.FOCUS_SESSION, d1!!.reason)

        // Schedule wins over limit when no focus session
        val d2 = BlockingRules.evaluateBlock(
            pkg, "com.focusguard.app", emptySet(), 35 * 60_000L,
            null, listOf(schedule), limit, nowMs, nowDt, "2026-12-28"
        )
        assertNotNull(d2)
        assertEquals(BlockReason.SCHEDULE, d2!!.reason)
        assertTrue(d2.strictMode)

        // Daily limit triggers when reached
        val d3 = BlockingRules.evaluateBlock(
            pkg, "com.focusguard.app", emptySet(), 30 * 60_000L,
            null, emptyList(), limit, nowMs, nowDt, "2026-12-28"
        )
        assertNotNull(d3)
        assertEquals(BlockReason.DAILY_LIMIT, d3!!.reason)

        // Essential apps are never blocked
        val d4 = BlockingRules.evaluateBlock(
            "com.android.phone", "com.focusguard.app", setOf("com.android.phone"),
            999 * 60_000L, session, listOf(schedule), limit, nowMs, nowDt, "2026-12-28"
        )
        assertNull(d4)
    }

    @Test
    fun bonusMinutes_extendOnlyForSameDay() {
        val limit = AppLimitEntity(
            packageName = "com.test", appLabel = "Test",
            dailyLimitMinutes = 30, bonusMinutes = 5, bonusDate = "2026-12-28"
        )
        assertEquals(35, BlockingRules.effectiveLimitMinutes(limit, "2026-12-28"))
        assertEquals(30, BlockingRules.effectiveLimitMinutes(limit, "2026-12-29"))
    }

    @Test
    fun warningThreshold_triggersOnceWithinFiveMinutes() {
        val limit = AppLimitEntity(
            packageName = "com.test", appLabel = "Test", dailyLimitMinutes = 30, isEnabled = true
        )
        assertFalse(BlockingRules.shouldSendWarning(limit, 24 * 60_000L, "2026-12-28"))
        assertTrue(BlockingRules.shouldSendWarning(limit, 26 * 60_000L, "2026-12-28"))
        assertFalse(BlockingRules.shouldSendWarning(limit, 30 * 60_000L, "2026-12-28"))
        assertFalse(
            BlockingRules.shouldSendWarning(
                limit.copy(warningNotifiedDate = "2026-12-28"), 26 * 60_000L, "2026-12-28"
            )
        )
    }

    @Test
    fun pinHasher_worksCorrectly() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin("7391", salt)
        assertTrue(PinHasher.verifyPin("7391", salt, hash))
        assertFalse(PinHasher.verifyPin("7392", salt, hash))
        assertTrue(PinHasher.isValidPin("1234"))
        assertFalse(PinHasher.isValidPin("12"))
    }
}
