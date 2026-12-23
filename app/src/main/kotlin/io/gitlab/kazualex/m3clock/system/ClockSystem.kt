// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Bedtime
import java.time.ZoneId

/** What the app asks of the phone. */
interface ClockSystem {
    /**
     * Brings the planned wake-ups, the sounds, the notifications and the widgets in line with [state].
     * With [isBoot], no service starts: Android would mute it. The planned wake-ups start it instead.
     */
    fun apply(state: AppState, now: Long, zone: ZoneId, isBoot: Boolean)

    fun notifyMissed(alarm: Alarm)

    fun notifyBedtimeSoon(bedtime: Bedtime)

    fun canSetDoNotDisturb(): Boolean

    fun setDoNotDisturb(on: Boolean)
}
