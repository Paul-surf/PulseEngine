package com.pulseengine.heartmonitor.bluetooth.repository

import android.content.Context
import com.pulseengine.heartmonitor.bluetooth.connection.BleConnectionManager
import com.pulseengine.heartmonitor.bluetooth.model.*
import com.pulseengine.heartmonitor.bluetooth.parser.*
import com.pulseengine.heartmonitor.bluetooth.scanner.BleScanner
import com.pulseengine.heartmonitor.bluetooth.util.BleLogger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class BleRepository(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val scanner = BleScanner(context)
    private var connectionManager: BleConnectionManager? = null
    
    private val parsers: List<BleParser> = listOf(
        HeartRateParser(),
        PulseOximeterParser(),
        DeviceInfoParser()
    )

    private val _deviceMetrics = MutableStateFlow(DeviceMetrics())
    val deviceMetrics = _deviceMetrics.asStateFlow()

    val scannedDevices = scanner.scannedDevices
    val isScanning = scanner.isScanning

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val connectionState = _connectionState.asStateFlow()

    private var eventJob: Job? = null

    fun startScan() = scanner.startScan()
    fun stopScan() = scanner.stopScan()

    fun connect(scannedDevice: ScannedDevice) {
        stopScan()
        connectionManager?.disconnect()
        eventJob?.cancel()
        
        _deviceMetrics.value = DeviceMetrics(
            manufacturer = scannedDevice.name, 
            model = scannedDevice.address,
            lastUpdateTime = System.currentTimeMillis()
        )
        
        val manager = BleConnectionManager(
            context = context,
            device = scannedDevice.device,
            categoryHint = scannedDevice.category
        ) { event ->
            handleBleEvent(event)
        }
        
        connectionManager = manager
        
        eventJob = manager.connectionState.onEach { state ->
            _connectionState.value = state
            if (state == BleConnectionState.DISCONNECTED) {
                _deviceMetrics.value = DeviceMetrics()
            }
        }.launchIn(scope)
        
        manager.connect()
    }

    private fun handleBleEvent(event: BleConnectionManager.BleEvent) {
        scope.launch {
            when (event) {
                is BleConnectionManager.BleEvent.DataReceived -> {
                    val hexData = event.data.joinToString("") { "%02X".format(it) }
                    BleLogger.v("PACKET_RECEIVED: [${event.uuid.toString().take(4)}] $hexData")
                    
                    var metrics = _deviceMetrics.value
                    var parsedAny = false
                    parsers.forEach { parser ->
                        parser.parse(event.uuid, event.data, metrics)?.let { updated ->
                            metrics = updated
                            parsedAny = true
                        }
                    }
                    
                    _deviceMetrics.value = metrics.copy(
                        lastRawData = "[${event.uuid.toString().take(4)}] $hexData",
                        lastUpdateTime = event.timestamp
                    )
                }
                is BleConnectionManager.BleEvent.SubscriptionStatus -> {
                    val currentMap = _deviceMetrics.value.subscriptionStatus.toMutableMap()
                    currentMap[event.uuid.toString().take(4)] = event.success
                    _deviceMetrics.value = _deviceMetrics.value.copy(
                        subscriptionStatus = currentMap,
                        lastUpdateTime = System.currentTimeMillis()
                    )
                }
                is BleConnectionManager.BleEvent.PacketRate -> {
                    // Logged in ConnectionManager
                }
                is BleConnectionManager.BleEvent.ServiceDiscovered -> {
                    // Diagnostics
                }
            }
        }
    }

    fun disconnect() {
        connectionManager?.disconnect()
        connectionManager = null
        eventJob?.cancel()
        _connectionState.value = BleConnectionState.DISCONNECTED
        _deviceMetrics.value = DeviceMetrics()
    }
}
