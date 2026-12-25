// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One of the rounded parts of a tablet's screen. */
@Composable
fun Pane(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) = Surface(modifier, shape = RoundedCornerShape(28.dp), color = color, content = content)

@Composable
fun TitledPane(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Pane(modifier) {
        Column(Modifier.fillMaxSize()) {
            PageTopBar(title, actions = actions)
            content()
        }
    }
}

/**
 * Two panes: side by side on a [wide][isWide] tablet, one above the other otherwise. [side] gets [sideSize], but never
 * more than half of the place, and [main] gets the rest. Without a size, [side] is as high as its content. Without one of them, the other takes the whole place.
 *
 * They keep their state when the tablet turns, because they stay at the same place in the composition.
 */
@Composable
fun TwoPanes(
    isWide: Boolean,
    sideSize: Dp?,
    isSideFirst: Boolean,
    modifier: Modifier = Modifier,
    side: (@Composable () -> Unit)? = null,
    main: (@Composable () -> Unit)? = null
) {
    Layout(contents = listOf({ side?.invoke() }, { main?.invoke() }), modifier = modifier) { (sides, mains), space ->
        val whole = Constraints.fixed(space.maxWidth, space.maxHeight)
        val gap = PANE_GAP.roundToPx()
        val length = if (isWide) space.maxWidth else space.maxHeight
        fun part(size: Int) =
            if (isWide) Constraints.fixed(size, space.maxHeight) else Constraints.fixed(space.maxWidth, size)

        val sideSpace = when {
            mains.isEmpty() -> whole
            sideSize != null -> part(minOf(sideSize.roundToPx(), (length - gap) / 2))
            isWide -> Constraints(maxWidth = length / 2, minHeight = space.maxHeight, maxHeight = space.maxHeight)
            else -> Constraints(minWidth = space.maxWidth, maxWidth = space.maxWidth, maxHeight = length * 2 / 3)
        }
        val placedSides = sides.map { it.measure(sideSpace) }
        val sideLength = placedSides.maxOfOrNull { if (isWide) it.width else it.height } ?: 0
        val placedMains = mains.map { it.measure(if (sides.isEmpty()) whole else part(length - gap - sideLength)) }
        layout(space.maxWidth, space.maxHeight) {
            val (first, second) = if (isSideFirst) placedSides to placedMains else placedMains to placedSides
            val start = first.maxOfOrNull { if (isWide) it.width else it.height }?.plus(gap) ?: 0
            first.forEach { it.placeRelative(0, 0) }
            second.forEach { if (isWide) it.placeRelative(start, 0) else it.placeRelative(0, start) }
        }
    }
}

private val PANE_GAP = 16.dp

/** As many columns of at least [minWidth] as there is room for, up to [max]. */
data class ColumnsUpTo(private val max: Int, private val minWidth: Dp) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = (availableSize + spacing) / (minWidth.roundToPx() + spacing)
        return with(GridCells.Fixed(count.coerceIn(1, max))) { calculateCrossAxisCellSizes(availableSize, spacing) }
    }
}
