package com.focusguard.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Upload
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.focusguard.app.BuildConfig
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.R
import com.focusguard.app.data.backup.FocusBackup
import com.focusguard.app.data.backup.FocusBackupManager
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.prefs.ThemeMode
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.NudgeMessages
import com.focusguard.app.domain.NudgeTone
import com.focusguard.app.security.PinHasher
import com.focusguard.app.service.MonitoringService
import com.focusguard.app.ui.components.VerifyPinDialog
import com.focusguard.app.ui.theme.FocusAmber
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repository: FocusRepository,
    preferences: PreferencesManager,
    usageTracker: UsageTracker,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val prefs by preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
    val todayKey = remember { LocalDate.now().toString() }
    val todayPuzzleLevel = preferences.unlockDifficultyFor(prefs, todayKey)

    var showThemeDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showCooldownDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showNudgeIntervalDialog by remember { mutableStateOf(false) }
    var showNudgeToneDialog by remember { mutableStateOf(false) }
    var showCustomNudgeDialog by remember { mutableStateOf(false) }
    var showPuzzleTypeDialog by remember { mutableStateOf(false) }
    var pendingRestoreBackup by remember { mutableStateOf<FocusBackup?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = withContext(Dispatchers.IO) { repository.exportBackupJson(prefs) }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                snackbar.showSnackbar(
                    if (result.isSuccess) "Backup exported successfully"
                    else "Export failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsed = runCatching {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.readBytes().toString(Charsets.UTF_8)
                        } ?: error("Could not read file")
                    }
                    FocusBackupManager.parseBackup(raw)
                }
                parsed.onSuccess { pendingRestoreBackup = it }
                    .onFailure {
                        snackbar.showSnackbar("Invalid backup file: ${it.message ?: "parse error"}")
                    }
            }
        }
    }

    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasUsage = remember(resumeTick) { usageTracker.hasUsageStatsPermission() }
    val hasOverlay = remember(resumeTick) { usageTracker.hasOverlayPermission() }
    val ignoringBattery = remember(resumeTick) { usageTracker.isIgnoringBatteryOptimizations() }
    val hasNotif = remember(resumeTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun guard(action: () -> Unit) {
        if (prefs.pinLockEnabled) pendingPinAction = action else action()
    }

    pendingPinAction?.let { action ->
        VerifyPinDialog(
            onVerify = { preferences.verifyPin(it) },
            onSuccess = {
                pendingPinAction = null
                action()
            },
            onDismiss = { pendingPinAction = null }
        )
    }

    pendingRestoreBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestoreBackup = null },
            title = { Text("Restore Backup", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Found ${backup.limits.size} app limits, ${backup.groups.size} groups, and ${backup.schedules.size} schedules.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Choose Merge to keep existing rules or Replace to overwrite them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val toRestore = backup
                    pendingRestoreBackup = null
                    scope.launch {
                        val s = withContext(Dispatchers.IO) { repository.restoreBackup(toRestore, replaceExisting = false) }
                        preferences.setDailyGoalMinutes(toRestore.settings.dailyGoalMinutes)
                        preferences.setWarningEnabled(toRestore.settings.warningEnabled)
                        preferences.setStrictCooldownSeconds(toRestore.settings.strictCooldownSeconds)
                        preferences.setLongUseNudgeEnabled(toRestore.settings.longUseNudgeEnabled)
                        preferences.setLongUseIntervalMinutes(toRestore.settings.longUseIntervalMinutes)
                        preferences.setNudgeTone(NudgeTone.fromKey(toRestore.settings.nudgeTone))
                        preferences.setCustomNudgeMessage(toRestore.settings.customNudgeMessage)
                        preferences.setChallengeType(ChallengeType.fromKey(toRestore.settings.challengeType))
                        preferences.setFocusRewardEnabled(toRestore.settings.focusRewardEnabled)
                        snackbar.showSnackbar("Merged ${s.limitsRestored} limits, ${s.groupsRestored} groups, ${s.schedulesRestored} schedules")
                    }
                }) { Text("Merge") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingRestoreBackup = null }) { Text("Cancel") }
                    TextButton(onClick = {
                        val toRestore = backup
                        pendingRestoreBackup = null
                        guard {
                            scope.launch {
                                val s = withContext(Dispatchers.IO) { repository.restoreBackup(toRestore, replaceExisting = true) }
                                preferences.setDailyGoalMinutes(toRestore.settings.dailyGoalMinutes)
                                preferences.setWarningEnabled(toRestore.settings.warningEnabled)
                                preferences.setStrictCooldownSeconds(toRestore.settings.strictCooldownSeconds)
                                preferences.setLongUseNudgeEnabled(toRestore.settings.longUseNudgeEnabled)
                                preferences.setLongUseIntervalMinutes(toRestore.settings.longUseIntervalMinutes)
                                preferences.setNudgeTone(NudgeTone.fromKey(toRestore.settings.nudgeTone))
                                preferences.setCustomNudgeMessage(toRestore.settings.customNudgeMessage)
                                preferences.setChallengeType(ChallengeType.fromKey(toRestore.settings.challengeType))
                                preferences.setFocusRewardEnabled(toRestore.settings.focusRewardEnabled)
                                snackbar.showSnackbar("Replaced with ${s.limitsRestored} limits, ${s.groupsRestored} groups, ${s.schedulesRestored} schedules")
                            }
                        }
                    }) { Text("Replace", color = MaterialTheme.colorScheme.error) }
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { preferences.setThemeMode(mode) }
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(selected = prefs.themeMode == mode, onClick = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(mode.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showGoalDialog) {
        var goal by remember { mutableFloatStateOf(prefs.dailyGoalMinutes.toFloat()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Daily screen time goal") },
            text = {
                Column {
                    Text(
                        BlockingRules.formatDurationMinutes(goal.toInt()),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = goal,
                        onValueChange = { goal = it },
                        valueRange = 30f..480f,
                        steps = 29
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferences.setDailyGoalMinutes(goal.toInt()) }
                    showGoalDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCooldownDialog) {
        AlertDialog(
            onDismissRequest = { showCooldownDialog = false },
            title = { Text("Unlock breathing delay") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pause duration required before unlocking +5 extra minutes on a blocked app:", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 10, 20, 30, 60).forEach { sec ->
                            FilterChip(
                                selected = prefs.strictCooldownSeconds == sec,
                                onClick = {
                                    scope.launch { preferences.setStrictCooldownSeconds(sec) }
                                    showCooldownDialog = false
                                },
                                label = { Text("${sec}s") }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCooldownDialog = false }) { Text("Close") } }
        )
    }

    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("Protect Rules with PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Require a 4–6 digit PIN before disabling or loosening limits and schedules.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it; error = null },
                        label = { Text("PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirm = it; error = null },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        !PinHasher.isValidPin(pin) -> error = "PIN must be 4–6 digits"
                        pin != confirm -> error = "PINs do not match"
                        else -> {
                            scope.launch {
                                preferences.setPin(pin)
                                snackbar.showSnackbar("Settings PIN enabled")
                            }
                            showPinSetupDialog = false
                        }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FocusGuard is 100% offline-first and private.", fontWeight = FontWeight.SemiBold)
                    Text("• Usage statistics are read locally via Android's UsageStatsManager and never leave your device.")
                    Text("• No account, cloud sync, analytics, or ads.")
                    Text("• Essential system apps (Phone, Messages, Clock, Settings, Launcher) are never blocked.")
                    Text("• Any PIN you set is hashed locally with salted SHA-256.")
                }
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (showNudgeIntervalDialog) {
        AlertDialog(
            onDismissRequest = { showNudgeIntervalDialog = false },
            title = { Text("Check-in interval", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Send a gentle reminder when you stay continuously inside the same app for:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 20, 30, 45, 60).forEach { min ->
                            FilterChip(
                                selected = prefs.longUseIntervalMinutes == min,
                                onClick = {
                                    scope.launch { preferences.setLongUseIntervalMinutes(min) }
                                    showNudgeIntervalDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                label = { Text(BlockingRules.formatDurationMinutes(min)) }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNudgeIntervalDialog = false }) { Text("Close") } }
        )
    }

    if (showNudgeToneDialog) {
        AlertDialog(
            onDismissRequest = { showNudgeToneDialog = false },
            title = { Text("Message tone", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NudgeTone.entries.forEach { tone ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { preferences.setNudgeTone(tone) }
                                    showNudgeToneDialog = false
                                    if (tone == NudgeTone.CUSTOM && prefs.customNudgeMessage.isBlank()) {
                                        showCustomNudgeDialog = true
                                    }
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(selected = prefs.nudgeTone == tone, onClick = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(tone.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (tone == NudgeTone.CUSTOM && prefs.customNudgeMessage.isBlank()) {
                                        "Tap to write your own message using {app} & {time}"
                                    } else {
                                        "\"${NudgeMessages.sampleForTone(tone, prefs.customNudgeMessage)}\""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNudgeToneDialog = false }) { Text("Close") } }
        )
    }

    if (showCustomNudgeDialog) {
        var draft by remember(prefs.customNudgeMessage) {
            mutableStateOf(
                prefs.customNudgeMessage.ifBlank {
                    "Pause for a second — you've been on {app} for {time}."
                }
            )
        }
        AlertDialog(
            onDismissRequest = { showCustomNudgeDialog = false },
            title = { Text("Your custom message", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Write your own reminder. Tap a chip to insert the app name or elapsed time:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 220) draft = it },
                        label = { Text("Reminder message") },
                        minLines = 3,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = { draft = "$draft {app}".trimStart() },
                            shape = RoundedCornerShape(10.dp),
                            label = { Text("+ {app}") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { draft = "$draft {time}".trimStart() },
                            shape = RoundedCornerShape(10.dp),
                            label = { Text("+ {time}") }
                        )
                    }
                    Text(
                        text = "Preview: \"${NudgeMessages.formatTemplate(draft, "YouTube", "20m")}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        scope.launch {
                            preferences.setCustomNudgeMessage(draft.trim())
                            preferences.setNudgeTone(NudgeTone.CUSTOM)
                            snackbar.showSnackbar("Custom message saved")
                        }
                        showCustomNudgeDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomNudgeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPuzzleTypeDialog) {
        AlertDialog(
            onDismissRequest = { showPuzzleTypeDialog = false },
            title = { Text("Friction puzzle", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChallengeType.entries.forEach { type ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { preferences.setChallengeType(type) }
                                    showPuzzleTypeDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(selected = prefs.challengeType == type, onClick = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(type.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    type.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPuzzleTypeDialog = false }) { Text("Close") } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionLabel("Protection")
            CardGroup {
                SwitchRow(
                    icon = Icons.Outlined.Shield,
                    title = "Background monitoring",
                    subtitle = "Enforce limits & schedules continuously",
                    checked = prefs.monitoringEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            guard {
                                scope.launch {
                                    preferences.setMonitoringEnabled(false)
                                    MonitoringService.stop(context)
                                }
                            }
                        } else {
                            scope.launch {
                                preferences.setMonitoringEnabled(true)
                                if (hasUsage) MonitoringService.start(context)
                            }
                        }
                    }
                )
                ActionRow(
                    icon = Icons.Outlined.Timer,
                    title = "Daily screen time goal",
                    subtitle = BlockingRules.formatDurationMinutes(prefs.dailyGoalMinutes),
                    onClick = { showGoalDialog = true }
                )
                SwitchRow(
                    icon = Icons.Outlined.Notifications,
                    title = "5-minute warning alert",
                    subtitle = "Notify before an app hits its daily limit",
                    checked = prefs.warningEnabled,
                    onCheckedChange = { scope.launch { preferences.setWarningEnabled(it) } }
                )
                ActionRow(
                    icon = Icons.Outlined.Extension,
                    title = "Friction puzzle",
                    subtitle = "${prefs.challengeType.label} · Next unlock: Level $todayPuzzleLevel",
                    onClick = { guard { showPuzzleTypeDialog = true } }
                )
                SwitchRow(
                    icon = Icons.Outlined.Savings,
                    title = "Earned time rewards",
                    subtitle = "Focus sessions bank minutes (${prefs.earnedMinutesBalance}m available)",
                    checked = prefs.focusRewardEnabled,
                    onCheckedChange = { scope.launch { preferences.setFocusRewardEnabled(it) } }
                )
                ActionRow(
                    icon = Icons.Outlined.Timer,
                    title = "Unlock breathing pause",
                    subtitle = if (prefs.strictCooldownSeconds == 0) "No delay" else "${prefs.strictCooldownSeconds}s pause (when puzzle is off)",
                    onClick = { guard { showCooldownDialog = true } }
                )
                SwitchRow(
                    icon = Icons.Outlined.Lock,
                    title = "PIN protect rules",
                    subtitle = "Prevent impulsive limit/schedule edits",
                    checked = prefs.pinLockEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) showPinSetupDialog = true
                        else guard { scope.launch { preferences.disablePin() } }
                    }
                )
            }

            SectionLabel("Check-in Messages")
            CardGroup {
                SwitchRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Long-use nudges",
                    subtitle = "Send a creative check-in during long sessions",
                    checked = prefs.longUseNudgeEnabled,
                    onCheckedChange = { scope.launch { preferences.setLongUseNudgeEnabled(it) } }
                )
                ActionRow(
                    icon = Icons.Outlined.Timer,
                    title = "Check-in interval",
                    subtitle = "Every ${BlockingRules.formatDurationMinutes(prefs.longUseIntervalMinutes)} in one sitting",
                    onClick = { showNudgeIntervalDialog = true }
                )
                ActionRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Message tone",
                    subtitle = prefs.nudgeTone.label,
                    onClick = { showNudgeToneDialog = true }
                )
                ActionRow(
                    icon = Icons.Outlined.EditNote,
                    title = "Custom message",
                    subtitle = if (prefs.customNudgeMessage.isBlank()) {
                        "Write your own reminder with {app} & {time}"
                    } else {
                        "\"${prefs.customNudgeMessage}\""
                    },
                    onClick = { showCustomNudgeDialog = true }
                )
                ActionRow(
                    icon = Icons.AutoMirrored.Outlined.Send,
                    title = "Send test nudge",
                    subtitle = "Preview your notification right now",
                    onClick = {
                        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        if (!canNotify) {
                            scope.launch { snackbar.showSnackbar("Allow Notifications below first") }
                        } else {
                            val msg = NudgeMessages.buildCheckIn(
                                tone = prefs.nudgeTone,
                                customTemplate = prefs.customNudgeMessage,
                                appLabel = "YouTube",
                                minutes = prefs.longUseIntervalMinutes,
                                seed = (System.currentTimeMillis() / 1000L).toInt()
                            )
                            val notif = NotificationCompat.Builder(context, FocusGuardApp.ALERTS_CHANNEL_ID)
                                .setSmallIcon(R.drawable.ic_notification)
                                .setContentTitle(msg.title)
                                .setContentText(msg.body)
                                .setStyle(NotificationCompat.BigTextStyle().bigText(msg.body))
                                .setAutoCancel(true)
                                .setPriority(NotificationCompat.PRIORITY_HIGH)
                                .build()
                            NotificationManagerCompat.from(context).notify(MonitoringService.NUDGE_NOTIFICATION_ID, notif)
                            scope.launch { snackbar.showSnackbar("Test nudge sent!") }
                        }
                    }
                )
            }

            SectionLabel("Permissions Health")
            CardGroup {
                PermRow(
                    icon = Icons.Outlined.QueryStats,
                    title = "Usage Access (Required)",
                    subtitle = if (hasUsage) "Granted" else "Tap to enable (use App Info → ⋮ → Allow restricted settings if blocked)",
                    granted = hasUsage,
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                )
                PermRow(
                    icon = Icons.Outlined.Layers,
                    title = "Display over other apps",
                    subtitle = if (hasOverlay) "Granted — faster blocking" else "Recommended for instant blocking",
                    granted = hasOverlay,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                )
                PermRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifications",
                    subtitle = if (hasNotif) "Granted" else "Tap to allow warnings & focus alerts",
                    granted = hasNotif,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                PermRow(
                    icon = Icons.Outlined.BatteryChargingFull,
                    title = "App Info & Battery",
                    subtitle = if (ignoringBattery) "Unrestricted battery active" else "Open App Info → Battery → Unrestricted (also holds ⋮ Allow restricted settings)",
                    granted = ignoringBattery,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    }
                )
            }

            SectionLabel("Backup & Restore")
            CardGroup {
                ActionRow(
                    icon = Icons.Outlined.Upload,
                    title = "Export backup (JSON)",
                    subtitle = "Save limits, groups, schedules & settings locally",
                    onClick = { exportBackupLauncher.launch("focusguard-backup-$todayKey.json") }
                )
                ActionRow(
                    icon = Icons.Outlined.Download,
                    title = "Restore backup (JSON)",
                    subtitle = "Merge or replace rules from a saved file",
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) }
                )
            }

            SectionLabel("Appearance & About")
            CardGroup {
                ActionRow(
                    icon = Icons.Outlined.DarkMode,
                    title = "Theme",
                    subtitle = prefs.themeMode.label,
                    onClick = { showThemeDialog = true }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow(
                        icon = Icons.Outlined.Palette,
                        title = "Material You colors",
                        subtitle = "Match accents to your wallpaper",
                        checked = prefs.useDynamicColor,
                        onCheckedChange = { scope.launch { preferences.setDynamicColor(it) } }
                    )
                }
                ActionRow(
                    icon = Icons.Outlined.PrivacyTip,
                    title = "Privacy policy",
                    subtitle = "100% offline — version ${BuildConfig.VERSION_NAME}",
                    onClick = { showPrivacyDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
    )
}

@Composable
private fun CardGroup(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = classicCardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (granted) FocusTeal else FocusAmber
        )
    }
}
