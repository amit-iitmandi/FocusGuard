package com.focusguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.service.MonitoringService
import com.focusguard.app.ui.screens.dashboard.DashboardScreen
import com.focusguard.app.ui.screens.focus.FocusScreen
import com.focusguard.app.ui.screens.limits.LimitsScreen
import com.focusguard.app.ui.screens.schedules.SchedulesScreen
import com.focusguard.app.ui.screens.settings.SettingsScreen
import com.focusguard.app.ui.theme.FocusGuardTheme
import com.focusguard.app.ui.theme.OpalMint
import com.focusguard.app.ui.theme.classicCardBorder
import kotlinx.coroutines.delay

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val bottomTabs = listOf(
    NavTab("dashboard", "Sanctum", Icons.Outlined.Home, Icons.Rounded.Home),
    NavTab("limits", "Blocks", Icons.Outlined.Shield, Icons.Rounded.Shield),
    NavTab("schedules", "Rituals", Icons.Outlined.Schedule, Icons.Rounded.Schedule),
    NavTab("focus", "Forge", Icons.Outlined.Bolt, Icons.Rounded.Bolt)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as FocusGuardApp).container

        setContent {
            val prefs by container.preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
            val activeSession by container.repository.observeActiveSession().collectAsState(initial = null)
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(activeSession?.id) {
                while (activeSession != null) {
                    nowMillis = System.currentTimeMillis()
                    delay(1000L)
                }
            }

            fun navigateToTab(route: String) {
                if (navController.currentDestination?.route == route) return
                if (route == "dashboard") {
                    val popped = navController.popBackStack(
                        route = "dashboard",
                        inclusive = false,
                        saveState = true
                    )
                    if (!popped) {
                        navController.navigate("dashboard") {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                } else {
                    navController.navigate(route) {
                        popUpTo("dashboard") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }

            LaunchedEffect(prefs.monitoringEnabled) {
                if (prefs.monitoringEnabled && container.usageTracker.hasUsageStatsPermission()) {
                    MonitoringService.start(this@MainActivity)
                }
            }

            FocusGuardTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.useDynamicColor
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(com.focusguard.app.ui.theme.signatureBackdropBrush())
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = "dashboard",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable("dashboard") {
                                DashboardScreen(
                                    repository = container.repository,
                                    usageTracker = container.usageTracker,
                                    preferences = container.preferences,
                                    onGoToLimits = { navigateToTab("limits") },
                                    onGoToFocus = { navigateToTab("focus") },
                                    onOpenSettings = { navController.navigate("settings") }
                                )
                            }
                            composable("limits") {
                                LimitsScreen(
                                    repository = container.repository,
                                    usageTracker = container.usageTracker,
                                    preferences = container.preferences
                                )
                            }
                            composable("schedules") {
                                SchedulesScreen(
                                    repository = container.repository,
                                    usageTracker = container.usageTracker,
                                    preferences = container.preferences
                                )
                            }
                            composable("focus") {
                                FocusScreen(
                                    repository = container.repository,
                                    usageTracker = container.usageTracker,
                                    preferences = container.preferences
                                )
                            }
                            composable("settings") {
                                SettingsScreen(
                                    repository = container.repository,
                                    preferences = container.preferences,
                                    usageTracker = container.usageTracker,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    // Floating Active Rule Mini-Player + Capsule Navigation Bar
                    if (currentRoute != "settings") {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val liveSession = activeSession?.takeIf { it.isActive && it.endsAt > nowMillis }
                            AnimatedVisibility(
                                visible = liveSession != null && currentRoute != "focus",
                                enter = fadeIn() + slideInVertically { it / 2 },
                                exit = fadeOut() + slideOutVertically { it / 2 }
                            ) {
                                liveSession?.let { session ->
                                    val remMs = (session.endsAt - nowMillis).coerceAtLeast(0L)
                                    val mins = remMs / 60_000L
                                    val secs = (remMs / 1000L) % 60L
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { navigateToTab("focus") }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                androidx.compose.foundation.Image(
                                                    painter = androidx.compose.ui.res.painterResource(R.drawable.gem_amethyst_sapphire),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                                Column {
                                                    Text(
                                                        text = "${session.label} · Forging",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${session.packages.size} apps sealed",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "%02d:%02d".format(mins, secs),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.95f),
                                border = classicCardBorder(),
                                shadowElevation = 18.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    bottomTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    else Color.Transparent
                                                )
                                                .clickable { navigateToTab(tab.route) }
                                                .padding(vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.icon,
                                                contentDescription = tab.label,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
    }

    override fun onResume() {
        super.onResume()
        val container = (application as FocusGuardApp).container
        if (container.usageTracker.hasUsageStatsPermission()) {
            runCatching { MonitoringService.start(this) }
        }
    }
}
