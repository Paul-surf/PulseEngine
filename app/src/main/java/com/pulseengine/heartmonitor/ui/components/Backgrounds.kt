package com.pulseengine.heartmonitor.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pulseengine.heartmonitor.ui.theme.PureWhite
import kotlin.math.PI
import kotlin.math.cos

@Composable
fun DotGridBackground() {
    val infiniteTransition = rememberInfiniteTransition(label = "DotGridTransition")
    val waveProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "WaveProgress"
    )

    Canvas(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A1A))) {
        val w = size.width
        val h = size.height
        
        val dotRadius = 1.2.dp.toPx()
        val spacing = 24.dp.toPx()
        
        val cols = (w / spacing).toInt() + 1
        val rows = (h / spacing).toInt() + 1
        
        val maxDist = (cols + rows).toFloat()

        for (col in 0..cols) {
            for (row in 0..rows) {
                val dist = (col + row).toFloat()
                val normalizedDist = dist / maxDist
                
                val frequency = 1.5f
                val phase = (normalizedDist * frequency - waveProgress + 1f) % 1f
                
                // Using a sharper curve for "neon" feel without actual blur
                // pow(cos, 4) or similar makes the peak narrower/sharper
                val rawWaveVal = (cos(phase * 2 * PI).toFloat() + 1f) / 2f
                val waveVal = Math.pow(rawWaveVal.toDouble(), 6.0).toFloat()
                
                // Darker base dots, brighter neon white peak
                val baseAlpha = 0.03f
                val peakAlpha = 0.6f
                val alpha = baseAlpha + waveVal * (peakAlpha - baseAlpha)

                // Increase radius slightly as dots get brighter
                val currentRadius = dotRadius + (waveVal * dotRadius * 0.8f)
                
                drawCircle(
                    color = PureWhite.copy(alpha = alpha),
                    radius = currentRadius,
                    center = Offset(col * spacing, row * spacing)
                )
            }
        }
    }
}
