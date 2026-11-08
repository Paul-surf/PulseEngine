package com.pulseengine.heartmonitor.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.annotation.SuppressLint
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.ContextCompat
import com.pulseengine.heartmonitor.bluetooth.model.*
import com.pulseengine.heartmonitor.ui.BleViewModel
import com.pulseengine.heartmonitor.ui.components.BluetoothAnimation
import com.pulseengine.heartmonitor.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(viewModel: BleViewModel? = null) {
    val context = LocalContext.current
    val isScanning by viewModel?.isScanning?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val scannedDevices by viewModel?.scannedDevices?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    val connectionState by viewModel?.connectionState?.collectAsState(initial = BleConnectionState.DISCONNECTED) ?: remember { mutableStateOf(BleConnectionState.DISCONNECTED) }
    val deviceMetrics by viewModel?.deviceMetrics?.collectAsState(initial = DeviceMetrics()) ?: remember { mutableStateOf(DeviceMetrics()) }

    var selectedCategoryFilter by remember { mutableStateOf<DeviceCategory?>(null) }
    var hasPermissions by remember { mutableStateOf(false) }

    val filteredDevices = remember(scannedDevices, selectedCategoryFilter) {
        if (selectedCategoryFilter == null) scannedDevices
        else scannedDevices.filter { it.category == selectedCategoryFilter }
    }

    val permissions = remember {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BODY_SENSORS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_SCAN)
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            list.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        list.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasPermissions = perms.values.all { it }
        if (hasPermissions) {
            if (isScanning) viewModel?.stopScan() else viewModel?.startScan()
        }
    }

    LaunchedEffect(Unit) {
        hasPermissions = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    val animationShown by viewModel?.connectionAnimationShown?.collectAsState() ?: remember { mutableStateOf(false) }
    val animationExploded by viewModel?.connectionExploded?.collectAsState() ?: remember { mutableStateOf(false) }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = { Text("Devices", color = PureWhite, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BluetoothAnimation(
                connectionState = connectionState,
                isScanning = isScanning,
                animationShown = animationShown,
                onAnimationComplete = { viewModel?.setConnectionAnimationShown(true) },
                onExplosion = { viewModel?.setConnectionExploded(true) },
                modifier = Modifier.padding(vertical = 16.dp)
            )
            
            Text(
                text = "Status: ${formatStatus(connectionState, animationExploded)}",
                color = if (connectionState == BleConnectionState.CONNECTED) Color(0xFF00BFFF) else LightGray,
                modifier = Modifier.padding(bottom = 16.dp),
                fontSize = 14.sp
            )

            // Temporary Trace Panel
            if (connectionState != BleConnectionState.DISCONNECTED) {
                TracePanel(connectionState, deviceMetrics)
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (connectionState == BleConnectionState.CONNECTED) {
                DeviceMetricsCard(metrics = deviceMetrics)
                Spacer(modifier = Modifier.height(16.dp))
            }

            Button(
                onClick = {
                    if (connectionState != BleConnectionState.DISCONNECTED) {
                        viewModel?.disconnect()
                    } else {
                        if (hasPermissions) {
                            if (isScanning) viewModel?.stopScan() else viewModel?.startScan()
                        } else {
                            launcher.launch(permissions)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScanning) RedAccent else PureWhite,
                    contentColor = if (isScanning) PureWhite else DarkBackground
                ),
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (connectionState != BleConnectionState.DISCONNECTED) "DISCONNECT" 
                           else if (isScanning) "STOP SCANNING" 
                           else "SCAN FOR DEVICES",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            if (isScanning || scannedDevices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                CategoryFilterRow(selectedCategoryFilter) { selectedCategoryFilter = it }
                Spacer(modifier = Modifier.height(16.dp))
                
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredDevices) { device ->
                        ScannedDeviceItem(device) { viewModel?.connectToDevice(device) }
                    }
                }
            }
        }
    }
}

@Composable
fun TracePanel(state: BleConnectionState, metrics: DeviceMetrics) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, RedAccent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("TRACE LOG", color = RedAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            TraceRow("State", state.name)
            TraceRow("Subs", metrics.subscriptionStatus.entries.joinToString { "${it.key}:${if(it.value) "OK" else "X"}" }.ifEmpty { "None" })
            TraceRow("Raw", metrics.lastRawData ?: "Waiting...")
            TraceRow("HR", "${metrics.heartRate ?: 0} BPM")
            
            val time = if (metrics.lastUpdateTime > 0) {
                SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(metrics.lastUpdateTime))
            } else "N/A"
            TraceRow("Last Update", time)
        }
    }
}

@Composable
fun TraceRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = LightGray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = PureWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

fun formatStatus(state: BleConnectionState, animationExploded: Boolean): String {
    return when (state) {
        BleConnectionState.CONNECTING -> "Connecting..."
        BleConnectionState.DISCOVERING_SERVICES -> "Discovering Services..."
        BleConnectionState.SUBSCRIBING -> "Setting up Data..."
        BleConnectionState.CONNECTED -> if (animationExploded) "Connected" else "Connecting..."
        BleConnectionState.ERROR -> "Connection Error"
        else -> state.name.replace("_", " ").lowercase(Locale.getDefault())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilterRow(selected: DeviceCategory?, onSelect: (DeviceCategory?) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("All") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = RedAccent,
                selectedLabelColor = PureWhite,
                labelColor = LightGray
            )
        )
        DeviceCategory.entries.filter { it != DeviceCategory.UNKNOWN }.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(category.name.replace("_", " ").lowercase(Locale.getDefault())
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = RedAccent,
                    selectedLabelColor = PureWhite,
                    labelColor = LightGray
                )
            )
        }
    }
}

@Composable
fun ScannedDeviceItem(scannedDevice: ScannedDevice, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val icon = when (scannedDevice.category) {
                DeviceCategory.HEART_RATE_MONITOR -> Icons.Filled.Favorite
                DeviceCategory.PULSE_OXIMETER -> Icons.Filled.Opacity
                DeviceCategory.SMART_WATCH -> Icons.Filled.Watch
                else -> Icons.Filled.Bluetooth
            }
            
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(DarkBackground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = RedAccent, modifier = Modifier.size(20.dp))
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                @SuppressLint("MissingPermission")
                val deviceName = scannedDevice.name ?: "Unknown Device"
                Text(
                    text = deviceName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PureWhite
                )
                Text(text = scannedDevice.address, color = LightGray, fontSize = 12.sp)
            }
            
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "${scannedDevice.rssi} dBm", color = LightGray, fontSize = 11.sp)
                Text(
                    text = scannedDevice.category.name.replace("_", " ").lowercase(Locale.getDefault())
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() },
                    color = RedAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun DeviceMetricsCard(metrics: DeviceMetrics) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Active Connection", color = LightGray, fontSize = 12.sp)
            metrics.batteryLevel?.let {
                Text("Battery: $it%", color = if (it < 20) RedAccent else Color.Green, fontSize = 12.sp)
            }
        }
        
        Spacer(Modifier.height(8.dp))
        
        Text(
            metrics.manufacturer ?: "Device Connected",
            color = PureWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        metrics.model?.let {
            Text(it, color = LightGray, fontSize = 14.sp)
        }
        
        if (metrics.spO2 != null || metrics.heartRate != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (metrics.heartRate != null) {
                    MetricBadge(Icons.Filled.Favorite, "${metrics.heartRate} BPM", RedAccent)
                }
                if (metrics.spO2 != null) {
                    MetricBadge(Icons.Filled.Opacity, "${metrics.spO2}% SpO2", Color(0xFF00BFFF))
                }
            }
        }
    }
}

@Composable
fun MetricBadge(icon: ImageVector, text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
