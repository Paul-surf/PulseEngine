package com.pulseengine.heartmonitor

import android.os.Bundle
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.pulseengine.heartmonitor.ui.theme.PulseEngineHeartMonitorTheme
import androidx.lifecycle.ViewModelProvider
import com.pulseengine.heartmonitor.data.AppDatabase
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.ExerciseViewModelFactory
import com.pulseengine.heartmonitor.ui.BleViewModel
import com.pulseengine.heartmonitor.ui.BleViewModelFactory
import com.pulseengine.heartmonitor.ui.ExerciseSettingsStore
import com.pulseengine.heartmonitor.bluetooth.repository.BleRepository
import com.pulseengine.heartmonitor.sync.CloudAuthManager
import com.pulseengine.heartmonitor.sync.CloudAuthStore
import com.pulseengine.heartmonitor.sync.CloudSyncScheduler
import com.pulseengine.heartmonitor.ui.theme.LocalUiDesign

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CloudAuthStore.load(applicationContext)
        
        val database = AppDatabase.getDatabase(this)
        val viewModelFactory = ExerciseViewModelFactory(database.exerciseDao(), applicationContext)
        val exerciseViewModel = ViewModelProvider(this, viewModelFactory)[ExerciseViewModel::class.java]

        val bleRepository = BleRepository(this)
        val bleViewModelFactory = BleViewModelFactory(bleRepository)
        val bleViewModel = ViewModelProvider(this, bleViewModelFactory)[BleViewModel::class.java]
        val settingsStore = ExerciseSettingsStore(applicationContext)

        setContent {
            val uiDesign by settingsStore.uiDesign.collectAsState()
            CompositionLocalProvider(LocalUiDesign provides uiDesign) {
                PulseEngineHeartMonitorTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        AppNavigation(exerciseViewModel, bleViewModel, settingsStore)
                    }
                }
            }
        }
        handleAuthorizationIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthorizationIntent(intent)
    }

    private fun handleAuthorizationIntent(intent: Intent?) {
        if (intent?.action != CloudAuthManager.ACTION_AUTH_COMPLETE) return
        CloudAuthManager.completeAuthorization(this, intent) { result ->
            runOnUiThread {
                result.onSuccess {
                    CloudSyncScheduler.enqueue(this)
                    Toast.makeText(this, "Cloud sync connected", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    Toast.makeText(this, error.message ?: "Cloud sign in failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
