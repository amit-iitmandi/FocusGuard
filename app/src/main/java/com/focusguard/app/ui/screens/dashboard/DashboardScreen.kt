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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import com.focusguard.app.R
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.IntentReasons
import com.focusguard.app.ui.components.AppIconImage
import com.focusguard.app.ui.components.FocusGem
import com.focusguard.app.ui.components.gemTierForScore
import com.focusguard.app.ui.theme.FocusAmber
import com.focusguard.app.ui.theme.FocusCoral
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.OpalCyan
import com.focusguard.app.ui.theme.OpalLilac
import com.focusguard.app.ui.theme.OpalMint
import com.focusguard.app.ui.theme.OpalPeach
import com.focusguard.app.ui.theme.OpalRose
import com.focusguard.app.ui.theme.OpalSky
import com.focusguard.app.ui.theme.OpalViolet
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.DailySummary
import com.focusguard.app.usage.DailyUsagePoint
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        today.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }
    val goalMillis = prefs.dailyGoalMinutes * 60_000L
    val reclaimedMillis = (goalMillis - summary.totalMillis).coerceAtLeast(0L)
    val focusScore = remember(summary.totalMillis, goalMillis, blockedToday, todayFocusMins) {
        BlockingRules.computeFocusScore(summary.totalMillis, goalMillis, blockedToday, todayFocusMins)
    }
    val tier = gemTierForScore(focusScore)
    val streakDays = remember(trend, goalMillis) {
        var s = 0
        for (pt in trend.asReversed()) {
            if (pt.totalMillis <= goalMillis) s++ else break
        }
        s.coerceAtLeast(if (summary.totalMillis <= goalMillis && hasPermission) 1 else 0)
    }
    val isDark = com.focusguard.app.ui.theme.LocalIsDarkTheme.current
    val cardBorder = classicCardBorder()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                    border = cardBorder
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (isDark) com.focusguard.app.ui.theme.GeodeGold else com.focusguard.app.ui.theme.AtelierForest,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (streakDays > 0) "$streakDays-day seal" else "Day 1",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { refreshKey++ },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
                            .border(cardBorder, CircleShape)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
                            .border(cardBorder, CircleShape)
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        // Permission Banners (high-contrast sleek pills)
        if (!hasPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Grant Usage Access", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Needed to track your Clarity Score and seal apps. On Android 13–16 sideloads: Open App Info → ⋮ → Allow restricted settings first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                shape = RoundedCornerShape(999.dp)
                            ) { Text("Usage Access") }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                },
                                border = cardBorder,
                                shape = RoundedCornerShape(999.dp)
                            ) { Text("App Info") }
                        }
                    }
                }
            }
        }

        if (hasPermission && !hasOverlay) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, FocusAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable instant sealing", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Allow display over apps for full-screen shields.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                )
                            },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text("Enable") }
                    }
                }
            }
        }

        // SIGNATURE BLENDED HERO STAGE (Midnight Geode / Sunlit Atelier)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.34f))
                ) {
                    Text(
                        text = if (isDark) "MIDNIGHT GEODE · ${tier.name.uppercase()}" else "SUNLIT ATELIER · ${tier.name.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) com.focusguard.app.ui.theme.GeodeChampagne else com.focusguard.app.ui.theme.AtelierForest,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp)
                    )
                }
                FocusGem(
                    score = focusScore,
                    size = 212.dp,
                    pulseActive = true,
                    showOrbitals = true,
                    showBeam = isDark
                )
                Text(
                    text = "$focusScore",
                    style = MaterialTheme.typography.displayLarge,
                    color = if (isDark) com.focusguard.app.ui.theme.GeodeChampagne else com.focusguard.app.ui.theme.AtelierInk
                )
                Text(
                    text = if (reclaimedMillis > 0L) {
                        "Clarity Score · ${BlockingRules.formatDuration(reclaimedMillis)} reclaimed"
                    } else {
                        "Clarity Score · Over ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes)} target"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (reclaimedMillis > 0L) FocusTeal else FocusCoral,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isDark) "\"Stillness shapes stone.\"" else "\"Clear space ahead.\"",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isDark) com.focusguard.app.ui.theme.champagneGoldBrush()
                            else com.focusguard.app.ui.theme.forestCtaBrush()
                        )
                        .clickable(onClick = onGoToFocus)
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF16110C) else com.focusguard.app.ui.theme.GeodeChampagne,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (activeSession != null) "Return to The Forge" else "Forge Focus Session",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFF16110C) else com.focusguard.app.ui.theme.GeodeChampagne
                        )
                    }
                }
            }
        }

        // 2x2 Smoked Sea-Glass / Alabaster Bento Metric Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoMetric(
                        label = "SCREEN TIME",
                        value = BlockingRules.formatDuration(summary.totalMillis),
                        sub = "Target ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes)}",
                        accent = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    BentoMetric(
                        label = "SEALS HELD",
                        value = "$blockedToday",
                        sub = "${summary.totalLaunches} app checks",
                        accent = FocusCoral,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoMetric(
                        label = "EARNED TIME",
                        value = "+${prefs.earnedMinutesBalance}m",
                        sub = if (prefs.focusRewardEnabled) "In your vault" else "Rewards off",
                        accent = FocusTeal,
                        modifier = Modifier.weight(1f)
                    )
                    BentoMetric(
                        label = "DEEP WORK (7D)",
                        value = if (weeklyFocusMins > 0) BlockingRules.formatDurationMinutes(weeklyFocusMins) else "0m",
                        sub = "${limits.count { it.isEnabled }} rituals active",
                        accent = if (isDark) com.focusguard.app.ui.theme.GeodeChampagne else com.focusguard.app.ui.theme.AtelierBrass,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3D Crystal Vault Shelf (retention loop!)
        item {
            data class GemMilestone(
                val title: String,
                val req: String,
                val drawable: Int,
                val unlocked: Boolean
            )
            val milestones = listOf(
                GemMilestone("First Spark", "1 sprint", R.drawable.gem_emerald_jade, weeklyFocusMins > 0 || todayFocusMins > 0),
                GemMilestone("3-Day Flow", "3d seal", R.drawable.gem_amethyst_sapphire, streakDays >= 3),
                GemMilestone("Prism Opal", "Score 85+", R.drawable.gem_prism_opal, focusScore >= 85),
                GemMilestone("Solar Seal", "7d seal", R.drawable.gem_rose_solar, streakDays >= 7)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Crystal Vault", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${milestones.count { it.unlocked }} / ${milestones.size} artifacts",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) com.focusguard.app.ui.theme.GeodeGold else com.focusguard.app.ui.theme.AtelierForest
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(milestones) { m ->
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (m.unlocked) Color(0xFF0A0A0D) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = cardBorder,
                            modifier = Modifier.width(108.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FocusGem(
                                    score = focusScore,
                                    size = 64.dp,
                                    pulseActive = false,
                                    overrideDrawable = m.drawable,
                                    locked = !m.unlocked
                                )
                                Text(
                                    text = m.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (m.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (m.unlocked) "Unlocked" else m.req,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (m.unlocked) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weekly Trend Pill Bars
        if (trend.isNotEmpty()) {
            item {
                val weekTotalMs = trend.sumOf { it.totalMillis }
                val daysOnGoal = trend.count { it.totalMillis <= goalMillis }
                val maxMs = trend.maxOf { it.totalMillis }.coerceAtLeast(goalMillis).coerceAtLeast(1L)
                val goalFraction = (goalMillis.toFloat() / maxMs).coerceIn(0.15f, 0.9f)
                val ruleColor = MaterialTheme.colorScheme.outlineVariant

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Weekly Pulse", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${BlockingRules.formatDuration(weekTotalMs)} total · $daysOnGoal/7 days on goal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = OpalMint.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    "Goal ${BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FocusTeal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val y = size.height * (1f - goalFraction)
                                drawLine(
                                    color = ruleColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                trend.forEach { point ->
                                    val isToday = point.date == today
                                    val frac = (point.totalMillis.toFloat() / maxMs).coerceIn(0.08f, 1f)
                                    val brush = when {
                                        point.totalMillis > goalMillis -> Brush.verticalGradient(listOf(OpalRose, OpalPeach))
                                        isToday -> Brush.verticalGradient(listOf(OpalMint, OpalCyan))
                                        else -> Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .fillMaxHeight(frac)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(brush)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            trend.forEach { point ->
                                val isToday = point.date == today
                                Text(
                                    text = point.dayShortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Trigger Insights (Why you opened apps)
        if (intentCounts.isNotEmpty()) {
            item {
                val totalIntents = intentCounts.sumOf { it.count }.coerceAtLeast(1)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Why you opened apps", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$totalIntents check-ins",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpalLilac
                            )
                        }
                        intentCounts.take(4).forEach { row ->
                            val frac = row.count.toFloat() / totalIntents.toFloat()
                            val pct = (frac * 100).toInt()
                            val barColor = when (row.reason) {
                                "WORK", "MESSAGE" -> OpalMint
                                "BREAK" -> OpalSky
                                "BORED", "HABIT" -> OpalPeach
                                else -> OpalViolet
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        IntentReasons.labelFor(row.reason),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "$pct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = barColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Most Used Apps
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Top Apps Today", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onGoToLimits)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Manage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                    }

                    if (summary.apps.isEmpty()) {
                        Text(
                            text = if (hasPermission) "Quiet day so far — no heavy app usage yet." else "Grant Usage Access above to unlock insights.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val topMax = summary.apps.first().usageMillis.coerceAtLeast(1L)
                        val shown = summary.apps.take(6)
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
                                    else -> FocusTeal
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onGoToLimits)
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconImage(app.packageName, usageTracker, size = 38.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(app.appLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                            Text(
                                                BlockingRules.formatDuration(app.usageMillis),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = barColor
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { barFrac },
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        Text(
                                            buildString {
                                                append("${app.launchCount} opens")
                                                if (effectiveLimitMs != null) {
                                                    append(" · ")
                                                    append(if (effectiveLimitMs == 0L) "Blocked" else "${BlockingRules.formatDuration(effectiveLimitMs)} limit")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (idx < shown.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
private fun BentoMetric(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = classicCardBorder(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
