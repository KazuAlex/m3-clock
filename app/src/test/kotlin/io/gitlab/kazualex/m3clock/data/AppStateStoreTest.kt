// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.Alert
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Buzz
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.model.Sound
import java.io.ByteArrayOutputStream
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
}
