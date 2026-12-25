// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

/**
 * Whether a released swipe up opens search: a flick, or far enough from where it started.
 * Travel taken back before letting go does not count.
 */
internal fun swipeUpOpensSearch(
    pulledUp: Float,
    draggedBack: Float,
    velocity: Float,
    openDistance: Float,
): Boolean = pulledUp - draggedBack > openDistance * 0.25f || velocity < -1200f
