// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.ui.geometry.Offset
import dev.victorialauncher.ui.applist.DOUBLE_TAP_WINDOW_MS

/**
 * Tells the second tap of a double tap from two unrelated ones. A finger that travelled past
 * [touchSlop] was a swipe nothing claimed rather than a tap, and two taps further apart than
 * [doubleTapSlop] were aimed at different places.
 */
internal class DoubleTapDetector(private val touchSlop: Float, private val doubleTapSlop: Float) {
    private var previousDownAt = 0L
    private var previousDown: Offset? = null

    /** Given every finished tap; true when it completes a double tap. */
    fun tap(downAt: Long, down: Offset, up: Offset): Boolean {
        if ((up - down).getDistance() > touchSlop) {
            previousDown = null
            return false
        }
        val previous = previousDown
        val completes = previous != null &&
            downAt - previousDownAt <= DOUBLE_TAP_WINDOW_MS &&
            (down - previous).getDistance() <= doubleTapSlop
        // A completed pair is spent, so a third tap starts over.
        previousDown = if (completes) null else down
        previousDownAt = downAt
        return completes
    }
}
