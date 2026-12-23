// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.alarm

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The hand of a dial. Lengths are in dp of the design, places are measured from the center.
 *
 * @property position where it points, in twelfths of a turn from the top.
 */
data class DialHand(val position: Float, val start: Float, val end: Float) {
    /** Whether a finger there is on the hand. Elsewhere, moving the finger scrolls the page. */
    fun isUnder(finger: Offset): Boolean {
        val direction = dialDirection(position)
        val along = finger.x * direction.x + finger.y * direction.y
        // Too close to the center, the smallest move would turn the hand a lot.
        val closest = direction * along.coerceIn(maxOf(start, MIN_GRAB), end)
        return (finger - closest).getDistance() <= GRAB_WIDTH
    }

    private companion object {
        const val MIN_GRAB = 40f
        const val GRAB_WIDTH = 32f
    }
}

/**
 * Says which circle of numbers a moving finger is on. The hand can be held by its middle: it only
 * changes circle when the finger goes from one side of the limit to the other.
 */
class DialRing(private val limit: Float, var isOuter: Boolean, grabbedAt: Float) {
    // The tip is on its own circle, wherever the finger touches it.
    private var isFingerOut = isOuter && grabbedAt > limit - TIP_RADIUS

    fun moveTo(distance: Float) {
        val isOut = if (isFingerOut) distance > limit - MARGIN else distance > limit + MARGIN
        if (isOut != isFingerOut) isOuter = isOut
        isFingerOut = isOut
    }

    private companion object {
        const val TIP_RADIUS = 10f

        // Avoids going back and forth when the finger follows the limit.
        const val MARGIN = 8f
    }
}

/** The direction of a [position], in twelfths of a turn from the top. */
fun dialDirection(position: Float): Offset {
    val angle = position * PI / 6
    return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
}

/** The opposite of [dialDirection]: from 0 to 12. */
fun dialPosition(place: Offset): Float {
    val position = atan2(place.x, -place.y) * 6 / PI.toFloat()
    return if (position < 0) position + 12 else position
}

/**
 * Follows a finger that takes the hand and turns it. [onGrab] tells whether the finger is on the
 * hand, [onRelease] is not called when the gesture is interrupted.
 */
suspend fun PointerInputScope.detectHandDrag(
    dialSize: Float,
    onGrab: (Offset) -> Boolean,
    onTurn: (Offset) -> Unit,
    onRelease: () -> Unit
) {
    fun fromCenter(place: Offset) = (place - Offset(size.width / 2f, size.height / 2f)) * (dialSize / size.width)

    awaitEachGesture {
        // The numbers, above, also get the finger: they are picked if it does not move.
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!onGrab(fromCenter(down.position))) return@awaitEachGesture
        val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        onTurn(fromCenter(start.position))
        val isReleased = drag(start.id) {
            onTurn(fromCenter(it.position))
            it.consume()
        }
        if (isReleased) onRelease()
    }
}
