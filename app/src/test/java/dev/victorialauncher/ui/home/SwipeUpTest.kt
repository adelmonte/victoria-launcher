// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeUpTest {

    @Test
    fun `a long enough pull opens search`() {
        assertTrue(swipeUpOpensSearch(pulledUp = 100f, draggedBack = 0f, velocity = 0f, openDistance = 200f))
    }

    @Test
    fun `a pull taken back does not`() {
        assertFalse(swipeUpOpensSearch(pulledUp = 100f, draggedBack = 90f, velocity = 800f, openDistance = 200f))
    }

    @Test
    fun `a short flick still does`() {
        assertTrue(swipeUpOpensSearch(pulledUp = 10f, draggedBack = 0f, velocity = -2000f, openDistance = 200f))
    }
}
