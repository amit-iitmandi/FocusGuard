package com.focusguard.app.ui.screens.schedules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.ui.components.MultiAppPickerDialog
import com.focusguard.app.ui.components.VerifyPinDialog
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.InstalledAppInfo
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen(
    repository: FocusRepository,
    usageTracker: UsageTracker,
    preferences: PreferencesManager
) {
    val scope = rememberCoroutineScope()
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val schedules by repository.observeSchedules().collectAsState(initial = emptyList())
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
    var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { usageTracker.getLaunchableApps() }
    }

    fun guard(action: () -> Unit) {
        if (prefs.pinLockEnabled) pendingProtectedAction = action else action()
    }

    pendingProtectedAction?.let { action ->
        VerifyPinDialog(
            onVerify = { preferences.verifyPin(it) },
            onSuccess = {
                pendingProtectedAction = null
                action()
            },
            onDismiss = { pendingProtectedAction = null }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingSchedule = ScheduleEntity(
                        name = "Focus Block",
                        daysMask = 0b0011111,
                        startMinute = 9 * 60,
                        endMinute = 17 * 60,
                        isEnabled = true
                    )
                },
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("New schedule") }
            )
        }
    ) { innerPadding ->
        val now = remember { LocalDateTime.now() }
        val cardBorder = classicCardBorder()
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Text(
                    "TIMETABLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text("Schedules", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Quiet hours and weekday rules (overnight ranges supported).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(schedules, key = { it.id }) { schedule ->
                val isNowActive = BlockingRules.isScheduleActiveAt(schedule, now) && schedule.packages.isNotEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingSchedule = schedule }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Schedule,
                                null,
                                tint = if (isNowActive) FocusTeal else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(schedule.name, style = MaterialTheme.typography.titleMedium)
                                    if (schedule.strictMode) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Outlined.Lock, "Strict Mode", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(
                                    text = "${BlockingRules.formatMinutesOfDay(schedule.startMinute)} – ${BlockingRules.formatMinutesOfDay(schedule.endMinute)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = schedule.isEnabled,
                                onCheckedChange = { enabled ->
                                    if (!enabled) {
                                        guard { scope.launch { repository.toggleSchedule(schedule, false) } }
                                    } else {
                                        scope.launch { repository.toggleSchedule(schedule, true) }
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${BlockingRules.formatDays(schedule.daysMask)} · ${
                                    if (schedule.packages.isEmpty()) "Tap to pick apps" else "${schedule.packages.size} apps"
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (schedule.packages.isEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isNowActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = FocusTeal.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        "Active now",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FocusTeal,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSchedule?.let { initial ->
        ScheduleEditorDialog(
            initial = initial,
            installedApps = installedApps,
            usageTracker = usageTracker,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                scope.launch { repository.saveSchedule(updated) }
                editingSchedule = null
            },
            onDelete = if (initial.id > 0L) {
                {
                    guard {
                        scope.launch { repository.deleteSchedule(initial) }
                        editingSchedule = null
                    }
                }
            } else null
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleEntity,
    installedApps: List<InstalledAppInfo>,
    usageTracker: UsageTracker,
    onDismiss: () -> Unit,
    onSave: (ScheduleEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial.name) }
    var daysMask by remember { mutableIntStateOf(initial.daysMask) }
    var startMin by remember { mutableIntStateOf(initial.startMinute) }
    var endMin by remember { mutableIntStateOf(initial.endMinute) }
    var selectedPackages by remember { mutableStateOf(initial.packages) }
    var strictMode by remember { mutableStateOf(initial.strictMode) }
    var showAppPicker by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    if (showAppPicker) {
        MultiAppPickerDialog(
            title = "Apps to block",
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

    if (pickingStartTime) {
        val state = rememberTimePickerState(initialHour = startMin / 60, initialMinute = startMin % 60)
        AlertDialog(
            onDismissRequest = { pickingStartTime = false },
            title = { Text("Start time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    startMin = state.hour * 60 + state.minute
                    pickingStartTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingStartTime = false }) { Text("Cancel") } }
        )
    }

    if (pickingEndTime) {
        val state = rememberTimePickerState(initialHour = endMin / 60, initialMinute = endMin % 60)
        AlertDialog(
            onDismissRequest = { pickingEndTime = false },
            title = { Text("End time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    endMin = state.hour * 60 + state.minute
                    pickingEndTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingEndTime = false }) { Text("Cancel") } }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial.id == 0L) "New schedule" else "Edit schedule")
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickingStartTime = true }, modifier = Modifier.weight(1f)) {
                        Text(BlockingRules.formatMinutesOfDay(startMin))
                    }
                    OutlinedButton(onClick = { pickingEndTime = true }, modifier = Modifier.weight(1f)) {
                        Text(BlockingRules.formatMinutesOfDay(endMin))
                    }
                }
                if (startMin > endMin) {
                    Text(
                        "Overnight schedule (${BlockingRules.formatMinutesOfDay(startMin)} → next day ${BlockingRules.formatMinutesOfDay(endMin)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                // Day pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val days = listOf(
                        DayOfWeek.MONDAY to "M",
                        DayOfWeek.TUESDAY to "T",
                        DayOfWeek.WEDNESDAY to "W",
                        DayOfWeek.THURSDAY to "T",
                        DayOfWeek.FRIDAY to "F",
                        DayOfWeek.SATURDAY to "S",
                        DayOfWeek.SUNDAY to "S"
                    )
                    days.forEach { (dow, letter) ->
                        val active = BlockingRules.isDaySelected(daysMask, dow)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                                .clickable { daysMask = BlockingRules.toggleDay(daysMask, dow) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Select apps (${selectedPackages.size} chosen)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Strict Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Prevent early unlock during this window", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = strictMode, onCheckedChange = { strictMode = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            daysMask = daysMask,
                            startMinute = startMin,
                            endMinute = endMin,
                            packagesCsv = selectedPackages.joinToString(","),
                            strictMode = strictMode,
                            isEnabled = if (initial.id == 0L) true else initial.isEnabled
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
