 # AGENT GUIDELINES — Pulse Engine Project

This file contains critical instructions, syntax rules, and architectural patterns for LLM agents working on the Pulse Engine project. Adhere to these guidelines to maintain consistency and prevent common errors.

---

## 1. SYNTAX & STRUCTURE RULES

### 🛑 CRITICAL: Braces & Nesting
- **Always verify closing braces** in Composable functions. Complex UI files like `TrackerScreen.kt` are prone to missing closing braces when adding new blocks (e.g., `if/else` or `Column/Row`).
- **Function nesting:** Ensure utility functions (e.g., `DashboardBlock`) are defined at the **top level** of the file, not nested inside another Composable unless explicitly required for scope.
- **Pattern Alert:** If you encounter "Unresolved reference" for a function defined in the same file, check if the preceding function is missing a `}`.

### Jetpack Compose Best Practices
- **State Management:** Use `collectAsState` for ViewModels with initial values.
- **Modifiers:** Chain modifiers starting with `Modifier.` and then use `.then(otherModifier)` only if conditional modifiers are needed.
- **Side Effects:** Use `LaunchedEffect` for triggers based on state changes (e.g., starting/stopping the `TrackingService`).

---

## 2. DESIGN SYSTEM (Android Implementation)

While `pulse-engine-style-guide.md` provides CSS/Tailwind tokens, the Android project uses `com.pulseengine.heartmonitor.ui.theme`.

### Colors (from `Color.kt`)
| Compose Variable | Hex | Role |
|------------------|-----|------|
| `DarkBackground` | `#121212` | Main screen background |
| `DarkSurface`    | `#1E1E1E` | Card / Container background |
| `RedAccent`      | `#E53935` | Primary action / Live heart rate |
| `PurpleAccent`   | `#8E24AA` | Secondary action / Trends |
| `PureWhite`      | `#FFFFFF` | Primary text |
| `LightGray`      | `#B0B0B0` | Muted / Secondary text |

### Theme Enforcement
- **Force Dark Mode:** The app is designed for high-contrast dark mode. `PulseEngineHeartMonitorTheme` defaults `darkTheme = true` and `dynamicColor = false`. Do not change these defaults.

---

## 3. ARCHITECTURE PATTERNS

### ViewModel Usage
- **ExerciseViewModel:** Handles workout logic, timer, and persistence.
- **BleViewModel:** Handles Bluetooth connectivity and live HR data.
- **State Flow:** Always observe state via `collectAsState` in the UI layer.

### Service Integration
- The `TrackingService` handles foreground tracking. 
- **Actions:** Use `TrackingService.ACTION_START` and `TrackingService.ACTION_STOP`.
- **Foreground:** Always check `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` before calling `startForegroundService`.

---

## 4. ERROR PATTERN ANALYSIS (Lessons Learned)

| Error Pattern | Root Cause | Prevention |
|---------------|------------|------------|
| `Unresolved reference 'X'` | Missing `}` in the function above definition of `X`. | Run `analyze_file` after every edit. |
| `Incorrect Theme Colors` | Hardcoding hex values instead of using `Theme` vars. | Use `PureWhite`, `RedAccent`, etc., from the theme. |
| `Service not starting` | Missing `Intent` action or context mismatch. | Verify `intent.action` is set before `startService`. |
| `UI Lag` | Heavy computations inside Composable. | Move logic to `ViewModel` or `derivedStateOf`. |

---

## 5. BEFORE SUBMITTING CHANGES

1. **Verify Braces:** Count open `{` and close `}`.
2. **Analyze File:** Run the `analyze_file` tool on modified files.
3. **Check Imports:** Ensure all new components/icons are imported (e.g., `androidx.compose.material.icons.filled.*`).
4. **Style Alignment:** Compare UI code against the `CrackedBackground` or `DashboardBlock` patterns for visual consistency.
