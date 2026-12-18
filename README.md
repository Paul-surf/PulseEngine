# Pulse Engine — Advanced Android Heart Rate & Fitness Monitor

[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.2.10-blue.svg)](https://kotlinlang.org)
[![Compose BOM](https://img.shields.io/badge/Jetpack%20Compose-2023.10.01-green.svg)](https://developer.android.com)
[![Android SDK](https://img.shields.io/badge/SDK-34%20(Android%2014)-orange.svg)](https://developer.android.com)
[![Room DB](https://img.shields.io/badge/Room-2.8.4-purple.svg)](https://developer.android.com/training/data-storage/room)

**Pulse Engine** is a professional-grade, native Android application engineered for real-time heart rate monitoring, pulse oximetry tracking, advanced workout performance analytics, freediving breath-hold training (STA, CO₂, O₂ tables), and privacy-first on-device data persistence. Built with a high-contrast **"Dark Tech / Cyber-Performance"** aesthetic, Pulse Engine interfaces directly with Bluetooth Low Energy (BLE) sensors to stream live biometrics, render real-time Canvas wave graphs, track personal records, and execute health calculations locally on-device.

---

## 📑 Table of Contents
- [System Architecture & Overview](#-system-architecture--overview)
- [Key Features](#-key-features)
- [Data Collection, Privacy & Handling](#-data-collection-privacy--handling)
- [End-to-End Data Flow](#-end-to-end-data-flow)
- [BLE Protocol & GATT Architecture](#-ble-protocol--gatt-architecture)
- [Source Tree Structure](#-source-tree-structure)
- [Tech Stack & Dependencies](#-tech-stack--dependencies)
- [Database Schema & Persistence](#-database-schema--persistence)
- [Build, Setup & Physical Device Testing](#-build-setup--physical-device-testing)
- [Automated Tests](#-automated-tests)
- [Medical Disclaimer](#-medical-disclaimer)

---

## 🏛 System Architecture & Overview

Pulse Engine follows a strict **MVVM (Model-View-ViewModel)** architecture combined with repository patterns, Kotlin Coroutines, StateFlows, and Room Database persistence. The system is partitioned into modular layers: Presentation (Jetpack Compose UI & ViewModels), Domain/Business Logic, Bluetooth Low Energy (BLE) Hardware Subsystem, Local Persistence (Room DB), and Local Data Export (CSV/JSON Engine).

```mermaid
graph TD
    subgraph Presentation ["Presentation Layer (Jetpack Compose)"]
        UI[Screens: Tracker, History, PR, Devices, Settings] --> VM[ViewModels: ExerciseViewModel, BleViewModel, BodyViewModel]
    end

    subgraph Domain ["Domain & Business Logic"]
        VM --> Engine[Exercise Engine & Audio Cues]
        Engine --> Speech[Text-to-Speech & Tone Generator]
    end

    subgraph BLE ["BLE Hardware Subsystem"]
        VM --> BleRepo[BleRepository]
        BleRepo --> BleMgr[BleConnectionManager]
        BleMgr --> Parsers[HeartRate & Oximeter Parsers]
    end

    subgraph Data ["Local Persistence Layer"]
        VM --> Room[(Room Database)]
        Room --> DAOs[ExerciseDao & BodyMetricsDao]
    end

    subgraph Storage ["Local Storage & Data Export"]
        Room --> DataExport[DataExport Engine]
        DataExport --> Files[Export Files: CSV / JSON]
    end

    BLE -.->|GATT Notifications| UI
```

---

## ⚡ Key Features

### 1. BLE Sensor Scanning & Gatt Connection Management
- **Intelligent Device Discovery**: Categorizes Bluetooth LE biometric peripherals into Heart Rate Monitors (Garmin, Polar), Pulse Oximeters (ChoiceMMed, Medisana), and Smartwatches, sorted dynamically by RSSI signal strength.
- **Robust GATT State Machine**: Implements a serialized command queue (`gattCommandQueue`), automated CCCD notification subscriptions, keep-alive write workarounds for proprietary pulse oximeters, and timeout fallbacks to prevent GATT busy (`0x85` / `133`) connection drops.

### 2. Multi-Mode Exercise Tracking
- **Standard Workout**: Continuous live heart rate streaming with a 20-second rolling Canvas wave graph featuring dynamic red gradient fills and glow effects.
- **Sleep Tracking**: Overnight heart rate recording with resting heart rate (RHR), stability variance analysis, and a calculated 0–100 Sleep Score.
- **Static Apnea (STA) & Apnea Tables (CO₂ / O₂)**: Freediving breath-hold training modes featuring configurable breath-up countdowns, synchronized 1:1 HR/SpO₂ recording, round progression, and dual-arc progress gauges.
- **Dive Mode**: Pool lap swimming tracker supporting 25m/50m pool lengths, auto-lap split detection, wall touch timing, and estimated speed calculations.

### 3. Persistent Background Foreground Service
- `TrackingService` keeps recording active even when the app is minimized or the screen locks, displaying an ongoing status notification complying with Android 14+ `health` and `connectedDevice` foreground service types.

### 4. Session History & Full-Screen Visualizations
- Complete local session persistence with category filtering (All, Workout, Sleep, STA, CO₂, O₂, Dive, Favorites), swipe-to-dismiss deletion, long-press favorite reordering, workout effort rating (1–10 slider), custom session naming, and interactive full-screen metric graph modals with min/max callouts.

### 5. Body Composition Analytics
- Profile tracking for age, height, weight, sex, BMI category formatting (Underweight, Normal, Overweight, Obese), and US Navy Body Fat % estimation with Metric and Imperial unit conversion support.

### 6. Personal Records & Achievement Rules
- Automated evaluation of personal records (Max BPM, Min RHR, Max SpO₂, Longest Workout, Max STA Breath-hold) across historical sessions with milestone celebration triggers.

### 7. Audio Cues & Text-to-Speech (TTS)
- Real-time auditory feedback during workouts and breath-hold sessions, announcing elapsed time milestones, heart rate thresholds, and STA breath-hold countdown phases using Android's TextToSpeech engine and synthesized tone generator.

### 8. Local Data Privacy & Portable Data Export
- 100% on-device data isolation with instant CSV and JSON data export capabilities via Android SAF (Storage Access Framework), providing users complete ownership of their biometric logs without requiring external cloud accounts or internet access.

---

## 🔒 Data Collection, Privacy & Handling

Pulse Engine is built upon a **Zero-Cloud, Privacy-First Architecture**. All health and biometric information collected by the application is processed strictly on the physical Android device.

### 1. Categories of Collected Data
- **Biometric Sensor Data**: Real-time heart rate (BPM), blood oxygen saturation levels (SpO₂ %), sensor battery percentages, and raw pulse waveform timestamps received via Bluetooth LE GATT notifications.
- **Workout & Activity Metadata**: Session duration, custom session names, subjective effort ratings (1–10 scale), exercise mode classification (Workout, Sleep, STA, CO₂, O₂, Dive), pool length settings (25m / 50m), lap split times, and recovery phase heart rate/SpO₂ curves.
- **Body Composition Metrics**: User-entered age, height, weight, biological sex, and optional body circumferences (waist, neck, hip, chest, arm, thigh) used exclusively for calculating BMI and US Navy body fat percentage estimations.
- **Personal Records**: Categorized milestones (such as longest static apnea hold, deepest/longest pool dive distance, maximum heart rate, and lowest resting heart rate).

### 2. Live Buffer vs. Persistent Storage Lifecycle
- **In-Memory Streaming Buffer**: During active session recording, high-frequency BLE biometric readings are streamed into temporary in-memory Kotlin data structures (`StateFlow` and array buffers). This real-time buffer powers live Canvas wave graph rendering and audio cue announcements without incurring immediate disk write overhead.
- **On-Device SQLite Persistence**: Upon session completion or manual save, buffered biometric arrays and calculated session summaries are committed directly to an encrypted local Room SQLite database (`pulse_engine_database`).
- **Background Service Buffer Protection**: If the screen locks or the application transitions to the background, `TrackingService` maintains the in-memory recording buffer in active Android memory, preventing data loss until the session is finalized and saved to disk.

### 3. Security, Privacy & Network Isolation
- **100% Offline-First (Zero Cloud Dependencies)**: Pulse Engine operates completely offline. The application does not transmit biometric data, personal health metrics, or body composition statistics to any external servers, remote APIs, cloud storage providers, or third-party analytics frameworks.
- **No Remote User Tracking or Telemetry**: No user analytics, crash reporting identifiers, or behavioral tracking SDKs are embedded within the app.
- **App Data Extraction Protection**: Device backup rules configured in `data_extraction_rules.xml` ensure local application databases remain under strict device sandbox isolation.

### 4. User Ownership, Export & Data Deletion
- **Full Data Export (CSV & JSON)**: Users can export their entire historical database—including full second-by-second biometric series and body composition logs—into standardized `.csv` or `.json` files at any time via Android's Storage Access Framework.
- **Instant Local Deletion**: Deleting an exercise session or clearing personal records immediately executes a hard SQL `DELETE` query against the local SQLite database. No shadow copies, remote tombstones, or deleted record caches are retained.

---

## 🔄 End-to-End Data Flow

The following sequence diagram illustrates how biometric sensor data flows from hardware broadcast to persistent local storage and real-time screen rendering:

```mermaid
sequenceDiagram
    autonumber
    participant Sensor as BLE Peripheral
    participant Manager as BleConnectionManager
    participant Repo as BleRepository
    participant VM as BleViewModel / ExerciseViewModel
    participant UI as TrackerScreen (Compose)
    participant DB as Room Database

    Sensor->>Manager: GATT Characteristic Notification (0x2A37 / 0x2A5F)
    Manager->>Repo: Raw Byte Array Stream
    Repo->>Repo: Decode via Specialized Parsers (HeartRate / SFLOAT)
    Repo->>VM: Emit Biometric StateFlow (BPM, SpO2, Battery)
    VM->>UI: Collects State & Renders Canvas Wave / Live Metrics
    UI->>VM: LaunchedEffect captures sample into buffer
    VM->>DB: Persists finalized session into Room Database
    DB->>DB: Saves locally in SQLite (Zero Network Overhead)
```

---

## 📡 BLE Protocol & GATT Architecture

```mermaid
stateDiagram-v2
    [*] --> Disconnected
    Disconnected --> Scanning: Start Scan (UUID Filter)
    Scanning --> Connecting: Select Device
    Connecting --> DiscoveringServices: GATT Connected (Status 0)
    DiscoveringServices --> SubscribingNotifications: Services Discovered
    SubscribingNotifications --> Ready: CCCD Enabled (0x2A37 / 0x2A5F)
    Ready --> Streaming: Live Biometrics Active
    Streaming --> Disconnected: Connection Dropped / User Disconnect
    Connected --> [*]
```

- **Queue Architecture**: `gattCommandQueue` serializes all BLE operations (`connect`, `discoverServices`, `setCharacteristicNotification`), preventing concurrent command collisions and GATT status `133` errors.
- **SIG UUIDs**:
  - Heart Rate Service: `0x180D` (Measurement: `0x2A37`)
  - Pulse Oximeter Service: `0x1822` (Spot-Check: `0x2A5E`, Continuous: `0x2A5F`)
  - Battery Service: `0x180F` (`0x2A19`)

---

## 🏗 Source Tree Structure

```
Pulse Engine/
├── app/
│   ├── build.gradle.kts                # SDK 34, Java 17, KSP, Compose configuration
│   └── src/main/
│       ├── AndroidManifest.xml          # Permissions & foreground service configuration
│       └── java/com/pulseengine/heartmonitor/
│           ├── MainActivity.kt          # Entry point & edge-to-edge window setup
│           ├── AppNavigation.kt         # Navigation graph & bottom navigation bar routing
│           ├── bluetooth/               # BLE subsystem (GATT connection, parsers, scanner)
│           ├── data/                    # Room database, entities, DAOs, Converters & DataExport
│           ├── service/                 # TrackingService foreground background recorder
│           └── ui/                      # ViewModels, Audio cues, Graph math & Compose screens
│               └── screens/             # TrackerScreen, HistoryScreen, PersonalRecords, Devices, Settings, Body
├── app/src/test/java/com/pulseengine/heartmonitor/ # Unit test suite (Converters, PR rules, Graph math, Speech)
├── BUILD_GUIDE.md                       # Setup and physical device build guide
└── DESIGN.md                            # Cyber-Performance design system specification
```

---

## 🛠 Tech Stack & Dependencies

- **Language & Runtime**: Kotlin `2.2.10`, Java 17 compatibility.
- **Build System**: Gradle with Android Gradle Plugin `9.2.1` and KSP `2.2.10-2.0.2`.
- **SDK Targets**: Compile SDK `34`, Target SDK `34`, Min SDK `26` (Android 8.0+).
- **UI Framework**: Jetpack Compose (BOM `2023.10.01`), Material3, Material Extended Icons, Navigation Compose (`2.7.5`).
- **Local Persistence**: Room `2.8.4` with KSP compilation.

---

## 🗄 Database Schema & Persistence

- **`ExerciseEntity`**: Stores completed workout sessions (Workout, Sleep, STA, CO₂, O₂, Dive), duration, timestamps, heart rate, SpO₂, calories, effort rating, custom titles, and biometric arrays.
- **`BodyMetricsEntity`**: User body composition profile (age, height, weight, sex, waist, neck, hip circumferences for Navy body fat calculation).
- **`PersonalRecordEntity`**: Tracks historical personal milestones.

---

## 🚀 Build, Setup & Physical Device Testing

1. **Open Project**: Launch Android Studio, select **Open**, and choose `X:\Projects\Pulse Engine`.
2. **Sync Gradle**: Allow Android Studio to sync dependencies and KSP plugins.
3. **Connect Physical Device** (Required for BLE scanning): Enable USB Debugging on an Android 8.0+ device and connect via USB.
4. **Run**: Select the `app` configuration and press **Run** (Shift + F10).

---

## 🛡 Medical Disclaimer

> **IMPORTANT MEDICAL DISCLAIMER**: Pulse Engine is designed for general fitness, athletic training, and wellness monitoring purposes only. It is **not** a medical device, nor is it intended to diagnose, treat, cure, or prevent any medical condition or cardiovascular disease. Always consult a qualified healthcare professional before beginning any intensive training program.
