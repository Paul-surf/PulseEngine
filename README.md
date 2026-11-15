# Pulse Engine — Advanced Android Heart Rate & Fitness Monitor

[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.2.10-blue.svg)](https://kotlinlang.org)
[![Compose BOM](https://img.shields.io/badge/Jetpack%20Compose-2023.10.01-green.svg)](https://developer.android.com/jetpack/compose)
[![Android SDK](https://img.shields.io/badge/SDK-34%20(Android%2014)-orange.svg)](https://developer.android.com)
[![Room DB](https://img.shields.io/badge/Room-2.8.4-purple.svg)](https://developer.android.com/training/data-storage/room)

**Pulse Engine** is a professional-grade, native Android application engineered for real-time heart rate monitoring, pulse oximetry tracking, advanced workout performance analytics, freediving breath-hold training (STA, CO₂, O₂ tables), and automated cloud synchronization. Built with a high-contrast **"Dark Tech / Cyber-Performance"** aesthetic, Pulse Engine interfaces directly with Bluetooth Low Energy (BLE) sensors to stream live biometrics, render real-time Canvas wave graphs, track personal records, and execute health calculations locally on-device.

---

## 📑 Table of Contents
- [System Architecture & Overview](#-system-architecture--overview)
- [Key Features](#-key-features)
- [End-to-End Data Flow](#-end-to-end-data-flow)
- [BLE Protocol & GATT Architecture](#-ble-protocol--gatt-architecture)
- [Source Tree Structure](#-source-tree-structure)
- [Tech Stack & Dependencies](#-tech-stack--dependencies)
- [Database Schema & Persistence](#-database-schema--persistence)
- [Cloud Sync & OAuth2 Authentication](#-cloud-sync--oauth2-authentication)
- [Build, Setup & Physical Device Testing](#-build-setup--physical-device-testing)
- [Automated Tests](#-automated-tests)
- [Medical Disclaimer](#-medical-disclaimer)

---

## 🏛 System Architecture & Overview

Pulse Engine follows a strict **MVVM (Model-View-ViewModel)** architecture combined with repository patterns, Kotlin Coroutines, StateFlows, and Room Database persistence. The system is partitioned into modular layers: Presentation (Jetpack Compose UI & ViewModels), Domain/Business Logic, Bluetooth Low Energy (BLE) Hardware Subsystem, Local Persistence (Room DB), and Remote Cloud Synchronization (WorkManager & AppAuth).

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

    subgraph Cloud ["Cloud & Sync Layer"]
        Room --> SyncWorker[WorkManager CloudSyncWorker]
        SyncWorker --> Auth[AppAuth OAuth2 Manager]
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

### 8. Cloud Synchronization & OAuth2 Authentication
- Secure OAuth2 / OpenID Connect authentication via AppAuth integration and automated background synchronization powered by WorkManager (`CloudSyncWorker`), syncing local workouts and biometrics to a remote Pulse API backend.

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
    DB->>DB: Schedules background CloudSyncWorker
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
│       ├── AndroidManifest.xml          # Permissions, foreground service & AppAuth scheme
│       └── java/com/pulseengine/heartmonitor/
│           ├── MainActivity.kt          # Entry point & edge-to-edge window setup
│           ├── AppNavigation.kt         # Navigation graph & bottom navigation bar routing
│           ├── bluetooth/               # BLE subsystem (GATT connection, parsers, scanner)
│           ├── data/                    # Room database, entities, DAOs, Converters & DataExport
│           ├── service/                 # TrackingService foreground background recorder
│           ├── sync/                    # AppAuth OAuth2 manager & WorkManager CloudSyncWorker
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
- **Background & Auth**: Android WorkManager `2.9.1`, AppAuth OAuth2 `0.11.1`.

---

## 🗄 Database Schema & Persistence

- **`ExerciseEntity`**: Stores completed workout sessions (Workout, Sleep, STA, CO₂, O₂, Dive), duration, timestamps, heart rate, SpO₂, calories, effort rating, custom titles, and biometric arrays.
- **`BodyMetricsEntity`**: User body composition profile (age, height, weight, sex, waist, neck, hip circumferences for Navy body fat calculation).
- **`PersonalRecordEntity`**: Tracks historical personal milestones.
- **`PendingExerciseDeletionEntity`**: Sync tracking for remote deletions.

---

## 🚀 Build, Setup & Physical Device Testing

1. **Open Project**: Launch Android Studio, select **Open**, and choose `X:\Projects\Pulse Engine`.
2. **Sync Gradle**: Allow Android Studio to sync dependencies and KSP plugins.
3. **Connect Physical Device** (Required for BLE scanning): Enable USB Debugging on an Android 8.0+ device and connect via USB.
4. **Run**: Select the `app` configuration and press **Run** (Shift + F10).

---

## 🛡 Medical Disclaimer

> **IMPORTANT MEDICAL DISCLAIMER**: Pulse Engine is designed for general fitness, athletic training, and wellness monitoring purposes only. It is **not** a medical device, nor is it intended to diagnose, treat, cure, or prevent any medical condition or cardiovascular disease. Always consult a qualified healthcare professional before beginning any intensive training program.
