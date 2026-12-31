package com.focusguard.app.ui.screens.focus

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.data.prefs.PreferencesManager
import com.focusguard.app.data.repository.FocusRepository
import com.focusguard.app.domain.BlockingRules
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.ui.components.FocusGem
import com.focusguard.app.ui.components.MultiAppPickerDialog
import com.focusguard.app.ui.components.UnlockChallengeDialog
import com.focusguard.app.ui.theme.FocusCoral
import com.focusguard.app.ui.theme.FocusTeal
import com.focusguard.app.ui.theme.OpalLilac
import com.focusguard.app.ui.theme.OpalMint
import com.focusguard.app.ui.theme.OpalSky
import com.focusguard.app.ui.theme.OpalViolet
import com.focusguard.app.ui.theme.classicCardBorder
import com.focusguard.app.usage.InstalledAppInfo
import com.focusguard.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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

    val todayKey = remember { LocalDate.now().toString() }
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
            title = "Apps to shield",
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

    val isDark = com.focusguard.app.ui.theme.LocalIsDarkTheme.current
    val cardBorder = classicCardBorder()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("The Forge", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Hold still to charge your crystal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (prefs.focusRewardEnabled) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            "+${prefs.earnedMinutesBalance}m vault",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        item {
            val session = activeSession
            if (session != null && session.endsAt > nowMillis) {
                val totalMs = (session.durationMinutes * 60_000L).coerceAtLeast(1L)
                val remainingMs = (session.endsAt - nowMillis).coerceAtLeast(0L)
                val elapsedFrac = (1f - (remainingMs.toFloat() / totalMs)).coerceIn(0f, 1f)
                val mins = remainingMs / 60_000L
                val secs = (remainingMs / 1000L) % 60L

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = FocusTeal.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, FocusTeal.copy(alpha = 0.34f))
                        ) {
                            Text(
                                text = "● DISTILLING ${session.label.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = FocusTeal,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        FocusGem(
                            score = 62,
                            size = 212.dp,
                            pulseActive = true,
                            showOrbitals = true,
                            showBeam = isDark,
                            orbitalColor = com.focusguard.app.ui.theme.GeodeCopper,
                            overrideDrawable = com.focusguard.app.R.drawable.gem_amethyst_sapphire
                        )
                        Text(
                            text = "%02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.displayLarge,
                            color = if (isDark) com.focusguard.app.ui.theme.GeodeChampagne else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${session.packages.size} distracting apps sealed · ${session.durationMinutes}m ritual",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(999.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(elapsedFrac.coerceAtLeast(0.04f))
                                    .height(7.dp)
                                    .background(
                                        brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(
                                                com.focusguard.app.ui.theme.GeodeSeafoam,
                                                com.focusguard.app.ui.theme.GeodeGold,
                                                com.focusguard.app.ui.theme.GeodeCopper
                                            )
                                        ),
                                        shape = RoundedCornerShape(999.dp)
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (prefs.focusRewardEnabled) {
                            val reward = (session.durationMinutes * prefs.earnedPer25Min / 25).coerceAtLeast(2)
                            Text(
                                text = "Crystal forged at 00:00 → +${reward}m earned",
                                style = MaterialTheme.typography.labelMedium,
                                color = FocusTeal
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        OutlinedButton(
                            onClick = {
                                if (prefs.challengeType == ChallengeType.NONE) {
                                    scope.launch { repository.stopAllSessions() }
                                } else {
                                    showEndPuzzle = true
                                }
                            },
                            border = BorderStroke(1.dp, FocusCoral.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Stop, null, tint = FocusCoral, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (prefs.challengeType == ChallengeType.NONE) "Break seal" else "Break seal (Lv.$puzzleDifficulty puzzle)",
                                color = FocusCoral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FocusGem(
                            score = 62,
                            size = 152.dp,
                            pulseActive = true,
                            showOrbitals = true,
                            showBeam = isDark,
                            orbitalColor = com.focusguard.app.ui.theme.GeodeCopper,
                            overrideDrawable = com.focusguard.app.R.drawable.gem_amethyst_sapphire
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Ritual intention") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(15, 25, 45, 60, 90).forEach { m ->
                                FilterChip(
                                    selected = durationMinutes == m,
                                    onClick = { durationMinutes = m },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    label = { Text(BlockingRules.formatDurationMinutes(m), fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showAppPicker = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            border = cardBorder,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Shielded apps (${selectedPackages.size} selected)")
                        }
                        if (prefs.focusRewardEnabled) {
                            val rewardPreview = (durationMinutes * prefs.earnedPer25Min / 25).coerceAtLeast(2)
                            Text(
                                text = "Finish to bank +${rewardPreview}m earned break time",
                                style = MaterialTheme.typography.labelMedium,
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
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Icon(Icons.Outlined.Bolt, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Start ${BlockingRules.formatDurationMinutes(durationMinutes)} Focus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val shown = recentSessions.take(8)
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Recent Sessions", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        shown.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    null,
                                    tint = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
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
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (item.completed) OpalMint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = if (item.completed) "Done" else if (item.isActive) "Live" else "Ended",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.completed) FocusTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
