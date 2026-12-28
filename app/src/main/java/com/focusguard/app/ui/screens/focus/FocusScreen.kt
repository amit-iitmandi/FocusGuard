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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.ui.components.MultiAppPickerDialog
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.usage.InstalledAppInfo
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    repository: FocusRepository,
    usageTracker: UsageTracker
) {
    val scope = rememberCoroutineScope()
    val activeSession by repository.observeActiveSession().collectAsState(initial = null)
    val recentSessions by repository.observeRecentSessions().collectAsState(initial = emptyList())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var durationMinutes by remember { mutableIntStateOf(25) }
    var label by remember { mutableStateOf("Deep Work") }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAppPicker by remember { mutableStateOf(false) }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Focus Timer", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Quick-block distracting apps for an instant deep-work sprint",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(session.label, style = MaterialTheme.typography.titleLarge, color = FocusTeal)
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(modifier = Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                            val track = MaterialTheme.colorScheme.surfaceContainerHighest
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                                val inset = stroke.width / 2f
                                val sz = Size(size.width - stroke.width, size.height - stroke.width)
                                drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = stroke)
                                drawArc(FocusTeal, -90f, 360f * frac, false, Offset(inset, inset), sz, style = stroke)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.displaySmall
                                )
                                Text(
                                    text = "${session.packages.size} apps blocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        OutlinedButton(
                            onClick = { scope.launch { repository.stopAllSessions() } },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Stop, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("End session early", color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Session goal") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60, 90).forEach { m ->
                                FilterChip(
                                    selected = durationMinutes == m,
                                    onClick = { durationMinutes = m },
                                    label = { Text(BlockingRules.formatDurationMinutes(m)) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showAppPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Choose apps to block (${selectedPackages.size} selected)")
                        }
                        Button(
                            enabled = selectedPackages.isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    repository.startFocusSession(label.trim(), durationMinutes, selectedPackages)
                                    nowMillis = System.currentTimeMillis()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start ${BlockingRules.formatDurationMinutes(durationMinutes)} Focus")
                        }
                    }
                }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item {
                Text("Recent sessions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
            }
            items(recentSessions.take(8), key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            null,
                            tint = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant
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
                            text = if (item.completed) "Completed" else if (item.isActive) "Active" else "Stopped",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
