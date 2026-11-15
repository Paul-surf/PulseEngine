package com.pulseengine.heartmonitor.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// Custom App Colors
val DarkBackground = Color(0xFF121212)
val LightGray = Color(0xFFB0B0B0)
val PureWhite = Color(0xFFFFFFFF)
val RedAccent = Color(0xFFE53935)
val PurpleAccent = Color(0xFF8E24AA)
val GoldAccent = Color(0xFFFFD700)

enum class UiDesign(
    val label: String,
    val panelColor: Color,
    val outlineColor: Color,
    val accentColor: Color
) {
    ORIGINAL("Original", Color(0xFF1E1E1E), Color.White.copy(alpha = 0.12f), RedAccent),
    BLACK_AND_SILVER("Black & Silver", Color.Black, Color(0xFFB8BCC2), Color(0xFFB8BCC2))
}

val LocalUiDesign = staticCompositionLocalOf { UiDesign.ORIGINAL }

val DarkSurface: Color
    @Composable get() = LocalUiDesign.current.panelColor
