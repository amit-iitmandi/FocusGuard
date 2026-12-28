package com.focusguard.app.ui.screens.limits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.ui.components.AppIconImage
import com.focusguard.app.ui.components.VerifyPinDialog
import com.focusguard.app.ui.theme.FocusAmber
import com.focusguard.app.ui.theme.FocusCoral
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.InstalledAppInfo
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LimitsScreen(
    repository: FocusRepository,
    usageTracker: UsageTracker,
    preferences: PreferencesManager
) {
    val scope = rememberCoroutineScope()
    val prefs by preferences.preferencesFlow.collectAsState(initial = com.focusguard.app.data.prefs.FocusPreferences())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())
    val limitMap = remember(limits) { limits.associateBy { it.packageName } }

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var usageMap by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Limited, 2=Used today
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { usageTracker.getLaunchableApps() }
        if (usageTracker.hasUsageStatsPermission()) {
            usageMap = withContext(Dispatchers.IO) {
                usageTracker.getTodaySummary().apps.associate { it.packageName to it.usageMillis }
            }
        }
    }

    fun guardAction(isRestrictingLess: Boolean, action: () -> Unit) {
        if (prefs.pinLockEnabled && isRestrictingLess) {
            pendingProtectedAction = action
        } else {
            action()
        }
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

    val filtered = remember(installedApps, limitMap, usageMap, query, filterMode) {
        val q = query.trim().lowercase()
        installedApps.filter { app ->
            val matchesQuery = q.isEmpty() || app.appLabel.lowercase().contains(q)
            val matchesFilter = when (filterMode) {
                1 -> app.packageName in limitMap
                2 -> (usageMap[app.packageName] ?: 0L) > 0L
                else -> true
            }
            matchesQuery && matchesFilter
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { limitMap[it.packageName]?.isEnabled == true }
                .thenByDescending { usageMap[it.packageName] ?: 0L }
                .thenBy { it.appLabel.lowercase() }
        )
    }

    val todayKey = remember { LocalDate.now().toString() }
    val cardBorder = classicCardBorder()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                "ALLOWANCES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text("App Limits", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Set daily maximums or pause an app entirely.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search installed apps…") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, shape = RoundedCornerShape(10.dp), label = { Text("All") })
                FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, shape = RoundedCornerShape(10.dp), label = { Text("Limited (${limits.size})") })
                FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, shape = RoundedCornerShape(10.dp), label = { Text("Used today") })
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                val limit = limitMap[app.packageName]
                val usedMs = usageMap[app.packageName] ?: 0L
                val effectiveMin = limit?.let { BlockingRules.effectiveLimitMinutes(it, todayKey) }
                val statusColor = when {
                    limit == null || !limit.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    effectiveMin == 0 -> FocusCoral
                    effectiveMin != null && usedMs >= effectiveMin * 60_000L -> FocusCoral
                    effectiveMin != null && usedMs >= effectiveMin * 48_000L -> FocusAmber
                    else -> FocusTeal
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedApp = app }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconImage(app.packageName, usageTracker, size = 40.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                val sub = buildString {
                                    if (usedMs > 0) append("${BlockingRules.formatDuration(usedMs)} used")
                                    else append("Not used today")
                                    if (limit != null) {
                                        append(" · ")
                                        append(
                                            if (limit.dailyLimitMinutes == 0) "Always blocked"
                                            else "Limit ${BlockingRules.formatDurationMinutes(limit.dailyLimitMinutes)}"
                                        )
                                    }
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = statusColor)
                            }
                            if (limit != null) {
                                Switch(
                                    checked = limit.isEnabled,
                                    onCheckedChange = { enabled ->
                                        guardAction(!enabled) {
                                            scope.launch { repository.toggleLimitEnabled(limit, enabled) }
                                        }
                                    }
                                )
                            } else {
                                Text(
                                    text = "+ Limit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (limit != null && limit.isEnabled && effectiveMin != null && effectiveMin > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (usedMs.toFloat() / (effectiveMin * 60_000L)).coerceIn(0f, 1f) },
                                color = statusColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        val existing: AppLimitEntity? = limitMap[app.packageName]
        var minutes by remember(app) { mutableFloatStateOf((existing?.dailyLimitMinutes ?: 30).toFloat()) }

        ModalBottomSheet(onDismissRequest = { selectedApp = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 26.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(app.packageName, usageTracker, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(app.appLabel, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Today: ${BlockingRules.formatDuration(usageMap[app.packageName] ?: 0L)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = if (minutes.toInt() == 0) "Always blocked (0 min/day)"
                    else "Daily limit: ${BlockingRules.formatDurationMinutes(minutes.toInt())}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (minutes.toInt() == 0) FocusCoral else MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = minutes,
                    onValueChange = { minutes = it },
                    valueRange = 0f..240f,
                    steps = 47 // 5-minute increments
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Block", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (m, label) ->
                        FilterChip(
                            selected = minutes.toInt() == m,
                            onClick = { minutes = m.toFloat() },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (existing != null) {
                        TextButton(onClick = {
                            guardAction(true) {
                                scope.launch { repository.removeLimit(app.packageName) }
                                selectedApp = null
                            }
                        }) { Text("Remove limit", color = MaterialTheme.colorScheme.error) }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { selectedApp = null }) { Text("Cancel") }
                        TextButton(onClick = {
                            val newMin = minutes.toInt()
                            val loosening = existing != null && newMin > existing.dailyLimitMinutes
                            guardAction(loosening) {
                                scope.launch { repository.saveLimit(app.packageName, app.appLabel, newMin, true) }
                                selectedApp = null
                            }
                        }) { Text("Save", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}
