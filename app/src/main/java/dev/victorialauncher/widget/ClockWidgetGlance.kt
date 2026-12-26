// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import dev.victorialauncher.R

/**
 * The clock widget's optional "at a glance" line: the next alarm, the battery when it is
 * charging or low, and the next event, in that order, leaving out what does not apply.
 *
 * It also watches for what changes the line, for as long as some widget shows it.
 */
object ClockWidgetGlance {

    enum class BatteryNote { CHARGING, LOW }

    private const val LOW_PERCENT = 20

    /** How far into the list to look past events already running. */
    private const val EVENT_CANDIDATES = 20
    private const val SEPARATOR = "  |  "

    /** Whether the battery is worth a mention, and why. */
    internal fun batteryNote(percent: Int, charging: Boolean): BatteryNote? = when {
        charging -> BatteryNote.CHARGING
        percent <= LOW_PERCENT -> BatteryNote.LOW
        else -> null
    }

    /**
     * The line, most pressing first, so that is what survives when it is cut short.
     *
     * The alarm, the battery and the events are left out where the widget already has rows for
     * them. The alarm and the events are not even read then.
     */
    internal fun compose(
        hasAlarmRow: Boolean,
        hasBatteryRow: Boolean,
        hasAgenda: Boolean,
        alarm: () -> String?,
        battery: String?,
        event: () -> String?,
    ): String = listOfNotNull(
        if (hasAlarmRow) null else alarm(),
        if (hasBatteryRow) null else battery,
        if (hasAgenda) null else event(),
    ).joinToString(SEPARATOR)

    /** What one widget's line says right now; empty when nothing applies. */
    fun line(context: Context, config: ClockWidgetConfig): String = compose(
        hasAlarmRow = config.showAlarm,
        hasBatteryRow = config.showBattery,
        hasAgenda = config.showAgenda,
        alarm = { alarm(context) },
        battery = battery(context),
        // A clock time rather than "in 20 minutes", which would go stale between draws. Reads
        // nothing without the calendar permission, and never asks for it.
        event = {
            val events = ClockWidgetAgenda.events(
                context,
                limit = EVENT_CANDIDATES,
                lookaheadHours = config.agendaLookaheadHours,
                relative = false,
                hiddenCalendars = config.agendaHiddenCalendars,
            )
            nextUp(events, System.currentTimeMillis())?.text
        },
    )

    /**
     * The next event to start, else the first of those already running: a week's holiday
     * would otherwise hide every meeting inside it. [events] is in order of start.
     */
    internal fun nextUp(events: List<ClockWidgetAgenda.Entry>, now: Long): ClockWidgetAgenda.Entry? =
        events.firstOrNull { it.begin >= now } ?: events.firstOrNull()

    /** "Alarm 7:30", with the day in front when it is not today. */
    private fun alarm(context: Context): String? = runCatching {
        val at = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime
            ?: return null
        val clock = ClockWidgetAgenda.formatClock(context, at)
        val day = ClockWidgetAgenda.dayPrefix(context, at, false, System.currentTimeMillis())
        context.getString(
            R.string.widget_clock_alarm_at,
            if (day == null) clock else context.getString(R.string.widget_clock_event_day_at, day, clock),
        )
    }.getOrNull()

    private fun battery(context: Context): String? = runCatching {
        // A null receiver reads the sticky value without registering anything.
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.let { batteryText(context, it) }
    }.getOrNull()

    private fun batteryText(context: Context, status: Intent): String? {
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val percent = level * 100 / scale
        val charging = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ==
            BatteryManager.BATTERY_STATUS_CHARGING
        return when (batteryNote(percent, charging)) {
            BatteryNote.CHARGING -> context.getString(R.string.widget_clock_glance_charging, percent)
            BatteryNote.LOW -> context.getString(R.string.widget_clock_glance_low, percent)
            null -> null
        }
    }

    private var receiver: BroadcastReceiver? = null

    /**
     * Watches only while some widget shows the line. Registered rather than declared, as for
     * the battery row: the battery broadcast is never delivered to a manifest receiver.
     */
    fun sync(context: Context) {
        val app = context.applicationContext
        val wanted = widgetsWithLine(app).isNotEmpty()
        val current = receiver
        if (wanted && current == null) {
            val added = watcher()
            val filter = IntentFilter().apply {
                // Also covers plugging in and out.
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
                // "Tomorrow" stops being true at midnight.
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            runCatching {
                ContextCompat.registerReceiver(app, added, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                receiver = added
            }
        } else if (!wanted && current != null) {
            runCatching { app.unregisterReceiver(current) }
            receiver = null
        }
    }

    private fun watcher() = object : BroadcastReceiver() {
        /** The battery arrives far more often than what the line says about it changes. */
        private var lastBattery: String? = null

        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                val text = batteryText(context, intent).orEmpty()
                if (text == lastBattery) return
                lastBattery = text
            }
            val manager = AppWidgetManager.getInstance(context)
            widgetsWithLine(context).forEach {
                runCatching { ClockWidgetProvider.render(context, manager, it) }
            }
        }
    }

    private fun widgetsWithLine(context: Context): List<Int> = runCatching {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ClockWidgetProvider.componentName(context))
            .filter { ClockWidgetConfig.read(context, it).showGlance }
    }.getOrDefault(emptyList())
}
