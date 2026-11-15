package com.pulseengine.heartmonitor.ui

import com.pulseengine.heartmonitor.data.ExerciseType

internal val DEFAULT_COUNTDOWN_PREFIX_SECONDS = listOf(120L, 60L, 30L, 20L, 10L)

internal fun isTimeStampDue(elapsedSeconds: Long, rules: List<TimeStampRule>): Boolean {
    if (elapsedSeconds <= 0L) return false

    var activeRule: TimeStampRule? = null
    for (rule in rules) {
        if (rule.startAfterSeconds >= 0L &&
            rule.intervalSeconds > 0L &&
            rule.startAfterSeconds <= elapsedSeconds &&
            (activeRule == null || rule.startAfterSeconds >= activeRule.startAfterSeconds)
        ) {
            // If rules share a start time, the last configured rule takes precedence.
            activeRule = rule
        }
    }

    val rule = activeRule ?: return false
    return (elapsedSeconds - rule.startAfterSeconds) % rule.intervalSeconds == 0L
}

internal fun spokenDuration(totalSeconds: Long): String {
    val durationSeconds = totalSeconds.coerceAtLeast(0L)
    val minutes = durationSeconds / 60L
    val seconds = durationSeconds % 60L
    return when {
        minutes == 0L -> "$seconds ${if (seconds == 1L) "second" else "seconds"}"
        seconds == 0L -> "$minutes ${if (minutes == 1L) "minute" else "minutes"}"
        else -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} " +
            "$seconds ${if (seconds == 1L) "second" else "seconds"}"
    }
}

internal fun elapsedSecondsSince(startElapsedRealtimeMillis: Long, nowElapsedRealtimeMillis: Long): Long =
    (nowElapsedRealtimeMillis - startElapsedRealtimeMillis).coerceAtLeast(0L) / 1_000L

internal fun normalizeCountdownPrefixSeconds(seconds: List<Long>): List<Long> = seconds
    .filter { it in 6L..3_600L }
    .distinct()
    .sortedDescending()

internal fun parseCountdownPrefixSeconds(value: String): List<Long> = normalizeCountdownPrefixSeconds(
    value.split(',').mapNotNull { it.trim().toLongOrNull() }
)

internal fun breathUpCountdownAnnouncement(
    startSeconds: Long,
    remainingSeconds: Long,
    prefixSeconds: List<Long> = DEFAULT_COUNTDOWN_PREFIX_SECONDS
): String? {
    if (startSeconds <= 0L || remainingSeconds < 0L || remainingSeconds > startSeconds) return null

    val elapsedSeconds = startSeconds - remainingSeconds
    return when {
        elapsedSeconds == 0L -> spokenDuration(startSeconds)
        remainingSeconds in 1L..5L -> remainingSeconds.toString()
        remainingSeconds in normalizeCountdownPrefixSeconds(prefixSeconds) -> spokenDuration(remainingSeconds)
        else -> null
    }
}

internal fun recoveryCountdownAnnouncement(
    startSeconds: Long,
    elapsedSeconds: Long,
    prefixSeconds: List<Long> = DEFAULT_COUNTDOWN_PREFIX_SECONDS
): String? {
    if (startSeconds <= 0L || elapsedSeconds < 0L || elapsedSeconds > startSeconds) return null

    val remainingSeconds = startSeconds - elapsedSeconds
    return when {
        elapsedSeconds == 0L -> "Breathe. ${spokenDuration(startSeconds)}"
        remainingSeconds in 1L..5L -> remainingSeconds.toString()
        remainingSeconds in normalizeCountdownPrefixSeconds(prefixSeconds) -> spokenDuration(remainingSeconds)
        else -> null
    }
}

@Suppress("UNUSED_PARAMETER")
internal fun shouldApneaTableUseStartCountdown(round: Int, breathUpFinished: Boolean): Boolean = false

internal fun apneaTableRecoveryDurationSeconds(
    type: ExerciseType,
    round: Int,
    o2RecoverySeconds: Long,
    co2Difficulty: Co2Difficulty
): Long? {
    if (round !in 1..6) return null
    return when (type) {
        ExerciseType.O2 -> o2RecoverySeconds.coerceIn(5L, 300L)
        ExerciseType.CO2 -> (co2Difficulty.startingRecoverySeconds - (round - 1L) * 10L).coerceAtLeast(1L)
        else -> null
    }
}

internal fun activeBreathHoldElapsedSeconds(
    type: ExerciseType,
    state: ExerciseState,
    staBreathHoldActive: Boolean,
    staBreathHoldElapsedSeconds: Long,
    apneaTablePhase: ApneaTablePhase,
    apneaTableBreathHoldElapsedSeconds: Long
): Long? {
    if (state != ExerciseState.RUNNING) return null

    return when (type) {
        ExerciseType.STA -> staBreathHoldElapsedSeconds.takeIf { staBreathHoldActive }
        ExerciseType.CO2, ExerciseType.O2 -> apneaTableBreathHoldElapsedSeconds.takeIf {
            apneaTablePhase == ApneaTablePhase.BREATH_HOLD
        }
        else -> null
    }
}

