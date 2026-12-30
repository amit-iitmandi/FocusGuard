package com.focusguard.app.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.R
import com.focusguard.app.domain.BlockReason
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.NudgeMessages
import com.focusguard.app.ui.screens.block.BlockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class MonitoringService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var overlayBlocker: OverlayBlocker
    private var monitorJob: Job? = null
    private var trackedForegroundPkg: String? = null
    private var lastLoggedPkg: String? = null
    private var lastLoggedAt: Long = 0L
    private var lastNotifiedBlockedPkg: String? = null
    private var lastNotifiedBlockedAt: Long = 0L
    private var lastSummaryRefreshAt: Long = 0L
    private var cachedUsageDateKey: String = ""
    private var cachedUsageByPkg: Map<String, Long> = emptyMap()
    private var cachedOpensByPkg: Map<String, Int> = emptyMap()
    private val clearedVisitPackages = mutableSetOf<String>()
    private var sessionAppPkg: String? = null
    private var sessionStartMillis: Long = 0L
    private var sessionLastNudgedStep: Int = 0
    private var nudgeSeed: Int = 0

    override fun onCreate() {
        super.onCreate()
        overlayBlocker = OverlayBlocker(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            overlayBlocker.dismiss()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildForegroundNotification("Monitoring app limits & schedules")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch { runLoop() }
        }
        return START_STICKY
    }

    private suspend fun runLoop() {
        val app = application as FocusGuardApp
        val repo = app.container.repository
        val tracker = app.container.usageTracker
        val prefsManager = app.container.preferences
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager

        while (scope.isActive) {
            try {
                val prefs = prefsManager.getOnce()
                if (!prefs.monitoringEnabled || !tracker.hasUsageStatsPermission()) {
                    overlayBlocker.dismiss()
                    delay(4_000L)
                    continue
                }

                // Pause polling while screen is off to save battery
                if (powerManager != null && !powerManager.isInteractive) {
                    overlayBlocker.dismiss()
                    trackedForegroundPkg = null
                    sessionAppPkg = null
                    sessionStartMillis = 0L
                    sessionLastNudgedStep = 0
                    clearedVisitPackages.clear()
                    delay(3_000L)
                    continue
                }

                val now = System.currentTimeMillis()
                val nowDateTime = LocalDateTime.now()
                val todayKey = LocalDate.now().toString()

                // Auto-complete expired focus session and award Earned Screen Time
                var activeSession = repo.getActiveSessionOnce()
                if (activeSession != null && activeSession.endsAt <= now) {
                    repo.finishSession(activeSession.id, completed = true)
                    val rewardBody = if (prefs.focusRewardEnabled) {
                        val reward = (activeSession.durationMinutes * prefs.earnedPer25Min / 25).coerceAtLeast(2)
                        prefsManager.addEarnedMinutes(reward)
                        "Nice work finishing \"${activeSession.label}\". You earned +${reward}m in your bank!"
                    } else {
                        "Nice work finishing \"${activeSession.label}\". Your apps are unlocked."
                    }
                    postAlert(
                        id = FOCUS_DONE_NOTIFICATION_ID,
                        title = "Focus session complete!",
                        body = rewardBody,
                        contentIntent = buildMainPendingIntent(FOCUS_DONE_NOTIFICATION_ID)
                    )
                    activeSession = null
                }

                // Refresh today's usage & launch maps every ~3 seconds; merge monotonically within same day
                if (now - lastSummaryRefreshAt >= 3_000L || cachedUsageDateKey != todayKey) {
                    val summary = tracker.getTodaySummary()
                    val freshUsage = summary.apps.associate { it.packageName to it.usageMillis }
                    val freshOpens = summary.apps.associate { it.packageName to it.launchCount }
                    if (cachedUsageDateKey != todayKey) {
                        cachedUsageDateKey = todayKey
                        cachedUsageByPkg = freshUsage
                        cachedOpensByPkg = freshOpens
                    } else if (freshUsage.isNotEmpty()) {
                        val mergedUsage = cachedUsageByPkg.toMutableMap()
                        val mergedOpens = cachedOpensByPkg.toMutableMap()
                        for ((pkg, ms) in freshUsage) {
                            mergedUsage[pkg] = maxOf(mergedUsage[pkg] ?: 0L, ms)
                        }
                        for ((pkg, cnt) in freshOpens) {
                            mergedOpens[pkg] = maxOf(mergedOpens[pkg] ?: 0, cnt)
                        }
                        cachedUsageByPkg = mergedUsage
                        cachedOpensByPkg = mergedOpens
                    }
                    lastSummaryRefreshAt = now

                    if (prefs.warningEnabled) {
                        val enabledLimits = repo.getEnabledLimitsOnce()
                        for (limit in enabledLimits) {
                            val used = cachedUsageByPkg[limit.packageName] ?: 0L
                            if (BlockingRules.shouldSendWarning(limit, used, todayKey)) {
                                repo.markWarningNotified(limit.packageName, todayKey)
                                postAlert(
                                    id = limit.packageName.hashCode(),
                                    title = "5 minutes left on ${limit.appLabel}",
                                    body = "Close to your ${BlockingRules.formatDurationMinutes(BlockingRules.effectiveLimitMinutes(limit, todayKey))} daily limit.",
                                    contentIntent = buildMainPendingIntent(limit.packageName.hashCode())
                                )
                            }
                        }
                    }
                }

                val fgPkg = tracker.getForegroundPackage(trackedForegroundPkg)
                val previousFg = trackedForegroundPkg
                trackedForegroundPkg = fgPkg

                // Clear visit-entry approval when user leaves an app
                if (previousFg != null && previousFg != fgPkg) {
                    clearedVisitPackages.remove(previousFg)
                }

                // Never cover FocusGuard itself or home launcher/system UI
                if (fgPkg == null || fgPkg == packageName || fgPkg in tracker.essentialPackages) {
                    overlayBlocker.dismiss()
                    lastLoggedPkg = null
                    sessionAppPkg = null
                    sessionStartMillis = 0L
                    sessionLastNudgedStep = 0
                    delay(450L)
                    continue
                }

                // Track continuous single-sitting usage in current app
                if (fgPkg != sessionAppPkg) {
                    sessionAppPkg = fgPkg
                    sessionStartMillis = now
                    sessionLastNudgedStep = 0
                }

                val schedules = repo.getEnabledSchedulesOnce()
                val groups = repo.getEnabledGroupsOnce()
                val limit = repo.getLimitForPackage(fgPkg)
                val usedMs = cachedUsageByPkg[fgPkg] ?: 0L
                val opensToday = cachedOpensByPkg[fgPkg] ?: 0

                val decision = BlockingRules.evaluateBlock(
                    packageName = fgPkg,
                    selfPackageName = packageName,
                    essentialPackages = tracker.essentialPackages,
                    usedTodayMillis = usedMs,
                    activeSession = activeSession,
                    schedules = schedules,
                    limit = limit,
                    nowMillis = now,
                    nowDateTime = nowDateTime,
                    todayKey = todayKey,
                    groups = groups,
                    usageByPkg = cachedUsageByPkg,
                    opensToday = opensToday
                )

                val appLabel = tracker.getAppLabel(fgPkg)

                if (decision != null) {
                    if (fgPkg != lastLoggedPkg || (now - lastLoggedAt) >= 15_000L) {
                        lastLoggedPkg = fgPkg
                        lastLoggedAt = now
                        repo.logBlockEvent(fgPkg, appLabel, decision.reason.key)
                    }

                    val quote = NudgeMessages.buildOverlayQuote(
                        tone = prefs.nudgeTone,
                        customTemplate = prefs.customNudgeMessage,
                        appLabel = appLabel,
                        durationLabel = BlockingRules.formatDuration(usedMs),
                        seed = nudgeSeed
                    )

                    val canSnooze = !decision.strictMode && (
                        decision.reason == BlockReason.DAILY_LIMIT ||
                            decision.reason == BlockReason.GROUP_LIMIT ||
                            decision.reason == BlockReason.OPEN_LIMIT
                        )
                    val unlockLabel = when (decision.reason) {
                        BlockReason.OPEN_LIMIT -> "+1 open"
                        else -> "+5 minutes"
                    }
                    val difficulty = prefsManager.unlockDifficultyFor(prefs, todayKey)

                    if (tracker.hasOverlayPermission()) {
                        overlayBlocker.show(
                            packageName = fgPkg,
                            appLabel = appLabel,
                            reasonTitle = decision.reason.title,
                            ruleLabel = decision.label,
                            detail = decision.detail,
                            canSnooze = canSnooze,
                            strictMode = decision.strictMode,
                            cooldownSeconds = prefs.strictCooldownSeconds,
                            quoteMessage = quote,
                            challengeType = prefs.challengeType,
                            challengeSeed = (nudgeSeed++ + (now / 1000L).toInt()),
                            challengeDifficulty = difficulty,
                            unlockLabel = unlockLabel,
                            earnedMinutesAvailable = if (decision.reason != BlockReason.OPEN_LIMIT) prefs.earnedMinutesBalance else 0,
                            onSpendEarnedTime = if (decision.reason != BlockReason.OPEN_LIMIT) {
                                { pkg ->
                                    scope.launch {
                                        if (prefsManager.spendEarnedMinutes(5)) {
                                            if (decision.reason == BlockReason.GROUP_LIMIT && decision.groupId != null) {
                                                repo.grantGroupBonusMinutes(decision.groupId, 5)
                                            } else {
                                                repo.grantBonusMinutes(pkg, 5)
                                            }
                                            lastSummaryRefreshAt = 0L
                                        }
                                    }
                                }
                            } else null,
                            onGrantFiveMinutes = { pkg ->
                                scope.launch {
                                    when {
                                        decision.reason == BlockReason.GROUP_LIMIT && decision.groupId != null -> {
                                            repo.grantGroupBonusMinutes(decision.groupId, 5)
                                        }
                                        decision.reason == BlockReason.OPEN_LIMIT -> {
                                            repo.grantBonusOpen(pkg, 1)
                                        }
                                        else -> {
                                            repo.grantBonusMinutes(pkg, 5)
                                        }
                                    }
                                    prefsManager.incrementDailyUnlockCount(todayKey)
                                    lastSummaryRefreshAt = 0L
                                }
                            }
                        )
                    } else {
                        if (fgPkg != lastNotifiedBlockedPkg || (now - lastNotifiedBlockedAt) >= 12_000L) {
                            lastNotifiedBlockedPkg = fgPkg
                            lastNotifiedBlockedAt = now
                            val blockIntent = Intent(this@MonitoringService, BlockOverlayActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                putExtra(BlockOverlayActivity.EXTRA_PKG, fgPkg)
                                putExtra(BlockOverlayActivity.EXTRA_APP_LABEL, appLabel)
                                putExtra(BlockOverlayActivity.EXTRA_REASON_TITLE, decision.reason.title)
                                putExtra(BlockOverlayActivity.EXTRA_REASON_KEY, decision.reason.key)
                                putExtra(BlockOverlayActivity.EXTRA_RULE_LABEL, decision.label)
                                putExtra(BlockOverlayActivity.EXTRA_DETAIL, decision.detail)
                                putExtra(BlockOverlayActivity.EXTRA_STRICT, decision.strictMode)
                                putExtra(BlockOverlayActivity.EXTRA_COOLDOWN_SECONDS, prefs.strictCooldownSeconds)
                            }
                            val pending = PendingIntent.getActivity(
                                this@MonitoringService,
                                fgPkg.hashCode(),
                                blockIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            postAlert(
                                id = BLOCK_ALERT_NOTIFICATION_ID,
                                title = "$appLabel is blocked",
                                body = "Enable 'Display over other apps' in FocusGuard Settings for instant full-screen blocking.",
                                contentIntent = pending
                            )
                        }
                    }
                } else {
                    // Check once-per-visit Delay-to-Open & "Why are you opening this?" Intent Prompt
                    val needsEntryGate = limit != null &&
                        limit.isEnabled &&
                        fgPkg !in clearedVisitPackages &&
                        (limit.delayToOpenSeconds > 0 || limit.intentPromptEnabled) &&
                        tracker.hasOverlayPermission()

                    if (needsEntryGate && limit != null) {
                        overlayBlocker.showDelayAndIntent(
                            packageName = fgPkg,
                            appLabel = appLabel,
                            delaySeconds = limit.delayToOpenSeconds,
                            showIntentPrompt = limit.intentPromptEnabled,
                            onAllowed = { reasonKey ->
                                clearedVisitPackages.add(fgPkg)
                                if (!reasonKey.isNullOrBlank()) {
                                    scope.launch { repo.logIntent(fgPkg, appLabel, reasonKey) }
                                }
                            }
                        )
                        delay(450L)
                        continue
                    }

                    overlayBlocker.dismiss()
                    lastLoggedPkg = null

                    // Creative / custom long-session check-in nudge
                    if (prefs.longUseNudgeEnabled && sessionStartMillis > 0L) {
                        val intervalMs = prefs.longUseIntervalMinutes * 60_000L
                        val elapsedMs = now - sessionStartMillis
                        val currentStep = (elapsedMs / intervalMs).toInt()
                        if (currentStep >= 1 && currentStep > sessionLastNudgedStep) {
                            sessionLastNudgedStep = currentStep
                            val totalMinutes = currentStep * prefs.longUseIntervalMinutes
                            val msg = NudgeMessages.buildCheckIn(
                                tone = prefs.nudgeTone,
                                customTemplate = prefs.customNudgeMessage,
                                appLabel = appLabel,
                                minutes = totalMinutes,
                                seed = nudgeSeed++
                            )
                            postAlert(
                                id = NUDGE_NOTIFICATION_ID,
                                title = msg.title,
                                body = msg.body,
                                contentIntent = buildMainPendingIntent(NUDGE_NOTIFICATION_ID)
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep monitor resilient on OEM edge cases
            }
            delay(450L)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val app = application as FocusGuardApp
        scope.launch {
            val prefs = app.container.preferences.getOnce()
            if (prefs.monitoringEnabled && app.container.usageTracker.hasUsageStatsPermission()) {
                val restartIntent = Intent(applicationContext, MonitoringService::class.java)
                val pending = PendingIntent.getService(
                    applicationContext,
                    99,
                    restartIntent,
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
                )
                val am = getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
                am?.set(
                    android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    android.os.SystemClock.elapsedRealtime() + 1_500L,
                    pending
                )
            }
        }
    }

    private fun buildMainPendingIntent(requestCode: Int): PendingIntent {
        val openIntent = Intent(this, MainActivity::class.java)
        return PendingIntent.getActivity(
            this,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildForegroundNotification(text: String): Notification {
        return NotificationCompat.Builder(this, FocusGuardApp.MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("FocusGuard Active")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(buildMainPendingIntent(0))
            .build()
    }

    private fun postAlert(id: Int, title: String, body: String, contentIntent: PendingIntent) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return

        val notification = NotificationCompat.Builder(this, FocusGuardApp.ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .build()
        NotificationManagerCompat.from(this).notify(id, notification)
    }

    override fun onDestroy() {
        overlayBlocker.dismiss()
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val FOCUS_DONE_NOTIFICATION_ID = 2002
        const val BLOCK_ALERT_NOTIFICATION_ID = 3003
        const val NUDGE_NOTIFICATION_ID = 4004
        const val ACTION_STOP = "com.focusguard.app.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, MonitoringService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitoringService::class.java))
        }
    }
}
