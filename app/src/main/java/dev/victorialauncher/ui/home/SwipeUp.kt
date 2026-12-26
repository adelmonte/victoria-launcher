// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

/**
 * One drag's upward travel: how far it has pulled up, and how much of that the finger has
 * since taken back.
 */
internal data class SwipeUpTravel(val pulled: Float = 0f, val takenBack: Float = 0f) {
    /** What is left of the pull, which is all that counts on release. */
    val net: Float get() = pulled - takenBack

    /**
     * The travel after the finger moves on by [delta] (down is positive). Coming up again
     * first returns what was taken back; the rest is new pull only where [counts].
     */
    fun moved(delta: Float, counts: Boolean): SwipeUpTravel {
        val back = (takenBack + delta).coerceIn(0f, pulled)
        val returned = (takenBack - back).coerceAtLeast(0f)
        val more = if (counts && delta < 0f) -delta - returned else 0f
        return SwipeUpTravel(pulled + more, back)
    }
}

/** Whether a released swipe up opens search: a flick, or far enough from where it started. */
internal fun swipeUpOpensSearch(
    pulled: Float,
    velocity: Float,
    openDistance: Float,
): Boolean = pulled > openDistance * 0.25f || velocity < -1200f

/** Whether a released swipe up runs its action: far enough from where it started, or a flick. */
internal fun swipeUpRunsAction(
    pulled: Float,
    velocity: Float,
    actionDistance: Float,
    flickDistance: Float,
): Boolean = pulled > actionDistance || (pulled > flickDistance && velocity < -1200f)
