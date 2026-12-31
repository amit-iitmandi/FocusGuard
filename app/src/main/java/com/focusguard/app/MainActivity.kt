package com.focusguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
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

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    NavTab("dashboard", "Today", Icons.Outlined.Insights),
    NavTab("limits", "Limits", Icons.Outlined.HourglassTop),
    NavTab("schedules", "Schedules", Icons.Outlined.Schedule),
    NavTab("focus", "Focus", Icons.Outlined.Timer)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as FocusGuardApp).container

        setContent {
            val prefs by container.preferences.preferencesFlow.collectAsState(initial = FocusPreferences())
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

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
                Scaffold(
                    bottomBar = {
                        if (currentRoute != "settings") {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp
                                ) {
                                    bottomTabs.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentRoute == tab.route,
                                            onClick = { navigateToTab(tab.route) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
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
