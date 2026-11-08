package com.pulseengine.heartmonitor.bluetooth.parser

import com.pulseengine.heartmonitor.bluetooth.model.DeviceMetrics
import com.pulseengine.heartmonitor.bluetooth.util.BleUuids
import java.util.UUID

class HeartRateParser : BleParser {
    override fun parse(uuid: UUID, data: ByteArray, currentMetrics: DeviceMetrics): DeviceMetrics? {
        if (uuid != BleUuids.HEART_RATE_MEASUREMENT) return null
        if (data.isEmpty()) return null

        val flag = data[0].toInt()
        val is16Bit = flag and 0x01 != 0
        
        val heartRate = if (is16Bit) {
            if (data.size < 3) return null
            ((data[2].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        } else {
            if (data.size < 2) return null
            data[1].toInt() and 0xFF
        }
        
        return currentMetrics.copy(heartRate = heartRate)
    }
}
