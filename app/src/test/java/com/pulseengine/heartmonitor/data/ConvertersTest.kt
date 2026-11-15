package com.pulseengine.heartmonitor.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    @Test
    fun apneaTableSplitTimesRoundTripThroughDatabaseConverter() {
        val converters = Converters()
        val splits = listOf(65L, 205L, 335L, 455L, 565L, 665L)

        assertEquals(splits, converters.toLongSecondsList(converters.fromLongSecondsList(splits)))
    }

    @Test
    fun malformedAndNegativeApneaSplitTimesAreIgnored() {
        assertEquals(listOf(65L, 205L), Converters().toLongSecondsList("65,bad,-10,205"))
    }
}
