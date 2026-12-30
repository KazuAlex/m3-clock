// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.CountdownTimer
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.Sound
import io.gitlab.kazualex.m3clock.model.TimerPreset
import java.io.ByteArrayOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppStateStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun state_isReadableBeforeThePhoneIsFirstUnlocked() = runTest {
        createAppStateStore(context, backgroundScope).updateData { it.copy(look = Look.Dark) }

        val folder = context.createDeviceProtectedStorageContext().dataDir
        assertTrue(folder.walk().any { it.name == "state.json" && it.length() > 0 })
        assertTrue(context.dataDir != folder)
        assertTrue(context.dataDir.walk().none { it.name == "state.json" })
    }

    @Test
    fun citiesOfTheFirstVersions_areKept() = runTest {
        val saved = """{"cities":["Paris","SaoPaulo","Noumea"]}"""
        val state = AppStateSerializer.readFrom(saved.byteInputStream())
        assertEquals(listOf("Nouméa NC", "Paris FR", "São Paulo BR"), state.cities)
    }

    @Test
    fun alarmsOfTheFirstVersions_getTheDefaultSound() = runTest {
        val saved = """{"alarms":[{"id":1,"hour":6}]}"""
        assertEquals(Alert(), AppStateSerializer.readFrom(saved.byteInputStream()).alarms.single().alert)
    }

    @Test
    fun soundsTheAppNoLongerHas_doNotLoseTheAlarms() = runTest {
        val saved = """{"alarms":[{"id":1,"hour":6,"alert":{"sound":{"type":"tune","tune":"Piano"},"volume":45}}]}"""
        val alarm = AppStateSerializer.readFrom(saved.byteInputStream()).alarms.single()
        assertEquals(Alarm(id = 1, hour = 6, alert = Alert(Sound.Default, volume = 45)), alarm)
    }

    @Test
    fun timerOfTheFirstVersions_isKept() = runTest {
        suspend fun timersOf(saved: String) = AppStateSerializer.readFrom(saved.byteInputStream()).timers

        val running = """{"timer":{"phase":"Running","total":540000,"endAt":1800000000000,"preset":"Pasta"}}"""
        val timer = CountdownTimer(
            phase = CountdownTimer.Phase.Running,
            total = 540_000,
            initial = 540_000,
            endAt = 1_800_000_000_000,
            preset = TimerPreset.Pasta
        )
        assertEquals(listOf(timer), timersOf(running))
        assertTrue(timersOf("""{"timer":{}}""").isEmpty())
        assertTrue(timersOf("{}").isEmpty())
    }

    @Test
    fun timers_areSaved() = runTest {
        val state = AppState().startTimer(0, 60_000).startTimer(0, 30_000, TimerPreset.Tea).run {
            changeTimer(timers.first().id) { addMinute(5_000).toggle(6_000) }
        }
        val output = ByteArrayOutputStream()
        AppStateSerializer.writeTo(state, output)
        assertEquals(state, AppStateSerializer.readFrom(output.toByteArray().inputStream()))
    }

    @Test
    fun sounds_areSaved() = runTest {
        val alerts = listOf(
            Alert(sound = null, stopAfterMinutes = null),
            Alert(sound = Sound.Phone("content://media/internal/audio/media/12", "Neon"), volume = 45),
            Alert(sound = Sound.File("1234", "My song"), buzz = Buzz.Strong)
        )
        val state = AppState(alerts.mapIndexed { index, alert -> Alarm(id = index + 1, alert = alert) })
        val output = ByteArrayOutputStream()
        AppStateSerializer.writeTo(state, output)
        assertEquals(state, AppStateSerializer.readFrom(output.toByteArray().inputStream()))
    }

    @Test
    fun cities_areSavedInOrder() = runTest {
        val state = AppState(cities = listOf("Paris FR", "Dakar SN"))
        val output = ByteArrayOutputStream()
        AppStateSerializer.writeTo(state, output)
        assertEquals(state, AppStateSerializer.readFrom(output.toByteArray().inputStream()))
    }

    @Test
    fun days_areSaved() = runTest {
        val day = LocalDate.of(2027, 1, 4)
        val alarms = listOf(
            Alarm(id = 1, days = setOf(DayOfWeek.MONDAY), pausedUntil = day, skippedAt = 1_800_000_000_000),
            Alarm(id = 2, date = day)
        )
        val output = ByteArrayOutputStream()
        AppStateSerializer.writeTo(AppState(alarms), output)
        assertEquals(alarms, AppStateSerializer.readFrom(output.toByteArray().inputStream()).alarms)
    }
}
