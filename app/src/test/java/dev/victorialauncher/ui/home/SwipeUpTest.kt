// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeUpTest {

    /** The travel after a drag through [deltas], down being positive. */
    private fun drag(vararg deltas: Float) =
        deltas.fold(SwipeUpTravel()) { travel, delta -> travel.moved(delta, counts = true) }

    private fun runs(pulled: Float, velocity: Float) =
        swipeUpRunsAction(pulled, velocity, actionDistance = 120f, flickDistance = 30f)

    @Test
    fun `a long enough pull runs the action`() {
        assertTrue(runs(drag(-150f).net, velocity = 0f))
    }

    @Test
    fun `a pull taken back does not`() {
        assertFalse(runs(drag(-150f, 140f).net, velocity = 800f))
    }

    @Test
    fun `a short flick still does`() {
        assertTrue(runs(drag(-40f).net, velocity = -2000f))
    }

    @Test
    fun `coming up again returns what was taken back, once`() {
        assertEquals(40f, drag(-100f, 60f).net)
        assertEquals(100f, drag(-100f, 60f, -60f).net)
        assertEquals(130f, drag(-100f, 60f, -90f).net)
    }

    @Test
    fun `no more is taken back than was pulled`() {
        assertEquals(SwipeUpTravel(pulled = 100f, takenBack = 100f), drag(-100f, 250f))
        assertEquals(SwipeUpTravel(), drag(80f))
        assertEquals(50f, drag(-100f, 250f, -50f).net)
    }

    @Test
    fun `travel up counts as pull only where it can`() {
        assertEquals(0f, SwipeUpTravel().moved(-50f, counts = false).net)
        assertEquals(100f, drag(-100f, 60f).moved(-90f, counts = false).net)
    }
}
