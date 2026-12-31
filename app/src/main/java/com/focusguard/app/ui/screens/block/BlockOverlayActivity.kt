package com.focusguard.app.ui.screens.block

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.domain.BlockReason
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.ui.components.AppIconImage
import com.focusguard.app.ui.components.UnlockChallengeDialog
import com.focusguard.app.ui.theme.FocusGuardTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BlockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { "This app" }
        val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE).orEmpty().ifBlank { "App blocked" }
        val reasonKey = intent.getStringExtra(EXTRA_REASON_KEY).orEmpty()
        val ruleLabel = intent.getStringExtra(EXTRA_RULE_LABEL).orEmpty()
        val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty()
        val strictMode = intent.getBooleanExtra(EXTRA_STRICT, false)
        val cooldown = intent.getIntExtra(EXTRA_COOLDOWN_SECONDS, 10)

        val container = (application as FocusGuardApp).container

        setContent {
            val prefs by container.preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
            val scope = rememberCoroutineScope()
            val todayKey = remember { java.time.LocalDate.now().toString() }
            val difficulty = container.preferences.unlockDifficultyFor(prefs, todayKey)
            val canSnooze = !strictMode && (
                reasonKey == BlockReason.DAILY_LIMIT.key ||
                    reasonKey == BlockReason.OPEN_LIMIT.key ||
                    reasonKey == BlockReason.GROUP_LIMIT.key
                )

            FocusGuardTheme(themeMode = prefs.themeMode, dynamicColor = prefs.useDynamicColor) {
                BlockScreen(
                    packageName = pkg,
                    appLabel = appLabel,
                    reasonTitle = reasonTitle,
                    ruleLabel = ruleLabel,
                    detail = detail,
                    canSnooze = canSnooze,
                    strictMode = strictMode,
                    cooldownSeconds = cooldown,
                    challengeType = prefs.challengeType,
                    challengeDifficulty = difficulty,
                    earnedMinutesAvailable = prefs.earnedMinutesBalance,
                    usageTracker = container.usageTracker,
                    onGoHome = ::goHome,
                    onSpendEarnedTime = {
                        scope.launch {
                            if (container.preferences.spendEarnedMinutes(5)) {
                                container.repository.grantBonusMinutes(pkg, 5)
                                finish()
                            }
                        }
                    },
                    onGrantFiveMinutes = {
                        scope.launch {
                            if (reasonKey == BlockReason.OPEN_LIMIT.key) {
                                container.repository.grantBonusOpen(pkg, 1)
                            } else {
                                container.repository.grantBonusMinutes(pkg, 5)
                            }
                            container.preferences.incrementDailyUnlockCount(todayKey)
                            finish()
                        }
                    }
                )
            }
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    companion object {
        const val EXTRA_PKG = "extra_pkg"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_REASON_KEY = "extra_reason_key"
        const val EXTRA_RULE_LABEL = "extra_rule_label"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_STRICT = "extra_strict"
        const val EXTRA_COOLDOWN_SECONDS = "extra_cooldown_seconds"
    }
}

@Composable
private fun BlockScreen(
    packageName: String,
    appLabel: String,
    reasonTitle: String,
    ruleLabel: String,
    detail: String,
    canSnooze: Boolean,
    strictMode: Boolean,
    cooldownSeconds: Int,
    challengeType: ChallengeType,
    challengeDifficulty: Int,
    earnedMinutesAvailable: Int,
    usageTracker: com.focusguard.app.usage.UsageTracker,
    onGoHome: () -> Unit,
    onSpendEarnedTime: () -> Unit,
    onGrantFiveMinutes: () -> Unit
) {
    var countdownRunning by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(cooldownSeconds) }
    var showPuzzle by remember { mutableStateOf(false) }

    LaunchedEffect(countdownRunning) {
        if (countdownRunning) {
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft--
            }
        }
    }

    if (showPuzzle) {
        UnlockChallengeDialog(
            challengeType = challengeType,
            actionLabel = "Unlock +5 min",
            difficulty = challengeDifficulty,
            onSolved = {
                showPuzzle = false
                onGrantFiveMinutes()
            },
            onDismiss = { showPuzzle = false }
        )
    }

    val isDark = com.focusguard.app.ui.theme.LocalIsDarkTheme.current
    val ctaBrush = if (isDark) com.focusguard.app.ui.theme.champagneGoldBrush() else com.focusguard.app.ui.theme.forestCtaBrush()
    val ctaTextColor = if (isDark) androidx.compose.ui.graphics.Color(0xFF16110C) else com.focusguard.app.ui.theme.GeodeChampagne

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(com.focusguard.app.ui.theme.signatureBackdropBrush())
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                com.focusguard.app.ui.components.FocusGem(
                    score = 92,
                    size = 188.dp,
                    pulseActive = true,
                    showOrbitals = true,
                    showBeam = isDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = com.focusguard.app.ui.theme.FocusTeal.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = reasonTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = com.focusguard.app.ui.theme.FocusTeal,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Hold the beam.",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (ruleLabel.isNotBlank()) {
                    Text(
                        text = "$appLabel is shielded · $ruleLabel",
                        style = MaterialTheme.typography.titleMedium,
                        color = com.focusguard.app.ui.theme.FocusAmber,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Take one breath. Your future self will thank you for closing this app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = ctaTextColor
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ctaBrush, RoundedCornerShape(999.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Return to your day", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ctaTextColor)
                    }
                }

                if (canSnooze && earnedMinutesAvailable >= 5) {
                    OutlinedButton(
                        onClick = onSpendEarnedTime,
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, com.focusguard.app.ui.theme.FocusTeal.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = com.focusguard.app.ui.theme.FocusTeal),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Spend 5m from Earned Vault (${earnedMinutesAvailable}m left)")
                    }
                }

                if (canSnooze) {
                    if (challengeType != ChallengeType.NONE) {
                        OutlinedButton(
                            onClick = { showPuzzle = true },
                            shape = RoundedCornerShape(999.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, com.focusguard.app.ui.theme.FocusCoral.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = com.focusguard.app.ui.theme.FocusCoral),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Break seal · Lv.$challengeDifficulty puzzle")
                        }
                    } else if (!countdownRunning) {
                        TextButton(onClick = {
                            if (cooldownSeconds <= 0) onGrantFiveMinutes()
                            else countdownRunning = true
                        }) {
                            Text("Need 5 more minutes?")
                        }
                    } else if (secondsLeft > 0) {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pause and breathe… ${secondsLeft}s", fontWeight = FontWeight.Medium)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onGrantFiveMinutes,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Unlock +5 minutes for today")
                        }
                    }
                } else if (strictMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Strict Mode is active — no early unlock.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
