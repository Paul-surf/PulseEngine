package com.pulseengine.heartmonitor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.pulseengine.heartmonitor.data.AppDatabase
import com.pulseengine.heartmonitor.ui.*
import com.pulseengine.heartmonitor.ui.screens.*
import com.pulseengine.heartmonitor.ui.theme.RedAccent
import com.pulseengine.heartmonitor.ui.theme.LightGray
import com.pulseengine.heartmonitor.ui.components.DotGridBackground

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Tracker : Screen("tracker", "Tracker", Icons.Filled.Timer)
    object Body : Screen("body", "Body", Icons.Filled.Accessibility)
    object History : Screen("history", "History", Icons.Filled.History)
    object Devices : Screen("devices", "Devices", Icons.Filled.Bluetooth)
}

val items = listOf(
    Screen.Tracker,
    Screen.History,
    Screen.Devices,
    Screen.Body,
)

@Composable
fun AppNavigation(exerciseViewModel: ExerciseViewModel, bleViewModel: BleViewModel) {
    val navController = rememberNavController()
    Box(modifier = Modifier.fillMaxSize()) {
        DotGridBackground()
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF0D0D0F),
                    modifier = Modifier.drawBehind {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                ) {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = navBackStackEntry?.destination
                    items.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title, fontSize = 10.sp) },
                            selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = RedAccent,
                                selectedTextColor = RedAccent,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = LightGray,
                                unselectedTextColor = LightGray,
                            ),
                        )
                    }
                }
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            val context = androidx.compose.ui.platform.LocalContext.current
            val bodyViewModel: BodyViewModel = viewModel(
                factory = BodyViewModelFactory(AppDatabase.getDatabase(context).bodyMetricsDao())
            )

            NavHost(
                navController = navController,
                startDestination = Screen.Tracker.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(Screen.Tracker.route) { TrackerScreen(exerciseViewModel, bleViewModel) }
                composable(Screen.Body.route) { BodyScreen(bodyViewModel) }
                composable(Screen.History.route) { HistoryScreen(exerciseViewModel) }
                composable(Screen.Devices.route) { DevicesScreen(bleViewModel) }
            }
        }
    }
}
