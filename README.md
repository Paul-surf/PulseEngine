# Pulse Engine — Android Heart Rate & Fitness Monitor

Pulse Engine is a native Android application engineered for real-time heart rate monitoring, pulse oximetry tracking, advanced workout performance analytics, freediving breath-hold training, and automated cloud synchronization. Designed with a high-contrast **"Dark Tech / Cyber-Performance"** aesthetic, Pulse Engine interfaces directly with Bluetooth Low Energy (BLE) sensors to stream live biometrics, record training sessions, render real-time Canvas wave graphs, track personal records, and calculate health indicators locally on-device.

---

## 📑 Table of Contents
- [Features](#-features)
- [Architecture & Source Tree](#-architecture--source-tree)
- [Tech Stack & Key Dependencies](#-tech-stack--key-dependencies)
- [End-to-End Data Flow](#-end-to-end-data-flow)
- [Database Schema & Persistence](#-database-schema--persistence)
- [BLE Protocol & GATT State Machine](#-ble-protocol--gatt-state-machine)
- [Cloud Sync & Authentication](#-cloud-sync--authentication)
- [Audio Cues & Text-to-Speech](#-audio-cues--text-to-speech)
- [Android Permissions](#-android-permissions)
- [Build, Setup & Physical Device Testing](#-build-setup--physical-device-testing)
- [Automated Tests & Coverage](#-automated-tests--coverage)
- [Safety, Privacy & Medical Disclaimer](#-safety-privacy--medical-disclaimer)

---

## ⚡ Features

### 1. BLE Sensor Scanning & Gatt Connection Management
- **Intelligent Device Discovery**: Discovers and categorizes Bluetooth LE biometric peripherals into Heart Rate Monitors (e.g., Garmin HRM-200, Polar H10), Pulse Oximeters (e.g., ChoiceMMed / Medisana), and Smartwatches, sorted dynamically by RSSI signal strength.
- **Robust GATT State Machine**: Implements a serialized command queue (`gattCommandQueue`), automated CCCD notification subscriptions, keep-alive write workarounds for proprietary pulse oximeters, and timeout fallbacks to prevent GATT busy (`0x85` / `133`) connection drops.

### 2. Multi-Mode Exercise Tracking
- **Standard Workout**: Continuous live heart rate streaming with a 20-second rolling Canvas wave graph featuring dynamic red gradient fills and glow effects.
- **Sleep Tracking**: Overnight heart rate recording with resting heart rate (RHR), stability variance analysis, and a calculated 0–100 Sleep Score.
- **Static Apnea (STA)**: Freediving breath-hold mode featuring a configurable breath-up countdown overlay (30s to 5m), synchronized 1:1 HR/SpO₂ recording, and dual-arc progress gauge.

### 3. Persistent Background Foreground Service
- `TrackingService` keeps recording active even when the app is minimized or the screen locks, displaying an ongoing status notification complying with Android 14+ `health` and `connectedDevice` foreground service types.

### 4. Session History & Full-Screen Visualizations
- Complete local session persistence with category filtering (All, Workout, Sleep, STA, Favorites), swipe-to-dismiss deletion, long-press favorite reordering, workout effort rating (1–10 slider), custom session naming, and interactive full-screen metric graph modals with min/max callouts.

### 5. Body Composition Analytics
- Profile tracking for age, height, weight, sex, BMI category formatting (Underweight, Normal, Overweight, Obese), and US Navy Body Fat % estimation (utilizing optional waist, neck, and hip circumferences) with Metric and Imperial unit conversion support.

### 6. Personal Records & Achievement Rules
- Automated evaluation of personal records (Max BPM, Min RHR, Max SpO₂, Longest Workout, Max STA Breath-hold) across historical sessions with badges and milestone celebration triggers.

### 7. Audio Cues & Text-to-Speech (TTS)
- Real-time auditory feedback during workouts and breath-hold sessions, announcing elapsed time milestones, heart rate thresholds, and STA breath-hold countdown phases using Android's TextToSpeech engine and synthesized tone generator.

### 8. Cloud Synchronization & OAuth2 Authentication
- Secure OAuth2 / OpenID Connect authentication via AppAuth integration and automated background synchronization powered by WorkManager (`CloudSyncWorker`), syncing local workouts and biometrics to a remote Pulse API backend.

### 9. Dark Tech UI Engine
- Dynamic dot-grid wave background canvas (`DotGridBackground`), custom silver/gold inner card glow modifiers (`silverGlow`, `goldGlow`), and animated Bluetooth connection state transitions.

---

## 🏗 Architecture & Source Tree

Pulse Engine follows a robust **MVVM (Model-View-ViewModel)** architectural pattern built with Jetpack Compose, Kotlin Coroutines, StateFlows, and Room Database.

```
Pulse Engine/
├── app/
│   ├── build.gradle.kts                # Application build configuration (SDK 34, Java 17, KSP, Compose)
│   └── src/main/
│       ├── AndroidManifest.xml          # Permissions, foreground service, and AppAuth redirect schema
│       └── java/com/pulseengine/heartmonitor/
│           ├── MainActivity.kt          # App entry point, edge-to-edge setup & ViewModel initialization
│           ├── AppNavigation.kt         # Navigation graph and bottom navigation bar routing
│           ├── bluetooth/
│           │   ├── README.md            # BLE subsystem deep-dive documentation
│           │   ├── connection/
│           │   │   └── BleConnectionManager.kt # GATT connection state machine & command queue
│           │   ├── model/
│           │   │   └── BleModels.kt     # BLE device models, connection states & biometric data classes
│           │   ├── parser/
│           │   │   ├── BleParser.kt     # Byte array parser interface
│           │   │   ├── HeartRateParser.kt   # Standard Heart Rate Service (0x2A37) parser
│           │   │   ├── PulseOximeterParser.kt # PLX SFLOAT (0x2A5E/0x2A5F) parser
│           │   │   └── DeviceInfoParser.kt  # Battery level & Device Information Service parser
│           │   ├── repository/
│           │   │   └── BleRepository.kt # Central BLE scanning and connection orchestrator
│           │   ├── scanner/
│           │   │   └── BleScanner.kt    # BLE scanner utilizing ScanFilter UUID matching
│           │   └── util/
│           │       ├── BleLogger.kt     # Centralized logcat utility for BLE traces
│           │       └── BleUuids.kt      # SIG-standard and proprietary UUID constants
│           ├── data/
│           │   ├── AppDatabase.kt       # Room Database configuration & migrations
│           │   ├── BodyMetricsEntity.kt # Entity for user profile & body composition metrics
│           │   ├── Converters.kt        # Room TypeConverters for lists and enums
│           │   ├── DataExport.kt        # JSON/CSV export utility for workout sessions
│           │   ├── ExerciseDao.kt       # DAO for querying workout sessions and biometrics
│           │   ├── ExerciseEntity.kt    # Entity representing recorded workout/sleep/STA sessions
│           │   ├── PendingExerciseDeletionEntity.kt # Sync tracking for remote deletions
│           │   └── PersonalRecordEntity.kt # Entity tracking personal milestones & records
│           ├── service/
│           │   └── TrackingService.kt   # Foreground service ensuring uninterrupted background recording
│           ├── sync/
│           │   ├── CloudAuthManager.kt  # AppAuth OAuth2 login, token exchange & refresh
│           │   ├── CloudAuthStore.kt    # Encrypted / SharedPreferences token persistence
│           │   ├── CloudConfig.kt       # API endpoints and client configuration
│           │   ├── CloudPayloads.kt     # DTO payload models for backend sync
│           │   ├── CloudSyncScheduler.kt# WorkManager periodic sync scheduler
│           │   └── CloudSyncWorker.kt   # Worker executing bi-directional cloud sync
│           └── ui/
│               ├── BleViewModel.kt      # State management for BLE scanner and connected devices
│               ├── BodyViewModel.kt     # State management for body composition and Navy fat calculations
│               ├── ExerciseAudioCuePlayer.kt # Audio tone generator for countdowns & cues
│               ├── ExerciseGraphLogic.kt# Math & scaling logic for canvas heart rate wave graphs
│               ├── ExerciseSettingsStore.kt # DataStore / SharedPreferences for user preferences
│               ├── ExerciseSpeech.kt    # Text-to-speech wrapper for workout milestones
│               ├── ExerciseViewModel.kt # Comprehensive ViewModel for live session state & database persistence
│               ├── components/
│               │   ├── Backgrounds.kt   # Dynamic dot-grid wave background canvas
│               │   └── BluetoothAnimation.kt # Animated Bluetooth connection status indicators
│               ├── screens/
│               │   ├── BodyScreen.kt    # Body composition screen & metric dialogs
│               │   ├── DevicesScreen.kt # BLE scanner, device pairing & GATT trace log screen
│               │   ├── HistoryScreen.kt # Session history, filters, detailed view & interactive graphs
│               │   ├── PersonalRecordsScreen.kt # Milestone badges and personal record leaderboards
│               │   ├── SettingsScreen.kt# Application configuration and data export settings
│               │   ├── SyncScreen.kt    # Cloud sync status and OAuth2 login dashboard
│               │   └── TrackerScreen.kt # Live workout tracker, STA apnea timer & rolling HR chart
│               └── theme/
│                   ├── Color.kt         # Dark Tech color palette tokens
│                   ├── ModifierExt.kt   # Custom Compose glow modifiers (silverGlow, goldGlow)
│                   └── Theme.kt         # Material3 Dark Theme wrapper
├── app/src/test/java/com/pulseengine/heartmonitor/
│   ├── data/
│   │   ├── ConvertersTest.kt            # Unit tests for Room TypeConverters
│   │   └── PersonalRecordRulesTest.kt   # Unit tests for PR calculation rules
│   └── ui/
│       ├── ExerciseGraphLogicTest.kt    # Unit tests for graph point scaling and rendering
│       └── ExerciseSpeechTest.kt        # Unit tests for text-to-speech cue scheduling
├── BUILD_GUIDE.md                       # Setup and build environment guide
├── DESIGN.md                            # Design language specification
└── build.gradle.kts                     # Root build configuration
```

---

## 🛠 Tech Stack & Key Dependencies

- **Language & Runtime**: Kotlin `2.2.10`, Java 17 compatibility (`jvmTarget = "17"`).
- **Build System**: Gradle with Android Gradle Plugin `9.2.1` and KSP `2.2.10-2.0.2`.
- **SDK Targets**: Compile SDK `34`, Target SDK `34`, Min SDK `26` (Android 8.0+).
- **UI Framework**: Jetpack Compose (BOM `2023.10.01`), Material3, Material Extended Icons (`material-icons-extended`), Navigation Compose (`2.7.5`).
- **Local Persistence**: Room `2.8.4` (`room-runtime`, `room-ktx`, KSP compiler `room-compiler`).
- **Background Processing & Auth**: Android WorkManager `2.9.1`, AppAuth OAuth2 `0.11.1`.
- **Concurrency**: Kotlin Coroutines & `StateFlow` / `SharedFlow`.

---

## 🔄 End-to-End Data Flow

The following pipeline handles biometrics from BLE peripheral broadcast to persistent local storage and real-time graph rendering:

```
+--------------------------+
|  BLE Sensor / Peripheral | (Garmin HRM-200 / ChoiceMMed PLX)
+--------------------------+
             |
             | GATT Characteristic Notification (0x2A37 / 0x2A5E / 0x2A5F)
             v
+--------------------------+
|   BleConnectionManager   | Serializes GATT commands & receives raw byte arrays
+--------------------------+
             |
             v
+--------------------------+
|      BleRepository       | Dispatches raw byte streams to specialized parsers
+--------------------------+
             |
             +---> HeartRateParser       -> Decodes BPM integer & RR intervals
             +---> PulseOximeterParser   -> Decodes IEEE-11073 SFLOAT (SpO2 % & Pulse)
             +---> DeviceInfoParser      -> Decodes Battery Level & Device Info
             |
             v
+--------------------------+
|      BleViewModel        | Updates DeviceMetrics StateFlow & emits live biometrics
+--------------------------+
             |
             v
+--------------------------+
|      TrackerScreen       | Collects biometrics StateFlow; renders live displays & Canvas wave
+--------------------------+
             | (LaunchedEffect stores samples into ExerciseViewModel buffers)
             v
+--------------------------+
|  ExerciseViewModel / DB  | Persists finalized session into Room Database & schedules sync
+--------------------------+
```

---

## 🗄 Database Schema & Persistence

Pulse Engine utilizes **Room Database** (`AppDatabase`, version 7) for robust local data persistence.

- **`ExerciseEntity`**: Stores completed workout sessions (Workout, Sleep, STA), duration, start/end timestamps, average/max heart rate, average/max SpO₂, calorie burn estimation, effort rating, custom titles, and time-series biometric arrays serialized via `Converters`.
- **`BodyMetricsEntity`**: Stores user body composition profile (ID `0`), age, height, weight, sex, waist, neck, and hip circumferences for Navy body fat estimation.
- **`PersonalRecordEntity`**: Tracks historical personal milestones (Max BPM, Min RHR, Max SpO₂, Longest Workout, Max STA Breath-hold) with achievement dates.
- **`PendingExerciseDeletionEntity`**: Tracks deleted session IDs for reliable synchronization with remote backends.

---

## 📡 BLE Protocol & GATT State Machine

The Bluetooth subsystem is built around `BleConnectionManager`, which guarantees reliable connectivity with fitness sensors:
1. **Queue Architecture**: `gattCommandQueue` prevents overlapping Bluetooth commands (`connect`, `discoverServices`, `readDescriptor`, `setCharacteristicNotification`), eliminating GATT status `133` failures.
2. **Standard SIG UUIDs**:
   - Heart Rate Service: `0x180D` (Characteristic: `0x2A37` - Heart Rate Measurement)
   - Pulse Oximeter Service: `0x1822` (Characteristics: `0x2A5E` PLX Spot-Check Measurement, `0x2A5F` PLX Continuous Measurement)
   - Battery Service: `0x180F` (Characteristic: `0x2A19` Battery Level)
   - Device Information Service: `0x180A` (Characteristics: `0x2A29` Manufacturer Name, `0x2A24` Model Number)

---

## 🌐 Cloud Sync & Authentication

- **AppAuth Integration**: Supports secure OAuth2 authorization code flow with PKCE (`CloudAuthManager`) against identity providers, storing tokens securely via `CloudAuthStore`.
- **Background Sync**: `CloudSyncWorker` runs periodically via WorkManager (`CloudSyncScheduler`) to upload local workout sessions and download remote updates when network conditions permit.

---

## 📱 Android Permissions

Pulse Engine requests the following runtime permissions in `AndroidManifest.xml` depending on Android version:
- **Android 12+ (API 31+)**: `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`
- **Android 11 and below**: `ACCESS_FINE_LOCATION`, `BLUETOOTH`, `BLUETOOTH_ADMIN`
- **Foreground Service**: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_HEALTH`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`
- **Notifications**: `POST_NOTIFICATIONS`

---

## 🚀 Build, Setup & Physical Device Testing

1. **Clone & Open**:
   Open Android Studio, select **Open**, and navigate to `X:\Projects\Pulse Engine`.
2. **Sync Gradle**:
   Allow Android Studio to sync Gradle dependencies and KSP compiler plugins.
3. **Connect a Physical Device** (Required for BLE scanning):
   - Enable **Developer Options** and **USB Debugging** on your Android device (API 26+).
   - Connect via USB and authorize debugging.
4. **Build and Run**:
   Select the `app` run configuration and click **Run** (Shift + F10).

---

## 🧪 Automated Tests & Coverage

Run unit tests via Gradle:
```bash
./gradlew test
```
The test suite covers:
- **`ConvertersTest`**: Validates JSON serialization/deserialization of biometric time-series arrays for Room.
- **`PersonalRecordRulesTest`**: Tests rule evaluation for updating personal milestones.
- **`ExerciseGraphLogicTest`**: Verifies canvas coordinate scaling and graph path generation.
- **`ExerciseSpeechTest`**: Tests Text-to-Speech cue scheduling and notification logic.

---

## 🛡 Safety, Privacy & Medical Disclaimer

> **IMPORTANT MEDICAL DISCLAIMER**: Pulse Engine is designed for general fitness, athletic training, and wellness monitoring purposes only. It is **not** a medical device, nor is it intended to diagnose, treat, cure, or prevent any medical condition or cardiovascular disease. Always consult a qualified healthcare professional before beginning any intensive training program or relying on biometric sensors.
