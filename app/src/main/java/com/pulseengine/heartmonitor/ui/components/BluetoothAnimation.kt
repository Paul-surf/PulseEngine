package com.pulseengine.heartmonitor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.pulseengine.heartmonitor.bluetooth.model.BleConnectionState
import com.pulseengine.heartmonitor.ui.theme.DarkSurface
import com.pulseengine.heartmonitor.ui.theme.LightGray

enum class ConnectionAnimStage { IDLE, EXPANDING, EXPLOSION, FINAL }

@Composable
fun BluetoothAnimation(
    connectionState: BleConnectionState,
    isScanning: Boolean,
    animationShown: Boolean,
    onAnimationComplete: () -> Unit,
    onExplosion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val blueColor = Color(0xFF00BFFF)
    val greyColor = LightGray
    val brightGrey = Color.White // Brightest state before explosion
    
    var stage by remember { mutableStateOf(ConnectionAnimStage.IDLE) }
    
    // Pulse animation for scanning
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isScanning && connectionState != BleConnectionState.CONNECTED) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LaunchedEffect(connectionState, animationShown) {
        if (connectionState == BleConnectionState.CONNECTED) {
            if (!animationShown && stage == ConnectionAnimStage.IDLE) {
                // Play redesign sequence
                stage = ConnectionAnimStage.EXPANDING
                kotlinx.coroutines.delay(1200) // Slow expansion
                stage = ConnectionAnimStage.EXPLOSION
                onExplosion()
                kotlinx.coroutines.delay(400) // Burst moment
                stage = ConnectionAnimStage.FINAL
                onAnimationComplete()
            } else if (animationShown) {
                stage = ConnectionAnimStage.FINAL
            }
        } else {
            stage = ConnectionAnimStage.IDLE
        }
    }

    // Icon Scale: Expands slowly, then snaps back/settles
    val iconScale by animateFloatAsState(
        targetValue = when (stage) {
            ConnectionAnimStage.IDLE -> 1f
            ConnectionAnimStage.EXPANDING -> 2.2f
            ConnectionAnimStage.EXPLOSION -> 0.8f
            ConnectionAnimStage.FINAL -> 1.2f
        },
        animationSpec = when (stage) {
            ConnectionAnimStage.EXPANDING -> tween(1200, easing = LinearOutSlowInEasing)
            ConnectionAnimStage.EXPLOSION -> spring(stiffness = Spring.StiffnessMedium)
            else -> spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        },
        label = "iconScale"
    )

    // Icon Color: Grey -> White -> Blue
    val iconColor by animateColorAsState(
        targetValue = when (stage) {
            ConnectionAnimStage.IDLE -> greyColor
            ConnectionAnimStage.EXPANDING -> brightGrey
            ConnectionAnimStage.EXPLOSION -> blueColor
            ConnectionAnimStage.FINAL -> blueColor
        },
        animationSpec = tween(if (stage == ConnectionAnimStage.EXPANDING) 1200 else 300),
        label = "iconColor"
    )

    // Energy Wave Progress
    val waveProgress = remember { Animatable(0f) }
    LaunchedEffect(stage) {
        if (stage == ConnectionAnimStage.EXPLOSION) {
            waveProgress.snapTo(0f)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1600, easing = LinearOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .size(200.dp)
            .drawBehind {
                // Only draw wave during EXPLOSION stage and ensure it clears at 1.0 progress
                if (stage == ConnectionAnimStage.EXPLOSION && waveProgress.value > 0f && waveProgress.value < 0.99f) {
                    val maxRadius = 1200.dp.toPx()
                    val radius = maxRadius * waveProgress.value
                    val progress = waveProgress.value
                    val alpha = (1f - progress) * (1f - progress) 
                    
                    // Outer Glow (Blue Mist) - Removed the sharp outline ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(blueColor.copy(alpha = alpha * 0.4f), Color.Transparent),
                            center = center,
                            radius = radius + 60.dp.toPx()
                        ),
                        radius = radius + 60.dp.toPx()
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Bluetooth Icon
        Icon(
            imageVector = Icons.Filled.Bluetooth,
            contentDescription = "Bluetooth",
            tint = if (connectionState == BleConnectionState.CONNECTED || isScanning) iconColor else DarkSurface,
            modifier = Modifier
                .size(80.dp)
                .drawBehind {
                    if (stage == ConnectionAnimStage.FINAL) {
                        // Permanent neon glow behind the icon
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(blueColor.copy(alpha = 0.3f), Color.Transparent),
                                center = center,
                                radius = 50.dp.toPx()
                            ),
                            radius = 50.dp.toPx()
                        )
                    }
                }
                .graphicsLayer {
                    val baseScale = if (isScanning && connectionState != BleConnectionState.CONNECTED) pulseScale else 1f
                    scaleX = iconScale * baseScale
                    scaleY = iconScale * baseScale
                }
        )
    }
}
