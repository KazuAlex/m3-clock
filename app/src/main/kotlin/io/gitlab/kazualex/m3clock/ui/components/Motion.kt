// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset

// The transitions of the app, close to those of Material. Android's setting that removes animations removes them too.

private const val LEAVE_MILLIS = 90
private const val ENTER_MILLIS = 210

private fun <T> entering() = tween<T>(ENTER_MILLIS, LEAVE_MILLIS, FastOutSlowInEasing)

/** Between two pages of the same level: the first one fades out, then the second one grows a little. */
fun fadeThrough(): ContentTransform {
    val enter = fadeIn(entering()) + scaleIn(entering(), initialScale = 0.92f)
    return ContentTransform(enter, fadeOut(tween(LEAVE_MILLIS)), sizeTransform = SizeTransform(clip = false))
}

/** Between two things of the same shape: the second one appears over the first one, which stays until then. */
fun fadeOver(): ContentTransform = fadeIn(tween(ENTER_MILLIS)) togetherWith fadeOut(snap(delayMillis = ENTER_MILLIS))

/** To a page that a button opens, or back from it. */
fun slideThrough(isForward: Boolean): ContentTransform {
    val side = if (isForward) 1 else -1
    val moving = tween<IntOffset>(LEAVE_MILLIS + ENTER_MILLIS, easing = FastOutSlowInEasing)
    val enter = fadeIn(entering()) + slideInHorizontally(moving) { side * it / SLIDE_PART }
    val exit = fadeOut(tween(LEAVE_MILLIS)) + slideOutHorizontally(moving) { -side * it / SLIDE_PART }
    return enter togetherWith exit
}

/** The part of the width by which the pages move. */
private const val SLIDE_PART = 12

/** Goes from a page to another. The one that leaves ignores touches, so that a double tap does not act twice. */
@Composable
fun <T> AnimatedPages(
    page: T,
    modifier: Modifier = Modifier,
    transform: (from: T, to: T) -> ContentTransform = { _, _ -> fadeThrough() },
    contentAlignment: Alignment = Alignment.TopStart,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        transitionSpec = { transform(initialState, targetState) },
        contentAlignment = contentAlignment,
        label = "page",
        contentKey = contentKey
    ) { shown ->
        val isLeaving = transition.targetState == EnterExitState.PostExit
        Box(if (isLeaving) Modifier.ignoreTouches() else Modifier, propagateMinConstraints = true) { content(shown) }
    }
}

private fun Modifier.ignoreTouches() = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** Options that unfold under the switch that needs them. */
@Composable
fun Unfolding(isOpen: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = isOpen,
        modifier = modifier,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
    ) {
        Column(content = content)
    }
}

/** An icon that turns into another one, like play and pause. */
@Composable
fun ChangingIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    AnimatedContent(
        targetState = icon,
        modifier = modifier,
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith
                (fadeOut() + scaleOut(targetScale = 0.6f))
        },
        label = "icon"
    ) { shown ->
        Icon(painterResource(shown), contentDescription, Modifier.fillMaxSize(), tint)
    }
}
