package com.pulseengine.heartmonitor.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

fun Modifier.silverGlow(): Modifier = composed {
    val design = LocalUiDesign.current
    val showSilverOutline = design == UiDesign.BLACK_AND_SILVER
    drawBehind {
        val cornerRadius = 12.dp.toPx()
        val glowWidth = 12.dp.toPx()
        val glowColor = Color.White.copy(alpha = 0.15f)

        drawIntoCanvas { canvas ->
            canvas.save()
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(cornerRadius)
                    )
                )
            }
            clipPath(path) {
                val shadowPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        glowWidth,
                        0f, 0f,
                        glowColor.toArgb()
                    )
                }

                val outerPath = android.graphics.Path().apply {
                    addRect(-glowWidth * 2, -glowWidth * 2, size.width + glowWidth * 2, size.height + glowWidth * 2, android.graphics.Path.Direction.CW)
                    addRoundRect(
                        0f, 0f, size.width, size.height,
                        cornerRadius, cornerRadius,
                        android.graphics.Path.Direction.CCW
                    )
                }
                canvas.nativeCanvas.drawPath(outerPath, shadowPaint)
            }
            canvas.restore()
        }
        if (showSilverOutline) {
            drawRoundRect(
                color = design.outlineColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(cornerRadius),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

fun Modifier.goldGlow(): Modifier = this.drawBehind {
    val cornerRadius = 12.dp.toPx()
    val glowWidth = 15.dp.toPx()
    val glowColor = GoldAccent.copy(alpha = 0.3f)

    drawIntoCanvas { canvas ->
        canvas.save()
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(cornerRadius)
                )
            )
        }
        clipPath(path) {
            val shadowPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(
                    glowWidth,
                    0f, 0f,
                    glowColor.toArgb()
                )
            }
            
            val outerPath = android.graphics.Path().apply {
                addRect(-glowWidth * 2, -glowWidth * 2, size.width + glowWidth * 2, size.height + glowWidth * 2, android.graphics.Path.Direction.CW)
                addRoundRect(
                    0f, 0f, size.width, size.height,
                    cornerRadius, cornerRadius,
                    android.graphics.Path.Direction.CCW
                )
            }
            canvas.nativeCanvas.drawPath(outerPath, shadowPaint)
        }
        canvas.restore()
    }
}
