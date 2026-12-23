// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.getSystemService
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.model.Alarm
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.ui.clockTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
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

    /** The texts on display, from top to bottom. */
    private fun View.texts(): List<String> = when {
        visibility != View.VISIBLE -> emptyList()
        this is ViewGroup -> children.flatMap { it.texts() }.toList()
        this is TextView -> listOf(text.toString())
        else -> emptyList()
    }

    private fun showCities(width: Float, height: Float, vararg cities: String) = ClockWidgets
        .views(context, CitiesWidget(), AppState(cities = cities.toList()), now, SizeF(width, height))
        .apply(context, FrameLayout(context))
        .texts()

    @Test
    fun cities_areInTheChosenOrder() {
        val names = listOf("Paris", "Tokyo", "New York")
        val texts = showCities(372f, 178f, "Paris FR", "Tokyo JP", "New York US")
        assertEquals(names, texts.filter { it in names })
        assertTrue("$texts", texts[1].matches(Regex("""\d\d:\d\d""")))
    }

    @Test
    fun cities_thatDoNotFitAreCounted() {
        val texts = showCities(81f, 81f, "Paris FR", "Tokyo JP", "New York US")
        assertEquals("Paris", texts.first())
        assertEquals("+2", texts.last())
    }

    @Test
    fun cities_areReplacedWhenTheWidgetIsUpdated() {
        val widget = show(CitiesWidget(), AppState(cities = listOf("Paris FR", "Tokyo JP")))
        ClockWidgets.views(context, CitiesWidget(), AppState(cities = listOf("Dakar SN")), now).reapply(context, widget)
        assertEquals(listOf("Dakar"), widget.texts().filter { it in setOf("Paris", "Tokyo", "Dakar") })
    }

    @Test
    fun withoutCities_itOffersToAddOne() {
        assertEquals(listOf("No clocks yet", "+"), showCities(178f, 178f))
        assertEquals(listOf("+"), showCities(81f, 81f))
    }

    @Test
    fun cities_followTheSizeOfEachWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val info = AppWidgetProviderInfo().apply { provider = ComponentName(context, CitiesWidget::class.java) }
        listOf(1 to 81, 2 to 372).forEach { (id, size) ->
            shadowOf(manager).addBoundWidget(id, info)
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, size)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, size)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, size)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, size)
            }
            manager.updateAppWidgetOptions(id, options)
        }
        ClockWidgets.update(context, AppState(), now)
        assertEquals("+3", shadowOf(manager).getViewFor(1).texts().last())
        assertTrue("Nouméa" in shadowOf(manager).getViewFor(2).texts())
    }

    @Test
    fun widgets_areLeftAloneUntilThePhoneIsFirstUnlocked() {
        val manager = AppWidgetManager.getInstance(context)
        // Without calling the widget itself, which would update it from the saved state meanwhile.
        shadowOf(manager).addBoundWidget(
            1,
            AppWidgetProviderInfo().apply {
                provider = ComponentName(context, NextAlarmWidget::class.java)
            }
        )
        manager.updateAppWidget(1, ClockWidgets.views(context, NextAlarmWidget(), AppState(), now))

        shadowOf(context.getSystemService<UserManager>()).setUserUnlocked(false)
        ClockWidgets.update(context, state, now)
        assertEquals("No alarm", shadowOf(manager).getViewFor(1).text(R.id.label))

        shadowOf(context.getSystemService<UserManager>()).setUserUnlocked(true)
        ClockWidgets.update(context, state, now)
        assertEquals("Work", shadowOf(manager).getViewFor(1).text(R.id.label))
    }
}
