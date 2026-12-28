// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import androidx.core.graphics.ColorUtils
import android.os.Build
import kotlin.math.roundToInt
import androidx.core.graphics.drawable.toBitmap
import androidx.core.content.ContextCompat
import androidx.annotation.DrawableRes
import android.graphics.Color
import android.graphics.Bitmap
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableString
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import dev.victorialauncher.R
import dev.victorialauncher.media.NotificationCountBus

/**
 * A clock and date, so a fresh launcher has something on it without hunting for a widget that
 * suits it.
 *
 * The views tick by themselves — TextClock runs inside whichever host draws it and follows the
 * system's 12- or 24-hour setting — so this provider is only ever asked to say where a tap
 * goes. There is no update interval and nothing is scheduled.
 */
class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    /** Settings belong to one widget, so each is drawn from its own. */
    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { ClockWidgetConfig.forget(context, it) }
        syncWeatherReceiver(context)
        ClockWidgetGlance.sync(context)
    }

    companion object {
        fun componentName(context: Context) =
            ComponentName(context, ClockWidgetProvider::class.java)

        /**
         * Leaves the weather receiver enabled only while some widget still shows weather.
         *
         * Asked after anything that can change the answer, rather than tracked: the widgets are
         * the only record of what is wanted, and reading all of them is cheaper than keeping a
         * count correct across a process that gets killed.
         */
        /** Redraws every clock widget, for the things that change without being asked about. */
        fun renderAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                manager.getAppWidgetIds(componentName(context))
                    ?.forEach { render(context, manager, it) }
            }
        }

        fun syncWeatherReceiver(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val wanted = runCatching {
                manager.getAppWidgetIds(componentName(context))
                    ?.any { ClockWidgetConfig.read(context, it).showWeather } == true
            }.getOrDefault(false)
            ClockWidgetWeather.setReceiverEnabled(context, wanted)
        }

        /**
         * Draws one widget as its own settings ask.
         *
         * Forcing 12 or 24 hours means giving TextClock the same pattern for both, since it
         * picks between them by the system setting and would otherwise ignore the choice.
         * Seconds are the same suffix on whichever of those the hour format chose, so one
         * toggle goes with all three.
         *
         * The request codes carry the widget id, or two clocks would share one PendingIntent
         * and the second would silently take the first's target. Three per widget, one for each
         * row that can be tapped.
         */
        fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val config = ClockWidgetConfig.read(context, widgetId)
            val twelve = if (config.showSeconds) "h:mm:ss" else "h:mm"
            val twentyFour = if (config.showSeconds) "HH:mm:ss" else "HH:mm"
            val density = context.resources.displayMetrics.density
            fun gap(dp: Int) = (dp * density).toInt()
            val views = RemoteViews(context.packageName, R.layout.widget_clock).apply {
                setViewPadding(R.id.widget_date, 0, gap(config.dateGapDp), 0, 0)
                setViewPadding(R.id.widget_weather_row, 0, gap(config.weatherGapDp), 0, 0)
                // No indent when there is no date for it to sit beside.
                setViewPadding(R.id.widget_weather_inline_row, if (config.datePattern == null) 0 else gap(16), 0, 0, 0)
                setViewPadding(R.id.widget_notifications, 0, gap(config.notificationsGapDp), 0, 0)
                setViewPadding(R.id.widget_battery, 0, gap(config.batteryGapDp), 0, 0)
                when (config.hourFormat) {
                    ClockWidgetConfig.HourFormat.SYSTEM, ClockWidgetConfig.HourFormat.HIDDEN -> {
                        setCharSequence(R.id.widget_time, "setFormat12Hour", twelve)
                        setCharSequence(R.id.widget_time, "setFormat24Hour", twentyFour)
                    }
                    ClockWidgetConfig.HourFormat.TWELVE -> {
                        setCharSequence(R.id.widget_time, "setFormat12Hour", twelve)
                        setCharSequence(R.id.widget_time, "setFormat24Hour", twelve)
                    }
                    ClockWidgetConfig.HourFormat.TWENTY_FOUR -> {
                        setCharSequence(R.id.widget_time, "setFormat12Hour", twentyFour)
                        setCharSequence(R.id.widget_time, "setFormat24Hour", twentyFour)
                    }
                }
                setTextViewTextSize(R.id.widget_time, TypedValue.COMPLEX_UNIT_SP, config.timeSizeSp.toFloat())
                setTextColor(R.id.widget_time, config.colorAt(config.timeOpacity))

                val styleLayout = config.clockStyle.layout
                if (config.hourFormat == ClockWidgetConfig.HourFormat.HIDDEN) {
                    setViewVisibility(R.id.widget_time, View.GONE)
                    setViewVisibility(R.id.widget_time_styled, View.GONE)
                    removeAllViews(R.id.widget_time_styled)
                } else if (styleLayout == null) {
                    setViewVisibility(R.id.widget_time, View.VISIBLE)
                    setViewVisibility(R.id.widget_time_styled, View.GONE)
                    removeAllViews(R.id.widget_time_styled)
                } else {
                    setViewVisibility(R.id.widget_time, View.GONE)
                    setViewVisibility(R.id.widget_time_styled, View.VISIBLE)
                    removeAllViews(R.id.widget_time_styled)
                    addView(R.id.widget_time_styled, styledTime(context, config, styleLayout))
                }

                val date = config.datePattern
                if (date == null) {
                    setViewVisibility(R.id.widget_date, View.GONE)
                } else {
                    setViewVisibility(R.id.widget_date, View.VISIBLE)
                    setCharSequence(R.id.widget_date, "setFormat12Hour", date)
                    setCharSequence(R.id.widget_date, "setFormat24Hour", date)
                    setTextViewTextSize(R.id.widget_date, TypedValue.COMPLEX_UNIT_SP, config.dateSizeSp.toFloat())
                    setTextColor(R.id.widget_date, config.colorAt(config.dateOpacity))
                }

                // Visible even with nothing to say, so the rows below do not move when
                // something turns up or goes.
                if (!config.showGlance) {
                    setViewVisibility(R.id.widget_glance, View.GONE)
                } else {
                    setViewVisibility(R.id.widget_glance, View.VISIBLE)
                    setTextViewText(R.id.widget_glance, ClockWidgetGlance.line(context, config))
                    setTextViewTextSize(R.id.widget_glance, TypedValue.COMPLEX_UNIT_SP, config.dateSizeSp.toFloat())
                    setTextColor(R.id.widget_glance, config.colorAt(config.dateOpacity))
                }

                // Read on each draw rather than followed: a RemoteViews can be told to keep up
                // with the clock, but there is no such thing for the battery.
                val battery = if (config.showBattery) ClockWidgetBattery.percent(context) else null
                if (battery == null) {
                    setViewVisibility(R.id.widget_battery, View.GONE)
                } else {
                    setViewVisibility(R.id.widget_battery, View.VISIBLE)
                    setTextViewText(R.id.widget_battery, context.getString(R.string.widget_clock_battery_percent, battery))
                    setTextViewTextSize(R.id.widget_battery, TypedValue.COMPLEX_UNIT_SP, config.batterySizeSp.toFloat())
                    setTextColor(R.id.widget_battery, config.colorAt(config.batteryOpacity))
                }

                // Whatever another app last told us, if it is recent enough to still be true.
                val weather = if (config.showWeather) ClockWidgetWeather.current(context) else null
                val (weatherRow, weatherIcon, weatherText) = if (config.weatherBesideDate) {
                    Triple(R.id.widget_weather_inline_row, R.id.widget_weather_inline_icon, R.id.widget_weather_inline)
                } else {
                    Triple(R.id.widget_weather_row, R.id.widget_weather_icon, R.id.widget_weather)
                }
                setViewVisibility(R.id.widget_weather_row, View.GONE)
                setViewVisibility(R.id.widget_weather_inline_row, View.GONE)
                if (weather != null) {
                    setViewVisibility(weatherRow, View.VISIBLE)
                    val icon = ClockWidgetWeather.icon(weather, config.weatherIcons)?.let { res ->
                        weatherIconBitmap(context, res, config.weatherSizeSp, config.colorAt(config.weatherOpacity), config.weatherIcons)
                    }
                    if (icon == null) {
                        setViewVisibility(weatherIcon, View.GONE)
                    } else {
                        setImageViewBitmap(weatherIcon, icon)
                        setViewVisibility(weatherIcon, View.VISIBLE)
                    }
                    setTextViewText(
                        weatherText,
                        ClockWidgetWeather.formatted(weather, config.weatherFahrenheit),
                    )
                    setTextViewTextSize(weatherText, TypedValue.COMPLEX_UNIT_SP, config.weatherSizeSp.toFloat())
                    setTextColor(weatherText, config.colorAt(config.weatherOpacity))
                }

                // A count and nothing else, for the same reason the badges carry no text: what
                // a notification says is its own business and not the home screen's.
                val notifications = if (config.showNotifications) {
                    NotificationCountBus.counts.value.values.sum().takeIf { it > 0 }
                } else {
                    null
                }
                if (notifications == null) {
                    setViewVisibility(R.id.widget_notifications, View.GONE)
                } else {
                    setViewVisibility(R.id.widget_notifications, View.VISIBLE)
                    setTextViewText(
                        R.id.widget_notifications,
                        context.resources.getQuantityString(
                            R.plurals.widget_clock_notification_count,
                            notifications,
                            notifications,
                        ),
                    )
                    setTextViewTextSize(R.id.widget_notifications, TypedValue.COMPLEX_UNIT_SP, config.notificationsSizeSp.toFloat())
                    setTextColor(R.id.widget_notifications, config.colorAt(config.notificationsOpacity))
                }

                // What is coming up. The event rows are a fixed ten in the layout rather
                // than a list, because a RemoteViews cannot be given children it was not
                // written with — so the unused ones are simply hidden.
                val events = if (config.showAgenda) {
                    ClockWidgetAgenda.events(
                        context,
                        limit = config.agendaCount,
                        lookaheadHours = config.agendaLookaheadHours,
                        relative = config.agendaRelative,
                        hiddenCalendars = config.agendaHiddenCalendars,
                    )
                } else {
                    emptyList()
                }
                EVENT_ROWS.forEachIndexed { index, viewId ->
                    val rowId = EVENT_ROW_GROUPS[index]
                    val whenId = EVENT_WHEN[index]
                    val entry = events.getOrNull(index)
                    if (entry == null) {
                        setViewVisibility(rowId, View.GONE)
                    } else {
                        setViewVisibility(rowId, View.VISIBLE)
                        val columns = config.agendaColumns && entry.whenText.isNotEmpty()
                        val text = if (columns) entry.title else entry.text
                        val color = entry.color
                        setTextViewText(
                            viewId,
                            if (config.agendaColors && color != null) {
                                SpannableString("\u25CF  " + text).apply {
                                    setSpan(ForegroundColorSpan(color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                }
                            } else {
                                text
                            },
                        )
                        setViewVisibility(whenId, if (columns) View.VISIBLE else View.GONE)
                        if (columns) setTextViewText(whenId, entry.whenText)
                        listOf(viewId, whenId).forEach {
                            setTextViewTextSize(it, TypedValue.COMPLEX_UNIT_SP, config.agendaSizeSp.toFloat())
                            setTextColor(it, config.colorAt(config.agendaOpacity))
                        }
                        setOnClickPendingIntent(
                            rowId,
                            // Every row opens the same calendar, so rows past the third share its code
                            // rather than reaching into the next widget's range.
                            open(context, calendarIntent(), widgetId * 8 + 4 + index.coerceAtMost(2)),
                        )
                    }
                }

                val alarm = if (config.showAlarm) ClockWidgetAgenda.nextAlarm(context) else null
                // Above the group rather than every row in it: the events read as one list.
                val agendaRows = EVENT_ROW_GROUPS.toList() + R.id.widget_alarm
                val firstAgendaRow = if (events.isNotEmpty()) R.id.widget_event_1_row else R.id.widget_alarm
                agendaRows.forEach { viewId ->
                    setViewPadding(viewId, 0, if (viewId == firstAgendaRow) gap(config.agendaGapDp) else 0, 0, 0)
                }
                if (alarm == null) {
                    setViewVisibility(R.id.widget_alarm, View.GONE)
                } else {
                    setViewVisibility(R.id.widget_alarm, View.VISIBLE)
                    setTextViewText(R.id.widget_alarm, alarm.text)
                    setTextViewTextSize(R.id.widget_alarm, TypedValue.COMPLEX_UNIT_SP, config.agendaSizeSp.toFloat())
                    setTextColor(R.id.widget_alarm, config.colorAt(config.agendaOpacity))
                    setOnClickPendingIntent(
                        R.id.widget_alarm,
                        open(context, clockIntent(context), widgetId * 8 + 7),
                    )
                }

                setOnClickPendingIntent(R.id.widget_time, open(context, clockIntent(context), widgetId * 3))
                setOnClickPendingIntent(R.id.widget_time_styled, open(context, clockIntent(context), widgetId * 3))
                setOnClickPendingIntent(R.id.widget_date, open(context, calendarIntent(), widgetId * 3 + 1))
                setOnClickPendingIntent(R.id.widget_battery, open(context, batteryIntent(context), widgetId * 3 + 2))
                // Only where there is somewhere to go. A row that looks tappable and does
                // nothing is worse than one that plainly is not.
                val weatherTarget = config.weatherPackage?.let { launchIntentFor(context, it) }
                setOnClickPendingIntent(
                    R.id.widget_weather_row,
                    weatherTarget?.let { open(context, it, widgetId * 4 + 3) },
                )
            }
            manager.updateAppWidget(widgetId, views)
        }

        private fun open(context: Context, intent: Intent, requestCode: Int): PendingIntent? =
            runCatching {
                PendingIntent.getActivity(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }.getOrNull()

        private val EVENT_ROWS = intArrayOf(
            R.id.widget_event_1, R.id.widget_event_2, R.id.widget_event_3, R.id.widget_event_4,
            R.id.widget_event_5, R.id.widget_event_6, R.id.widget_event_7, R.id.widget_event_8,
            R.id.widget_event_9, R.id.widget_event_10,
        )
        private val EVENT_ROW_GROUPS = intArrayOf(
            R.id.widget_event_1_row, R.id.widget_event_2_row, R.id.widget_event_3_row, R.id.widget_event_4_row,
            R.id.widget_event_5_row, R.id.widget_event_6_row, R.id.widget_event_7_row, R.id.widget_event_8_row,
            R.id.widget_event_9_row, R.id.widget_event_10_row,
        )
        private val EVENT_WHEN = intArrayOf(
            R.id.widget_event_1_when, R.id.widget_event_2_when, R.id.widget_event_3_when, R.id.widget_event_4_when,
            R.id.widget_event_5_when, R.id.widget_event_6_when, R.id.widget_event_7_when, R.id.widget_event_8_when,
            R.id.widget_event_9_when, R.id.widget_event_10_when,
        )

        private fun launchIntentFor(context: Context, pkg: String): Intent? = runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }.getOrNull()

        private fun clockIntent(context: Context): Intent {
            val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            val handler = runCatching {
                context.packageManager.resolveActivity(showAlarms, 0)
            }.getOrNull()?.activityInfo
            if (handler != null && handler.exported) {
                return showAlarms
                    .setClassName(handler.packageName, handler.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launch = handler?.packageName
                ?.let { runCatching { context.packageManager.getLaunchIntentForPackage(it) }.getOrNull() }
            return (launch ?: showAlarms).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        /**
         * Battery settings, or the settings app if this device has no such screen. A
         * PendingIntent aimed at nothing fails silently at the tap, which reads as a dead
         * widget rather than as a missing screen.
         */
        private fun batteryIntent(context: Context): Intent {
            val usage = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            val resolved = runCatching {
                context.packageManager.resolveActivity(usage, 0)
            }.getOrNull() != null
            return (if (resolved) usage else Intent(Settings.ACTION_SETTINGS))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        private fun calendarIntent() = Intent(Intent.ACTION_VIEW)
            .setData(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/**
 * The weather icon at the weather text's size. Outline icons take the text's color and
 * opacity; color ones keep their own colors and take only the opacity.
 */
private fun weatherIconBitmap(
    context: Context,
    @DrawableRes res: Int,
    textSizeSp: Int,
    textColor: Int,
    style: ClockWidgetConfig.WeatherIcons,
): Bitmap? = runCatching {
    val px = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, textSizeSp * 1.3f, context.resources.displayMetrics,
    ).roundToInt().coerceIn(8, 512)
    val drawable = ContextCompat.getDrawable(context, res)?.mutate() ?: return@runCatching null
    if (style == ClockWidgetConfig.WeatherIcons.OUTLINE) {
        drawable.setTint(textColor)
    } else {
        drawable.alpha = Color.alpha(textColor)
    }
    drawable.toBitmap(px, px)
}.getOrNull()

/**
 * The time in one of the picked styles (#242): hours and minutes as two clocks, so the minutes
 * can take an accent. A forced 12 or 24 hours gives both formats the same pattern, as the
 * plain clock does, and seconds ride along with the minutes.
 */
private fun styledTime(context: Context, config: ClockWidgetConfig, layout: Int): RemoteViews =
    RemoteViews(context.packageName, layout).apply {
        val (hours12, hours24) = when (config.hourFormat) {
            ClockWidgetConfig.HourFormat.SYSTEM, ClockWidgetConfig.HourFormat.HIDDEN -> "h" to "HH"
            ClockWidgetConfig.HourFormat.TWELVE -> "h" to "h"
            ClockWidgetConfig.HourFormat.TWENTY_FOUR -> "HH" to "HH"
        }
        val minutes = if (config.showSeconds) "mm:ss" else "mm"
        setCharSequence(R.id.clock_hours, "setFormat12Hour", hours12)
        setCharSequence(R.id.clock_hours, "setFormat24Hour", hours24)
        setCharSequence(R.id.clock_minutes, "setFormat12Hour", minutes)
        setCharSequence(R.id.clock_minutes, "setFormat24Hour", minutes)
        val size = config.timeSizeSp.toFloat()
        val hoursColor = config.colorAt(config.timeOpacity)
        listOf(R.id.clock_hours, R.id.clock_sep, R.id.clock_minutes).forEach {
            setTextViewTextSize(it, TypedValue.COMPLEX_UNIT_SP, size)
            setTextColor(it, hoursColor)
        }
        setTextColor(R.id.clock_minutes, minutesColor(context, config, hoursColor))
    }

/**
 * The system theme's accent, light on light text and deep on dark, so it reads on the same
 * wallpaper the text was chosen for. Before Android 12 there is no theme to follow.
 */
private fun minutesColor(context: Context, config: ClockWidgetConfig, hoursColor: Int): Int {
    val base = when (config.minutesColor) {
        ClockWidgetConfig.MinutesColor.SAME -> return hoursColor
        ClockWidgetConfig.MinutesColor.ACCENT -> config.accentColor
        ClockWidgetConfig.MinutesColor.SYSTEM -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return hoursColor
            val lightText = ColorUtils.calculateLuminance(config.textColor) > 0.5
            context.getColor(if (lightText) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
        }
    }
    return ClockWidgetConfig.opacityOf(base, config.timeOpacity)
}
