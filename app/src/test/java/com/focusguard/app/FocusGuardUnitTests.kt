package com.focusguard.app

import com.focusguard.app.data.backup.FocusBackupManager
import com.focusguard.app.data.local.AppGroupEntity
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.FocusSessionEntity
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.domain.BlockReason
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.ForegroundResolver
import com.focusguard.app.domain.NudgeMessages
import com.focusguard.app.domain.NudgeTone
import com.focusguard.app.domain.SimpleEventType
import com.focusguard.app.domain.SimpleUsageEvent
import com.focusguard.app.domain.UnlockChallenge
import com.focusguard.app.domain.UnlockChallenges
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

    @Test
    fun foregroundResolver_recentsAndReturnToBlockedApp() {
        val yt = "com.google.android.youtube"
        val launcher = "com.google.android.apps.nexuslauncher"

        // Open YouTube -> open Recents -> tap YouTube again
        val events = listOf(
            SimpleUsageEvent(yt, "MainActivity", SimpleEventType.RESUMED, 100),
            SimpleUsageEvent(yt, "MainActivity", SimpleEventType.PAUSED, 200),
            SimpleUsageEvent(launcher, "RecentsActivity", SimpleEventType.RESUMED, 210),
            SimpleUsageEvent(launcher, "RecentsActivity", SimpleEventType.PAUSED, 300),
            SimpleUsageEvent(yt, "MainActivity", SimpleEventType.RESUMED, 310),
            SimpleUsageEvent(launcher, "RecentsActivity", SimpleEventType.STOPPED, 320)
        )
        assertEquals(yt, ForegroundResolver.resolve(events))
    }

    @Test
    fun foregroundResolver_ignoresPhantomLauncherAfterPauseAndHandlesScreenOff() {
        val yt = "com.google.android.youtube"
        val launcher = "com.sec.android.app.launcher"

        // User cancels Recents swipe back into YouTube (launcher resumed then paused)
        val events = listOf(
            SimpleUsageEvent(yt, "Main", SimpleEventType.RESUMED, 100),
            SimpleUsageEvent(launcher, "Recents", SimpleEventType.RESUMED, 150),
            SimpleUsageEvent(launcher, "Recents", SimpleEventType.PAUSED, 180)
        )
        assertEquals(yt, ForegroundResolver.resolve(events))

        // Screen turns off -> null
        val offEvents = events + SimpleUsageEvent("android", "", SimpleEventType.SCREEN_OFF, 250)
        assertNull(ForegroundResolver.resolve(offEvents, fallbackPkg = yt))

        // Notification shade ignored
        val shadeEvents = listOf(
            SimpleUsageEvent(yt, "Main", SimpleEventType.RESUMED, 100),
            SimpleUsageEvent("com.android.systemui", "Shade", SimpleEventType.RESUMED, 140)
        )
        assertEquals(yt, ForegroundResolver.resolve(shadeEvents))
    }

    @Test
    fun nudgeMessages_supportsCustomPlaceholdersAndFallback() {
        val custom = NudgeMessages.buildCheckIn(
            tone = NudgeTone.CUSTOM,
            customTemplate = "Hey, close {app} — that's {time}!",
            appLabel = "YouTube",
            minutes = 25
        )
        assertEquals("Hey, close YouTube — that's 25m!", custom.body)

        val fallback = NudgeMessages.buildCheckIn(
            tone = NudgeTone.CUSTOM,
            customTemplate = "   ",
            appLabel = "Instagram",
            minutes = 20,
            seed = 0
        )
        assertTrue(fallback.body.contains("Instagram"))
        assertTrue(fallback.body.contains("20m"))

        val quote = NudgeMessages.buildOverlayQuote(
            tone = NudgeTone.CUSTOM,
            customTemplate = "Finish your chapter before {app}",
            appLabel = "YouTube"
        )
        assertEquals("Finish your chapter before YouTube", quote)
    }

    @Test
    fun unlockChallenges_generateAndVerifyAllTypes() {
        val math = UnlockChallenges.generate(ChallengeType.MATH, seed = 42) as UnlockChallenge.MathChallenge
        assertTrue(UnlockChallenges.verifyMath(math, math.answer.toString()))
        assertTrue(UnlockChallenges.verifyMath(math, "  ${math.answer}  "))
        assertFalse(UnlockChallenges.verifyMath(math, "${math.answer + 1}"))

        val seq = UnlockChallenges.generate(ChallengeType.SEQUENCE, seed = 7) as UnlockChallenge.SequenceChallenge
        assertEquals(6, seq.numbers.size)
        assertEquals(6, seq.numbers.toSet().size)
        assertTrue(UnlockChallenges.isSequenceTapCorrect(seq, 0, seq.sorted[0]))
        assertFalse(UnlockChallenges.isSequenceTapCorrect(seq, 0, seq.sorted[1]))

        val typing = UnlockChallenges.generate(ChallengeType.TYPING, seed = 3) as UnlockChallenge.TypingChallenge
        assertTrue(UnlockChallenges.verifyTyping(typing, "  ${typing.phrase.uppercase()}  "))
        assertFalse(UnlockChallenges.verifyTyping(typing, "wrong phrase"))

        // Mixed rotates across distinct types
        val mixedTypes = (0..2).map { UnlockChallenges.generate(ChallengeType.MIXED, it)::class }.toSet()
        assertEquals(3, mixedTypes.size)
    }

    @Test
    fun sharedGroupBudget_triggersOnCombinedUsageAndRespectsBonus() {
        val nowMs = 1_000_000L
        val nowDt = LocalDateTime.of(2026, 12, 30, 14, 0)
        val group = AppGroupEntity(
            id = 10L,
            name = "Social Media",
            dailyLimitMinutes = 45,
            packagesCsv = "com.instagram.android,com.google.android.youtube,com.reddit.frontpage",
            isEnabled = true
        )
        val usage = mapOf(
            "com.instagram.android" to 25 * 60_000L,
            "com.google.android.youtube" to 22 * 60_000L
        )
        val decision = BlockingRules.evaluateBlock(
            packageName = "com.instagram.android",
            selfPackageName = "com.focusguard.app",
            essentialPackages = emptySet(),
            usedTodayMillis = 25 * 60_000L,
            activeSession = null,
            schedules = emptyList(),
            limit = null,
            nowMillis = nowMs,
            nowDateTime = nowDt,
            todayKey = "2026-12-30",
            groups = listOf(group),
            usageByPkg = usage
        )
        assertNotNull(decision)
        assertEquals(BlockReason.GROUP_LIMIT, decision!!.reason)
        assertEquals(10L, decision.groupId)

        // Same-day +5m bonus unlocks combined 47m < 50m
        val bonused = group.copy(bonusMinutes = 5, bonusDate = "2026-12-30")
        val afterBonus = BlockingRules.evaluateBlock(
            packageName = "com.instagram.android",
            selfPackageName = "com.focusguard.app",
            essentialPackages = emptySet(),
            usedTodayMillis = 25 * 60_000L,
            activeSession = null,
            schedules = emptyList(),
            limit = null,
            nowMillis = nowMs,
            nowDateTime = nowDt,
            todayKey = "2026-12-30",
            groups = listOf(bonused),
            usageByPkg = usage
        )
        assertNull(afterBonus)
    }

    @Test
    fun dailyOpenLimit_blocksAfterMaxOpensAndAllowsSameDayBonusOpen() {
        val nowMs = 1_000_000L
        val nowDt = LocalDateTime.of(2026, 12, 30, 15, 0)
        val limit = AppLimitEntity(
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            dailyLimitMinutes = 60,
            isEnabled = true,
            maxOpensPerDay = 6
        )
        // 6th open still allowed
        assertNull(
            BlockingRules.evaluateBlock(
                "com.instagram.android", "com.focusguard.app", emptySet(), 10 * 60_000L,
                null, emptyList(), limit, nowMs, nowDt, "2026-12-30", opensToday = 6
            )
        )
        // 7th open triggers OPEN_LIMIT
        val blocked = BlockingRules.evaluateBlock(
            "com.instagram.android", "com.focusguard.app", emptySet(), 10 * 60_000L,
            null, emptyList(), limit, nowMs, nowDt, "2026-12-30", opensToday = 7
        )
        assertNotNull(blocked)
        assertEquals(BlockReason.OPEN_LIMIT, blocked!!.reason)

        // Bonus +1 open on same day allows 7th open
        val withBonus = limit.copy(bonusOpens = 1, bonusDate = "2026-12-30")
        assertNull(
            BlockingRules.evaluateBlock(
                "com.instagram.android", "com.focusguard.app", emptySet(), 10 * 60_000L,
                null, emptyList(), withBonus, nowMs, nowDt, "2026-12-30", opensToday = 7
            )
        )
    }

    @Test
    fun focusScore_rewardsLowUsageAndDeepWork() {
        val strong = BlockingRules.computeFocusScore(
            totalMillis = 60 * 60_000L,
            goalMillis = 180 * 60_000L,
            blockedCount = 4,
            completedFocusMinutes = 50
        )
        val weak = BlockingRules.computeFocusScore(
            totalMillis = 300 * 60_000L,
            goalMillis = 180 * 60_000L,
            blockedCount = 0,
            completedFocusMinutes = 0
        )
        assertTrue(strong > weak)
        assertTrue(strong in 80..100)
        assertTrue(weak in 5..50)
    }

    @Test
    fun progressiveDifficulty_escalatesSequenceAndTyping() {
        val seq1 = UnlockChallenges.generate(ChallengeType.SEQUENCE, seed = 5, difficulty = 1) as UnlockChallenge.SequenceChallenge
        val seq2 = UnlockChallenges.generate(ChallengeType.SEQUENCE, seed = 5, difficulty = 2) as UnlockChallenge.SequenceChallenge
        val seq3 = UnlockChallenges.generate(ChallengeType.SEQUENCE, seed = 5, difficulty = 3) as UnlockChallenge.SequenceChallenge
        assertEquals(6, seq1.numbers.size)
        assertEquals(8, seq2.numbers.size)
        assertEquals(9, seq3.numbers.size)

        val t1 = UnlockChallenges.generate(ChallengeType.TYPING, seed = 1, difficulty = 1) as UnlockChallenge.TypingChallenge
        val t3 = UnlockChallenges.generate(ChallengeType.TYPING, seed = 1, difficulty = 3) as UnlockChallenge.TypingChallenge
        assertTrue(t3.phrase.length > t1.phrase.length)

        val m3 = UnlockChallenges.generate(ChallengeType.MATH, seed = 9, difficulty = 3) as UnlockChallenge.MathChallenge
        assertTrue(UnlockChallenges.verifyMath(m3, m3.answer.toString()))
    }

    @Test
    fun backupJson_roundTripsLimitsGroupsSchedulesAndSettings() {
        val limits = listOf(
            AppLimitEntity(
                packageName = "com.google.android.youtube",
                appLabel = "YouTube",
                dailyLimitMinutes = 30,
                isEnabled = true,
                maxOpensPerDay = 6,
                delayToOpenSeconds = 10,
                intentPromptEnabled = true
            )
        )
        val groups = listOf(
            AppGroupEntity(id = 1, name = "Social Media", dailyLimitMinutes = 45, packagesCsv = "com.instagram.android,com.reddit.frontpage", isEnabled = true)
        )
        val schedules = listOf(
            ScheduleEntity(id = 2, name = "Deep Work", daysMask = 0b0011111, startMinute = 540, endMinute = 1020, packagesCsv = "com.google.android.youtube", isEnabled = true, strictMode = true)
        )
        val prefs = FocusPreferences(dailyGoalMinutes = 150, focusRewardEnabled = false, customNudgeMessage = "Pause {app}")

        val raw = FocusBackupManager.exportToJson(limits, groups, schedules, prefs)
        val parsed = FocusBackupManager.parseBackup(raw)

        assertEquals(2, parsed.schemaVersion)
        assertEquals(1, parsed.limits.size)
        assertEquals(6, parsed.limits[0].maxOpensPerDay)
        assertEquals(10, parsed.limits[0].delayToOpenSeconds)
        assertTrue(parsed.limits[0].intentPromptEnabled)
        assertEquals("Social Media", parsed.groups[0].name)
        assertEquals(45, parsed.groups[0].dailyLimitMinutes)
        assertTrue(parsed.schedules[0].strictMode)
        assertEquals(150, parsed.settings.dailyGoalMinutes)
        assertFalse(parsed.settings.focusRewardEnabled)
        assertEquals("Pause {app}", parsed.settings.customNudgeMessage)
    }
}
