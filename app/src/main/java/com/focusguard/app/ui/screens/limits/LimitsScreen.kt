package com.focusguard.app.ui.screens.limits

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.focusguard.app.data.local.AppGroupEntity
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.ui.components.AppIconImage
import com.focusguard.app.ui.components.MultiAppPickerDialog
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
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val limits by repository.observeLimits().collectAsState(initial = emptyList())
    val groups by repository.observeGroups().collectAsState(initial = emptyList())
    val limitMap = remember(limits) { limits.associateBy { it.packageName } }

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var usageMap by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var opensMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var sectionTab by remember { mutableIntStateOf(0) } // 0 = Apps, 1 = Groups
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Limited, 2=Used today
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var editingGroup by remember { mutableStateOf<AppGroupEntity?>(null) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { usageTracker.getLaunchableApps() }
        if (usageTracker.hasUsageStatsPermission()) {
            val today = withContext(Dispatchers.IO) { usageTracker.getTodaySummary() }
            usageMap = today.apps.associate { it.packageName to it.usageMillis }
            opensMap = today.apps.associate { it.packageName to it.launchCount }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (sectionTab == 1) {
                FloatingActionButton(
                    onClick = { showCreateGroup = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New group")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text(
                    "ALLOWANCES & FRICTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    if (sectionTab == 0) "App Limits" else "Shared Groups",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    if (sectionTab == 0) "Time caps, launch limits, delay-to-open & intent prompts."
                    else "Pool daily budgets across multiple distracting apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                // Segmented Apps | Groups switch
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        listOf("Apps (${limits.count { it.isEnabled }})" to 0, "Groups (${groups.count { it.isEnabled }})" to 1).forEach { (title, idx) ->
                            val selected = sectionTab == idx
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { sectionTab = idx }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (sectionTab == 0) {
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
            }

            if (sectionTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val limit = limitMap[app.packageName]
                        val usedMs = usageMap[app.packageName] ?: 0L
                        val opens = opensMap[app.packageName] ?: 0
                        val effectiveMin = limit?.let { BlockingRules.effectiveLimitMinutes(it, todayKey) }
                        val effectiveOpens = limit?.let { BlockingRules.effectiveMaxOpens(it, todayKey) } ?: 0
                        val statusColor = when {
                            limit == null || !limit.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                            effectiveMin == 0 -> FocusCoral
                            effectiveMin != null && usedMs >= effectiveMin * 60_000L -> FocusCoral
                            effectiveOpens > 0 && opens > effectiveOpens -> FocusCoral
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
                                            if (opens > 0) append(" · $opens opens")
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

                                if (limit != null && (limit.maxOpensPerDay > 0 || limit.delayToOpenSeconds > 0 || limit.intentPromptEnabled)) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (limit.maxOpensPerDay > 0) {
                                            MiniBadge("Max $opens/${effectiveOpens} opens", if (opens > effectiveOpens) FocusCoral else MaterialTheme.colorScheme.primary)
                                        }
                                        if (limit.delayToOpenSeconds > 0) {
                                            MiniBadge("${limit.delayToOpenSeconds}s pause", FocusAmber)
                                        }
                                        if (limit.intentPromptEnabled) {
                                            MiniBadge("Intent prompt", FocusTeal)
                                        }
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
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (groups.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.FolderCopy, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                                    Text("No shared groups yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap + to combine Instagram, YouTube, and Reddit under one shared daily allowance.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(groups, key = { it.id }) { group ->
                        val effectiveMin = BlockingRules.effectiveGroupLimitMinutes(group, todayKey)
                        val groupUsedMs = group.packages.sumOf { usageMap[it] ?: 0L }
                        val frac = if (effectiveMin > 0) (groupUsedMs.toFloat() / (effectiveMin * 60_000L)).coerceIn(0f, 1f) else 1f
                        val barColor = when {
                            !group.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                            effectiveMin == 0 || groupUsedMs >= effectiveMin * 60_000L -> FocusCoral
                            frac >= 0.8f -> FocusAmber
                            else -> FocusTeal
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingGroup = group }
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(group.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${group.packages.size} apps · ${BlockingRules.formatDuration(groupUsedMs)} of ${BlockingRules.formatDurationMinutes(effectiveMin)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = barColor
                                        )
                                    }
                                    Switch(
                                        checked = group.isEnabled,
                                        onCheckedChange = { enabled ->
                                            guardAction(!enabled) {
                                                scope.launch { repository.toggleGroup(group, enabled) }
                                            }
                                        }
                                    )
                                }
                                if (group.packages.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.packages.take(6).forEach { pkg ->
                                            AppIconImage(pkg, usageTracker, size = 26.dp)
                                        }
                                    }
                                } else {
                                    Text(
                                        "Tap to pick apps for this shared budget.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        val existing: AppLimitEntity? = limitMap[app.packageName]
        var minutes by remember(app) { mutableFloatStateOf((existing?.dailyLimitMinutes ?: 30).toFloat()) }
        var maxOpens by remember(app) { mutableIntStateOf(existing?.maxOpensPerDay ?: 0) }
        var delaySecs by remember(app) { mutableIntStateOf(existing?.delayToOpenSeconds ?: 0) }
        var intentEnabled by remember(app) { mutableStateOf(existing?.intentPromptEnabled ?: false) }

        ModalBottomSheet(onDismissRequest = { selectedApp = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(app.packageName, usageTracker, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(app.appLabel, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Today: ${BlockingRules.formatDuration(usageMap[app.packageName] ?: 0L)} · ${opensMap[app.packageName] ?: 0} opens",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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
                    steps = 47
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Block", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (m, label) ->
                        FilterChip(selected = minutes.toInt() == m, onClick = { minutes = m.toFloat() }, label = { Text(label) })
                    }
                }

                Text("MAX OPENS / DAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Unlimited", 3 to "3", 5 to "5", 6 to "6", 8 to "8", 10 to "10", 15 to "15").forEach { (n, label) ->
                        FilterChip(selected = maxOpens == n, onClick = { maxOpens = n }, label = { Text(label) })
                    }
                }

                Text("DELAY-TO-OPEN PAUSE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Off", 5 to "5s", 10 to "10s", 15 to "15s").forEach { (s, label) ->
                        FilterChip(selected = delaySecs == s, onClick = { delaySecs = s }, label = { Text(label) })
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { intentEnabled = !intentEnabled }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("\"Why are you opening this?\"", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Prompt once per visit & chart triggers on Today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = intentEnabled, onCheckedChange = { intentEnabled = it })
                }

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
                        }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { selectedApp = null }) { Text("Cancel") }
                        Button(onClick = {
                            val newMin = minutes.toInt()
                            val loosening = existing != null && newMin > existing.dailyLimitMinutes
                            guardAction(loosening) {
                                scope.launch {
                                    repository.saveLimit(
                                        pkg = app.packageName,
                                        label = app.appLabel,
                                        dailyLimitMinutes = newMin,
                                        enabled = true,
                                        maxOpensPerDay = maxOpens,
                                        delayToOpenSeconds = delaySecs,
                                        intentPromptEnabled = intentEnabled
                                    )
                                }
                                selectedApp = null
                            }
                        }) { Text("Save") }
                    }
                }
            }
        }
    }

    val activeGroupDraft = editingGroup ?: if (showCreateGroup) AppGroupEntity(name = "", dailyLimitMinutes = 45) else null
    if (activeGroupDraft != null) {
        GroupEditorSheet(
            initial = activeGroupDraft,
            installedApps = installedApps,
            usageTracker = usageTracker,
            onDismiss = {
                editingGroup = null
                showCreateGroup = false
            },
            onSave = { updated ->
                scope.launch { repository.saveGroup(updated) }
                editingGroup = null
                showCreateGroup = false
            },
            onDelete = if (editingGroup != null) {
                {
                    val target = editingGroup!!
                    guardAction(true) {
                        scope.launch { repository.deleteGroup(target) }
                        editingGroup = null
                    }
                }
            } else null
        )
    }
}

@Composable
private fun MiniBadge(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupEditorSheet(
    initial: AppGroupEntity,
    installedApps: List<InstalledAppInfo>,
    usageTracker: UsageTracker,
    onDismiss: () -> Unit,
    onSave: (AppGroupEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var minutes by remember(initial) { mutableFloatStateOf(initial.dailyLimitMinutes.toFloat()) }
    var selectedPkgs by remember(initial) { mutableStateOf(initial.packages) }
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        MultiAppPickerDialog(
            title = "Apps in group",
            installedApps = installedApps,
            initialSelected = selectedPkgs,
            usageTracker = usageTracker,
            onDismiss = { showPicker = false },
            onConfirm = {
                selectedPkgs = it
                showPicker = false
            }
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (initial.id == 0L) "New Shared Group" else "Edit Group Budget",
                style = MaterialTheme.typography.headlineMedium
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Group name (e.g., Social Media)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (minutes.toInt() == 0) "Always blocked (0m combined)"
                else "Shared daily cap: ${BlockingRules.formatDurationMinutes(minutes.toInt())}",
                style = MaterialTheme.typography.titleMedium,
                color = if (minutes.toInt() == 0) FocusCoral else MaterialTheme.colorScheme.primary
            )
            Slider(
                value = minutes,
                onValueChange = { minutes = it },
                valueRange = 0f..240f,
                steps = 47
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90, 120).forEach { m ->
                    FilterChip(
                        selected = minutes.toInt() == m,
                        onClick = { minutes = m.toFloat() },
                        label = { Text(BlockingRules.formatDurationMinutes(m)) }
                    )
                }
            }
            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Select apps (${selectedPkgs.size} chosen)")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSave(
                                initial.copy(
                                    name = name.trim(),
                                    dailyLimitMinutes = minutes.toInt(),
                                    packagesCsv = selectedPkgs.joinToString(","),
                                    isEnabled = selectedPkgs.isNotEmpty()
                                )
                            )
                        }
                    ) { Text("Save") }
                }
            }
        }
    }
}
