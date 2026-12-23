// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.text.format.DateFormat
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.os.BundleCompat
import io.gitlab.kazualex.m3clock.MainActivity
import io.gitlab.kazualex.m3clock.R
import io.gitlab.kazualex.m3clock.clockApplication
import io.gitlab.kazualex.m3clock.model.AppState
import io.gitlab.kazualex.m3clock.model.Look
import io.gitlab.kazualex.m3clock.system.ClockAction
import io.gitlab.kazualex.m3clock.system.canBeExact
import io.gitlab.kazualex.m3clock.ui.Tab
import io.gitlab.kazualex.m3clock.ui.clockTime
import io.gitlab.kazualex.m3clock.ui.nameOf
import io.gitlab.kazualex.m3clock.ui.span
import io.gitlab.kazualex.m3clock.ui.theme.darkScheme
import io.gitlab.kazualex.m3clock.ui.theme.lightScheme
import io.gitlab.kazualex.m3clock.update

/** A home screen widget. The launcher keeps its time up to date, the app fills in the rest. */
abstract class ClockWidget(@param:LayoutRes val layout: Int, val tab: Tab, val fill: WidgetScope.() -> Unit) :
    AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Goes through the state, which then updates every widget.
        context.clockApplication.update { _, _ -> this }
    }

    /** Whether [fill] looks at the size of the widget. */
    open val dependsOnSize get() = false

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        if (dependsOnSize) onUpdate(context, manager, intArrayOf(id))
    }
}

class LargeClockWidget :
    ClockWidget(R.layout.widget_large, Tab.World, {
        tint(R.id.background, ColorScheme::primary)
        listOf(R.id.date, R.id.time, R.id.next_alarm).forEach { textColor(it, ColorScheme::onPrimary) }
        tint(R.id.icon, ColorScheme::onPrimary)
        dateFormat(R.id.date, "EEEEdMMMM")
        text(R.id.next_alarm, nextAlarm?.let { "${clockTime(it.first)}, ${context.nameOf(it.second)}" } ?: noAlarm)
    })

class LogoClockWidget :
    ClockWidget(R.layout.widget_logo, Tab.World, {
        clockTints(ColorScheme::primary, ColorScheme::primaryContainer, ColorScheme::onPrimary)
    })

class StackedClockWidget :
    ClockWidget(R.layout.widget_stacked, Tab.World, {
        tint(R.id.background, ColorScheme::surface)
        textColor(R.id.hours, ColorScheme::primary)
        textColor(R.id.minutes, ColorScheme::onSurface)
    })

class PillClockWidget :
    ClockWidget(R.layout.widget_pill, Tab.World, {
        tint(R.id.background, ColorScheme::primary)
        textColor(R.id.time, ColorScheme::onPrimary)
        textColor(R.id.date, ColorScheme::onPrimary)
        dateFormat(R.id.date, "EEEdMMM")
    })

class DialClockWidget :
    ClockWidget(R.layout.widget_dial, Tab.World, {
        tint(R.id.background, ColorScheme::surface)
        clockTints(ColorScheme::onSurface, ColorScheme::onSurface, ColorScheme::primary)
    })

class NextAlarmWidget :
    ClockWidget(R.layout.widget_next_alarm, Tab.Alarm, {
        tint(R.id.background, ColorScheme::primaryContainer)
        tint(R.id.icon, ColorScheme::onPrimaryContainer)
        listOf(R.id.label, R.id.time, R.id.remaining).forEach { textColor(it, ColorScheme::onPrimaryContainer) }
        text(R.id.label, nextAlarm?.let { context.nameOf(it.second) } ?: noAlarm)
        text(R.id.time, nextAlarm?.let { clockTime(it.first) }.orEmpty())
        text(
            R.id.remaining,
            nextAlarm?.let {
                context.getString(R.string.in_duration, context.span(it.first - now))
            }.orEmpty()
        )
    })

/** What a widget needs to fill in its [views], which take up [size] dp. */
class WidgetScope(val context: Context, val views: RemoteViews, val state: AppState, val now: Long, val size: SizeF) {
    val nextAlarm = state.nextAlarm

    val noAlarm: String get() = context.getString(R.string.no_alarm)

    private val dayScheme = if (state.look == Look.Dark) state.color.darkScheme else state.color.lightScheme
    private val nightScheme = if (state.look == Look.Light) state.color.lightScheme else state.color.darkScheme

    /** Another layout, to be added to this one. */
    fun nested(@LayoutRes layout: Int, fill: WidgetScope.() -> Unit) =
        RemoteViews(context.packageName, layout).also { WidgetScope(context, it, state, now, size).fill() }

    fun text(id: Int, value: String) = views.setTextViewText(id, value)

    fun textColor(id: Int, role: ColorScheme.() -> Color) = color(id, "setTextColor", role)

    fun tint(id: Int, role: ColorScheme.() -> Color) = color(id, "setColorFilter", role)

    private fun color(id: Int, method: String, role: ColorScheme.() -> Color) {
        val day = dayScheme.role().toArgb()
        val night = nightScheme.role().toArgb()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorInt(id, method, day, night)
        } else {
            val mode = Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            views.setInt(id, method, if (mode == Configuration.UI_MODE_NIGHT_YES) night else day)
        }
    }

    /** Before Android 12, clocks with hands keep the default colors. */
    fun clockTints(
        dial: ColorScheme.() -> Color,
        hourHand: ColorScheme.() -> Color,
        minuteHand: ColorScheme.() -> Color
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        mapOf("setDialTintList" to dial, "setHourHandTintList" to hourHand, "setMinuteHandTintList" to minuteHand)
            .forEach { (method, role) ->
                views.setColorStateList(
                    R.id.clock,
                    method,
                    ColorStateList.valueOf(dayScheme.role().toArgb()),
                    ColorStateList.valueOf(nightScheme.role().toArgb())
                )
            }
    }

    /** In the phone's language, because the launcher writes the date. */
    fun dateFormat(id: Int, skeleton: String) {
        val locale = LocaleManagerCompat.getSystemLocales(context)[0]
        val format = DateFormat.getBestDateTimePattern(locale, skeleton)
        views.setCharSequence(id, "setFormat12Hour", format)
        views.setCharSequence(id, "setFormat24Hour", format)
    }
}

object ClockWidgets {
    val all = listOf(
        LargeClockWidget(),
        LogoClockWidget(),
        StackedClockWidget(),
        PillClockWidget(),
        DialClockWidget(),
        NextAlarmWidget(),
        CitiesWidget()
    )

    fun update(context: Context, state: AppState, now: Long) {
        // After a restart, Android refuses any access to widgets until the phone is unlocked.
        if (!context.getSystemService<UserManager>()!!.isUserUnlocked) return
        // Absent from phones that have no home screen widgets.
        val manager = AppWidgetManager.getInstance(context) ?: return
        val localized = ContextCompat.getContextForLanguage(context)
        val used = all
            .associateWith { manager.getAppWidgetIds(ComponentName(context, it.javaClass)) }
            .filterValues { it.isNotEmpty() }
        used.forEach { (widget, ids) ->
            if (widget.dependsOnSize) {
                ids.forEach { id ->
                    val sizes = manager.getAppWidgetOptions(id).sizes()
                    manager.updateAppWidget(id, sizedViews(sizes) { views(localized, widget, state, now, it) })
                }
            } else {
                manager.updateAppWidget(ids, views(localized, widget, state, now))
            }
        }
        val hasCountdown = used.keys.any { it is NextAlarmWidget } && state.nextAlarmAt != null
        planRefresh(context, if (hasCountdown) now - now % MINUTE + MINUTE else null)
    }

    fun views(
        context: Context,
        widget: ClockWidget,
        state: AppState,
        now: Long,
        size: SizeF = DEFAULT_SIZE
    ): RemoteViews {
        val views = RemoteViews(context.packageName, widget.layout)
        widget.fill(WidgetScope(context, views, state, now, size))
        views.setOnClickPendingIntent(R.id.root, MainActivity.pendingIntent(context, widget.tab))
        return views
    }

    /** The sizes the launcher gives the widget as the phone turns: portrait, then landscape. */
    private fun Bundle.sizes(): List<SizeF> {
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BundleCompat.getParcelableArrayList(this, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            null
        }
        if (!exact.isNullOrEmpty()) return exact
        fun dp(option: String) = getInt(option).toFloat()
        return listOf(
            SizeF(
                dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
                dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            ),
            SizeF(
                dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
                dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            )
        ).filter { it.width > 0 && it.height > 0 }
    }

    private fun sizedViews(sizes: List<SizeF>, views: (SizeF) -> RemoteViews): RemoteViews = when {
        sizes.isEmpty() -> views(DEFAULT_SIZE)

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            RemoteViews(sizes.distinct().take(MAX_SIZES).associateWith(views))

        sizes.size == 2 -> RemoteViews(views(sizes[1]), views(sizes[0]))

        else -> views(sizes[0])
    }

    /** The time left before the next alarm changes every minute. This does not wake up a sleeping phone. */
    private fun planRefresh(context: Context, time: Long?) {
        val alarmManager = context.getSystemService<AlarmManager>()!!
        val intent: PendingIntent = ClockAction.RefreshWidgets.pendingIntent(context)
        if (time != null && alarmManager.canBeExact()) {
            alarmManager.setExact(AlarmManager.RTC, time, intent)
        } else {
            alarmManager.cancel(intent)
        }
    }

    private const val MINUTE = 60_000L

    /** About 4 by 2 places of the home screen. */
    private val DEFAULT_SIZE = SizeF(372f, 178f)

    /** As many as Android accepts. */
    private const val MAX_SIZES = 16
}
