// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.time.DayOfWeek
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusHoursTest {
    // 2026-03-02 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 3, day, hour, minute)

    private val office = FocusWindow(setOf(DayOfWeek.MONDAY), 9 * 60, 18 * 60)
    private val night = FocusWindow(setOf(DayOfWeek.SUNDAY), 22 * 60, 6 * 60)

    @Test
    fun `a window holds from its start up to its end on its days`() {
        assertFalse(office.holds(at(2, 8, 59)))
        assertTrue(office.holds(at(2, 9)))
        assertTrue(office.holds(at(2, 17, 59)))
        assertFalse(office.holds(at(2, 18)))
        assertFalse(office.holds(at(3, 12)))
    }

    @Test
    fun `a window past midnight belongs to the day it starts on`() {
        assertTrue(night.holds(at(1, 23)))
        assertTrue(night.holds(at(2, 5, 59)))
        assertFalse(night.holds(at(2, 6)))
        assertFalse(night.holds(at(1, 5)))
        assertFalse(night.holds(at(2, 23)))
    }

    @Test
    fun `the same start and end is a whole day`() {
        val all = FocusWindow(setOf(DayOfWeek.MONDAY), 9 * 60, 9 * 60)
        assertTrue(all.holds(at(2, 9)))
        assertTrue(all.holds(at(3, 8, 59)))
        assertFalse(all.holds(at(3, 9)))
        assertFalse(all.holds(at(2, 8, 59)))
    }

    @Test
    fun `the next boundary is the nearest start or end ahead`() {
        assertEquals(at(2, 9), nextFocusBoundary(listOf(office), at(2, 7)))
        assertEquals(at(2, 18), nextFocusBoundary(listOf(office), at(2, 9)))
        assertEquals(at(9, 9), nextFocusBoundary(listOf(office), at(2, 18)))
        assertEquals(at(2, 6), nextFocusBoundary(listOf(office, night), at(2, 1)))
        assertNull(nextFocusBoundary(emptyList(), at(2, 1)))
    }

    @Test
    fun `windows read back as written and junk is dropped`() {
        val windows = listOf(office, night)
        assertEquals(windows, FocusWindow.parseAll(FocusWindow.encodeAll(windows)))
        assertEquals(emptyList<FocusWindow>(), FocusWindow.parseAll("|540|600\n1|x|600\n1|0|1440\nnonsense"))
    }

    @Test
    fun `apps are held back only while the feature is on and active`() {
        val distracting = setOf("a.b")
        assertEquals(distracting, focusHeldPackages(enabled = true, active = true, distracting))
        assertEquals(emptySet<String>(), focusHeldPackages(enabled = true, active = false, distracting))
        assertEquals(emptySet<String>(), focusHeldPackages(enabled = false, active = true, distracting))
    }
}
