// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.system

import android.content.Context
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3clock.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class NightClockLayoutTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val root by lazy {
        val view = LayoutInflater.from(context).inflate(R.layout.night_clock, null) as ViewGroup
        val (width, height) = context.resources.displayMetrics.run { widthPixels to heightPixels }
        view.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        view
    }

    private fun bounds(id: Int) = Rect().also {
        val view = root.findViewById<View>(id)
        view.getDrawingRect(it)
        root.offsetDescendantRectToMyCoords(view, it)
    }

    private fun assertEverythingIsBelowTheDigits() {
        assertTrue(bounds(R.id.date).top >= bounds(R.id.minutes).bottom)
        assertTrue(bounds(R.id.next_alarm).top >= bounds(R.id.date).bottom)
        assertTrue(bounds(R.id.next_alarm).bottom <= root.height)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun phone_hasTheHoursAboveTheMinutes() {
        assertTrue(bounds(R.id.hours).bottom <= bounds(R.id.minutes).top)
        assertEverythingIsBelowTheDigits()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-port")
    fun tallTablet_hasTheHoursAboveTheMinutes() {
        assertTrue(bounds(R.id.hours).bottom <= bounds(R.id.minutes).top)
        assertEverythingIsBelowTheDigits()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun wideTablet_hasTheHoursNextToTheMinutes() {
        assertTrue(bounds(R.id.hours).right <= bounds(R.id.minutes).left)
        assertEquals(bounds(R.id.hours).top, bounds(R.id.minutes).top)
        assertEverythingIsBelowTheDigits()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun tablet_hasLargerDigits() {
        val hours = root.findViewById<TextView>(R.id.hours)
        assertEquals(context.resources.getDimensionPixelSize(R.dimen.night_digits), hours.autoSizeMaxTextSize)
        assertEquals(420f, hours.autoSizeMaxTextSize / context.resources.displayMetrics.density, 1f)
    }
}
