// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.data

import androidx.datastore.core.DataStoreFactory
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Bedtime
import io.gitlab.kazualex.m3clock.model.Challenge
import io.gitlab.kazualex.m3clock.model.ChallengeType
import io.gitlab.kazualex.m3clock.model.PARIS
import io.gitlab.kazualex.m3clock.model.at
import io.gitlab.kazualex.m3clock.system.ClockSystem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.DayOfWeek
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ClockRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val system = FakeSystem()
    private var now = at("2026-12-21T22:00")

    private fun TestScope.repository() = ClockRepository(
        store = DataStoreFactory.create(AppStateSerializer, scope = backgroundScope) {
            folder.root.resolve("state.json")
        },
        system = system,
        scope = backgroundScope,
        clock = { now },
        zone = { PARIS }
    )

    @Test
    fun update_isSavedAndAppliedToThePhone() = runTest {
        val repository = repository()
        repository.update { now, zone -> saveAlarm(Alarm(hour = 7), now, zone) }

        assertEquals(1, repository.states.first().alarms.size)
        assertEquals(at("2026-12-22T07:00"), system.applied.last().nextAlarmAt)
    }

    @Test
    fun tick_reportsMissedAlarms() = runTest {
        val repository = repository()
        repository.update { now, zone -> saveAlarm(Alarm(hour = 7), now, zone) }
        now = at("2026-12-22T12:00")
        repository.tick()

        assertEquals(1, system.missed.size)
    }

    @Test
    fun doNotDisturb_turnsOnAndOffOnce() = runTest {
        val repository = repository()
        repository.update { now, zone -> withBedtime(Bedtime(doNotDisturb = true), now, zone) }
        assertTrue(system.doNotDisturb.isEmpty())

        now = at("2026-12-21T22:45")
        repository.tick()
        repository.tick()
        now = at("2026-12-22T06:45")
        repository.tick()
        assertEquals(listOf(true, false), system.doNotDisturb)
    }

    @Test
    fun doNotDisturb_needsPermission() = runTest {
        system.allowed = false
        val repository = repository()
        now = at("2026-12-21T23:00")
        repository.update { now, zone -> withBedtime(Bedtime(doNotDisturb = true), now, zone) }

        assertTrue(system.doNotDisturb.isEmpty())
        assertNull(repository.states.first().bedtimeModeUntil)
    }

    @Test
    fun state_survivesSaving() = runTest {
        val alarm = Alarm(days = setOf(DayOfWeek.MONDAY), challenge = Challenge(ChallengeType.Qr, qrCode = "é\"1"))
        val state = AppState().saveAlarm(alarm, now, PARIS).previewAlarm(alarm, now)
        val bytes = ByteArrayOutputStream().also { AppStateSerializer.writeTo(state, it) }.toByteArray()

        assertEquals(state, AppStateSerializer.readFrom(ByteArrayInputStream(bytes)))
    }

    private class FakeSystem : ClockSystem {
        val applied = mutableListOf<AppState>()
        val missed = mutableListOf<Alarm>()
        val doNotDisturb = mutableListOf<Boolean>()
        var allowed = true

        override fun apply(state: AppState, now: Long, zone: ZoneId, isBoot: Boolean) {
            applied += state
        }

        override fun notifyMissed(alarm: Alarm) {
            missed += alarm
        }

        override fun notifyBedtimeSoon(bedtime: Bedtime) = Unit

        override fun canSetDoNotDisturb() = allowed

        override fun setDoNotDisturb(on: Boolean) {
            doNotDisturb += on
        }
    }
}
