// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubleTapDetectorTest {

    private val detector = DoubleTapDetector(touchSlop = 20f, doubleTapSlop = 250f)
    private val spot = Offset(500f, 900f)

    private fun tap(at: Long, down: Offset = spot, up: Offset = down) = detector.tap(at, down, up)

    @Test
    fun `two quick taps in about the same place are a double tap`() {
        assertFalse(tap(1_000))
        assertTrue(tap(1_300, spot + Offset(60f, 40f)))
    }

    @Test
    fun `a second tap after the window starts over`() {
        assertFalse(tap(1_000))
        assertFalse(tap(1_301))
        assertTrue(tap(1_400))
    }

    @Test
    fun `two taps far apart are not a double tap`() {
        assertFalse(tap(1_000))
        assertFalse(tap(1_100, Offset(100f, 200f)))
    }

    @Test
    fun `a swipe is not a tap and breaks the pair`() {
        assertFalse(tap(1_000))
        assertFalse(tap(1_100, up = spot + Offset(200f, 0f)))
        assertFalse(tap(1_200))
    }

    @Test
    fun `a third tap does not fire again`() {
        assertFalse(tap(1_000))
        assertTrue(tap(1_100))
        assertFalse(tap(1_200))
    }
}
