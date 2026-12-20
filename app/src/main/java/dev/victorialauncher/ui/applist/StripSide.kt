// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.EdgeSide

/**
 * The side the A-Z strip sits on for a gesture that started on [touching].
 *
 * [mirror] is the second of the two edge settings: off keeps the letters under the hand that
 * reached in, on puts them on the far edge. With both edges in use the far edge is whichever
 * one the finger is not on — that is the point of mirroring them, the letters stay where the
 * hand is not.
 */
internal fun stripSideFor(touching: EdgeSide, mirror: Boolean): EdgeSide = when {
    !mirror -> touching
    touching == EdgeSide.LEFT -> EdgeSide.RIGHT
    else -> EdgeSide.LEFT
}

/**
 * The side, or both sides, the strip may show on: where room has to be kept for it around the
 * list and the home screen. Both edges can be touched with either mirror setting, so a strip
 * on one of them can still appear on the other side.
 */
internal fun stripSidesToKeepClear(edgeSide: EdgeSide, mirror: Boolean): EdgeSide = when {
    edgeSide == EdgeSide.BOTH -> EdgeSide.BOTH
    !mirror -> edgeSide
    edgeSide == EdgeSide.LEFT -> EdgeSide.RIGHT
    else -> EdgeSide.LEFT
}

/**
 * The side the strip rests on when no gesture is running. Both edges live has always rested on
 * the right; what the mirror setting says only has a side to move to when one edge is in use.
 */
internal fun stripRestingSide(edgeSide: EdgeSide, mirror: Boolean): EdgeSide =
    if (edgeSide == EdgeSide.BOTH) EdgeSide.RIGHT else stripSidesToKeepClear(edgeSide, mirror)
