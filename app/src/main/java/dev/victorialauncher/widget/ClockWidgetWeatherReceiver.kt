// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONObject

/**
 * Takes weather from whichever app is already fetching it, over the broadcast Gadgetbridge
 * defined and Breezy Weather sends.
 *
 * This has to be exported, or the app sending it cannot reach us, and a broadcast carries no
 * trustworthy word on who sent it — so anything arriving here is a stranger's input and is
 * treated as such. What that buys an attacker is the wrong temperature on your own home
 * screen, which is the whole of it; there is nothing else here to reach.
 *
 * Two deliberate omissions. `WeatherGz` is ignored, so nothing untrusted is ever decompressed —
 * a few hundred bytes claiming to expand into a great many is a denial of service that costs
 * the sender nothing, and the gzipped extra only ever carried locations we do not draw.
 * `WeatherSecondaryJson` is ignored for the same reason: one widget shows one temperature.
 */
class ClockWidgetWeatherReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GENERIC_WEATHER) return
        val json = runCatching { intent.getStringExtra(EXTRA_WEATHER_JSON) }.getOrNull() ?: return
        // Read before parsing: a parser handed something enormous is the problem, not the
        // answer it eventually gives.
        if (json.length > MAX_JSON_CHARS) return

        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        // Kelvin, as whole degrees. Gadgetbridge's own WeatherSpec is the shape here; the
        // condition code and the day's sunrise and sunset pick the icon (#241).
        val stored = ClockWidgetWeather.store(
            context,
            tempK = obj.optInt("currentTemp", 0),
            condition = obj.optString("currentCondition", ""),
            code = obj.optInt("currentConditionCode", 0),
            sunriseSec = obj.optLong("sunRise", 0L),
            sunsetSec = obj.optLong("sunSet", 0L),
        )
        if (!stored) return

        // The widgets are only ever drawn when something asks, and weather arriving is the
        // only thing that knows this one changed.
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ClockWidgetProvider.componentName(context))
                ?.forEach { ClockWidgetProvider.render(context, manager, it) }
        }
    }

    private companion object {
        const val ACTION_GENERIC_WEATHER =
            "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
        const val EXTRA_WEATHER_JSON = "WeatherJson"

        /**
         * Breezy sends every hour of its forecast, two weeks and more of them, and each hour
         * grows when Gadgetbridge's format does: 6.2.3 took a long forecast past 64K and
         * weather stopped arriving (#237). A broadcast can't carry much more than this anyway.
         */
        const val MAX_JSON_CHARS = 512 * 1024
    }
}
