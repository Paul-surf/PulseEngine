package com.pulseengine.heartmonitor.bluetooth.parser

import com.pulseengine.heartmonitor.bluetooth.model.DeviceMetrics
import com.pulseengine.heartmonitor.bluetooth.util.BleUuids
import java.util.UUID
import kotlin.math.pow

class PulseOximeterParser : BleParser {
    override fun parse(uuid: UUID, data: ByteArray, currentMetrics: DeviceMetrics): DeviceMetrics? {
        return when (uuid) {
            BleUuids.PLX_SPOT_CHECK_MEASUREMENT, 
            BleUuids.PLX_CONTINUOUS_MEASUREMENT,
            BleUuids.CHOICEMMED_DATA_NOTIFY -> parsePlx(data, currentMetrics)
            else -> null
        }
    }

    private fun parsePlx(data: ByteArray, currentMetrics: DeviceMetrics): DeviceMetrics? {
        if (data.size < 5) return null

        // Indices 1-2: SpO2 (SFLOAT), Indices 3-4: Pulse (SFLOAT)
        val spo2Value = decodeSFloat(data[1], data[2])
        val pulseValue = decodeSFloat(data[3], data[4])

        var updatedMetrics = currentMetrics
        if (!spo2Value.isNaN() && spo2Value in 50.0..100.0) {
            updatedMetrics = updatedMetrics.copy(spO2 = spo2Value.toInt())
        }
        if (!pulseValue.isNaN() && pulseValue in 30.0..250.0) {
            updatedMetrics = updatedMetrics.copy(heartRate = pulseValue.toInt())
        }

        return if (updatedMetrics != currentMetrics) updatedMetrics else null
    }

    private fun decodeSFloat(b1: Byte, b2: Byte): Double {
        val lsb = b1.toInt() and 0xFF
        val msb = b2.toInt() and 0xFF
        
        val mantissaRaw = lsb or ((msb and 0x0F) shl 8)
        val mantissa = if (mantissaRaw >= 0x0800) mantissaRaw - 0x1000 else mantissaRaw
        
        val exponentRaw = msb shr 4
        val exponent = if (exponentRaw >= 0x08) exponentRaw - 0x10 else exponentRaw
        
        if (mantissa == 0x07FE) return Double.POSITIVE_INFINITY
        if (mantissa == 0x07FF) return Double.NaN
        if (mantissa == 0x0800) return Double.NaN
        if (mantissa == 0x0801) return Double.NEGATIVE_INFINITY
        
        return mantissa * 10.0.pow(exponent.toDouble())
    }
}
