package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulseengine.heartmonitor.sync.CloudAuthStore
import com.pulseengine.heartmonitor.ui.theme.DarkSurface
import com.pulseengine.heartmonitor.ui.theme.LightGray
import com.pulseengine.heartmonitor.ui.theme.PureWhite
import com.pulseengine.heartmonitor.ui.theme.RedAccent

@Composable
fun SyncScreen(
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("CLOUD SYNC", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (signedIn) "Connected to Cloudflare Access" else "Your data stays on this phone until you sign in",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    if (signedIn) {
                        "Saved sessions and body metrics sync when the phone is online. Your website shows a read-only view."
                    } else {
                        "Sign in with an invited email address. Pulse Engine keeps recording locally and queues uploads while offline."
                    },
                    color = LightGray
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = if (signedIn) onSignOut else onSignIn,
                    colors = ButtonDefaults.buttonColors(containerColor = RedAccent)
                ) {
                    Text(if (signedIn) "Sign out" else "Sign in to sync", color = PureWhite)
                }
            }
        }
        if (!CloudAuthStore.isConfigured()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.85f))
            ) {
                Text(
                    "Cloud sync setup is incomplete. Configure pulseApiBaseUrl and pulseAccessClientId in your local Gradle properties after setting up the Cloudflare Worker.",
                    modifier = Modifier.padding(18.dp),
                    color = LightGray
                )
            }
        }
    }
}
