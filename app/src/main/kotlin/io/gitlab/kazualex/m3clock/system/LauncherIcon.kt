// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.ComponentEnabledSetting
import android.content.pm.PackageManager.DONT_KILL_APP
import android.os.Build
import io.gitlab.kazualex.m3clock.model.DEFAULT_COLOR
import io.gitlab.kazualex.m3clock.model.ThemeColor

/** The launcher's entry for the app with its icon in this [color], as named in the manifest. */
fun launcherEntry(context: Context, color: ThemeColor) =
    ComponentName(context, "io.gitlab.kazualex.m3clock.icon.${color.name}")

/**
 * Shows the app's icon in this [color]. The launcher sees another app replace this one, and Android
 * removes the app from the recent ones: only call it when the app is not on screen.
 */
fun setLauncherIcon(context: Context, color: ThemeColor) {
    val manager = context.packageManager
    // The new one first, to never be without any.
    val changes = ThemeColor.entries.sortedByDescending { it == color }
        .filter { manager.isOn(launcherEntry(context, it), it) != (it == color) }
        .associate {
            val state = if (it == color) COMPONENT_ENABLED_STATE_ENABLED else COMPONENT_ENABLED_STATE_DISABLED
            launcherEntry(context, it) to state
        }
    if (changes.isEmpty()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        manager.setComponentEnabledSettings(changes.map { ComponentEnabledSetting(it.key, it.value, DONT_KILL_APP) })
    } else {
        changes.forEach { (entry, state) -> manager.setComponentEnabledSetting(entry, state, DONT_KILL_APP) }
    }
}

private fun PackageManager.isOn(entry: ComponentName, color: ThemeColor) = when (getComponentEnabledSetting(entry)) {
    COMPONENT_ENABLED_STATE_DEFAULT -> color == DEFAULT_COLOR
    else -> getComponentEnabledSetting(entry) == COMPONENT_ENABLED_STATE_ENABLED
}
