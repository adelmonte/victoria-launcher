// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ForegroundTimeTest {

    private fun resumed(time: Long, activity: String = "A", app: String = "app") = UsageEvent(time, app, activity, 1)

    private fun paused(time: Long, activity: String = "A", app: String = "app") = UsageEvent(time, app, activity, 2)

    private fun stopped(time: Long, activity: String = "A", app: String = "app") = UsageEvent(time, app, activity, 23)

    private fun millis(vararg events: UsageEvent) = foregroundMillis(events.toList(), start = 1000, now = 9000)

    @Test
    fun `resumes pair with the pause that follows, each package apart`() {
        assertEquals(
            mapOf("app" to 300L, "other" to 50L),
            millis(
                resumed(2000), paused(2100), stopped(2150),
                resumed(3000, app = "other"), paused(3050, app = "other"),
                resumed(4000), paused(4200),
            ),
        )
    }

    @Test
    fun `an app still in front counts up to now`() {
        assertEquals(mapOf("app" to 1000L), millis(resumed(8000)))
    }

    @Test
    fun `an app in front at midnight counts from midnight`() {
        assertEquals(mapOf("app" to 500L), millis(paused(1500), stopped(1600)))
    }

    @Test
    fun `a stop left over from yesterday counts nothing`() {
        assertEquals(emptyMap<String, Long>(), millis(stopped(1500)))
    }

    @Test
    fun `a stop arriving after the next activity resumed does not end it`() {
        assertEquals(
            mapOf("app" to 3000L),
            millis(resumed(2000), paused(3000), resumed(3000, "B"), stopped(3100), paused(5000, "B")),
        )
        // The same class again, as when one chat opens another.
        assertEquals(
            mapOf("app" to 3000L),
            millis(resumed(2000), paused(3000), resumed(3000), stopped(3100), paused(5000)),
        )
    }

    @Test
    fun `a stop without a pause still ends it`() {
        assertEquals(mapOf("app" to 400L), millis(resumed(2000), stopped(2400)))
    }

    private fun shutdown(time: Long) = UsageEvent(time, "android", "", 26)

    private fun startup(time: Long) = UsageEvent(time, "android", "", 27)

    @Test
    fun `a shutdown ends what was in front`() {
        assertEquals(mapOf("app" to 500L), millis(resumed(2000), shutdown(2500), startup(8000)))
    }

    @Test
    fun `counting starts afresh after a reboot`() {
        assertEquals(
            mapOf("app" to 600L),
            millis(resumed(2000), shutdown(2500), startup(7000), resumed(8000), paused(8100)),
        )
    }

    @Test
    fun `a forced reboot counts only up to the last thing logged before it`() {
        val kept = listOf(
            keptEvent(resumed(2000), setOf("app"), previousTime = null),
            keptEvent(startup(8000), setOf("app"), previousTime = 2300),
        ).filterNotNull()
        assertEquals(mapOf("app" to 300L), millis(*kept.toTypedArray()))
    }

    @Test
    fun `only watched packages and the device's own events are kept`() {
        assertEquals(null, keptEvent(resumed(2000, app = "other"), setOf("app"), previousTime = null))
        assertEquals(shutdown(2000), keptEvent(shutdown(2000), setOf("app"), previousTime = 1500))
    }
}
