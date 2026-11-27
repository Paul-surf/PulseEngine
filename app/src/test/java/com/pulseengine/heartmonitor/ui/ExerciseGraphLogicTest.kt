package com.pulseengine.heartmonitor.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseGraphLogicTest {
    @Test
    fun axisOmitsZeroSecondsAtExactMinutes() {
        assertEquals("3m", formatGraphElapsedTime(180L))
        assertEquals("1m", formatGraphElapsedTime(60L, isEndTick = true))
    }

    @Test
    fun axisShowsSpecificSecondsAtEndAndWhenZoomed() {
        assertEquals("3m", formatGraphElapsedTime(183L))
        assertEquals("3m 03s", formatGraphElapsedTime(183L, isEndTick = true))
        assertEquals("3m 03s", formatGraphElapsedTime(183L, showExactSeconds = true))
    }

    @Test
    fun shortAxisUsesSeconds() {
        assertEquals("0s", formatGraphElapsedTime(0L))
        assertEquals("30s", formatGraphElapsedTime(30L))
    }

    @Test
    fun tableSplitLinesUseHoldEndTimesAndExcludeTheFinalEndpoint() {
        val fractions = apneaTableSplitLineFractions(
            durationSeconds = 180L,
            splitSeconds = listOf(60L, 120L, 180L, 0L, -5L, 60L)
        )

        assertEquals(2, fractions.size)
        assertEquals(1f / 3f, fractions[0], 0.0001f)
        assertEquals(2f / 3f, fractions[1], 0.0001f)
    }

    @Test
    fun splitIsRecordedAtEachHoldEndButNotAfterTheLastHold() {
        assertEquals(65L, apneaTableSplitSecondsAtHoldEnd(round = 1, elapsedSeconds = 65L))
        assertEquals(390L, apneaTableSplitSecondsAtHoldEnd(round = 6, elapsedSeconds = 390L))
        assertNull(apneaTableSplitSecondsAtHoldEnd(round = 7, elapsedSeconds = 450L))
        assertNull(apneaTableSplitSecondsAtHoldEnd(round = 1, elapsedSeconds = 0L))
    }

    @Test
    fun zoomAddsYAxisTicksAndLabelsStayReadableForFractionalSteps() {
        val normalStep = graphYAxisStepSize(range = 50f, isDetailed = true, isSpo2 = true)
        val zoomedStep = graphYAxisStepSize(range = 50f, isDetailed = true, isSpo2 = true, zoomLevel = 2f)
        val closerStep = graphYAxisStepSize(range = 50f, isDetailed = true, isSpo2 = true, zoomLevel = 4f)

        assertEquals(10f, normalStep)
        assertEquals(5f, zoomedStep)
        assertEquals(2f, closerStep)
        assertEquals("82", formatGraphYAxisValue(82f))
        assertEquals("82.5", formatGraphYAxisValue(82.5f))
    }

    @Test
    fun o2TableProducesOneVisibleSplitPerCompletedHoldRound() {
        val splits = (1L..6L).map { it * 65L }
        val fractions = apneaTableSplitLineFractions(durationSeconds = 455L, splitSeconds = splits)

        assertEquals(6, fractions.size)
        assertEquals(65f / 455f, fractions.first(), 0.0001f)
        assertEquals(390f / 455f, fractions.last(), 0.0001f)
        assertTrue(fractions.all { it < 1f })
    }

    @Test
    fun exerciseSettingsDefaultToSimplifiedHistoryGraphDisplay() {
        val defaultSettings = ExerciseSettings()
        assertEquals(HistoryGraphDisplayMode.SIMPLIFIED, defaultSettings.historyGraphDisplayMode)

        val updatedSettings = defaultSettings.copy(historyGraphDisplayMode = HistoryGraphDisplayMode.COMPLEX)
        assertEquals(HistoryGraphDisplayMode.COMPLEX, updatedSettings.historyGraphDisplayMode)
    }
}
