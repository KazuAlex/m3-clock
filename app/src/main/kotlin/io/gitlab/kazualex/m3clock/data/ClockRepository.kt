// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.data

import androidx.datastore.core.DataStore
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.advance
import io.gitlab.kazualex.m3clock.system.ClockSystem
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A change to the state, given the current time and time zone. */
typealias StateChange = AppState.(now: Long, zone: ZoneId) -> AppState

/** Holds the app's state, and keeps the phone's alarms, sounds and Do Not Disturb in line with it. */
class ClockRepository(
    private val store: DataStore<AppState>,
    private val system: ClockSystem,
    scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    private val mutex = Mutex()

    /** Never behind the last [update], unlike [latest]. */
    val states: Flow<AppState> = store.data

    /** Null until the saved state is read. */
    val latest: StateFlow<AppState?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun update(change: StateChange) = update(isBoot = false, change)

    private suspend fun update(isBoot: Boolean, change: StateChange) = mutex.withLock {
        val now = clock()
        val zone = zone()
        var wasBedtimeModeOn = false
        val state = store.updateData { old ->
            wasBedtimeModeOn = old.bedtimeModeUntil != null
            old.change(now, zone).run {
                copy(bedtimeModeUntil = if (system.canSetDoNotDisturb()) bedtime.activeUntil(now, zone) else null)
            }
        }
        val isBedtimeModeOn = state.bedtimeModeUntil != null
        if (isBedtimeModeOn != wasBedtimeModeOn) system.setDoNotDisturb(isBedtimeModeOn)
        system.apply(state, now, zone, isBoot)
    }

    /** Makes everything that is due happen: alarms ring, timers end, reminders show. */
    suspend fun tick() {
        update { now, zone ->
            val advanced = advance(now, zone)
            advanced.missed.forEach(system::notifyMissed)
            if (advanced.isBedtimeSoon) system.notifyBedtimeSoon(bedtime)
            advanced.state
        }
    }

    /** Puts everything back in place after the phone restarted or the app was updated. */
    suspend fun restore() = update(isBoot = true) { now, _ -> restarted(now) }
}
