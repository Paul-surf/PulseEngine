package com.pulseengine.heartmonitor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.pulseengine.heartmonitor.data.DataExport
import com.pulseengine.heartmonitor.data.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    object History : Screen("history", "History", Icons.Filled.History)
    object PersonalRecords : Screen("pr", "PR", Icons.Filled.EmojiEvents)
    object Devices : Screen("devices", "Devices", Icons.Filled.Bluetooth)
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings)
}

val items = listOf(
    Screen.PersonalRecords,
    Screen.History,
    Screen.Tracker,
    Screen.Devices,
    Screen.Settings,
)

@Composable
fun AppNavigation(
    exerciseViewModel: ExerciseViewModel,
    bleViewModel: BleViewModel,
    settingsStore: ExerciseSettingsStore
) {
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
            val coroutineScope = rememberCoroutineScope()
            val csvExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)) { uri ->
                if (uri != null) {
                    coroutineScope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val database = AppDatabase.getDatabase(context)
                                val csv = DataExport.toCsv(
                                    database.exerciseDao().getAllExercisesForExport(),
                                    database.bodyMetricsDao().getBodyMetricsForExport()
                                )
                                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(csv) }
                                    ?: error("Could not open the selected file")
                            }
                        }
                        Toast.makeText(context, if (result.isSuccess) "CSV export saved" else "Export failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
            val jsonExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.JSON.mimeType)) { uri ->
                if (uri != null) {
                    coroutineScope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val database = AppDatabase.getDatabase(context)
                                val json = DataExport.toJson(
                                    database.exerciseDao().getAllExercisesForExport(),
                                    database.bodyMetricsDao().getBodyMetricsForExport()
                                )
                                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                                    ?: error("Could not open the selected file")
                            }
                        }
                        Toast.makeText(context, if (result.isSuccess) "JSON export saved" else "Export failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
            val startExport: (ExportFormat) -> Unit = { format ->
                val filename = "pulse-engine-export.${format.extension}"
                when (format) {
                    ExportFormat.CSV -> csvExporter.launch(filename)
                    ExportFormat.JSON -> jsonExporter.launch(filename)
                }
            }
            NavHost(
                navController = navController,
                startDestination = Screen.Tracker.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(Screen.Tracker.route) { TrackerScreen(exerciseViewModel, bleViewModel, settingsStore) }
                composable(Screen.PersonalRecords.route) { PersonalRecordsScreen(exerciseViewModel) }
                composable(Screen.History.route) { HistoryScreen(exerciseViewModel, settingsStore = settingsStore, onExport = startExport) }
                composable(Screen.Devices.route) { DevicesScreen(bleViewModel) }
                composable(Screen.Settings.route) { SettingsScreen(settingsStore, exerciseViewModel) }
            }
        }
    }
}
