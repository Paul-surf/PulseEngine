package com.pulseengine.heartmonitor.bluetooth.parser

import java.util.UUID
import com.pulseengine.heartmonitor.bluetooth.model.DeviceMetrics

interface BleParser {
    fun parse(uuid: UUID, data: ByteArray, currentMetrics: DeviceMetrics): DeviceMetrics?
}
