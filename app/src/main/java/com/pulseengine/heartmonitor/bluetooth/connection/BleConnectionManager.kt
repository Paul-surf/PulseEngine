package com.pulseengine.heartmonitor.bluetooth.connection

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import com.pulseengine.heartmonitor.bluetooth.model.BleConnectionState
import com.pulseengine.heartmonitor.bluetooth.model.DeviceCategory
import com.pulseengine.heartmonitor.bluetooth.util.BleLogger
import com.pulseengine.heartmonitor.bluetooth.util.BleUuids
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@SuppressLint("MissingPermission")
class BleConnectionManager(
    private val context: Context,
    private val device: BluetoothDevice,
    private val categoryHint: DeviceCategory,
    private val eventCallback: (BleEvent) -> Unit
) {
    sealed class BleEvent {
        data class DataReceived(val uuid: UUID, val data: ByteArray, val timestamp: Long = System.currentTimeMillis()) : BleEvent()
        data class SubscriptionStatus(val uuid: UUID, val success: Boolean) : BleEvent()
        data class ServiceDiscovered(val services: List<BluetoothGattService>) : BleEvent()
        data class PacketRate(val count: Int) : BleEvent()
    }

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var bluetoothGatt: BluetoothGatt? = null

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val connectionState = _connectionState.asStateFlow()

    private var keepAliveJob: Job? = null
    private val gattCommandQueue = mutableListOf<() -> Unit>()
    private var isGattBusy = false
    private var commandTimeoutJob: Job? = null
    
    private val packetCounter = AtomicInteger(0)
    private var rateMonitorJob: Job? = null

    private val subscribedCharacteristics = mutableSetOf<UUID>()

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            scope.launch {
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            BleLogger.i("DEVICE_STREAM_START: Connected to ${device.address}")
                            _connectionState.value = BleConnectionState.DISCOVERING_SERVICES
                            gatt.discoverServices()
                        } else {
                            handleError("GATT_ERROR_CODE: Connection failed with status $status")
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        BleLogger.i("DEVICE_DISCONNECT_REASON: Status $status")
                        _connectionState.value = BleConnectionState.DISCONNECTED
                        cleanup()
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            scope.launch {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    BleLogger.i("TRACE: Services discovered for ${device.address}")
                    eventCallback(BleEvent.ServiceDiscovered(gatt.services))
                    _connectionState.value = BleConnectionState.SUBSCRIBING
                    prepareHandshake(gatt)
                } else {
                    handleError("GATT_ERROR_CODE: Service discovery failed with status $status")
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            packetCounter.incrementAndGet()
            eventCallback(BleEvent.DataReceived(characteristic.uuid, value))
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val data = characteristic.value
            if (data != null) {
                packetCounter.incrementAndGet()
                eventCallback(BleEvent.DataReceived(characteristic.uuid, data))
            }
        }

        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            isGattBusy = false
            if (status == BluetoothGatt.GATT_SUCCESS) {
                eventCallback(BleEvent.DataReceived(characteristic.uuid, value))
            } else {
                BleLogger.w("GATT_ERROR_CODE: Read failed $status for ${characteristic.uuid.toString().take(4)}")
            }
            processNextCommand()
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            isGattBusy = false
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                val data = characteristic.value
                if (data != null) {
                    eventCallback(BleEvent.DataReceived(characteristic.uuid, data))
                }
            }
            processNextCommand()
        }

        @Deprecated("Deprecated in Java")
        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            isGattBusy = false
            val charUuid = descriptor.characteristic.uuid
            if (status == BluetoothGatt.GATT_SUCCESS) {
                BleLogger.i("TRACE: CCCD Write Success for ${charUuid.toString().take(4)}")
                eventCallback(BleEvent.SubscriptionStatus(charUuid, true))
            } else {
                BleLogger.e("GATT_ERROR_CODE: CCCD Write FAILED ($status) for ${charUuid.toString().take(4)}")
                eventCallback(BleEvent.SubscriptionStatus(charUuid, false))
            }
            processNextCommand()
        }
        
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            isGattBusy = false
            processNextCommand()
        }
    }

    fun connect() {
        if (_connectionState.value != BleConnectionState.DISCONNECTED) return
        _connectionState.value = BleConnectionState.CONNECTING
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
        startRateMonitor()
    }

    fun disconnect() {
        if (_connectionState.value == BleConnectionState.DISCONNECTED) return
        _connectionState.value = BleConnectionState.DISCONNECTING
        bluetoothGatt?.disconnect()
    }

    private fun cleanup() {
        rateMonitorJob?.cancel()
        keepAliveJob?.cancel()
        commandTimeoutJob?.cancel()
        bluetoothGatt?.close()
        bluetoothGatt = null
        gattCommandQueue.clear()
        subscribedCharacteristics.clear()
        isGattBusy = false
    }

    private fun handleError(message: String) {
        BleLogger.e(message)
        _connectionState.value = BleConnectionState.ERROR
        disconnect()
    }

    private fun startRateMonitor() {
        rateMonitorJob?.cancel()
        rateMonitorJob = scope.launch {
            while (isActive) {
                delay(1000)
                val count = packetCounter.getAndSet(0)
                if (count > 0) {
                    BleLogger.d("PACKET_RATE_PER_SECOND: $count")
                    eventCallback(BleEvent.PacketRate(count))
                }
            }
        }
    }

    private fun prepareHandshake(gatt: BluetoothGatt) {
        gattCommandQueue.clear()
        
        // 1. Read Device Info
        readCharacteristic(gatt, BleUuids.DEVICE_INFO_SERVICE, BleUuids.MANUFACTURER_NAME)
        readCharacteristic(gatt, BleUuids.DEVICE_INFO_SERVICE, BleUuids.MODEL_NUMBER)
        readCharacteristic(gatt, BleUuids.BATTERY_SERVICE, BleUuids.BATTERY_LEVEL)

        // 2. Setup Subscriptions
        when (categoryHint) {
            DeviceCategory.HEART_RATE_MONITOR -> {
                enableNotification(gatt, BleUuids.HEART_RATE_SERVICE, BleUuids.HEART_RATE_MEASUREMENT)
            }
            DeviceCategory.PULSE_OXIMETER -> {
                // Subscribe to ALL available PLX characteristics
                enableNotification(gatt, BleUuids.PULSE_OXIMETER_SERVICE, BleUuids.PLX_CONTINUOUS_MEASUREMENT)
                enableNotification(gatt, BleUuids.PULSE_OXIMETER_SERVICE, BleUuids.PLX_SPOT_CHECK_MEASUREMENT)
                enableNotification(gatt, BleUuids.CHOICEMMED_SERVICE, BleUuids.CHOICEMMED_DATA_NOTIFY)
            }
            else -> {
                enableNotification(gatt, BleUuids.HEART_RATE_SERVICE, BleUuids.HEART_RATE_MEASUREMENT)
                enableNotification(gatt, BleUuids.PULSE_OXIMETER_SERVICE, BleUuids.PLX_CONTINUOUS_MEASUREMENT)
                enableNotification(gatt, BleUuids.PULSE_OXIMETER_SERVICE, BleUuids.PLX_SPOT_CHECK_MEASUREMENT)
            }
        }
        
        processNextCommand()
    }

    private fun checkSubscriptionCompletion() {
        if (gattCommandQueue.isEmpty() && _connectionState.value == BleConnectionState.SUBSCRIBING) {
            BleLogger.i("TRACE: Handshake complete")
            _connectionState.value = BleConnectionState.CONNECTED
            
            if (categoryHint == DeviceCategory.PULSE_OXIMETER || 
                bluetoothGatt?.getService(BleUuids.CHOICEMMED_SERVICE) != null) {
                startKeepAlive()
            }
        }
    }

    private fun readCharacteristic(gatt: BluetoothGatt, serviceUuid: UUID, charUuid: UUID) {
        val service = gatt.getService(serviceUuid) ?: return
        val characteristic = service.getCharacteristic(charUuid) ?: return
        if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
            queueCommand {
                gatt.readCharacteristic(characteristic)
            }
        }
    }

    private fun enableNotification(gatt: BluetoothGatt, serviceUuid: UUID, charUuid: UUID) {
        if (subscribedCharacteristics.contains(charUuid)) return
        
        val service = gatt.getService(serviceUuid) ?: return
        val characteristic = service.getCharacteristic(charUuid) ?: return
        
        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(BleUuids.CLIENT_CHARACTERISTIC_CONFIG)
        if (descriptor != null) {
            queueCommand {
                @Suppress("DEPRECATION")
                descriptor.value = if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
                subscribedCharacteristics.add(charUuid)
            }
        }
    }

    private fun startKeepAlive() {
        keepAliveJob?.cancel()
        val gatt = bluetoothGatt ?: return
        val service = gatt.getService(BleUuids.CHOICEMMED_SERVICE) ?: return
        val writeChar = service.getCharacteristic(BleUuids.CHOICEMMED_DATA_WRITE) ?: return

        keepAliveJob = scope.launch {
            while (isActive) {
                delay(8000)
                queueCommand {
                    @Suppress("DEPRECATION")
                    writeChar.value = byteArrayOf(0x01)
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(writeChar)
                }
                if (!isGattBusy) processNextCommand()
            }
        }
    }

    private fun queueCommand(command: () -> Unit) {
        synchronized(gattCommandQueue) {
            gattCommandQueue.add(command)
        }
        if (!isGattBusy) processNextCommand()
    }

    private fun processNextCommand() {
        synchronized(gattCommandQueue) {
            if (isGattBusy || gattCommandQueue.isEmpty()) {
                checkSubscriptionCompletion()
                return
            }
            isGattBusy = true
            val command = gattCommandQueue.removeAt(0)
            
            commandTimeoutJob?.cancel()
            commandTimeoutJob = scope.launch {
                delay(3000)
                if (isGattBusy) {
                    BleLogger.w("TRACE: GATT command timeout")
                    isGattBusy = false
                    processNextCommand()
                }
            }
            command()
        }
    }
}
