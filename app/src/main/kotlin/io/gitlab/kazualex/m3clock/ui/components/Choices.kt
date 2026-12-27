// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.ui.fullName
import java.time.DayOfWeek

/** One of the choices of a [SegmentedChoice]. */
data class Segment<T>(
    val value: T,
    val label: String,
    val description: String = label,
    @param:DrawableRes val icon: Int? = null
)

/**
 * Choices side by side. The chosen one takes the shape of a pill. With [isLastWide], the last one takes all the room the
 * others do not need.
 */
@Composable
fun <T> SegmentedChoice(
    segments: List<Segment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    isLastWide: Boolean = false
) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        segments.forEachIndexed { index, segment ->
            val isSelected = segment.value == selected
            val start by animateDpAsState(if (isSelected || index == 0) 24.dp else 8.dp)
            val end by animateDpAsState(if (isSelected || index == segments.lastIndex) 24.dp else 8.dp)
            val color by animateColorAsState(
                MaterialTheme.colorScheme.run { if (isSelected) primary else surfaceContainerHighest }
            )
            Surface(
                color = color,
                contentColor = MaterialTheme.colorScheme.run { if (isSelected) onPrimary else onSurfaceVariant },
                shape = RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end),
                modifier = if (isLastWide && index < segments.lastIndex) Modifier else Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(segment.value) }
                        .height(48.dp)
                        .padding(horizontal = if (isLastWide) 14.dp else 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    segment.icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp)) }
                    Text(
                        text = segment.label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (segment.description == segment.label) {
                            Modifier
                        } else {
                            Modifier.clearAndSetSemantics { contentDescription = segment.description }
                        }
                    )
                }
            }
        }
    }
}

/** The seven days, from Monday. */
@Composable
fun DayPicker(
    days: Set<DayOfWeek>,
    onChange: (Set<DayOfWeek>) -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = MaterialTheme.colorScheme.primary
) {
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { day ->
            val isSelected = day in days
            val radius by animateDpAsState(if (isSelected) 16.dp else 24.dp)
            val color by animateColorAsState(
                if (isSelected) selectedColor else MaterialTheme.colorScheme.surfaceContainerHighest
            )
            val name = day.fullName(locale)
            Surface(
                color = color,
                contentColor = if (isSelected) contentColorFor(selectedColor) else MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(radius)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .toggleable(isSelected, role = Role.Checkbox) { onChange(if (it) days + day else days - day) }
                        .size(48.dp)
                ) {
                    Text(
                        text = name.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = name }
                    )
                }
            }
        }
    }
}

/** An icon, a title and a subtitle, on their own background. */
@Composable
fun OptionRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    minHeight: Dp = 68.dp,
    end: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(modifier)
            .heightIn(min = minHeight)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f))
        end()
    }
}

@Composable
fun SwitchRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    OptionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        shape = shape,
        modifier = modifier.background(
            MaterialTheme.colorScheme.surfaceContainer
        ).toggleable(checked, role = Role.Switch, onValueChange = onChange)
    ) {
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun TitleAndSubtitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Settings grouped on a darker background, inside a sheet. */
@Composable
fun SheetGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
    )
}
