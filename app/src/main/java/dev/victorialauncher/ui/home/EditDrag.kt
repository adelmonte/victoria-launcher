// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import kotlin.math.roundToInt

/** How far apart the ticks of a dragged value are, and what a screen reader's step is worth. */
const val DRAG_TICK_DP = 8

/**
 * The value a handle dragged [deltaDp] from [start] stands for. [followers] is how many things
 * stacked over the handle each take the value, so the edge under the finger keeps up with it.
 */
fun draggedValue(start: Int, deltaDp: Float, range: IntRange, followers: Int = 1): Int =
    (start + (deltaDp / followers.coerceAtLeast(1)).roundToInt()).coerceIn(range.first, range.last)

/** Whether going from [from] to [to] reaches or passes a tick mark, or runs into a limit. */
fun dragTicks(from: Int, to: Int, range: IntRange): Boolean = when {
    to == from -> false
    to == range.first || to == range.last -> true
    // Counted from the side being left, so a mark ticks on arrival from either direction.
    to > from -> Math.floorDiv(to, DRAG_TICK_DP) > Math.floorDiv(from, DRAG_TICK_DP)
    else -> -Math.floorDiv(-to, DRAG_TICK_DP) < -Math.floorDiv(-from, DRAG_TICK_DP)
}

/**
 * How many of a slot's widgets take the set height, of which [selfSized] size themselves under
 * Auto height. None means the height changes nothing.
 */
fun heightFollowers(count: Int, selfSized: Int, autoHeight: Boolean, stacked: Boolean): Int {
    val following = count - if (autoHeight) selfSized else 0
    // Swiped pages share one height, so only one of them is ever over the handle.
    return if (stacked) following else following.coerceAtMost(1)
}
