package com.pulseengine.heartmonitor.ui

import com.pulseengine.heartmonitor.data.ExerciseType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseSpeechTest {
    @Test
    fun timestampRulesSwitchAtStartAndUseNewIntervalFromThatPoint() {
        val rules = listOf(
            TimeStampRule(startAfterSeconds = 0L, intervalSeconds = 10L),
            TimeStampRule(startAfterSeconds = 22L, intervalSeconds = 3L)
        )

        assertTrue(isTimeStampDue(10L, rules))
        assertTrue(isTimeStampDue(20L, rules))
        assertFalse(isTimeStampDue(21L, rules))
        assertTrue(isTimeStampDue(22L, rules))
        assertFalse(isTimeStampDue(23L, rules))
        assertTrue(isTimeStampDue(25L, rules))
        assertTrue(isTimeStampDue(28L, rules))
        assertFalse(isTimeStampDue(30L, rules))
    }

    @Test
    fun staTimestampClockStartsWhenBreathHoldButtonIsPressed() {
        val rules = listOf(
            TimeStampRule(startAfterSeconds = 0L, intervalSeconds = 10L),
            TimeStampRule(startAfterSeconds = 22L, intervalSeconds = 3L)
        )

        // Session time is 14 seconds, but the user pressed Start Breath Hold at second 4.
        val holdElapsedAtFirstMilestone = activeBreathHoldElapsedSeconds(
            type = ExerciseType.STA,
            state = ExerciseState.RUNNING,
            staBreathHoldActive = true,
            staBreathHoldElapsedSeconds = elapsedSecondsSince(4_000L, 14_000L),
            apneaTablePhase = ApneaTablePhase.IDLE,
            apneaTableBreathHoldElapsedSeconds = 0L
        )!!
        assertEquals(10L, holdElapsedAtFirstMilestone)
        assertTrue(isTimeStampDue(holdElapsedAtFirstMilestone, rules))
        assertFalse(isTimeStampDue(14L, rules))

        // The 22-second rule is also measured from the button press, not session start.
        val holdElapsedAtSecondRule = activeBreathHoldElapsedSeconds(
            type = ExerciseType.STA,
            state = ExerciseState.RUNNING,
            staBreathHoldActive = true,
            staBreathHoldElapsedSeconds = elapsedSecondsSince(4_000L, 26_000L),
            apneaTablePhase = ApneaTablePhase.IDLE,
            apneaTableBreathHoldElapsedSeconds = 0L
        )!!
        assertEquals(22L, holdElapsedAtSecondRule)
        assertTrue(isTimeStampDue(holdElapsedAtSecondRule, rules))
        assertFalse(isTimeStampDue(26L, rules))
    }

    @Test
    fun timestampRulesIgnoreInvalidAndPreferLastRuleAtDuplicateStart() {
        val rules = listOf(
            TimeStampRule(startAfterSeconds = -1L, intervalSeconds = 1L),
            TimeStampRule(startAfterSeconds = 5L, intervalSeconds = 2L),
            TimeStampRule(startAfterSeconds = 5L, intervalSeconds = 3L),
            TimeStampRule(startAfterSeconds = 8L, intervalSeconds = 0L)
        )

        assertFalse(isTimeStampDue(7L, rules))
        assertTrue(isTimeStampDue(8L, rules))
        assertFalse(isTimeStampDue(9L, rules))
    }

    @Test
    fun durationSpeechFormatsMinutesAndSecondsWithCorrectSingularForms() {
        assertEquals("1 second", spokenDuration(1L))
        assertEquals("10 seconds", spokenDuration(10L))
        assertEquals("1 minute", spokenDuration(60L))
        assertEquals("2 minutes", spokenDuration(120L))
        assertEquals("1 minute 1 second", spokenDuration(61L))
        assertEquals("2 minutes 23 seconds", spokenDuration(143L))
    }

    @Test
    fun breathUpUsesItsOwnMilestonesAndDoesNotAnnounceArbitraryRemainingSeconds() {
        assertEquals("2 minutes", breathUpCountdownAnnouncement(120L, 120L))
        assertEquals("1 minute", breathUpCountdownAnnouncement(120L, 60L))
        assertEquals("30 seconds", breathUpCountdownAnnouncement(120L, 30L))
        assertEquals("20 seconds", breathUpCountdownAnnouncement(120L, 20L))
        assertEquals("10 seconds", breathUpCountdownAnnouncement(120L, 10L))
        assertEquals(listOf("5", "4", "3", "2", "1"), (5L downTo 1L).map {
            breathUpCountdownAnnouncement(120L, it)
        })
        assertNull(breathUpCountdownAnnouncement(120L, 8L))
        assertNull(breathUpCountdownAnnouncement(120L, 121L))
    }

    @Test
    fun breathUpAnnouncesFullStartDurationAndMinuteBoundaries() {
        assertEquals("2 minutes 10 seconds", breathUpCountdownAnnouncement(130L, 130L))
        assertEquals("2 minutes", breathUpCountdownAnnouncement(130L, 120L))
        assertEquals("1 minute", breathUpCountdownAnnouncement(130L, 60L))
    }

    @Test
    fun breathUpPrefixesCanBeCustomizedWithoutChangingStartingDurationOrFinalCount() {
        val prefixes = parseCountdownPrefixSeconds("45, 15, 5, 0, invalid, 45")
        assertEquals(listOf(45L, 15L), prefixes)
        assertEquals("2 minutes", breathUpCountdownAnnouncement(120L, 120L, prefixes))
        assertEquals("45 seconds", breathUpCountdownAnnouncement(120L, 45L, prefixes))
        assertNull(breathUpCountdownAnnouncement(120L, 30L, prefixes))
        assertEquals("5", breathUpCountdownAnnouncement(120L, 5L, prefixes))
    }

    @Test
    fun recoveryAnnouncesItsStartThenPrefixesAndFinalCountdown() {
        val startingRecoverySeconds = 75L
        val prefixes = listOf(60L, 30L, 20L, 10L)

        assertEquals("Breathe. 1 minute 15 seconds", recoveryCountdownAnnouncement(startingRecoverySeconds, 0L, prefixes))
        assertEquals("1 minute", recoveryCountdownAnnouncement(startingRecoverySeconds, 15L, prefixes))
        assertEquals("30 seconds", recoveryCountdownAnnouncement(startingRecoverySeconds, 45L, prefixes))
        assertEquals("20 seconds", recoveryCountdownAnnouncement(startingRecoverySeconds, 55L, prefixes))
        assertEquals("10 seconds", recoveryCountdownAnnouncement(startingRecoverySeconds, 65L, prefixes))
        assertEquals(listOf("5", "4", "3", "2", "1"), (70L..74L).map {
            recoveryCountdownAnnouncement(startingRecoverySeconds, it, prefixes)
        })
        assertNull(recoveryCountdownAnnouncement(startingRecoverySeconds, 66L, prefixes))
        assertNull(recoveryCountdownAnnouncement(startingRecoverySeconds, startingRecoverySeconds, prefixes))
        assertNull(recoveryCountdownAnnouncement(startingRecoverySeconds, startingRecoverySeconds + 1L, prefixes))
    }

    @Test
    fun recoveryDurationTracksO2SettingAndCo2RoundProfile() {
        assertEquals(75L, apneaTableRecoveryDurationSeconds(ExerciseType.O2, 2, 75L, Co2Difficulty.NORMAL))
        assertEquals(5L, apneaTableRecoveryDurationSeconds(ExerciseType.O2, 2, 1L, Co2Difficulty.NORMAL))
        assertEquals(300L, apneaTableRecoveryDurationSeconds(ExerciseType.O2, 2, 900L, Co2Difficulty.NORMAL))
        assertEquals(80L, apneaTableRecoveryDurationSeconds(ExerciseType.CO2, 1, 100L, Co2Difficulty.NORMAL))
        assertEquals(70L, apneaTableRecoveryDurationSeconds(ExerciseType.CO2, 2, 100L, Co2Difficulty.NORMAL))
        assertNull(apneaTableRecoveryDurationSeconds(ExerciseType.CO2, 7, 100L, Co2Difficulty.NORMAL))
        assertNull(apneaTableRecoveryDurationSeconds(ExerciseType.O2, 0, 100L, Co2Difficulty.NORMAL))
    }

    @Test
    fun apneaTableDoesNotInjectSeparateStartCountdown() {
        assertFalse(shouldApneaTableUseStartCountdown(round = 1, breathUpFinished = false))
        assertFalse(shouldApneaTableUseStartCountdown(round = 1, breathUpFinished = true))
        assertFalse(shouldApneaTableUseStartCountdown(round = 2, breathUpFinished = false))
        assertFalse(shouldApneaTableUseStartCountdown(round = 7, breathUpFinished = false))
    }

    @Test
    fun timestampEligibilityStopsAfterStaHoldAndDuringTableRecovery() {
        assertEquals(
            65L,
            activeBreathHoldElapsedSeconds(
                type = ExerciseType.STA,
                state = ExerciseState.RUNNING,
                staBreathHoldActive = true,
                staBreathHoldElapsedSeconds = 65L,
                apneaTablePhase = ApneaTablePhase.IDLE,
                apneaTableBreathHoldElapsedSeconds = 0L
            )
        )
        assertNull(
            activeBreathHoldElapsedSeconds(
                type = ExerciseType.STA,
                state = ExerciseState.RUNNING,
                staBreathHoldActive = false,
                staBreathHoldElapsedSeconds = 65L,
                apneaTablePhase = ApneaTablePhase.RECOVERY,
                apneaTableBreathHoldElapsedSeconds = 0L
            )
        )
        assertNull(
            activeBreathHoldElapsedSeconds(
                type = ExerciseType.CO2,
                state = ExerciseState.RUNNING,
                staBreathHoldActive = false,
                staBreathHoldElapsedSeconds = 0L,
                apneaTablePhase = ApneaTablePhase.RECOVERY,
                apneaTableBreathHoldElapsedSeconds = 65L
            )
        )
        assertEquals(
            65L,
            activeBreathHoldElapsedSeconds(
                type = ExerciseType.O2,
                state = ExerciseState.RUNNING,
                staBreathHoldActive = false,
                staBreathHoldElapsedSeconds = 0L,
                apneaTablePhase = ApneaTablePhase.BREATH_HOLD,
                apneaTableBreathHoldElapsedSeconds = 65L
            )
        )
    }
}
