// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import dev.victorialauncher.R
import java.util.Locale

/**
 * The last weather another app sent us, and whether it is still worth drawing.
 *
 * Victoria has no network permission and is not getting one, so there is no fetching here: a
 * weather app that already has the forecast broadcasts it, and this is where what arrived is
 * kept. Nothing asks for a location either — the sender says where it is.
 *
 * Written to disk rather than held in memory because a widget outlives the process that drew
 * it. A launcher gets killed often, and weather that vanishes every time it does is worse than
 * no weather at all.
 */
object ClockWidgetWeather {

    private const val FILE = "clock_widget_weather"
    private const val KEY_TEMP_K = "tempK"
    private const val KEY_CONDITION = "condition"
    private const val KEY_RECEIVED_AT = "receivedAt"
    private const val KEY_CODE = "code"
    private const val KEY_SUNRISE = "sunrise"
    private const val KEY_SUNSET = "sunset"

    /**
     * Past this, say nothing rather than something old.
     *
     * A forecast is a claim about now. Breezy sends on its own schedule and after a long doze
     * the last one can be hours stale, which is the one case where a blank row is the honest
     * answer.
     */
    private const val FRESH_FOR_MS = 3 * 60 * 60 * 1000L

    /** Kelvin, and wide enough for anywhere on Earth without accepting a parse gone wrong. */
    private val PLAUSIBLE_K = 150..350

    /** Enough for "Partly cloudy"; past this something is wrong with the sender, not the sky. */
    private const val MAX_CONDITION_CHARS = 40

    /**
     * [code] is the OpenWeatherMap condition Gadgetbridge's format carries, 0 when not sent;
     * [night] comes from the day's sunrise and sunset, so a clear night can show a moon (#241).
     */
    data class Reading(val tempK: Int, val condition: String, val code: Int = 0, val night: Boolean = false)

    /** Null when nothing has arrived, or when what did is too old to repeat. */
    fun current(context: Context): Reading? {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val tempK = prefs.getInt(KEY_TEMP_K, 0)
        if (tempK !in PLAUSIBLE_K) return null
        val receivedAt = prefs.getLong(KEY_RECEIVED_AT, 0L)
        if (receivedAt <= 0L || System.currentTimeMillis() - receivedAt > FRESH_FOR_MS) return null
        val now = System.currentTimeMillis() / 1000
        val sunrise = prefs.getLong(KEY_SUNRISE, 0L)
        val sunset = prefs.getLong(KEY_SUNSET, 0L)
        val night = sunrise > 0L && sunset > sunrise && (now < sunrise || now > sunset)
        return Reading(tempK, prefs.getString(KEY_CONDITION, null).orEmpty(), prefs.getInt(KEY_CODE, 0), night)
    }

    /** Returns false for anything that does not look like a temperature, having stored nothing. */
    fun store(
        context: Context,
        tempK: Int,
        condition: String?,
        code: Int = 0,
        sunriseSec: Long = 0L,
        sunsetSec: Long = 0L,
    ): Boolean {
        if (tempK !in PLAUSIBLE_K) return false
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt(KEY_TEMP_K, tempK)
            .putInt(KEY_CODE, code.coerceIn(0, 9999))
            .putLong(KEY_SUNRISE, sunriseSec.coerceAtLeast(0L))
            .putLong(KEY_SUNSET, sunsetSec.coerceAtLeast(0L))
            .putString(KEY_CONDITION, condition?.take(MAX_CONDITION_CHARS)?.trim().orEmpty())
            .putLong(KEY_RECEIVED_AT, System.currentTimeMillis())
            .apply()
        return true
    }

    /**
     * The icon for a reading, or null when the sender gave no condition to draw. Eight
     * pictures for OpenWeatherMap's many codes: fog and haze read as overcast, sleet and hail
     * as snow, squalls and tornadoes as wind.
     */
    @DrawableRes
    fun icon(reading: Reading, style: ClockWidgetConfig.WeatherIcons): Int? {
        if (style == ClockWidgetConfig.WeatherIcons.NONE) return null
        val color = style == ClockWidgetConfig.WeatherIcons.COLOR
        fun pick(colorRes: Int, outlineRes: Int) = if (color) colorRes else outlineRes
        return when (val code = reading.code) {
            in 200..299 -> pick(R.drawable.weather_storm_color, R.drawable.weather_storm_outline)
            in 300..599 -> pick(R.drawable.weather_rain_color, R.drawable.weather_rain_outline)
            in 600..699 -> pick(R.drawable.weather_snow_color, R.drawable.weather_snow_outline)
            771, 781 -> pick(R.drawable.weather_wind_color, R.drawable.weather_wind_outline)
            in 700..799 -> pick(R.drawable.weather_overcast_color, R.drawable.weather_overcast_outline)
            800 -> if (reading.night) {
                pick(R.drawable.weather_moon_color, R.drawable.weather_moon_outline)
            } else {
                pick(R.drawable.weather_sun_color, R.drawable.weather_sun_outline)
            }
            801, 802 -> if (reading.night) {
                pick(R.drawable.weather_moon_color, R.drawable.weather_moon_outline)
            } else {
                pick(R.drawable.weather_partly_cloudy_color, R.drawable.weather_partly_cloudy_outline)
            }
            803, 804 -> pick(R.drawable.weather_overcast_color, R.drawable.weather_overcast_outline)
            else -> if (code == 0) null else pick(R.drawable.weather_overcast_color, R.drawable.weather_overcast_outline)
        }
    }

    fun formatted(reading: Reading, fahrenheit: Boolean): String {
        val celsius = reading.tempK - 273.15
        val value = if (fahrenheit) celsius * 9 / 5 + 32 else celsius
        val unit = if (fahrenheit) "F" else "C"
        // Rounded first, then printed: -0.4 rounds to a zero that still carries its sign, and
        // "-0°C" is not a temperature anyone reads (#241).
        val degrees = String.format(Locale.getDefault(), "%d°%s", Math.round(value).toInt(), unit)
        return if (reading.condition.isEmpty()) degrees else "$degrees  ${reading.condition}"
    }

    /** Where Fahrenheit is what people mean by a temperature, so the first draw is not wrong. */
    fun fahrenheitByDefault(): Boolean =
        Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")

    /**
     * Turns the receiver on, or off again once no widget wants weather.
     *
     * It ships disabled. A receiver another app can reach is surface that should not exist
     * while the feature is switched off, and this is the one way to have none at all rather
     * than some that is merely careful.
     */
    fun setReceiverEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, ClockWidgetWeatherReceiver::class.java),
                if (enabled) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
