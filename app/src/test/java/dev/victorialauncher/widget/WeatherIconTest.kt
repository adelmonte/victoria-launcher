// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import dev.victorialauncher.R
import dev.victorialauncher.widget.ClockWidgetConfig.WeatherIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherIconTest {

    private fun icon(code: Int, night: Boolean = false, style: WeatherIcons = WeatherIcons.OUTLINE) =
        ClockWidgetWeather.icon(ClockWidgetWeather.Reading(280, "", code, night), style)

    @Test
    fun `a clear sky is a sun by day and a moon by night`() {
        assertEquals(R.drawable.weather_sun_outline, icon(800))
        assertEquals(R.drawable.weather_moon_outline, icon(800, night = true))
        assertEquals(R.drawable.weather_sun_color, icon(800, style = WeatherIcons.COLOR))
    }

    @Test
    fun `breezy's codes land on the eight pictures`() {
        assertEquals(R.drawable.weather_storm_outline, icon(211))
        assertEquals(R.drawable.weather_rain_outline, icon(500))
        assertEquals(R.drawable.weather_snow_outline, icon(616))
        assertEquals(R.drawable.weather_wind_outline, icon(771))
        assertEquals(R.drawable.weather_overcast_outline, icon(741))
        assertEquals(R.drawable.weather_partly_cloudy_outline, icon(802))
        assertEquals(R.drawable.weather_overcast_outline, icon(804))
    }

    @Test
    fun `no icon for text only or for a sender that gave no condition`() {
        assertNull(icon(800, style = WeatherIcons.NONE))
        assertNull(icon(0))
    }

    @Test
    fun `just under zero reads as zero`() {
        assertEquals("0°C", ClockWidgetWeather.formatted(ClockWidgetWeather.Reading(273, ""), fahrenheit = false))
    }
}
