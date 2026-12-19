// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

/**
 * One source of truth for where the A-Z strip sits, so the letter your finger is on is the
 * letter that lights up. The strip occupies a band — by default the vertical span of the
 * favorites list — rather than the whole screen, so scrubbing never asks for a stretch.
 */
object ScrubberGeometry {

    /** Fallback band (as a fraction of the screen) when the favorites bounds aren't known. */
    const val FALLBACK_TOP_FRACTION = 0.35f
    const val FALLBACK_HEIGHT_FRACTION = 0.5f

    fun indexForY(y: Float, topPx: Float, heightPx: Float, count: Int): Int {
        if (count <= 0 || heightPx <= 0f) return 0
        val idx = ((y - topPx) / (heightPx / count)).toInt()
        return idx.coerceIn(0, count - 1)
    }

    /** True while [y] is within the band, rather than clamped to one of its ends. */
    fun isWithin(y: Float, topPx: Float, heightPx: Float): Boolean =
        heightPx > 0f && y >= topPx && y <= topPx + heightPx

    /**
     * The band the strip should take, given where the favorites are.
     *
     * Normally exactly their span — the strip sits beside what it belongs to. But the favorites
     * are as tall as there are favorites, and one of them is one row: the whole alphabet then
     * has a row's height to divide between its letters, which is a strip with nothing in it
     * anyone could hit or read. Below a minimum it grows around its own middle instead, so it
     * stays where the favorites are without being their size.
     *
     * Growing stays between [ceilingPx] and [floorPx] where there is room, which is where the
     * widgets above and below the favorites end and begin (#209). Without room it starts at
     * the ceiling, so it is the widget below that the letters run into, if anything.
     */
    fun bandForFavorites(
        topPx: Float,
        bottomPx: Float,
        viewportPx: Float,
        minHeightPx: Float,
        ceilingPx: Float = 0f,
        floorPx: Float = viewportPx,
    ): ScrubBand {
        val height = (bottomPx - topPx).coerceAtLeast(0f)
        if (viewportPx <= 0f) return ScrubBand(topPx, height)
        // A measurement taken mid-move can run past the screen, and the letters past its
        // edge could then never be reached. Kept on screen the way a hand-set band is.
        if (height >= minHeightPx) {
            val fitted = height.coerceAtMost(viewportPx)
            return ScrubBand(topPx.coerceIn(0f, viewportPx - fitted), fitted)
        }
        val wanted = minHeightPx.coerceAtMost(viewportPx)
        val center = (topPx + bottomPx) / 2f
        val low = ceilingPx.coerceIn(0f, viewportPx - wanted)
        val high = (floorPx - wanted).coerceAtMost(viewportPx - wanted)
        val top = if (high >= low) (center - wanted / 2f).coerceIn(low, high) else low
        return ScrubBand(top, wanted)
    }

    /** Screen-space center of the letter at [index]. */
    fun letterCenterY(index: Int, topPx: Float, heightPx: Float, count: Int): Float {
        if (count <= 0) return topPx
        val spacing = heightPx / count
        return topPx + index * spacing + spacing / 2f
    }
}

/** The vertical band the strip is laid out in, in screen pixels. */
data class ScrubBand(val topPx: Float, val heightPx: Float) {
    val bottomPx: Float get() = topPx + heightPx

    /**
     * The band kept between [lowestTop] and [highestBottom]: the system's gesture edges, where
     * Android takes the touch before the strip or its handles can (#240). Grown back to
     * [minHeightPx] inside them when trimming would leave it shorter.
     */
    fun within(lowestTop: Float, highestBottom: Float, minHeightPx: Float): ScrubBand {
        if (highestBottom <= lowestTop) return this
        val room = highestBottom - lowestTop
        var top = topPx.coerceAtLeast(lowestTop)
        var bottom = bottomPx.coerceAtMost(highestBottom)
        val wanted = minHeightPx.coerceAtMost(room)
        if (bottom - top < wanted) {
            val center = ((top + bottom) / 2f).coerceIn(lowestTop + wanted / 2f, highestBottom - wanted / 2f)
            top = center - wanted / 2f
            bottom = center + wanted / 2f
        }
        return if (top == topPx && bottom == bottomPx) this else ScrubBand(top, bottom - top)
    }

    companion object {
        fun fallbackFor(viewportHeightPx: Int) = ScrubBand(
            topPx = viewportHeightPx * ScrubberGeometry.FALLBACK_TOP_FRACTION,
            heightPx = viewportHeightPx * ScrubberGeometry.FALLBACK_HEIGHT_FRACTION,
        )
    }
}