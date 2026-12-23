// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.data.ClockRepository
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.widget.ClockWidgets
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val (action, id) = ClockAction.from(intent) ?: return
        finishLater(context) {
            when (action) {
                ClockAction.Tick -> tick()
                ClockAction.RefreshWidgets -> ClockWidgets.update(context, states.first(), System.currentTimeMillis())
                else -> update(action.changeFor(id))
            }
        }
    }
}

/** Planned alarms do not survive a restart, and depend on the clock: plans them again. */
class SystemChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> finishLater(context) { restore() }

            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> finishLater(context) { update(AppState::rescheduled) }

            Intent.ACTION_LOCALE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                finishLater(context) { update { _, _ -> this } }
        }
    }
}

/** Keeps the phone awake until [work] is done. */
private fun BroadcastReceiver.finishLater(context: Context, work: suspend ClockRepository.() -> Unit) {
    val application = context.clockApplication
    val result = goAsync()
    application.scope.launch {
        try {
            application.repository.work()
        } finally {
            result.finish()
        }
    }
}
