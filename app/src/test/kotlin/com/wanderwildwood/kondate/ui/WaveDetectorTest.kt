package com.wanderwildwood.kondate.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveDetectorTest {
    private fun waves(vararg readings: Pair<Boolean, Long>) = WaveDetector().let { d -> readings.count { d.reading(it.first, it.second) } }

    @Test fun aHandPassingIsOneWave() = assertEquals(1, waves(false to 0L, true to 1_000L, false to 1_200L))
    @Test fun aHandThatStaysIsNone() = assertEquals(0, waves(false to 0L, true to 1_000L, false to 2_500L))
    @Test fun aFlickerIsNone() = assertEquals(0, waves(false to 0L, true to 1_000L, false to 1_010L))
    @Test fun aPhoneCoveredFromTheStartIsNone() = assertEquals(0, waves(true to 0L, false to 200L))
    @Test fun theHandComingBackIsNotASecond() = assertEquals(1, waves(false to 0L, true to 1_000L, false to 1_200L, true to 1_500L, false to 1_700L))
    @Test fun aSecondWaveLaterCounts() = assertEquals(2, waves(false to 0L, true to 1_000L, false to 1_200L, true to 2_600L, false to 2_800L))

    @Test fun aRepeatedReadingChangesNothing() {
        val d = WaveDetector()
        d.reading(false, 0); d.reading(true, 1_000)
        assertFalse(d.reading(true, 1_100))
        assertTrue(d.reading(false, 1_200))
    }
}
