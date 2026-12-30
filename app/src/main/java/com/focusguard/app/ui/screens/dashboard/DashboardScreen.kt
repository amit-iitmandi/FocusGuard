package com.focusguard.app.ui.screens.dashboard

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.ui.components.AppIconImage
import com.focusguard.app.ui.theme.FocusAmber
import com.focusguard.app.ui.theme.FocusCoral
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.DailySummary
import com.focusguard.app.usage.DailyUsagePoint
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardScreen(
    repository: FocusRepository,
    usageTracker: UsageTracker,
    preferences: PreferencesManager,
    onGoToLimits: () -> Unit,
    onGoToFocus: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())
    val activeSession by repository.observeActiveSession().collectAsState(initial = null)
    val blockedToday by repository.observeBlockedTodayCount().collectAsState(initial = 0)
    val sevenDaysAgoMillis = remember { UsageTracker.startOfTodayMillis() - 6L * 86_400_000L }
    val intentCounts by repository.observeIntentCountsSince(sevenDaysAgoMillis).collectAsState(initial = emptyList())
    val weeklyFocusMins by repository.observeCompletedFocusMinutesSince(sevenDaysAgoMillis).collectAsState(initial = 0)
    val todayFocusMins by repository.observeCompletedFocusMinutesSince(UsageTracker.startOfTodayMillis()).collectAsState(initial = 0)

    var hasPermission by remember { mutableStateOf(usageTracker.hasUsageStatsPermission()) }
    var hasOverlay by remember { mutableStateOf(usageTracker.hasOverlayPermission()) }
    var summary by remember { mutableStateOf(DailySummary(0L, 0, emptyList())) }
    var trend by remember { mutableStateOf<List<DailyUsagePoint>>(emptyList()) }
    var refreshKey by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshKey) {
        hasPermission = usageTracker.hasUsageStatsPermission()
        hasOverlay = usageTracker.hasOverlayPermission()
        if (hasPermission) {
            summary = withContext(Dispatchers.IO) { usageTracker.getTodaySummary() }
            trend = withContext(Dispatchers.IO) { usageTracker.getLast7DaysTrend() }
        }
    }

    val limitMap = remember(limits) { limits.associateBy { it.packageName } }
    val today = remember { LocalDate.now() }
    val todayKey = today.toString()
    val dateLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
    val goalMillis = prefs.dailyGoalMinutes * 60_000L
    val progress = (summary.totalMillis.toFloat() / goalMillis.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val focusScore = remember(summary.totalMillis, goalMillis, blockedToday, todayFocusMins) {
        BlockingRules.computeFocusScore(summary.totalMillis, goalMillis, blockedToday, todayFocusMins)
    }
    val gaugeColor = when {
        progress >= 1f -> FocusCoral
        progress >= 0.8f -> FocusAmber
        else -> MaterialTheme.colorScheme.primary
    }
    val cardBorder = classicCardBorder()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (hasPermission && prefs.monitoringEnabled) FocusTeal else FocusAmber)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasPermission && prefs.monitoringEnabled) "FOCUSGUARD · ACTIVE" else "FOCUSGUARD · SETUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Today", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { refreshKey++ },
                        modifier = Modifier
                            .size(40.dp)
                            .border(cardBorder, CircleShape)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(40.dp)
                            .border(cardBorder, CircleShape)
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enable Usage Access", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Grant Usage Access so FocusGuard can measure screen time and enforce your daily limits and schedules. Everything remains strictly on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "If Android shows \"App was denied\": tap Open App Info → ⋮ (top right) → Allow restricted settings, then enable Usage Access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Usage Access")
                            }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                    )
                                },
                                border = cardBorder,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Open App Info")
                            }
                        }
                    }
                }
            }
        }

        if (hasPermission && !hasOverlay) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, FocusAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Display over other apps", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Required so FocusGuard can place the pause screen directly over YouTube and other blocked apps immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Enable Overlay")
                        }
                    }
                }
            }
        }

        // Precision Horological Daily Gauge Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(134.dp), contentAlignment = Alignment.Center) {
                        val trackColor = MaterialTheme.colorScheme.outlineVariant
                        val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val outerRadius = size.minDimension / 2f
                            // Subtle watch-dial tick marks
                            for (i in 0 until 24) {
                                val angle = Math.toRadians((i * 15.0) - 90.0)
                                val major = i % 6 == 0
                                val innerR = outerRadius - if (major) 9.dp.toPx() else 5.dp.toPx()
                                val start = Offset(
                                    center.x + (outerRadius * cos(angle)).toFloat(),
                                    center.y + (outerRadius * sin(angle)).toFloat()
                                )
                                val end = Offset(
                                    center.x + (innerR * cos(angle)).toFloat(),
                                    center.y + (innerR * sin(angle)).toFloat()
                                )
                                drawLine(
                                    color = tickColor,
                                    start = start,
                                    end = end,
                                    strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx()
                                )
                            }
                            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            val ringInset = 17.dp.toPx()
                            val arcSize = Size(size.width - ringInset * 2, size.height - ringInset * 2)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(ringInset, ringInset),
                                size = arcSize,
                                style = stroke
                            )
                            drawArc(
                                color = gaugeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(ringInset, ringInset),
                                size = arcSize,
                                style = stroke
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = BlockingRules.formatDuration(summary.totalMillis),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "OF ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes).uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SCORE $focusScore",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focusScore >= 70) FocusTeal else if (focusScore >= 45) FocusAmber else FocusCoral,
                                fontWeight = FontWeight.Bold
                            )
                            if (prefs.focusRewardEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = FocusTeal.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "+${prefs.earnedMinutesBalance}m bank",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FocusTeal,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        val remaining = (goalMillis - summary.totalMillis).coerceAtLeast(0L)
                        Text(
                            text = if (remaining > 0) "${BlockingRules.formatDuration(remaining)} left today"
                            else "Time to step away",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (activeSession != null) "Focus session in progress" else "Stay deliberate with your screen time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onGoToFocus,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Outlined.Timer, null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (activeSession != null) "View session" else "Start focus",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Hairline 3-Column Ledger Stat Strip
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LedgerStat(
                        value = "$blockedToday",
                        label = "BLOCKED",
                        color = if (blockedToday > 0) FocusCoral else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.75f)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    LedgerStat(
                        value = "${summary.totalLaunches}",
                        label = "OPENS",
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.75f)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    LedgerStat(
                        value = "${limits.count { it.isEnabled }}",
                        label = "LIMITS",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Editorial 7-Day Column Chart with Goal Reference Line
        if (trend.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("WEEKLY RECORD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Goal ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        val maxMs = trend.maxOf { it.totalMillis }.coerceAtLeast(goalMillis).coerceAtLeast(1L)
                        val goalFraction = (goalMillis.toFloat() / maxMs).coerceIn(0.1f, 0.95f)
                        val ruleColor = MaterialTheme.colorScheme.outlineVariant

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val y = size.height * (1f - goalFraction)
                                drawLine(
                                    color = ruleColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                trend.forEach { point ->
                                    val isToday = point.date == today
                                    val frac = (point.totalMillis.toFloat() / maxMs).coerceIn(0.04f, 1f)
                                    val barColor = when {
                                        point.totalMillis > goalMillis -> FocusCoral
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .fillMaxHeight(frac)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            trend.forEach { point ->
                                val isToday = point.date == today
                                Text(
                                    text = point.dayShortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weekly Digest & 7-Day Trigger Insights
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                val weekTotalMs = trend.sumOf { it.totalMillis }
                val avgDailyMs = if (trend.isNotEmpty()) weekTotalMs / trend.size else 0L
                val daysUnderGoal = trend.count { it.totalMillis <= goalMillis }
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "WEEKLY DIGEST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (trend.isNotEmpty()) "$daysUnderGoal / ${trend.size} days on goal" else "Last 7 days",
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusTeal
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LedgerStat(
                            value = BlockingRules.formatDuration(weekTotalMs),
                            label = "7D TOTAL",
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight(0.75f)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        LedgerStat(
                            value = BlockingRules.formatDuration(avgDailyMs),
                            label = "DAILY AVG",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight(0.75f)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        LedgerStat(
                            value = BlockingRules.formatDurationMinutes(weeklyFocusMins).replace("Always blocked", "0m"),
                            label = "DEEP WORK",
                            color = FocusTeal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (intentCounts.isNotEmpty()) {
            item {
                val totalIntents = intentCounts.sumOf { it.count }.coerceAtLeast(1)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "TRIGGER INSIGHTS (7D)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "$totalIntents check-ins",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        intentCounts.take(4).forEach { row ->
                            val frac = row.count.toFloat() / totalIntents.toFloat()
                            val pct = (frac * 100).toInt()
                            val color = when (row.reason) {
                                "WORK", "MESSAGE" -> FocusTeal
                                "BREAK" -> MaterialTheme.colorScheme.primary
                                "BORED", "HABIT" -> FocusAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        com.focusguard.app.domain.IntentReasons.labelFor(row.reason),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "${row.count} · $pct%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = color
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = color,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Most Used Today Ledger
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("MOST USED TODAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Manage limits →",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onGoToLimits)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (summary.apps.isEmpty()) {
                    Text(
                        text = if (hasPermission) "No significant app usage recorded yet today." else "Grant Usage Access above to inspect your daily usage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    val topMax = summary.apps.first().usageMillis.coerceAtLeast(1L)
                    val shown = summary.apps.take(8)
                    Column {
                        shown.forEachIndexed { idx, app ->
                            val limit = limitMap[app.packageName]
                            val effectiveLimitMs = limit?.takeIf { it.isEnabled }
                                ?.let { BlockingRules.effectiveLimitMinutes(it, todayKey) * 60_000L }
                            val barFrac = if (effectiveLimitMs != null && effectiveLimitMs > 0) {
                                (app.usageMillis.toFloat() / effectiveLimitMs).coerceIn(0f, 1f)
                            } else {
                                (app.usageMillis.toFloat() / topMax).coerceIn(0f, 1f)
                            }
                            val barColor = when {
                                effectiveLimitMs != null && app.usageMillis >= effectiveLimitMs -> FocusCoral
                                effectiveLimitMs != null && barFrac >= 0.8f -> FocusAmber
                                else -> MaterialTheme.colorScheme.primary
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onGoToLimits)
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconImage(app.packageName, usageTracker, size = 36.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(app.appLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        Text(
                                            text = BlockingRules.formatDuration(app.usageMillis),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = barColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { barFrac },
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "${app.launchCount} opens",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (effectiveLimitMs != null) {
                                            Text(
                                                text = if (effectiveLimitMs == 0L) "Blocked" else "Limit ${BlockingRules.formatDuration(effectiveLimitMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = barColor
                                            )
                                        }
                                    }
                                }
                            }
                            if (idx < shown.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerStat(
    value: String,
    label: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = color
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
