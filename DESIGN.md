# Pulse Engine - Design Language

This document defines the visual style and UI patterns for the Pulse Engine app to ensure consistency across development.

## 1. Core Visual Identity
The app follows a **"Dark Tech / Cyber-Performance"** aesthetic, characterized by deep blacks, vibrant neon accents, and subtle glassmorphism/glow effects.

### Color Palette
- **Background:** `#121212` (DarkBackground)
- **Surface:** `#1E1E1E` (DarkSurface) - used for cards and containers.
- **Accent Primary:** `#E53935` (RedAccent) - used for primary CTAs and heart rate indicators.
- **Accent Secondary:** `#8E24AA` (PurpleAccent) - used for secondary categories or subtle highlights.
- **Accent Premium:** `#FFD700` (GoldAccent) - reserved for "Elite" or premium metrics.
- **Text Primary:** `#FFFFFF` (PureWhite)
- **Text Secondary:** `#B0B0B0` (LightGray)

## 2. Component Design Patterns

### Surfaces & Cards
- **Rounded Corners:** Standard radius is **16.dp** for row items and **24.dp** for large dashboard cards.
- **Glow Effects:** Cards use custom modifiers to create a "depth" effect:
    - `silverGlow()`: A subtle white inner glow (`alpha = 0.15f`, `12.dp` width).
    - `goldGlow()`: A prominent gold inner glow (`alpha = 0.3f`, `15.dp` width) for featured items.
- **Elevation:** Avoid standard Material 3 elevation shadows. Use container colors and inner glows instead.

### Backgrounds
- **Dot Grid System:** A dynamic background layer (`DotGridBackground`) consisting of a `24.dp` spaced grid of small dots (`1.2.dp` radius).
- **Subtle Animation:** The grid has a slow `4.5s` linear wave animation that influences dot opacity or color to create a living "engine" feel.

## 3. Typography
- **Headlines:** Bold or ExtraBold weights.
- **Metric Values:** Large, prominent font sizes (e.g., `32.sp` for primary numbers).
- **Sub-labels:** Medium weight, smaller sizes (`14.sp`), using accent colors to denote categories (e.g., BMI status).

## 4. Interaction & Motion
- **Entrance Animations:** Screens should use `AnimatedVisibility` with a combination of `fadeIn` and a slight `slideInVertically` (offset by ~`it/8`).
- **Transitions:** Standard tween duration is **600ms** for entrance animations.
- **Feedback:** Use `RedAccent` for active states (e.g., `FilterChip` selection).

## 5. Layout Principles
- **Scaffold:** Always use a transparent container color for the `Scaffold` to allow the global `DotGridBackground` to show through.
- **Spacing:** Use standard 16.dp padding for screen edges. Arrangement between cards should be `Arrangement.spacedBy(16.dp)`.
- **Navigation:** Bottom navigation uses a custom `drawBehind` modifier to render a thin, fading horizontal gradient line at the top border.

## 6. Global Constraints
- **Orientation:** Locked to **Portrait** only to maintain the integrity of complex data visualizations and grid layouts.
