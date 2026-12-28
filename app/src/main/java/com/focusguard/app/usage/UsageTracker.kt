package com.focusguard.app.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import com.focusguard.app.domain.ForegroundResolver
import com.focusguard.app.domain.SimpleEventType
import com.focusguard.app.domain.SimpleUsageEvent
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

data class AppUsageInfo(
    val packageName: String,
    val appLabel: String,
    val usageMillis: Long,
    val launchCount: Int
)

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String
)

data class DailyUsagePoint(
    val date: LocalDate,
    val dayShortLabel: String,
    val totalMillis: Long
)

data class DailySummary(
    val totalMillis: Long,
    val totalLaunches: Int,
    val apps: List<AppUsageInfo>
)

class UsageTracker(private val context: Context) {
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val packageManager = context.packageManager
    private val iconCache = ConcurrentHashMap<String, Drawable>()
    private val labelCache = ConcurrentHashMap<String, String>()

    val essentialPackages: Set<String> by lazy {
        val defaults = mutableSetOf(
            "com.android.settings",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.dialer",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.android.contacts",
            "com.google.android.contacts",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            context.packageName
        )
        // Include default home launcher so user is never blocked from home screen
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.let { defaults.add(it) }
        defaults
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun getAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val label = try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
        labelCache[packageName] = label
        return label
    }

    fun getAppIcon(packageName: String): Drawable? {
        iconCache[packageName]?.let { return it }
        return try {
            val icon = packageManager.getApplicationIcon(packageName)
            iconCache[packageName] = icon
            icon
        } catch (_: Exception) {
            null
        }
    }

    fun getLaunchableApps(): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val seen = mutableSetOf<String>()
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
            val label = info.loadLabel(packageManager).toString()
            labelCache[pkg] = label
            InstalledAppInfo(pkg, label)
        }.sortedBy { it.appLabel.lowercase() }
    }

    /** Returns the package name of the app currently active using per-activity event reconstruction. */
    fun getForegroundPackage(fallbackPkg: String? = null): String? {
        val mgr = usageStatsManager ?: return fallbackPkg
        val now = System.currentTimeMillis()
        val events = mgr.queryEvents(now - 30 * 60_000L, now) ?: return fallbackPkg
        val event = UsageEvents.Event()
        val parsed = ArrayList<SimpleUsageEvent>(64)

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val mapped = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> SimpleEventType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> SimpleEventType.PAUSED
                UsageEvents.Event.ACTIVITY_STOPPED -> SimpleEventType.STOPPED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> SimpleEventType.SCREEN_OFF
                else -> null
            } ?: continue
            parsed.add(
                SimpleUsageEvent(
                    packageName = pkg,
                    className = event.className.orEmpty(),
                    type = mapped,
                    timestamp = event.timeStamp
                )
            )
        }
        return ForegroundResolver.resolve(parsed, fallbackPkg)
    }

    /** Computes accurate foreground usage & launch counts for today using UsageEvents. */
    fun getTodaySummary(): DailySummary {
        if (!hasUsageStatsPermission() || usageStatsManager == null) {
            return DailySummary(0L, 0, emptyList())
        }
        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        return computeUsageBetween(startOfDay, now)
    }

    /** Computes daily usage for a single past day. */
    fun getDailyTotal(date: LocalDate): Long {
        if (!hasUsageStatsPermission() || usageStatsManager == null) return 0L
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = if (date == LocalDate.now(zone)) {
            System.currentTimeMillis()
        } else {
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        }
        return computeUsageBetween(start, end).totalMillis
    }

    fun getLast7DaysTrend(): List<DailyUsagePoint> {
        val today = LocalDate.now()
        val letters = arrayOf("M", "T", "W", "T", "F", "S", "S")
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val label = letters[date.dayOfWeek.value - 1]
            DailyUsagePoint(
                date = date,
                dayShortLabel = label,
                totalMillis = getDailyTotal(date)
            )
        }
    }

    private fun computeUsageBetween(startMillis: Long, endMillis: Long): DailySummary {
        val mgr = usageStatsManager ?: return DailySummary(0L, 0, emptyList())
        val events = mgr.queryEvents(startMillis, endMillis) ?: return DailySummary(0L, 0, emptyList())
        val event = UsageEvents.Event()

        val activeStarts = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()
        val launches = mutableMapOf<String, Int>()
        val launcherPkg = essentialPackages.firstOrNull { it != context.packageName && it.contains("launcher") }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (pkg != context.packageName && pkg != "com.android.systemui") {
                        activeStarts[pkg] = event.timeStamp
                        if (pkg !in essentialPackages) {
                            launches[pkg] = (launches[pkg] ?: 0) + 1
                        }
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val started = activeStarts.remove(pkg)
                    if (started != null && event.timeStamp > started) {
                        val delta = (event.timeStamp - started).coerceAtMost(4 * 3_600_000L)
                        totals[pkg] = (totals[pkg] ?: 0L) + delta
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    activeStarts.forEach { (p, started) ->
                        if (event.timeStamp > started) {
                            val delta = (event.timeStamp - started).coerceAtMost(4 * 3_600_000L)
                            totals[p] = (totals[p] ?: 0L) + delta
                        }
                    }
                    activeStarts.clear()
                }
            }
        }

        // Credit currently active foreground app up to endMillis (if still today)
        if (endMillis >= System.currentTimeMillis() - 5_000L) {
            activeStarts.forEach { (p, started) ->
                if (endMillis > started) {
                    val delta = (endMillis - started).coerceAtMost(2 * 3_600_000L)
                    totals[p] = (totals[p] ?: 0L) + delta
                }
            }
        }

        val apps = totals.entries
            .filter { (pkg, ms) ->
                ms >= 10_000L &&
                    pkg != context.packageName &&
                    pkg != "com.android.systemui" &&
                    pkg != launcherPkg &&
                    !pkg.contains("nexuslauncher") &&
                    !pkg.contains("launcher")
            }
            .map { (pkg, ms) ->
                AppUsageInfo(
                    packageName = pkg,
                    appLabel = getAppLabel(pkg),
                    usageMillis = ms,
                    launchCount = launches[pkg] ?: 0
                )
            }
            .sortedByDescending { it.usageMillis }

        val totalMillis = apps.sumOf { it.usageMillis }
        val totalLaunches = apps.sumOf { it.launchCount }
        return DailySummary(totalMillis, totalLaunches, apps)
    }

    companion object {
        fun startOfTodayMillis(): Long {
            val zone = ZoneId.systemDefault()
            return LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        }
    }
}
