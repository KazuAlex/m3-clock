// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith

// Android's setting that removes animations also applies to all of these.

private const val LEAVE_MILLIS = 90
private const val ENTER_MILLIS = 210

/** Between two screens of the same level: the first one fades out, then the second one grows a little. */
fun fadeThrough(): ContentTransform {
    val enter = fadeIn(tween(ENTER_MILLIS, LEAVE_MILLIS)) +
        scaleIn(tween(ENTER_MILLIS, LEAVE_MILLIS, FastOutSlowInEasing), initialScale = 0.92f)
    return enter togetherWith fadeOut(tween(LEAVE_MILLIS))
}
