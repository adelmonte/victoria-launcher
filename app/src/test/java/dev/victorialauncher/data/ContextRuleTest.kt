// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextRuleTest {

    @Test
    fun `every rule reads back as itself`() {
        listOf(ContextRule.Vpn, ContextRule.Bluetooth("AA:BB:CC:DD:EE:FF", "Car"), ContextRule.Wifi("Home net"))
            .forEach { assertEquals(it, ContextRule.parse(it.encode())) }
    }

    @Test
    fun `a rule from a newer version reads as none`() {
        assertNull(ContextRule.parse("geofence:52.1,4.3"))
        assertNull(ContextRule.parse("wifi:"))
    }

    @Test
    fun `rules hold only while their connection is there`() {
        val home = ContextState(vpn = true, bluetooth = setOf("aa:bb:cc:dd:ee:ff"), ssid = "Home net")
        assertTrue(ContextRule.Vpn.holds(home))
        assertTrue(ContextRule.Bluetooth("AA:BB:CC:DD:EE:FF", "Car").holds(home))
        assertTrue(ContextRule.Wifi("Home net").holds(home))
        assertFalse(ContextRule.Vpn.holds(ContextState()))
        assertFalse(ContextRule.Wifi("Home net").holds(home.copy(ssid = "Cafe")))
    }

    @Test
    fun `android's quoted and placeholder names are cleaned`() {
        assertEquals("Home net", cleanSsid("\"Home net\""))
        assertNull(cleanSsid("<unknown ssid>"))
        assertNull(cleanSsid(null))
    }
}
