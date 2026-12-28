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
                    delay(3_000L)
                    continue
                }

                val now = System.currentTimeMillis()
                val nowDateTime = LocalDateTime.now()
                val todayKey = LocalDate.now().toString()

                // Auto-complete expired focus session
                var activeSession = repo.getActiveSessionOnce()
                if (activeSession != null && activeSession.endsAt <= now) {
                    repo.finishSession(activeSession.id, completed = true)
                    postAlert(
                        id = FOCUS_DONE_NOTIFICATION_ID,
                        title = "Focus session complete!",
                        body = "Nice work finishing \"${activeSession.label}\". Your apps are unlocked.",
                        contentIntent = buildMainPendingIntent(FOCUS_DONE_NOTIFICATION_ID)
                    )
                    activeSession = null
                }

                // Refresh today's usage map every ~3 seconds; merge monotonically within the same day
                if (now - lastSummaryRefreshAt >= 3_000L || cachedUsageDateKey != todayKey) {
                    val summary = tracker.getTodaySummary()
                    val fresh = summary.apps.associate { it.packageName to it.usageMillis }
                    if (cachedUsageDateKey != todayKey) {
                        cachedUsageDateKey = todayKey
                        cachedUsageByPkg = fresh
                    } else if (fresh.isNotEmpty()) {
                        val merged = cachedUsageByPkg.toMutableMap()
                        for ((pkg, ms) in fresh) {
                            merged[pkg] = maxOf(merged[pkg] ?: 0L, ms)
                        }
                        cachedUsageByPkg = merged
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
                trackedForegroundPkg = fgPkg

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
                val limit = repo.getLimitForPackage(fgPkg)
                val usedMs = cachedUsageByPkg[fgPkg] ?: 0L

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
                    todayKey = todayKey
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

                    if (tracker.hasOverlayPermission()) {
                        // Instant real WindowManager overlay right on top of YouTube / blocked app!
                        overlayBlocker.show(
                            packageName = fgPkg,
                            appLabel = appLabel,
                            reasonTitle = decision.reason.title,
                            ruleLabel = decision.label,
                            detail = decision.detail,
                            canSnooze = decision.reason == BlockReason.DAILY_LIMIT && !decision.strictMode,
                            strictMode = decision.strictMode,
                            cooldownSeconds = prefs.strictCooldownSeconds,
                            quoteMessage = quote,
                            challengeType = prefs.challengeType,
                            challengeSeed = (nudgeSeed++ + (now / 1000L).toInt()),
                            onGrantFiveMinutes = { pkg ->
                                scope.launch {
                                    repo.grantBonusMinutes(pkg, 5)
                                    lastSummaryRefreshAt = 0L
                                }
                            }
                        )
                    } else {
                        // Overlay permission missing — post a direct alert instead of launching over FocusGuard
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
