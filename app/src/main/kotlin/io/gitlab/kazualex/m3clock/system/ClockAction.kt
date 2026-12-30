// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.gitlab.kazualex.m3clock.data.StateChange
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Stopwatch
import io.gitlab.kazualex.m3clock.model.advance
import java.time.ZoneId

/** What notifications, widgets and planned wake-ups can ask of the app while it is closed. */
enum class ClockAction(private val change: AppState.(id: Int, now: Long, zone: ZoneId) -> AppState) {
    /** Handled apart, because it can also show notifications. */
    Tick({ _, now, zone -> advance(now, zone).state }),
    RefreshWidgets({ _, _, _ -> this }),
    SnoozeAlarm({ id, now, _ -> snooze(id, now) }),
    DismissAlarm({ id, now, _ -> stopRinging(id, now) }),
    ConfirmAwake({ _, now, _ -> confirmAwake(now) }),
    SkipAlarm({ id, now, zone -> skipFromNotice(id, now, zone) }),
    UndoSkip({ _, now, zone -> undoNoticedSkip(now, zone) }),
    ToggleTimer({ id, now, _ -> changeTimer(id) { toggle(now) } }),
    AddTimerMinute({ id, now, _ -> changeTimer(id) { addMinute(now) } }),
    ResetTimer({ id, _, _ -> changeTimer(id) { reset() } }),
    ToggleStopwatch({ _, now, _ -> copy(stopwatch = stopwatch.toggle(now)) }),
    AddLap({ _, now, _ -> copy(stopwatch = stopwatch.lap(now)) }),
    ResetStopwatch({ _, _, _ -> copy(stopwatch = Stopwatch()) }),
    StartBedtime({ _, now, zone -> copy(bedtime = bedtime.startNow(now, zone)) }),
    SkipBedtime({ _, now, zone -> copy(bedtime = bedtime.skipTonight(now, zone)) });

    fun changeFor(id: Int): StateChange = { now, zone -> change(id, now, zone) }

    /** Two pending intents with different [id]s do not replace each other. */
    fun pendingIntent(context: Context, id: Int = 0): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ClockReceiver::class.java).setAction(name).setData("$SCHEME:$id".toUri()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        private const val SCHEME = "m3clock"

        fun from(intent: Intent): Pair<ClockAction, Int>? {
            val action = entries.find { it.name == intent.action } ?: return null
            return action to (intent.data?.schemeSpecificPart?.toIntOrNull() ?: 0)
        }
    }
}
