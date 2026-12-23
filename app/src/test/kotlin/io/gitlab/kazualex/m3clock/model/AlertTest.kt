// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertTest {
    @Test
    fun gradualVolume_risesThenStays() {
        val alert = Alert(volume = 100, riseSeconds = 60)
        assertEquals(0.03f, alert.gainAt(0), 0.001f)
        assertEquals(0.515f, alert.gainAt(30_000), 0.001f)
        assertEquals(1f, alert.gainAt(60_000), 0.001f)
        assertEquals(1f, alert.gainAt(600_000), 0.001f)
        assertEquals("the clock went back", 0.03f, alert.gainAt(-5_000), 0.001f)
    }

    @Test
    fun volume_isFullRightAwayWhenItIsNotGradual() {
        assertEquals(1f, Alert(volume = 100, isGradual = false).gainAt(0), 0.001f)
        val half = Alert(volume = 50, isGradual = false).gainAt(0)
        assertTrue("$half", half in 0.3f..0.35f)
    }

    @Test
    fun alarm_isMuteWithoutSoundAndVibration() {
        assertFalse(Alert(sound = null).isMute)
        assertFalse(Alert(vibrates = false).isMute)
        assertTrue(Alert(sound = null, vibrates = false).isMute)
    }
}
