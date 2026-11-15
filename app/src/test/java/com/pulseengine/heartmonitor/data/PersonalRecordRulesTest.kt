package com.pulseengine.heartmonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalRecordRulesTest {
    @Test
    fun staRecordUsesBreathHoldTimeInsteadOfWholeSessionDuration() {
        val value = PersonalRecordRules.valueFromSession(
            category = PersonalRecordCategory.STA,
            exerciseType = ExerciseType.STA,
            durationSeconds = 150,
            actualBreathHoldSeconds = 83,
            diveLengthMeters = 0,
            breathHoldSplits = emptyList()
        )

        assertEquals(83L, value)
    }

    @Test
    fun diveSessionCanBeLinkedToEachDynamicVariant() {
        listOf(PersonalRecordCategory.DNF, PersonalRecordCategory.DYN, PersonalRecordCategory.DYNB).forEach { category ->
            assertEquals(
                75L,
                PersonalRecordRules.valueFromSession(
                    category = category,
                    exerciseType = ExerciseType.DIVE,
                    durationSeconds = 40,
                    actualBreathHoldSeconds = 0,
                    diveLengthMeters = 75,
                    breathHoldSplits = emptyList()
                )
            )
        }
    }

    @Test
    fun tableRecordUsesCompletedBreathHoldCountForMatchingTableOnly() {
        val splits = listOf(60L, 60L, 45L, 30L)

        assertEquals(
            4L,
            PersonalRecordRules.valueFromSession(
                category = PersonalRecordCategory.O2,
                exerciseType = ExerciseType.O2,
                durationSeconds = 300,
                actualBreathHoldSeconds = 0,
                diveLengthMeters = 0,
                breathHoldSplits = splits
            )
        )
        assertNull(
            PersonalRecordRules.valueFromSession(
                category = PersonalRecordCategory.O2,
                exerciseType = ExerciseType.CO2,
                durationSeconds = 300,
                actualBreathHoldSeconds = 0,
                diveLengthMeters = 0,
                breathHoldSplits = splits
            )
        )
    }

    @Test
    fun sessionCannotBeUsedWhenItsMetricIsMissing() {
        assertNull(
            PersonalRecordRules.valueFromSession(
                category = PersonalRecordCategory.DYN,
                exerciseType = ExerciseType.DIVE,
                durationSeconds = 30,
                actualBreathHoldSeconds = 0,
                diveLengthMeters = 0,
                breathHoldSplits = emptyList()
            )
        )
        assertNull(
            PersonalRecordRules.valueFromSession(
                category = PersonalRecordCategory.STA,
                exerciseType = ExerciseType.STA,
                durationSeconds = 120,
                actualBreathHoldSeconds = 0,
                diveLengthMeters = 0,
                breathHoldSplits = emptyList()
            )
        )
        assertNull(
            PersonalRecordRules.valueFromSession(
                category = PersonalRecordCategory.CO2,
                exerciseType = ExerciseType.CO2,
                durationSeconds = 30,
                actualBreathHoldSeconds = 0,
                diveLengthMeters = 0,
                breathHoldSplits = emptyList()
            )
        )
    }

    @Test
    fun timeFormattingUsesCorrectSingularAndPluralUnits() {
        assertEquals("1 minute", PersonalRecordRules.formatValue(PersonalRecordCategory.STA, 60))
        assertEquals("2 minutes 1 second", PersonalRecordRules.formatValue(PersonalRecordCategory.STA, 121))
        assertEquals("9 seconds", PersonalRecordRules.formatValue(PersonalRecordCategory.STA, 9))
        assertEquals("3 rounds", PersonalRecordRules.formatValue(PersonalRecordCategory.CO2, 3))
    }

    @Test
    fun staManualTimeAcceptsMinutesAndSeconds() {
        assertEquals(143L, PersonalRecordRules.parseStaTimeSeconds("2:23"))
        assertEquals(83L, PersonalRecordRules.parseStaTimeSeconds("83"))
        assertNull(PersonalRecordRules.parseStaTimeSeconds("1:60"))
        assertNull(PersonalRecordRules.parseStaTimeSeconds("0:00"))
    }

    @Test
    fun sensorMinimumIgnoresMissingOrInvalidSamples() {
        assertEquals(91, PersonalRecordRules.lowestSensorValue(listOf(0, 97, 91, -1, 95)))
        assertNull(PersonalRecordRules.lowestSensorValue(listOf(0, -1)))
    }

    @Test
    fun divePerformanceUsesCompleted25mSplitsAndIgnoresFinalPartialSplit() {
        val performance = PersonalRecordRules.divePerformance(
            listOf(
                DiveSplitRecord(swimDurationMillis = 30_000, wallRotationMillis = 2_000, endedAtWallTouch = true),
                DiveSplitRecord(swimDurationMillis = 20_000, wallRotationMillis = null, endedAtWallTouch = false)
            )
        )

        assertEquals(30.0, performance?.average25mSplitSeconds ?: 0.0, 0.001)
        assertEquals(25.0 / 30.0, performance?.averageSpeedMetersPerSecond ?: 0.0, 0.001)
        assertEquals(2.0, performance?.averageWallRotationSeconds ?: 0.0, 0.001)
        assertNull(PersonalRecordRules.divePerformance(emptyList()))
    }

    @Test
    fun diveDistanceEstimateAccountsForSwimPaceAndWallRotations() {
        val estimate = PersonalRecordRules.estimateDiveDistanceMeters(
            elapsedMillis = 110_000,
            splits = listOf(
                DiveSplitRecord(swimDurationMillis = 30_000, wallRotationMillis = 2_000, endedAtWallTouch = true)
            )
        )

        // First length is 30s, turns take 2s, and the final wall touch has no turn.
        assertEquals(87, estimate)
        assertNotEquals(100, estimate)
    }

    @Test
    fun diveDistanceEstimateDoesNotChargeRotationAtStartOrFinalTouch() {
        val splits = listOf(
            DiveSplitRecord(swimDurationMillis = 30_000, wallRotationMillis = 2_000, endedAtWallTouch = true)
        )

        assertEquals(25, PersonalRecordRules.estimateDiveDistanceMeters(30_000, splits))
        assertEquals(50, PersonalRecordRules.estimateDiveDistanceMeters(62_000, splits))
    }

    @Test
    fun diveDurationFormatsAsMinutesAndSeconds() {
        assertEquals("2:03", PersonalRecordRules.formatDurationSeconds(123))
        assertEquals("1:00", PersonalRecordRules.formatDurationSeconds(60))
        assertEquals("0:07", PersonalRecordRules.formatDurationSeconds(7))
    }
}
