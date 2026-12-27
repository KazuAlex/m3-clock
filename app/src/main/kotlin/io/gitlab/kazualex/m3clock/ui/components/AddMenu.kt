// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.round
import io.gitlab.kazualex.m3clock.R

private const val SCRIM_ALPHA = 0.32f

/** Links an [AddMenu] to the button that opens it. */
@Stable
class AddMenuState {
    var isOpen by mutableStateOf(false)

    /** Also while it closes. */
    internal var isShown by mutableStateOf(false)

    /** Where the button is in the window. */
    internal var button by mutableStateOf(IntRect.Zero)
}

/** For the button that opens the menu, which draws its own one at the same place. */
fun Modifier.opens(menu: AddMenuState) = onGloballyPositioned {
    menu.button = IntRect(it.positionInWindow().round(), it.size)
}.alpha(if (menu.isShown) 0f else 1f)

/** For what is under the menu: screen readers do not see it while the menu is open. */
fun Modifier.under(menu: AddMenuState) = if (menu.isOpen) clearAndSetSemantics {} else this

/** One of the things an [AddMenu] can add. */
class AddChoice(
    @param:StringRes @get:StringRes val label: Int,
    @param:DrawableRes @get:DrawableRes val icon: Int,
    val onClick: () -> Unit
)

/**
 * Covers the screen when it is open, with the [choices] next to the button, the closest first. They are above it, or
 * below with [isBelow].
 */
@Composable
fun AddMenu(
    state: AddMenuState,
    choices: List<AddChoice>,
    modifier: Modifier = Modifier,
    isBelow: Boolean = false,
    elevation: Dp = 0.dp
) {
    val progress by animateFloatAsState(if (state.isOpen) 1f else 0f)
    val isShown = state.isOpen || progress > 0f
    SideEffect { state.isShown = isShown }
    if (!isShown) return

    val close = { state.isOpen = false }
    BackHandler(enabled = state.isOpen, onBack = close)
    val scrim = MaterialTheme.colorScheme.scrim
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box(
                Modifier
                    .background(scrim.copy(alpha = SCRIM_ALPHA * progress))
                    .pointerInput(state) { detectTapGestures { close() } }
            )
            CloseButton(state.button, progress, elevation, close)
            Column(
                modifier = Modifier.graphicsLayer {
                    alpha = progress
                    val scale = 0.8f + 0.2f * progress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = if (isBelow) TransformOrigin(0f, 0f) else TransformOrigin(1f, 1f)
                },
                horizontalAlignment = if (isBelow) Alignment.Start else Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (if (isBelow) choices else choices.asReversed()).forEach { choice ->
                    ChoiceButton(choice, onClick = {
                        close()
                        choice.onClick()
                    })
                }
            }
        }
    ) { (scrimPart, closePart, choicesPart), constraints ->
        val free = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val background = scrimPart.measure(constraints)
        val button = closePart.measure(free)
        val list = choicesPart.measure(free)
        layout(constraints.maxWidth, constraints.maxHeight) {
            background.place(0, 0)
            val origin = coordinates?.positionInWindow()?.round() ?: return@layout
            val place = state.button.translate(-origin)
            button.place(place.topLeft)
            val gap = 8.dp.roundToPx()
            if (isBelow) {
                list.place(place.left, place.bottom + gap)
            } else {
                list.place(place.right - list.width, place.top - gap - list.height)
            }
        }
    }
}

/** The "+" of the button that opened the menu turns into a cross. */
@Composable
private fun CloseButton(button: IntRect, progress: Float, elevation: Dp, onClick: () -> Unit) {
    val size = with(LocalDensity.current) { button.width.toDp() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(lerp(20.dp, size / 2, progress)),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = elevation
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.cancel),
                modifier = Modifier.size(28.dp).rotate(45 * progress)
            )
        }
    }
}

@Composable
private fun ChoiceButton(choice: AddChoice, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.height(56.dp).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(choice.icon), null)
            Text(stringResource(choice.label), style = MaterialTheme.typography.titleMedium)
        }
    }
}
