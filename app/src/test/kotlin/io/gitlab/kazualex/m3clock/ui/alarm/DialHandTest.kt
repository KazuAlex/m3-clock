// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialHandTest {
    @Test
    fun position_isTheOppositeOfDirection() {
        for (position in listOf(0f, 1f, 3f, 5.8f, 6f, 9f, 11.8f)) {
            assertEquals(position, dialPosition(dialDirection(position) * 50f), 0.001f)
        }
    }

    @Test
    fun hand_isTakenByItsTipOrItsLine() {
        val hand = DialHand(position = 3f, start = 0f, end = 126f)
        assertTrue(hand.isUnder(Offset(126f, 0f)))
        assertTrue(hand.isUnder(Offset(145f, 10f)))
        assertTrue(hand.isUnder(Offset(60f, -20f)))
        assertFalse("center", hand.isUnder(Offset(0f, 0f)))
        assertFalse("other side", hand.isUnder(Offset(-60f, 0f)))
        assertFalse("beside", hand.isUnder(Offset(100f, 50f)))
    }

    @Test
    fun ring_changesWhenTheFingerCrossesTheLimit() {
        val ring = DialRing(limit = 104f, isOuter = true, grabbedAt = 126f)
        ring.moveTo(100f)
        assertTrue("still too close to the limit", ring.isOuter)
        ring.moveTo(82f)
        assertFalse(ring.isOuter)
        ring.moveTo(108f)
        assertFalse("still too close to the limit", ring.isOuter)
        ring.moveTo(126f)
        assertTrue(ring.isOuter)
    }

    @Test
    fun ring_staysWhenTheHandIsHeldByItsMiddle() {
        val ring = DialRing(limit = 104f, isOuter = true, grabbedAt = 60f)
        ring.moveTo(70f)
        assertTrue(ring.isOuter)
        ring.moveTo(126f)
        assertTrue(ring.isOuter)
        ring.moveTo(82f)
        assertFalse(ring.isOuter)
    }
}
