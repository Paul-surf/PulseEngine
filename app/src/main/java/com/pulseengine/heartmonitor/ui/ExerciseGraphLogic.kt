package com.pulseengine.heartmonitor.ui

import java.util.Locale

internal fun formatGraphElapsedTime(
    totalSeconds: Long,
    isEndTick: Boolean = false,
    showExactSeconds: Boolean = false
): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    val minutes = safeSeconds / 60L
    val seconds = safeSeconds % 60L
    return when {
        minutes == 0L -> "${seconds}s"
        seconds == 0L -> "${minutes}m"
        isEndTick || showExactSeconds -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
        else -> "${minutes}m"
    }
}

internal fun apneaTableSplitSecondsAtHoldEnd(
    round: Int,
    elapsedSeconds: Long,
    totalRounds: Int = 7
): Long? = elapsedSeconds.takeIf { round in 1 until totalRounds && it > 0L }

internal fun apneaTableSplitLineFractions(durationSeconds: Long, splitSeconds: List<Long>): List<Float> {
    if (durationSeconds <= 0L) return emptyList()
    return splitSeconds
        .filter { it in 1 until durationSeconds }
        .distinct()
        .sorted()
        .map { it.toFloat() / durationSeconds.toFloat() }
}

internal fun graphYAxisStepSize(
    range: Float,
    isDetailed: Boolean,
    isSpo2: Boolean,
    zoomLevel: Float = 1f
): Float {
    val safeRange = range.coerceAtLeast(5f)
    val baseStep = if (isDetailed) {
        val ideal = safeRange / 5f
        when {
            ideal <= 2f -> 2f
            ideal <= 5f -> 5f
            ideal <= 10f -> 10f
            else -> 20f
        }
    } else if (isSpo2) {
        5f
    } else {
        val ideal = safeRange / 4f
        when {
            ideal <= 7.5f -> 5f
            ideal <= 15f -> 10f
            ideal <= 30f -> 20f
            else -> 40f
        }
    }

    val effectiveZoom = if (isDetailed) zoomLevel.coerceIn(1f, 4f) else 1f
    val targetStep = baseStep / effectiveZoom
    return listOf(0.5f, 1f, 2f, 5f, 10f, 20f, 40f)
        .lastOrNull { it <= targetStep }
        ?: 0.5f
}

internal fun formatGraphYAxisValue(value: Float): String {
    val rounded = value.toInt()
    return if (kotlin.math.abs(value - rounded) < 0.001f) rounded.toString() else String.format(Locale.US, "%.1f", value)
}
