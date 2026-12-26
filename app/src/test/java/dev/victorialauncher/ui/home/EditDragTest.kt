// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditDragTest {
    private val range = 0..400

    @Test fun dragAddsToTheStartingValue() {
        assertEquals(32, draggedValue(8, 24f, range))
        assertEquals(8, draggedValue(24, -15.6f, range))
    }

    @Test fun dragStopsAtTheLimits() {
        assertEquals(0, draggedValue(8, -100f, range))
        assertEquals(400, draggedValue(390, 100f, range))
        assertEquals(80, draggedValue(100, -500f, 80..900))
    }

    @Test fun stackedWidgetsShareTheDrag() {
        assertEquals(220, draggedValue(200, 60f, 80..900, followers = 3))
    }

    @Test fun ticksOnReachingAMarkFromEitherSide() {
        assertTrue(dragTicks(7, 8, range))
        assertTrue(dragTicks(9, 8, range))
        assertFalse(dragTicks(8, 9, range))
        assertFalse(dragTicks(8, 7, range))
        assertFalse(dragTicks(10, 15, range))
        assertTrue(dragTicks(10, 40, range))
        assertFalse(dragTicks(16, 16, range))
    }

    @Test fun ticksOnReachingALimit() {
        assertTrue(dragTicks(83, 81, 81..900))
        assertTrue(dragTicks(397, 399, 0..399))
    }

    @Test fun heightFollowersLeaveOutSelfSizedClocks() {
        assertEquals(0, heightFollowers(count = 1, selfSized = 1, autoHeight = true, stacked = false))
        assertEquals(1, heightFollowers(count = 1, selfSized = 1, autoHeight = false, stacked = false))
        assertEquals(1, heightFollowers(count = 3, selfSized = 1, autoHeight = true, stacked = false))
        assertEquals(2, heightFollowers(count = 3, selfSized = 1, autoHeight = true, stacked = true))
        assertEquals(3, heightFollowers(count = 3, selfSized = 1, autoHeight = false, stacked = true))
    }
}
