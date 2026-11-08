# Pulse Engine — Android Heart Rate & Fitness Monitor

Pulse Engine is a native Android application built for real-time heart rate monitoring, pulse oximetry tracking, and workout performance analytics. Designed around a high-contrast **"Dark Tech / Cyber-Performance"** aesthetic, it interfaces directly with Bluetooth Low Energy (BLE) sensors to stream live biometrics, record training sessions, render real-time wave Canvas graphs, and calculate health indicators locally on-device.

---

## 📑 Table of Contents
- [Features](#-features)
- [Architecture & Source Tree](#-architecture--source-tree)
- [Tech Stack & Key Dependencies](#-tech-stack--key-dependencies)
- [End-to-End Data Flow](#-end-to-end-data-flow)
- [Database Architecture & Persistence](#-database-architecture--persistence)
- [Biometric Sampling & Graph Alignment](#-biometric-sampling--graph-alignment)
- [BLE Protocol & Device Support](#-ble-protocol--device-support)
- [Android Permissions](#-android-permissions)
- [Build, Setup & Physical Device Testing](#-build-setup--physical-device-testing)
- [Automated Tests & Coverage](#-automated-tests--coverage)
- [Troubleshooting & Known Limitations](#-troubleshooting--known-limitations)
- [Safety & Privacy Disclaimer](#-safety--privacy-disclaimer)
- [Documentation Index & Corrections](#-documentation-index--corrections)

---

## ⚡ Features

- **BLE Sensor Scanning & Categorization**: Discovers and categorizes Bluetooth LE biometrics devices into Heart Rate Monitors (e.g., Garmin HRM-200, Polar H10), Pulse Oximeters (e.g., ChoiceMMed / Medisana), and Smartwatches, sorted by RSSI signal strength.
- **Robust GATT Connection State Machine**: Managed sequential handshake queue (`gattCommandQueue`), CCCD notification subscriptions, automatic keep-alive writes for proprietary pulse oximeters, and timeout fallbacks to prevent GATT busy (`0x85` / `133`) crashes.
- **Multi-Mode Exercise Tracking**:
  - **Standard Workout**: Continuous live heart rate tracking with a 20-second rolling Canvas wave graph featuring red gradient fills and glow effects.
  - **Sleep Tracking**: Overnight heart rate recording with resting heart rate (RHR), stability variance analysis, and a calculated 0–100 Sleep Score.
  - **Static Apnea (STA)**: Freediving breath-hold mode with configurable breath-up countdown overlay (30s to 5m), synchronized 1:1 HR/SpO₂ recording, and dual-arc progress gauge.
- **Background Foreground Service**: `TrackingService` keeps recording alive even when the app is minimized, displaying an ongoing status notification with Android 14 `health` and `connectedDevice` service types.
- **Session History & Full-Screen Visualizations**: Session persistence with category filtering (All, Workout, Sleep, STA, Favorites), swipe-to-dismiss deletion, long-press favorite reordering, workout effort rating (1–10 slider), custom workout naming, and interactive full-screen metric graph modals with min/max callouts.
- **Body Composition Analytics**: Profile tracking for age, height, weight, sex, BMI category formatting (Underweight, Normal, Overweight, Obese), and US Navy Body Fat % estimation (utilizing optional waist, neck, and hip circumferences) with Metric and Imperial formatting support.
- **Dark Tech UI Engine**: Dynamic dot-grid wave background canvas (`DotGridBackground`), custom silver/gold inner card glow modifiers (`silverGlow`, `goldGlow`), and animated Bluetooth connection transitions.

---

## 🏗 Architecture & Source Tree

Pulse Engine follows a reactive **MVVM (Model-View-ViewModel)** architecture built with Jetpack Compose and Kotlin Coroutines/Flow.

```
Pulse Engine/
├── app/
│   ├── build.gradle.kts                # Application build configuration (SDK 34, Java 17, Dependencies)
│   └── src/main/
│       ├── AndroidManifest.xml          # Permissions, Activity, and TrackingService configuration
│       └── java/com/pulseengine/heartmonitor/
│           ├── MainActivity.kt          # Main activity entry point & ViewModel initialization
│           ├── AppNavigation.kt         # Navigation graph and bottom navigation bar
│           ├── bluetooth/
│           │   ├── README.md            # Deep-dive BLE research doc
│           │   ├── connection/
│           │   │   └── BleConnectionManager.kt # GATT state machine & queue management
│           │   ├── model/
│           │   │   └── BleModels.kt     # Connection states, device categories, and metrics data classes
│           │   ├── parser/
│           │   │   ├── BleParser.kt     # Parser interface
│           │   │   ├── HeartRateParser.kt   # Standard HRP (0x2A37) parser
│           │   │   ├── PulseOximeterParser.kt # PLX SFLOAT (0x2A5E/0x2A5F) parser
│           │   │   └── DeviceInfoParser.kt  # Battery & Device Info parser
│           │   ├── repository/
│           │   │   └── BleRepository.kt # Central BLE orchestration layer
│           │   ├── scanner/
│           │   │   └── BleScanner.kt    # BLE scanner using ScanFilter UUID matching
│           │   └── util/
│           │       ├── BleLogger.kt     # Unified logging utility
│           │       └── BleUuids.kt      # Standard SIG & proprietary UUID constants
│           ├── data/
│           │   ├── AppDatabase.kt       # Room Database (v7, pulse_engine_database)
│           │   ├── BodyMetricsDao.kt    # DAO for user profile & body metrics
│           │   ├── BodyMetricsEntity.kt # Entity for body composition data (single profile id=0)
│           │   ├── Converters.kt        # Room TypeConverters (List<Int>, Enums)
│           │   ├── ExerciseDao.kt       # DAO for workout exercise sessions
│           │   └── ExerciseEntity.kt    # Entity for workout sessions and biometrics arrays
│           ├── service/
│           │   └── TrackingService.kt   # Android Foreground Service for persistent recording
│           └── ui/
│               ├── BleViewModel.kt      # State management for scanner & connected biometrics
│               ├── BodyViewModel.kt     # BMI & US Navy body fat calculation logic
│               ├── ExerciseViewModel.kt # Workout timer, live HR/SpO2 arrays, and DB saving
│               ├── components/
│               │   ├── Backgrounds.kt   # Dynamic wave DotGridBackground canvas
│               │   └── BluetoothAnimation.kt # Animated Bluetooth connection status component
│               ├── screens/
│               │   ├── BodyScreen.kt    # Body composition screen & metric dialogs
│               │   ├── DevicesScreen.kt # BLE scanner, device pairing, and GATT trace log screen
│               │   ├── HistoryScreen.kt # Session list, detail view, and interactive graphs
│               │   └── TrackerScreen.kt # Live workout tracker, STA apnea timer, and rolling HR chart
│               └── theme/
│                   ├── Color.kt         # Project color tokens (DarkBackground, RedAccent, etc.)
│                   ├── ModifierExt.kt   # Custom Compose inner glow modifiers (silverGlow, goldGlow)
│                   └── Theme.kt         # Force dark-mode theme wrapper
├── AGENT_GUIDELINES.md                  # Project rules & guidelines for LLM agents
├── BUILD_GUIDE.md                       # Setup and build environment guide
├── DESIGN.md                            # Design language specification
├── pulse-engine-style-guide.md          # Visual design system reference
├── build.gradle.kts                     # Root build configuration
└── settings.gradle.kts                  # Subproject settings
```

---

## 🛠 Tech Stack & Key Dependencies

- **Language & Runtime**: Kotlin `2.2.10`, Java 17 compatibility (`jvmTarget = "17"`).
- **Build System**: Gradle with Android Gradle Plugin `9.2.1` and KSP `2.2.10-2.0.2`.
- **SDK Targets**: Compile SDK `34`, Target SDK `34`, Min SDK `26` (Android 8.0+).
- **UI Framework**: Jetpack Compose (BOM `2023.10.01`), Material3 (`material3`), Material Extended Icons (`material-icons-extended`), Navigation Compose (`2.7.5`).
- **Database**: Room `2.8.4` (`room-runtime`, `room-ktx`, KSP compiler `room-compiler`).
- **Concurrency & State**: Kotlin Coroutines & `StateFlow` / `SharedFlow`.

---

## 🔄 End-to-End Data Flow

The following data pipeline handles biometrics from BLE peripheral broadcast to persistent storage and graph rendering:

```
+--------------------------+
|  BLE Sensor / Peripheral | (Garmin HRM-200 / ChoiceMMed PLX)
+--------------------------+
             |
             | GATT Characteristic Notification (0x2A37 / 0x2A5E / 0x2A5F / 0x003784cf)
             v
+--------------------------+
|   BleConnectionManager   | Enqueues command, receives byte array on onCharacteristicChanged
+--------------------------+
             |
             v
+--------------------------+
|      BleRepository       | Dispatches raw bytes to specialized parsers
+--------------------------+
             |
             +---> HeartRateParser       -> Extracts BPM integer
             +---> PulseOximeterParser   -> Decodes IEEE-11073 SFLOAT (SpO2 % & Pulse)
             +---> DeviceInfoParser      -> Decodes Battery % & Device Strings
             |
             v
+--------------------------+
|      BleViewModel        | Updates DeviceMetrics StateFlow & emits currentHeartRate / currentSpO2
+--------------------------+
             |
             v
+--------------------------+
|      TrackerScreen       | Collects biometrics StateFlow; renders live display & rolling graph
+--------------------------+
             | (LaunchedEffect listener forwards non-zero values while ExerciseState == RUNNING)
             v
+--------------------------+
|    ExerciseViewModel     | Appends to _hrHistory / _spo2History StateFlow lists
+--------------------------+
             |
             | User taps "SAVE EXERCISE" -> finalizeExercise() -> saveExercise()
             v
+--------------------------+
|   ExerciseDao / Room DB  | Serializes hrData & spo2Data to CSV string in exercises table
+--------------------------+
             |
             v
+--------------------------+
|  HistoryScreen / Canvas  | Deserializes Int list; calculates bounds; draws smooth cubic bezier curve
+--------------------------+
```

---

## 💾 Database Architecture & Persistence

Local storage is managed by Room in SQLite database file `pulse_engine_database` (Database version `7`, schema export disabled, fallback to destructive migration enabled).

### 1. `ExerciseEntity` (`tableName = "exercises"`)
Stores workout sessions and biometric time-series samples.
| Field | Type | Description |
|---|---|---|
| `id` | `Int` | Primary Key (auto-generated) |
| `name` | `String` | Workout title (e.g., "Workout", "Sleep", "STA Session") |
| `dateMillis` | `Long` | Session creation timestamp |
| `durationSeconds` | `Long` | Active tracking duration in seconds |
| `avgHr` | `Int` | Calculated average heart rate (BPM) |
| `effort` | `Int` | User-rated effort scale (1–10) |
| `hrData` | `List<Int>` | Time-series list of heart rate samples |
| `spo2Data` | `List<Int>` | Time-series list of blood oxygen saturation samples |
| `exerciseType` | `ExerciseType` | Enum (`STANDARD`, `SLEEP`, `STA`) |
| `isFavorite` | `Boolean` | Favorite status flag |
| `favoriteOrder` | `Int` | Order index for favorite reordering |
| `breathUpDurationSeconds`| `Long` | STA mode breath-up preparation duration |
| `actualBreathHoldSeconds`| `Long` | STA mode actual breath-hold duration |
| `sessionStartTimestamp`  | `Long` | Session start epoch millis |
| `sessionEndTimestamp`    | `Long` | Session end epoch millis |

### 2. `BodyMetricsEntity` (`tableName = "body_metrics"`)
Stores user profile information for body composition calculations. A single profile record is enforced (`id = 0`).
| Field | Type | Description |
|---|---|---|
| `id` | `Int` | Primary Key (fixed to `0`) |
| `age` | `Int?` | User age in years |
| `heightCm` | `Float?` | Height in centimeters |
| `weightKg` | `Float?` | Weight in kilograms |
| `sex` | `BiologicalSex` | Enum (`MALE`, `FEMALE`, `UNDISCLOSED`) |
| `lastSyncTimeMillis` | `Long?` | Last profile update timestamp |
| `waistCm` | `Float?` | Circumference for US Navy body fat formula |
| `neckCm` | `Float?` | Circumference for US Navy body fat formula |
| `hipCm` | `Float?` | Circumference for US Navy body fat formula (female) |
| `chestCm`, `armCm`, `thighCm` | `Float?` | Extended body measurement fields |
| `useImperial` | `Boolean` | Unit preference toggle (`true` = lbs/ft-in, `false` = kg/cm) |

### 3. Type Converters (`Converters.kt`)
- `List<Int>` <-> `String`: Converts integer lists to comma-separated strings (e.g., `[72, 75, 80]` <-> `"72,75,80"`).
- `BiologicalSex` <-> `String` & `ExerciseType` <-> `String`: Converts enums to String names with graceful fallback values (`BiologicalSex.UNDISCLOSED`, `ExerciseType.STANDARD`).

### 4. Retention & Backup Policy
- **Local-Only Policy**: All biometric and workout records are stored **strictly on-device** in local SQLite. Data is never transmitted to cloud servers or third-party endpoints.
- **Android Backup System**: Configured with `android:allowBackup="true"`, pointing to `@xml/data_extraction_rules` and `@xml/backup_rules` for standard Android device-to-device backup.

---

## 📊 Biometric Sampling & Graph Alignment

### Sample Representation
While `ExerciseState == RUNNING`, incoming biometric updates are appended to `_hrHistory` and `_spo2History` in `ExerciseViewModel`.
- **Sampling Frequency**: Updates arrive on BLE notification (typically 1 Hz to 10 Hz depending on sensor hardware).
- **STA Alignment**: In Static Apnea mode (`ExerciseType.STA`), when a sample arrives for one metric (e.g., HR), the last known value of the second metric (e.g., SpO₂) is padded to maintain 1:1 array index alignment across both arrays.

### Graph Rendering & Time Relation
- **Live Tracker Graph (`LiveHeartRateCard`)**: Renders a 20-second rolling window (`rollingWindowSeconds = 20f`) updated at 100ms intervals using high-resolution nanosecond frame timing (`withFrameNanos`). Sample horizontal position $x$ is calculated as:
  $$x = \text{width} \times \frac{t_{\text{sample}} - (t_{\text{current}} - 20)}{20}$$
- **Session History Graph (`MetricGraphContent`)**: Maps array index $i$ of $N$ points across total session duration `durationSeconds`. Point horizontal coordinate $x$ is calculated as:
  $$x = i \times \frac{\text{width}}{N - 1}$$
  Cubic bezier interpolation (`path.cubicTo`) connects adjacent points to form a smooth continuous curve.

---

## 📡 BLE Protocol & Device Support

### Standard SIG Services & Characteristics
- **Heart Rate Service (`0x180D`)**:
  - `Heart Rate Measurement` (`0x2A37`): Standard HRP notifications. Supports 8-bit or 16-bit heart rate values parsed from flag byte `data[0]`.
- **Pulse Oximeter Service (`0x1822`)**:
  - `PLX Spot-Check` (`0x2A5E`) & `PLX Continuous` (`0x2A5F`): Parses SpO₂ % and pulse rate encoded as **IEEE-11073 16-bit SFLOAT** (12-bit signed mantissa, 4-bit signed exponent).
- **Battery Service (`0x180F`)**: `Battery Level` (`0x2A19`).
- **Device Information Service (`0x180A`)**: `Manufacturer Name` (`0x2A29`), `Model Number` (`0x2A24`).
- **Client Characteristic Configuration Descriptor (CCCD)**: `0x2902`.

### Proprietary ChoiceMMed / Medisana Support
- **Service UUID**: `0000fee8-0000-1000-8000-00805f9b34fb`
- **Notify Characteristic**: `003784cf-f7e3-55b4-6c4c-9fd140100a16`
- **Write Characteristic**: `013784cf-f7e3-55b4-6c4c-9fd140100a16`
- **Keep-Alive Ping**: `BleConnectionManager` initiates a periodic job writing byte `0x01` to `0x013784cf...` every **8 seconds** to prevent the sensor from disconnecting or falling back to idle spot-check mode.

### GATT Command Queue & Stability
To avoid Android GATT busy errors (`status 133` / `0x85`):
1. All read, write, and CCCD descriptor operations are routed through `gattCommandQueue`.
2. Operations execute sequentially; `isGattBusy` locks execution until `onCharacteristicRead`, `onCharacteristicWrite`, or `onDescriptorWrite` completes.
3. A **3-second timeout watchdog** (`commandTimeoutJob`) automatically unlocks the queue if a firmware response is missed.

---

## 🔐 Android Permissions

The app declares and requests the following permissions (`AndroidManifest.xml` & `DevicesScreen` runtime check):

| Permission | Min API | Purpose |
|---|---|---|
| `BLUETOOTH` & `BLUETOOTH_ADMIN` | 26 | Legacy Bluetooth access |
| `BLUETOOTH_SCAN` | 31 | BLE scanning (`android:usesPermissionFlags="neverForLocation"`) |
| `BLUETOOTH_CONNECT` | 31 | Connecting to paired BLE sensors |
| `ACCESS_FINE_LOCATION` | 26 | Required for BLE scanning on Android 11 (API 30) and below |
| `FOREGROUND_SERVICE` | 26 | Running `TrackingService` in background |
| `FOREGROUND_SERVICE_HEALTH` | 34 | Android 14 Health foreground service type |
| `FOREGROUND_SERVICE_CONNECTED_DEVICE` | 34 | Android 14 Connected Device service type |
| `BODY_SENSORS` & `ACTIVITY_RECOGNITION` | 26 / 29 | On-device sensor and activity detection |
| `HIGH_SAMPLING_RATE_SENSORS` | 31 | High-frequency sensor sample rate access |
| `POST_NOTIFICATIONS` | 33 | Displaying persistent tracking notification |

---

## 💻 Build, Setup & Physical Device Testing

### Prerequisites
1. **Android Studio**: Android Studio Ladybug (2024.2+) or newer.
2. **Java Development Kit (JDK)**: JDK 17 (embedded in Android Studio or system JDK 17).
3. **Android SDK**: API Level 34 Platform and SDK Build-Tools.

### Command-Line Build
From the project root:
```bash
# Build Debug APK
./gradlew assembleDebug

# Windows PowerShell
.\gradlew.bat assembleDebug
```
The compiled APK will be output to `app/build/outputs/apk/debug/app-debug.apk`.

### Physical Device Testing (Recommended for BLE)
Testing Bluetooth Low Energy biometrics requires a physical Android device running Android 8.0 (API 26) or higher.
1. Enable **Developer Options** on your Android device (Settings > About Phone > tap "Build Number" 7 times).
2. Enable **USB Debugging** in Developer Options.
3. Connect the phone via USB and authorize debugging.
4. In Android Studio, select your physical device in the target device dropdown and press **Run** (`Shift + F10`).
5. Open the **Devices** tab in the app, click **SCAN FOR DEVICES**, grant permissions, and select your BLE Heart Rate Monitor or Pulse Oximeter.

---

## 🧪 Automated Tests & Coverage

> [!IMPORTANT]
> **Current Test Status: 0% / Not Implemented**
>
> `app/build.gradle.kts` includes testing dependency declarations (`junit:4.13.2`, `androidx.test.ext:junit:1.1.5`, `espresso-core:3.5.1`, `compose.ui:ui-test-junit4`). However, **no unit tests or instrumentation tests currently exist in `src/test` or `src/androidTest`**.
>
> Automated test suites are planned for future development.

---

## ⚠️ Troubleshooting & Known Limitations

### Troubleshooting
- **Device Disconnects After 5–20 Seconds**:
  - *Cause*: Aggressive MTU requests or concurrent CCCD descriptor writes.
  - *Fix*: `BleConnectionManager` disables explicit `requestMtu()` and enforces single-command queueing with an 8-second keep-alive ping for ChoiceMMed hardware.
- **Connection Stable But UI Shows 0 BPM**:
  - *Check*: Inspect the **TRACE LOG** card in `DevicesScreen`. Ensure CCCD write returned `OK` and `PACKET_RECEIVED` logs are firing.
- **Foreground Service Crash on Android 14 (API 34)**:
  - *Cause*: Missing service type declarations.
  - *Fix*: `AndroidManifest.xml` specifies `foregroundServiceType="health|connectedDevice"` and requests corresponding permissions.
- **Room Database Schema Reset**:
  - *Note*: `AppDatabase` uses `.fallbackToDestructiveMigration()`. Modifying database entities without incrementing database version and providing a Migration path will clear local exercise history.

### Known Limitations
- **Local-Only Storage**: No cloud sync, user accounts, or social sharing endpoints exist.
- **Single Profile**: `BodyMetricsEntity` hardcodes `id = 0` for a single device owner.
- **No Export Options**: Exporting sessions to FIT, TCX, or CSV formats is not currently implemented.

---

## ⚖️ Safety & Privacy Disclaimer

### Medical Disclaimer
**PULSE ENGINE IS NOT A MEDICAL DEVICE.**
This application is designed solely for personal fitness, sports training, and wellness monitoring. It is **not** intended for clinical diagnosis, disease prevention, medical monitoring, or treatment. Always consult a qualified healthcare professional before beginning any intensive training program.

### Privacy Assurance
Pulse Engine respects user privacy. All heart rate data, pulse oximetry readings, exercise records, and body composition measurements remain **100% local to your device**. The application contains no analytics SDKs, telemetry tracking, or cloud uploads.

---

## 📚 Documentation Index & Corrections

### Document Index
- [`AGENT_GUIDELINES.md`](file:///X:/Projects/Pulse%20Engine/AGENT_GUIDELINES.md): Architectural patterns, Compose rules, and lesson-learned error preventions.
- [`BUILD_GUIDE.md`](file:///X:/Projects/Pulse%20Engine/BUILD_GUIDE.md): Setup walkthrough for Android Studio.
- [`DESIGN.md`](file:///X:/Projects/Pulse%20Engine/DESIGN.md): Visual design specification (colors, grid background, glow effects).
- [`pulse-engine-style-guide.md`](file:///X:/Projects/Pulse%20Engine/pulse-engine-style-guide.md): Design system reference.
- [`bluetooth/README.md`](file:///X:/Projects/Pulse%20Engine/app/src/main/java/com/pulseengine/heartmonitor/bluetooth/README.md): Detailed GATT architecture and firmware research notes.

### Documentation Corrections
- **Java Version Correction**: `BUILD_GUIDE.md` references "Java 1.8 compatibility". **Correction**: The project build configuration (`app/build.gradle.kts`) specifies **Java 17** (`JavaVersion.VERSION_17`, `jvmTarget = "17"`). JDK 17 is required to build the app.
- **Design System Mapping**: `pulse-engine-style-guide.md` lists web CSS/Tailwind tokens. The Android app implements these tokens via Jetpack Compose package `com.pulseengine.heartmonitor.ui.theme` (`DarkBackground`, `RedAccent`, `PureWhite`, `silverGlow`, `goldGlow`).
