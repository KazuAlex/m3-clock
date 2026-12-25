// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.world

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.ui.components.groupShape
import io.gitlab.kazualex.m3clock.ui.theme.M3ClockTheme
import io.gitlab.kazualex.m3clock.ui.windowLayout

/** The cities, to be dragged into another order or removed. */
@Composable
fun EditClocks(
    cities: List<City>,
    onReorder: (List<City>) -> Unit,
    onRemove: (City) -> Unit,
    modifier: Modifier = Modifier
) {
    val list = rememberLazyListState()
    val drag = remember(cities, list) { ClockDrag(cities, list) }
    val currentDrag by rememberUpdatedState(drag)
    val currentOnReorder by rememberUpdatedState(onReorder)
    LaunchedEffect(drag, drag.isAtAnEdge) {
        while (drag.isAtAnEdge) {
            withFrameNanos {}
            drag.scrollAtTheEdge()
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = if (windowLayout().isTablet) 24.dp else 16.dp)) {
        Text(
            text = stringResource(R.string.edit_clocks_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(drag.order, key = { _, city -> city.id }) { index, city ->
                val isDragged = drag.dragged == city
                EditedCity(
                    city = city,
                    isDragged = isDragged,
                    shape = if (isDragged) RoundedCornerShape(16.dp) else groupShape(index, cities.size),
                    onRemove = { onRemove(city) },
                    onMove = { by ->
                        drag.moveBy(city, by).also { hasMoved -> if (hasMoved) onReorder(drag.order) }
                    },
                    modifier = if (isDragged) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = drag.shift }
                    } else {
                        Modifier.animateItem()
                    },
                    handleModifier = Modifier.pointerInput(city.id) {
                        val onEnd = {
                            currentDrag.dragged = null
                            currentOnReorder(currentDrag.order)
                        }
                        detectVerticalDragGestures(
                            onDragStart = { currentDrag.start(city) },
                            onDragEnd = onEnd,
                            onDragCancel = onEnd
                        ) { change, distance ->
                            change.consume()
                            currentDrag.moveFinger(distance)
                        }
                    }
                )
            }
        }
    }
}

/** The order while a city is being dragged. It is only saved when the finger lifts. */
private class ClockDrag(cities: List<City>, private val list: LazyListState) {
    var order by mutableStateOf(cities)
        private set
    var dragged by mutableStateOf<City?>(null)

    /** Where the finger holds the top of the dragged city, in the list. */
    private var top by mutableFloatStateOf(0f)

    private val item get() = list.layoutInfo.visibleItemsInfo.find { it.key == dragged?.id }

    /** How far the dragged city is from its place. */
    val shift get() = item?.let { top - it.offset } ?: 0f

    /** How far the dragged city goes above or below what is visible of the list. */
    private val overflow: Float
        get() {
            val height = item?.size ?: return 0f
            val above = top - list.layoutInfo.viewportStartOffset
            val below = top + height - list.layoutInfo.viewportEndOffset
            return if (above < 0) above else below.coerceAtLeast(0f)
        }
    val isAtAnEdge by derivedStateOf { overflow != 0f }

    fun start(city: City) {
        dragged = city
        top = item?.offset?.toFloat() ?: 0f
    }

    fun moveFinger(distance: Float) {
        top += distance
        followFinger()
    }

    suspend fun scrollAtTheEdge() {
        // The further out, the faster.
        list.scrollBy(overflow / 8)
        followFinger()
    }

    fun moveBy(city: City, by: Int): Boolean {
        val from = order.indexOf(city)
        if (from + by !in order.indices) return false
        move(from, from + by)
        return true
    }

    private fun followFinger() {
        val item = item ?: return
        // The list is not laid out yet since the last move.
        if (order.getOrNull(item.index) != dragged) return
        val others = list.layoutInfo.visibleItemsInfo
        val middle = (top + item.size / 2f).coerceIn(
            others.first().offset.toFloat(),
            others.last().run { offset + size - 1f }
        )
        val target = others.find { middle >= it.offset && middle < it.offset + it.size } ?: return
        if (target.index != item.index) move(item.index, target.index)
    }

    private fun move(from: Int, to: Int) {
        // Otherwise the list scrolls to follow the city that was at the top.
        if (list.firstVisibleItemIndex in minOf(from, to)..maxOf(from, to)) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
}

@Composable
private fun EditedCity(
    city: City,
    isDragged: Boolean,
    shape: Shape,
    onRemove: () -> Unit,
    onMove: (by: Int) -> Boolean,
    modifier: Modifier = Modifier,
    handleModifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    val name = city.nameIn(locale)
    val color by animateColorAsState(
        MaterialTheme.colorScheme.run { if (isDragged) secondaryContainer else surfaceContainer }
    )
    val elevation by animateDpAsState(if (isDragged) 6.dp else 0.dp)
    val moveDescription = stringResource(R.string.move_city, name)
    // For those who cannot drag, such as TalkBack users.
    val moves = listOf(
        CustomAccessibilityAction(stringResource(R.string.move_up)) { onMove(-1) },
        CustomAccessibilityAction(stringResource(R.string.move_down)) { onMove(1) }
    )
    Surface(modifier, shape = shape, color = color, shadowElevation = elevation) {
        Row(
            modifier = Modifier.heightIn(min = 76.dp).padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = handleModifier.size(48.dp).semantics {
                    contentDescription = moveDescription
                    customActions = moves
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_drag), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CityText(name, city.countryIn(locale), Modifier.weight(1f))
            IconButton(onRemove) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.remove_city, name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EditClocksPreview() {
    M3ClockTheme { Surface { EditClocks(previewCities, onReorder = {}, onRemove = {}) } }
}
