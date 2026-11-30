package com.sigmadrive.dualcam.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderPresentationClockTest {
    @Test
    fun surfaceTimestampsStayInMonotonicClockDomain() {
        val recorderStartNs = 150_579_000_000_000L
        val times = longArrayOf(
            recorderStartNs + 10_000_000L,
            recorderStartNs + 43_333_333L,
        )
        var index = 0
        val clock = RecorderPresentationClock { times[index++] }

        val first = clock.next()
        val second = clock.next()

        assertTrue(first >= recorderStartNs)
        assertEquals(33_333_333L, second - first)
    }

    @Test
    fun duplicateFrameTimesStillIncreaseAtMicrosecondPrecision() {
        val clock = RecorderPresentationClock { 150_579_010_000_000L }
        val first = clock.next()
        assertEquals(first + 1_000L, clock.next())
        clock.reset()
        assertEquals(first, clock.next())
    }
}
