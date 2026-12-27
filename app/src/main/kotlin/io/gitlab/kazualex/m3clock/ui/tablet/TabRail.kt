// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.tablet

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.ui.Tab

/** The button that adds something to the tab, at the top of the rail. */
internal class AddAction(
    @get:StringRes val description: Int,
    val modifier: Modifier = Modifier,
    val onClick: () -> Unit
)

/** The tabs on the side, with the settings at the bottom. Without a [currentTab], the settings are open. */
@Composable
internal fun TabRail(
    currentTab: Tab?,
    addAction: AddAction?,
    onSelect: (Tab) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.width(96.dp).fillMaxHeight()) {
        val isShort = maxHeight < ROOMY_HEIGHT
        Column(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .padding(top = if (isShort) 0.dp else 16.dp, bottom = if (isShort) 0.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isShort) 0.dp else 12.dp)
        ) {
            Box(Modifier.size(64.dp)) { AddButton(addAction) }
            Spacer(Modifier.height(if (isShort) 8.dp else 16.dp))
            Tab.entries.forEach { tab ->
                RailItem(tab.label, tab.icon, tab.selectedIcon, tab == currentTab, onClick = { onSelect(tab) })
            }
            Spacer(Modifier.weight(1f))
            RailItem(
                R.string.settings,
                R.drawable.ic_settings,
                R.drawable.ic_settings,
                currentTab == null,
                onOpenSettings
            )
        }
    }
}

private val ROOMY_HEIGHT = 660.dp

@Composable
private fun RailItem(@StringRes label: Int, icon: Int, selectedIcon: Int, isSelected: Boolean, onClick: () -> Unit) {
    NavigationRailItem(
        selected = isSelected,
        onClick = onClick,
        icon = {
            Crossfade(isSelected) { Icon(painterResource(if (it) selectedIcon else icon), contentDescription = null) }
        },
        label = { Text(stringResource(label), maxLines = 1) },
        colors = NavigationRailItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface)
    )
}

@Composable
private fun AddButton(action: AddAction?) {
    // Still there while the button goes away.
    var lastAction by remember { mutableStateOf(action) }
    if (action != null) lastAction = action
    AnimatedVisibility(action != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        FloatingActionButton(
            onClick = { action?.onClick?.invoke() },
            modifier = Modifier.size(64.dp).then(lastAction?.modifier ?: Modifier),
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
        ) {
            Icon(
                painterResource(R.drawable.ic_add),
                lastAction?.let {
                    stringResource(it.description)
                },
                Modifier.size(28.dp)
            )
        }
    }
}
