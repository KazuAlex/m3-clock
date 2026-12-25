// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** The current time, updated each time a [period] starts. */
@Composable
fun currentMillis(period: Long = 1_000): Long {
    val ticks = remember(period) {
        flow {
            while (true) {
                val now = System.currentTimeMillis()
                emit(now)
                delay(period - now % period)
            }
        }
    }
    val now by ticks.collectAsStateWithLifecycle(System.currentTimeMillis())
    return now
}

/** The current time, updated at each frame while [isRunning]. Read it while drawing to avoid recompositions. */
@Composable
fun frameMillis(isRunning: Boolean): State<Long> {
    // Not produceState(), which would still give the time of the last pause for one frame.
    val now = remember(isRunning) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(now) {
        while (isRunning) withInfiniteAnimationFrameMillis { now.longValue = System.currentTimeMillis() }
    }
    return now
}

/** False when animations are turned off in the phone's settings. */
fun areAnimationsOn() = ValueAnimator.areAnimatorsEnabled()
