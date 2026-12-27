// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import dev.victorialauncher.widget.ClockWidgetGlance.BatteryNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClockWidgetGlanceTest {
    @Test
    fun `the battery is mentioned when charging or low`() {
        assertEquals(BatteryNote.CHARGING, ClockWidgetGlance.batteryNote(64, charging = true))
        assertEquals(BatteryNote.CHARGING, ClockWidgetGlance.batteryNote(5, charging = true))
        assertEquals(BatteryNote.LOW, ClockWidgetGlance.batteryNote(20, charging = false))
        assertNull(ClockWidgetGlance.batteryNote(21, charging = false))
    }

    @Test
    fun `alarm, battery and event come in that order`() {
        assertEquals(
            "alarm  |  battery  |  event",
            ClockWidgetGlance.compose(false, false, false, { "alarm" }, "battery", { "event" }),
        )
    }

    @Test
    fun `what does not apply is left out`() {
        assertEquals("event", ClockWidgetGlance.compose(false, false, false, { null }, null, { "event" }))
        assertEquals("", ClockWidgetGlance.compose(false, false, false, { null }, null, { null }))
    }

    @Test
    fun `what the widget already shows is not repeated`() {
        assertEquals(
            "battery",
            ClockWidgetGlance.compose(true, false, true, { "alarm" }, "battery", { "event" }),
        )
    }

    @Test
    fun `the battery is left to its own row`() {
        assertEquals("event", ClockWidgetGlance.compose(false, true, false, { null }, "battery", { "event" }))
    }

    @Test
    fun `an event already running does not hide the next one`() {
        val running = ClockWidgetAgenda.Entry("holiday", begin = 100)
        val later = ClockWidgetAgenda.Entry("meeting", begin = 300)
        assertEquals(later, ClockWidgetGlance.nextUp(listOf(running, later), now = 200))
        assertEquals(running, ClockWidgetGlance.nextUp(listOf(running), now = 200))
        assertNull(ClockWidgetGlance.nextUp(emptyList(), now = 200))
    }
}
