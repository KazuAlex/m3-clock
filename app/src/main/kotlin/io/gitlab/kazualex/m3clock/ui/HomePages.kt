// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.gitlab.kazualex.m3clock.AlarmActivity
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.TimerPreset
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmPermission
import io.gitlab.kazualex.m3clock.ui.alarm.AlarmScreen
import io.gitlab.kazualex.m3clock.ui.bedtime.BedtimeScreen
import io.gitlab.kazualex.m3clock.ui.bedtime.BedtimeSettings
import io.gitlab.kazualex.m3clock.ui.components.AddChoice
import io.gitlab.kazualex.m3clock.ui.tablet.BedtimePanes
import io.gitlab.kazualex.m3clock.ui.world.ClockGrid
import io.gitlab.kazualex.m3clock.ui.world.EditClocks
import io.gitlab.kazualex.m3clock.ui.world.WorldScreen
import java.time.LocalDate

/** What the tabs ask for, on a phone and on a tablet. */
internal class HomeEvents(
    val onChange: (StateChange) -> Unit,
    val onNeedNotifications: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onEdit: (Alarm) -> Unit,
    val onEnable: (Alarm, isEnabled: Boolean) -> Unit,
    val onSkip: (Alarm) -> Unit,
    val onAddCity: () -> Unit,
    val onRemoveCity: (City) -> Unit,
    val onRemoveTimer: (CountdownTimer) -> Unit
) {
    /** For the button that adds something to the tab of the alarms, the closest to it first. */
    fun alarmChoices(alert: Alert) = listOf(
        AddChoice(R.string.tab_alarm, R.drawable.ic_alarm) { onEdit(Alarm(alert = alert)) },
        AddChoice(R.string.reminder, R.drawable.ic_event) {
            onEdit(Alarm.newReminder(LocalDate.now(), alert))
        }
    )

    fun startTimer(duration: Long, preset: TimerPreset?) {
        onNeedNotifications()
        onChange { now, _ -> startTimer(now, duration, preset) }
    }
}

@Composable
internal fun Alarms(state: AppState, events: HomeEvents, modifier: Modifier = Modifier, selectedId: Int? = null) {
    val context = LocalContext.current
    // Read again when coming back from the phone's settings.
    var missingPermission by remember { mutableStateOf(AlarmPermission.firstMissing(context)) }
    LifecycleResumeEffect(Unit) {
        missingPermission = AlarmPermission.firstMissing(context)
        onPauseOrDispose {}
    }
    AlarmScreen(
        state = state,
        missingPermission = missingPermission,
        onFixPermission = { context.startActivity(it.settings(context)) },
        onEdit = events.onEdit,
        onEnable = events.onEnable,
        onSkip = events.onSkip,
        onDismissSnooze = { active ->
            if (active.alarm.challenge.type == ChallengeType.None) {
                events.onChange { _, _ -> dismiss(active.alarm.id) }
            } else {
                context.startActivity(AlarmActivity.intent(context, active.alarm.id))
            }
        },
        modifier = modifier,
        selectedId = selectedId
    )
}

@Composable
internal fun Clocks(
    state: AppState,
    isEditing: Boolean,
    events: HomeEvents,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit = events.onAddCity
) {
    val catalog = LocalContext.current.clockApplication.cityCatalog
    val cities = remember(state.cities, catalog) { catalog.withIds(state.cities) }
    if (isEditing) {
        EditClocks(
            cities = cities,
            onReorder = { order -> events.onChange { _, _ -> copy(cities = order.map { it.id }) } },
            onRemove = events.onRemoveCity,
            modifier = modifier
        )
    } else if (windowLayout().isTablet) {
        ClockGrid(cities, onAdd, modifier)
    } else {
        WorldScreen(cities, onAdd, modifier)
    }
}

@Composable
internal fun Sleep(state: AppState, events: HomeEvents, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Read again when coming back from the phone's settings.
    var canSetDoNotDisturb by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        canSetDoNotDisturb = context.getSystemService<NotificationManager>()!!.isNotificationPolicyAccessGranted
        onPauseOrDispose {}
    }
    val openDoNotDisturb = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
    val layout = windowLayout()
    if (layout.isTablet) {
        BedtimePanes(layout == WindowLayout.WideTablet, state.bedtime) {
            BedtimeSettings(
                bedtime = state.bedtime,
                canSetDoNotDisturb = canSetDoNotDisturb,
                onChange = events.onChange,
                onNeedNotifications = events.onNeedNotifications,
                onNeedDoNotDisturb = openDoNotDisturb
            )
        }
    } else {
        BedtimeScreen(
            bedtime = state.bedtime,
            canSetDoNotDisturb = canSetDoNotDisturb,
            onChange = events.onChange,
            onNeedNotifications = events.onNeedNotifications,
            onNeedDoNotDisturb = openDoNotDisturb,
            modifier = modifier
        )
    }
}
