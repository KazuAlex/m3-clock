// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.widget

import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.City
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.ui.isDaytimeAt
import io.gitlab.kazualex.m3clock.ui.offsetText
import kotlin.math.roundToInt

/** Shows as many cities as it can read well in its size. */
class CitiesWidget :
    ClockWidget(R.layout.widget_cities, Tab.World, {
        val locale = context.resources.configuration.locales[0]
        val cities = context.clockApplication.cityCatalog.withIds(state.cities)
        val names = cities.map { it.nameIn(locale) }.ifEmpty { listOf(context.getString(R.string.no_clocks)) }
        val layout = CitiesLayout.of(size.width, size.height, names)

        tint(R.id.background, ColorScheme::surface)
        // Half of each gap is around each place, so that they all have the same size.
        padding(R.id.rows, layout.paddingX - layout.gapX / 2f, layout.paddingY - layout.gapY / 2f)
        val places = List(layout.shown) { cityView(layout, names[it], cities.getOrNull(it)) } +
            listOfNotNull((names.size - layout.shown).takeIf { it > 0 }?.let { moreView(layout, it) })
        // The launcher updates the views it already has.
        views.removeAllViews(R.id.rows)
        places.chunked(layout.columns).forEach { inRow ->
            val row = RemoteViews(context.packageName, R.layout.widget_cities_row)
            inRow.forEach { row.addView(R.id.row, it) }
            repeat(layout.columns - inRow.size) {
                row.addView(R.id.row, RemoteViews(context.packageName, R.layout.widget_city_empty))
            }
            views.addView(R.id.rows, row)
        }
    }) {
    override val dependsOnSize get() = true
}

/** Without a [city], it is an invitation to add one. */
private fun WidgetScope.cityView(layout: CitiesLayout, name: String, city: City?): RemoteViews =
    nested(if (layout.isRow) R.layout.widget_city_row else R.layout.widget_city_stack) {
        padding(R.id.city, layout.gapX / 2f, layout.gapY / 2f)

        text(R.id.name, if (layout.isShort) CitiesLayout.shortName(name) else name)
        views.setContentDescription(R.id.name, name)
        show(R.id.name, city != null || !layout.isShort)
        textLine(R.id.name, layout.nameSize, layout.nameLine.toFloat())
        textColor(R.id.name, if (layout.isRow) ColorScheme::onSurface else ColorScheme::onSurfaceVariant)

        val isDay = city?.isDaytimeAt(now) == true
        views.setImageViewResource(R.id.icon, if (isDay) R.drawable.ic_light_mode else R.drawable.ic_bedtime_filled)
        views.setInt(R.id.icon, "setMaxWidth", pixels(layout.nameSize + 2f))
        views.setInt(R.id.icon, "setMaxHeight", pixels(layout.nameSize + 2f))
        tint(R.id.icon, ColorScheme::onSurfaceVariant)
        show(R.id.icon, city != null && layout.hasIcon)

        if (city == null) {
            // Quoted, because it is a date format.
            views.setCharSequence(R.id.time, "setFormat12Hour", "'+'")
            views.setCharSequence(R.id.time, "setFormat24Hour", "'+'")
        } else {
            views.setString(R.id.time, "setTimeZone", city.zone.id)
        }
        textLine(R.id.time, layout.timeSize, (layout.timeSize * TIME_LINE).toFloat())
        textColor(R.id.time, ColorScheme::onSurface)

        text(R.id.offset, city?.let { context.offsetText(it.zone, now) }.orEmpty())
        textLine(R.id.offset, layout.nameSize, layout.nameLine.toFloat())
        textColor(R.id.offset, ColorScheme::onSurfaceVariant)
        show(R.id.offset, city != null && layout.hasOffset)
    }

private fun WidgetScope.moreView(layout: CitiesLayout, count: Int): RemoteViews = nested(R.layout.widget_city_more) {
    padding(R.id.city, layout.gapX / 2f, layout.gapY / 2f)
    text(R.id.city, "+$count")
    views.setContentDescription(R.id.city, context.resources.getQuantityString(R.plurals.more_cities, count, count))
    views.setTextViewTextSize(R.id.city, TypedValue.COMPLEX_UNIT_DIP, layout.timeSize.toFloat())
    textColor(R.id.city, ColorScheme::primary)
}

private fun WidgetScope.show(id: Int, isShown: Boolean) =
    views.setViewVisibility(id, if (isShown) View.VISIBLE else View.GONE)

private fun WidgetScope.pixels(dp: Float) = (dp * context.resources.displayMetrics.density).roundToInt()

private fun WidgetScope.padding(id: Int, x: Float, y: Float) =
    views.setViewPadding(id, pixels(x), pixels(y), pixels(x), pixels(y))

/** A text of [size] in a line of [height]. The padding, sometimes negative, makes up for the font's own height. */
private fun WidgetScope.textLine(id: Int, size: Int, height: Float) {
    views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size.toFloat())
    padding(id, 0f, (height - size * FONT_HEIGHT) / 2)
}

/** The height of Roboto for a text size of 1. */
private const val FONT_HEIGHT = 1.17f
