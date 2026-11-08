package com.pulseengine.heartmonitor.bluetooth.scanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.pulseengine.heartmonitor.bluetooth.model.DeviceCategory
import com.pulseengine.heartmonitor.bluetooth.model.ScannedDevice
import com.pulseengine.heartmonitor.bluetooth.util.BleLogger
import com.pulseengine.heartmonitor.bluetooth.util.BleUuids
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@SuppressLint("MissingPermission")
class BleScanner(context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private val scanner = bluetoothAdapter?.bluetoothLeScanner

    private val _scannedDevices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val scannedDevices = _scannedDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            val scanRecord = result.scanRecord
            val serviceUuids = scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList()
            
            val category = detectCategory(device.name, serviceUuids)
            
            val scannedDevice = ScannedDevice(
                device = device,
                name = device.name,
                address = device.address,
                rssi = result.rssi,
                category = category
            )

            updateDeviceList(scannedDevice)
        }

        override fun onScanFailed(errorCode: Int) {
            BleLogger.e("Scan failed with error code: $errorCode")
            _isScanning.value = false
        }
    }

    fun startScan() {
        if (scanner == null || !bluetoothAdapter!!.isEnabled) {
            BleLogger.w("Scanner not available or Bluetooth disabled")
            return
        }

        _scannedDevices.value = emptyList()
        _isScanning.value = true

        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.HEART_RATE_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.PULSE_OXIMETER_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.CHOICEMMED_SERVICE)).build()
        )

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner.startScan(filters, settings, scanCallback)
        BleLogger.i("BLE Scan started")
    }

    fun stopScan() {
        if (_isScanning.value) {
            scanner?.stopScan(scanCallback)
            _isScanning.value = false
            BleLogger.i("BLE Scan stopped")
        }
    }

    private fun detectCategory(name: String?, serviceUuids: List<java.util.UUID>): DeviceCategory {
        return when {
            serviceUuids.contains(BleUuids.HEART_RATE_SERVICE) -> DeviceCategory.HEART_RATE_MONITOR
            serviceUuids.contains(BleUuids.PULSE_OXIMETER_SERVICE) || 
            serviceUuids.contains(BleUuids.CHOICEMMED_SERVICE) -> DeviceCategory.PULSE_OXIMETER
            name?.contains("HRM", ignoreCase = true) == true || 
            name?.contains("Polar", ignoreCase = true) == true -> DeviceCategory.HEART_RATE_MONITOR
            name?.contains("Watch", ignoreCase = true) == true || 
            name?.contains("Garmin", ignoreCase = true) == true -> DeviceCategory.SMART_WATCH
            else -> DeviceCategory.UNKNOWN
        }
    }

    private fun updateDeviceList(device: ScannedDevice) {
        val currentList = _scannedDevices.value.toMutableList()
        val index = currentList.indexOfFirst { it.address == device.address }
        if (index != -1) {
            currentList[index] = device
        } else {
            currentList.add(device)
        }
        _scannedDevices.value = currentList.sortedByDescending { it.rssi }
    }
}
