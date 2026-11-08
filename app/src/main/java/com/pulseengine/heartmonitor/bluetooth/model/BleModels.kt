package com.pulseengine.heartmonitor.bluetooth.model

import android.bluetooth.BluetoothDevice

enum class BleConnectionState {
    DISCONNECTED,
    CONNECTING,
    DISCOVERING_SERVICES,
    SUBSCRIBING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

enum class DeviceCategory {
    HEART_RATE_MONITOR,
    PULSE_OXIMETER,
    SMART_WATCH,
    UNKNOWN
}

enum class MeasurementType {
    HEART_RATE,
    SPO2,
    BATTERY,
    DEVICE_INFO
}

data class ScannedDevice(
    val device: BluetoothDevice,
    val name: String?,
    val address: String,
    val rssi: Int,
    val category: DeviceCategory = DeviceCategory.UNKNOWN
)

data class DeviceMetrics(
    val heartRate: Int? = null,
    val spO2: Int? = null,
    val batteryLevel: Int? = null,
    val signalQuality: Int? = null,
    val manufacturer: String? = null,
    val model: String? = null,
    val lastRawData: String? = null,
    val lastUpdateTime: Long = 0,
    val subscriptionStatus: Map<String, Boolean> = emptyMap()
)
