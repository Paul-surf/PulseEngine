package com.pulseengine.heartmonitor.bluetooth.parser

import com.pulseengine.heartmonitor.bluetooth.model.DeviceMetrics
import com.pulseengine.heartmonitor.bluetooth.util.BleUuids
import java.util.UUID

class DeviceInfoParser : BleParser {
    override fun parse(uuid: UUID, data: ByteArray, currentMetrics: DeviceMetrics): DeviceMetrics? {
        val stringValue = String(data).trim()
        if (stringValue.isEmpty()) return null
        
        return when (uuid) {
            BleUuids.MANUFACTURER_NAME -> currentMetrics.copy(manufacturer = stringValue)
            BleUuids.MODEL_NUMBER -> currentMetrics.copy(model = stringValue)
            BleUuids.BATTERY_LEVEL -> {
                if (data.isNotEmpty()) {
                    currentMetrics.copy(batteryLevel = data[0].toInt() and 0xFF)
                } else null
            }
            else -> null
        }
    }
}
