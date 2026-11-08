package com.pulseengine.heartmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.pulseengine.heartmonitor.ui.theme.PulseEngineHeartMonitorTheme
import androidx.lifecycle.ViewModelProvider
import com.pulseengine.heartmonitor.data.AppDatabase
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.ExerciseViewModelFactory
import com.pulseengine.heartmonitor.ui.BleViewModel
import com.pulseengine.heartmonitor.ui.BleViewModelFactory
import com.pulseengine.heartmonitor.bluetooth.repository.BleRepository

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val database = AppDatabase.getDatabase(this)
        val viewModelFactory = ExerciseViewModelFactory(database.exerciseDao())
        val exerciseViewModel = ViewModelProvider(this, viewModelFactory)[ExerciseViewModel::class.java]

        val bleRepository = BleRepository(this)
        val bleViewModelFactory = BleViewModelFactory(bleRepository)
        val bleViewModel = ViewModelProvider(this, bleViewModelFactory)[BleViewModel::class.java]

        setContent {
            PulseEngineHeartMonitorTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(exerciseViewModel, bleViewModel)
                }
            }
        }
    }
}
