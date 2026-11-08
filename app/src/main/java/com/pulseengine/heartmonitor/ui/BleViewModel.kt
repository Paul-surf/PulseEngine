package com.pulseengine.heartmonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pulseengine.heartmonitor.bluetooth.model.*
import com.pulseengine.heartmonitor.bluetooth.repository.BleRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview

class BleViewModel(private val repository: BleRepository) : ViewModel() {

    val isScanning = repository.isScanning
    val scannedDevices = repository.scannedDevices
    val connectionState = repository.connectionState
    
    val deviceMetrics = repository.deviceMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeviceMetrics())
    
    val currentHeartRate = deviceMetrics.map { it.heartRate ?: 0 }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentSpO2 = deviceMetrics.map { it.spO2 }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _connectionAnimationShown = MutableStateFlow(false)
    val connectionAnimationShown: StateFlow<Boolean> = _connectionAnimationShown.asStateFlow()

    private val _connectionExploded = MutableStateFlow(false)
    val connectionExploded: StateFlow<Boolean> = _connectionExploded.asStateFlow()

    init {
        viewModelScope.launch {
            connectionState.collect { state ->
                if (state != BleConnectionState.CONNECTED) {
                    _connectionAnimationShown.value = false
                    _connectionExploded.value = false
                }
            }
        }
    }

    fun setConnectionAnimationShown(shown: Boolean) {
        _connectionAnimationShown.value = shown
    }

    fun setConnectionExploded(exploded: Boolean) {
        _connectionExploded.value = exploded
    }

    fun startScan() {
        repository.startScan()
    }

    fun stopScan() {
        repository.stopScan()
    }

    fun connectToDevice(scannedDevice: ScannedDevice) {
        repository.connect(scannedDevice)
    }

    fun disconnect() {
        repository.disconnect()
    }
}

class BleViewModelFactory(private val repository: BleRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BleViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BleViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
