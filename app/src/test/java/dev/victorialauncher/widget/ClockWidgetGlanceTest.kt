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
            ClockWidgetGlance.compose(false, false, { "alarm" }, "battery", { "event" }),
        )
    }

    @Test
    fun `what does not apply is left out`() {
        assertEquals("event", ClockWidgetGlance.compose(false, false, { null }, null, { "event" }))
        assertEquals("", ClockWidgetGlance.compose(false, false, { null }, null, { null }))
    }

    @Test
    fun `what the widget already shows is not repeated`() {
        assertEquals(
            "battery",
            ClockWidgetGlance.compose(true, true, { "alarm" }, "battery", { "event" }),
        )
    }
}
