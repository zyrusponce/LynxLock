package com.lynxlock.app.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictnessModeTest {

    @Test
    fun usesTheThreeNamedModesWithDescriptions() {
        assertEquals("Normal Mode", StrictnessMode.NORMAL.title)
        assertEquals("Time Out Mode", StrictnessMode.TIMEOUT.title)
        assertEquals("Deep Focus Mode", StrictnessMode.DEEP_FOCUS.title)
        StrictnessMode.entries.forEach { mode ->
            assertTrue(mode.description.isNotBlank())
        }
    }

    @Test
    fun formatsLockDurations() {
        assertEquals(listOf(15, 30, 60, 480), LOCK_DURATION_OPTIONS)
        assertEquals("15m", formatLockDuration(15))
        assertEquals("30m", formatLockDuration(30))
        assertEquals("1h", formatLockDuration(60))
        assertEquals("Overnight", formatLockDuration(480))
    }
}
