package com.focusguard.app.ui.screens.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.ui.components.MultiAppPickerDialog
import com.focusguard.app.ui.components.UnlockChallengeDialog
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.InstalledAppInfo
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    repository: FocusRepository,
    usageTracker: UsageTracker,
    preferences: PreferencesManager
) {
    val scope = rememberCoroutineScope()
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val activeSession by repository.observeActiveSession().collectAsState(initial = null)
    val recentSessions by repository.observeRecentSessions().collectAsState(initial = emptyList())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var durationMinutes by remember { mutableIntStateOf(25) }
    var label by remember { mutableStateOf("Deep Work") }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showEndPuzzle by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { usageTracker.getLaunchableApps() }
    }

    LaunchedEffect(limits) {
        if (selectedPackages.isEmpty() && limits.isNotEmpty()) {
            selectedPackages = limits.filter { it.isEnabled }.map { it.packageName }.toSet()
        }
    }

    LaunchedEffect(activeSession?.id) {
        while (activeSession != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val todayKey = remember { java.time.LocalDate.now().toString() }
    val puzzleDifficulty = preferences.unlockDifficultyFor(prefs, todayKey)

    if (showEndPuzzle) {
        UnlockChallengeDialog(
            challengeType = prefs.challengeType,
            actionLabel = "End session",
            difficulty = puzzleDifficulty,
            onSolved = {
                showEndPuzzle = false
                scope.launch {
                    preferences.incrementDailyUnlockCount(todayKey)
                    repository.stopAllSessions()
                }
            },
            onDismiss = { showEndPuzzle = false }
        )
    }

    if (showAppPicker) {
        MultiAppPickerDialog(
            title = "Block during Focus",
            installedApps = installedApps,
            initialSelected = selectedPackages,
            usageTracker = usageTracker,
            onDismiss = { showAppPicker = false },
            onConfirm = {
                selectedPackages = it
                showAppPicker = false
            }
        )
    }

    val cardBorder = classicCardBorder()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "CHRONOGRAPH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Focus Session", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Uninterrupted sprints with distracting apps held at bay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (prefs.focusRewardEnabled) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FocusTeal.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, FocusTeal.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "+${prefs.earnedMinutesBalance}m",
                                style = MaterialTheme.typography.titleMedium,
                                color = FocusTeal
                            )
                            Text(
                                "EARNED",
                                style = MaterialTheme.typography.labelSmall,
                                color = FocusTeal
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = cardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                val session = activeSession
                if (session != null && session.endsAt > nowMillis) {
                    val totalMs = (session.durationMinutes * 60_000L).coerceAtLeast(1L)
                    val remainingMs = (session.endsAt - nowMillis).coerceAtLeast(0L)
                    val frac = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
                    val mins = remainingMs / 60_000L
                    val secs = (remainingMs / 1000L) % 60L

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = session.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Box(modifier = Modifier.size(216.dp), contentAlignment = Alignment.Center) {
                            val track = MaterialTheme.colorScheme.outlineVariant
                            val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            val arcColor = MaterialTheme.colorScheme.primary
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val outerR = size.minDimension / 2f
                                for (i in 0 until 60) {
                                    val angle = Math.toRadians((i * 6.0) - 90.0)
                                    val major = i % 5 == 0
                                    val innerR = outerR - if (major) 10.dp.toPx() else 5.dp.toPx()
                                    drawLine(
                                        color = if (major) tickColor.copy(alpha = 0.65f) else tickColor,
                                        start = Offset(
                                            center.x + (outerR * cos(angle)).toFloat(),
                                            center.y + (outerR * sin(angle)).toFloat()
                                        ),
                                        end = Offset(
                                            center.x + (innerR * cos(angle)).toFloat(),
                                            center.y + (innerR * sin(angle)).toFloat()
                                        ),
                                        strokeWidth = if (major) 1.5.dp.toPx() else 0.8.dp.toPx()
                                    )
                                }
                                val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                val inset = 20.dp.toPx()
                                val sz = Size(size.width - inset * 2, size.height - inset * 2)
                                drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = stroke)
                                drawArc(arcColor, -90f, 360f * frac, false, Offset(inset, inset), sz, style = stroke)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.displaySmall
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${session.packages.size} APPS PAUSED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        OutlinedButton(
                            onClick = {
                                if (prefs.challengeType == ChallengeType.NONE) {
                                    scope.launch { repository.stopAllSessions() }
                                } else {
                                    showEndPuzzle = true
                                }
                            },
                            border = cardBorder,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.Stop, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (prefs.challengeType == ChallengeType.NONE) "End session" else "Solve puzzle to end",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Intention") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "DURATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60, 90).forEach { m ->
                                FilterChip(
                                    selected = durationMinutes == m,
                                    onClick = { durationMinutes = m },
                                    shape = RoundedCornerShape(10.dp),
                                    label = { Text(BlockingRules.formatDurationMinutes(m)) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showAppPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            border = cardBorder,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Apps to pause (${selectedPackages.size} selected)")
                        }
                        if (prefs.focusRewardEnabled) {
                            val rewardPreview = (durationMinutes * prefs.earnedPer25Min / 25).coerceAtLeast(2)
                            Text(
                                text = "Complete to bank +${rewardPreview}m of earned break time",
                                style = MaterialTheme.typography.bodySmall,
                                color = FocusTeal
                            )
                        }
                        Button(
                            enabled = selectedPackages.isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    repository.startFocusSession(label.trim(), durationMinutes, selectedPackages)
                                    nowMillis = System.currentTimeMillis()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Begin ${BlockingRules.formatDurationMinutes(durationMinutes)} session")
                        }
                    }
                }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item {
                Text(
                    "SESSION LOG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val shown = recentSessions.take(8)
                    Column {
                        shown.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    null,
                                    tint = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${BlockingRules.formatDurationMinutes(item.durationMinutes)} · ${item.packages.size} apps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = (if (item.completed) "DONE" else if (item.isActive) "LIVE" else "ENDED"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
