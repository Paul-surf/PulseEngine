# Bluetooth Subsystem: Research & Implementation Guide

This document provides a technical deep-dive into the Pulse Engine Bluetooth architecture, specifically addressing the integration of medical-grade sensors like the **Garmin HRM-200** and **ChoiceMMed/Medisana Pulse Oximeters**.

## 🏗️ Architecture Overview

The subsystem follows a **Reactive Layered Architecture** to ensure GATT stability and thread safety:

1.  **Scanner (`BleScanner`)**: Categorizes devices during discovery using UUID filtering and name heuristics.
2.  **Connection Manager (`BleConnectionManager`)**: A low-level GATT state machine that manages sequential command execution.
3.  **Repository (`BleRepository`)**: The orchestration layer that connects the manager to domain-specific parsers.
4.  **Parsers (`BleParser`)**: Specialized decoders for SIG-standard (HRP, PLX) and proprietary protocols.

---

## 🔌 Establishing a Connection

The connection flow is strictly sequential to prevent the "GATT Busy" errors common in medical firmware:

### 1. Discovery & Selection
Devices are filtered by `BleScanner` using `ScanFilter` for:
- `0x180D` (Heart Rate Service)
- `0x1822` (Pulse Oximeter Service)
- `0xFEE8` (ChoiceMMed Proprietary)

### 2. The Handshake Sequence
Located in `BleConnectionManager.prepareHandshake()`:
```kotlin
private fun prepareHandshake(gatt: BluetoothGatt) {
    // 1. Mandatory Service Discovery
    gatt.discoverServices() 
    
    // 2. Sequential Device Info Reads (Model, Manufacturer, Battery)
    readCharacteristic(gatt, DEVICE_INFO_SERVICE, MODEL_NUMBER)
    
    // 3. Targeted Subscription (CCCD Writes)
    enableNotification(gatt, PULSE_OXIMETER_SERVICE, PLX_SPOT_CHECK_MEASUREMENT)
}
```

---

## 📥 Fetching & Parsing Data

Data arrives via `onCharacteristicChanged`. Pulse Engine handles two primary formats:

### Standard Heart Rate (HRP)
Used by **Garmin HRM-200**. Uses simple integer offsets.
- **UUID**: `00002a37-0000-1000-8000-00805f9b34fb`

### Pulse Oximetry (PLX) with SFLOAT
Used by **ChoiceMMed / Medisana**. Uses **IEEE-11073 16-bit SFLOAT**.
- **Characteristic**: `0x2A5E` (Spot Check) or `0x2A5F` (Continuous)
- **Decoding Logic**:
    ```kotlin
    // 12-bit signed mantissa, 4-bit signed exponent
    val mantissaRaw = lsb or ((msb and 0x0F) shl 8)
    val mantissa = if (mantissaRaw >= 0x0800) mantissaRaw - 0x1000 else mantissaRaw
    val exponentRaw = msb shr 4
    val exponent = if (exponentRaw >= 0x08) exponentRaw - 0x10 else exponentRaw
    val value = mantissa * 10.0.pow(exponent.toDouble())
    ```

---

## 🛠️ Known Issues & Research Findings

### 1. The "Blinking/Crash" Phenomenon
**Symptom**: Device connects, blinks its Bluetooth LED, and shuts down after 5-20 seconds.
**Cause**: Overly aggressive MTU requests or concurrent CCCD writes.
**Solution**:
- Removed `requestMtu()`.
- Implemented a `gattCommandQueue` to ensure only one operation is active at a time.
- Added a `keepAliveJob` writing `0x01` to proprietary characteristic `0x0137...` to force Continuous Streaming mode.

### 2. Missing Real-Time Data
**Symptom**: Connection is stable (`CONNECTED` state) but UI shows 0.
**Verification Path**:
- Check if `onDescriptorWrite` returned `GATT_SUCCESS`.
- Verify the device is not in "Idle/Spot Check" mode (requires proprietary activation write).
- Ensure the Parser is not filtering out values as "NaN" due to incorrect bit-masking.

## 📝 Diagnostic Trace Logs
Filter Logcat by `TRACE` to see the internal pipeline:
- `TRACE: Queuing CCCD write` -> Start of subscription.
- `TRACE: Raw Data [...]` -> Bytes arriving from hardware.
- `TRACE: Repo updated metrics` -> Successful parsing and UI dispatch.
