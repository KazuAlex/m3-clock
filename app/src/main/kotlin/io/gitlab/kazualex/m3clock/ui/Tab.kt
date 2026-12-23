// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.gitlab.kazualex.m3clock.R

enum class Tab(
    @StringRes val label: Int,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int
) {
    Alarm(R.string.tab_alarm, R.string.tab_alarm, R.drawable.ic_alarm, R.drawable.ic_alarm_filled),
    World(R.string.tab_world, R.string.title_world, R.drawable.ic_world, R.drawable.ic_world_filled),
    Timer(R.string.tab_timer, R.string.tab_timer, R.drawable.ic_timer, R.drawable.ic_timer_filled),
    Stopwatch(
        R.string.tab_stopwatch,
        R.string.title_stopwatch,
        R.drawable.ic_stopwatch,
        R.drawable.ic_stopwatch_filled
    ),
    Bedtime(R.string.tab_bedtime, R.string.tab_bedtime, R.drawable.ic_bedtime, R.drawable.ic_bedtime_filled)
}
