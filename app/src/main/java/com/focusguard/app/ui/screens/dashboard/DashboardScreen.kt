package com.focusguard.app.ui.screens.dashboard

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.focusguard.app.usage.DailySummary
import com.focusguard.app.usage.DailyUsagePoint
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
    val scope = rememberCoroutineScope()
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())
    val activeSession by repository.observeActiveSession().collectAsState(initial = null)
    val blockedToday by repository.observeBlockedTodayCount().collectAsState(initial = 0)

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
    val todayKey = remember { LocalDate.now().toString() }
    val goalMillis = prefs.dailyGoalMinutes * 60_000L
    val progress = (summary.totalMillis.toFloat() / goalMillis.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val ringColor = when {
        progress >= 1f -> FocusCoral
        progress >= 0.8f -> FocusAmber
        else -> FocusTeal
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("FocusGuard", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = if (hasPermission && prefs.monitoringEnabled) "Monitoring active" else "Setup needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasPermission && prefs.monitoringEnabled) FocusTeal else FocusAmber
                    )
                }
                Row {
                    IconButton(onClick = { refreshKey++ }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh usage")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Enable Usage Access", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Grant Usage Access so FocusGuard can track your screen time and enforce your daily limits & schedules. All data stays 100% on your phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "If Android shows \"App was denied\" or \"Restricted setting\": tap Open App Info below → ⋮ (top right) → Allow restricted settings, then enable Usage Access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                },
                                shape = RoundedCornerShape(12.dp)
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
                                shape = RoundedCornerShape(12.dp)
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("One last step: Display over other apps", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Enable this so FocusGuard can draw the block screen directly over YouTube and other blocked apps immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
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
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Enable Overlay")
                        }
                    }
                }
            }
        }

        // Hero Screen Time Ring
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.size(126.dp), contentAlignment = Alignment.Center) {
                        val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                            val inset = stroke.width / 2f
                            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = stroke
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = stroke
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = BlockingRules.formatDuration(summary.totalMillis),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (summary.totalMillis <= goalMillis) "On track!" else "Over daily goal",
                            style = MaterialTheme.typography.titleMedium,
                            color = ringColor
                        )
                        Text(
                            text = "Daily goal: ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val remaining = (goalMillis - summary.totalMillis).coerceAtLeast(0L)
                        Text(
                            text = if (remaining > 0) "${BlockingRules.formatDuration(remaining)} remaining" else "Take a screen break!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onGoToFocus,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Outlined.Timer, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (activeSession != null) "Focus active" else "Start Focus")
                        }
                    }
                }
            }
        }

        // Quick stats row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatCard(
                    icon = Icons.Outlined.Block,
                    value = "$blockedToday",
                    label = "Blocked",
                    tint = FocusCoral,
                    modifier = Modifier.weight(1f)
                )
                MiniStatCard(
                    icon = Icons.Outlined.TouchApp,
                    value = "${summary.totalLaunches}",
                    label = "App opens",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MiniStatCard(
                    icon = Icons.Outlined.HourglassTop,
                    value = "${limits.count { it.isEnabled }}",
                    label = "Active limits",
                    tint = FocusTeal,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7-day trend chart
        if (trend.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(14.dp))
                        val maxMs = trend.maxOf { it.totalMillis }.coerceAtLeast(goalMillis).coerceAtLeast(1L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            trend.forEach { point ->
                                val isToday = point.date == LocalDate.now()
                                val frac = (point.totalMillis.toFloat() / maxMs).coerceIn(0.04f, 1f)
                                val barColor = when {
                                    point.totalMillis > goalMillis -> FocusCoral
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height((76 * frac).dp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                            .background(barColor)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = point.dayShortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top apps today
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Most used today", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Manage limits",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onGoToLimits)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        if (summary.apps.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (hasPermission) "No significant app usage recorded yet today." else "Grant Usage Access above to see your top apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            val topMax = summary.apps.first().usageMillis.coerceAtLeast(1L)
            items(summary.apps.take(8), key = { it.packageName }) { app ->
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

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            // Quick tap navigates to Limits tab
                            onGoToLimits()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app.packageName, usageTracker, size = 40.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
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
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${app.launchCount} opens",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (effectiveLimitMs != null) {
                                    Text(
                                        text = if (effectiveLimitMs == 0L) "Blocked all day"
                                        else "Limit: ${BlockingRules.formatDuration(effectiveLimitMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = barColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
