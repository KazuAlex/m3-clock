package io.gitlab.kazualex.m3clock.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.ui.clockTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ClockWidgetsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = 1_800_000_000_000
    private val nextAt = now + 8 * 3_600_000L
    private val state = AppState(listOf(Alarm(1, label = "Work", nextAt = nextAt)))

    /** Displays the widget like a launcher does. */
    private fun show(widget: ClockWidget, state: AppState = this.state): View =
        ClockWidgets.views(context, widget, state, now).apply(context, FrameLayout(context))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun everyWidget_opensTheApp() = ClockWidgets.all.forEach {
        assertTrue(it.javaClass.simpleName, show(it).findViewById<View>(R.id.root).hasOnClickListeners())
    }

    @Test
    @Config(sdk = [26, 30])
    fun everyWidget_displaysOnOldVersions() = ClockWidgets.all.forEach { show(it) }

    @Test
    fun nextAlarm_isShown() {
        val widget = show(NextAlarmWidget())
        assertEquals("Work", widget.text(R.id.label))
        assertEquals(clockTime(nextAt), widget.text(R.id.time))
        assertEquals("in 8 h 0 min", widget.text(R.id.remaining))
        assertEquals("${clockTime(nextAt)}, Work", show(LargeClockWidget()).text(R.id.next_alarm))
    }

    @Test
    fun withoutAlarm_itSaysSo() = assertEquals("No alarm", show(NextAlarmWidget(), AppState()).text(R.id.label))

    @Test
    fun cities_leaveUnusedPlacesEmpty() {
        val widget = show(CitiesWidget(), AppState(cities = setOf(City.Paris, City.Tokyo)))
        assertEquals("Tokyo", widget.text(R.id.name1))
        assertEquals("Paris", widget.text(R.id.name2))
        assertEquals(View.INVISIBLE, widget.findViewById<View>(R.id.city3).visibility)
    }
}
