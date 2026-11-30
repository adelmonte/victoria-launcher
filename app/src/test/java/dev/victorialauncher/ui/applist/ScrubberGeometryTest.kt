// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrubberGeometryTest {

    @Test
    fun `favorites tall enough keep their own span`() {
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 400f, bottomPx = 1000f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertEquals(400f, band.topPx, 0.01f)
        assertEquals(600f, band.heightPx, 0.01f)
    }

    @Test
    fun `a single favorite still gets a strip worth aiming at`() {
        // One row tall: the whole alphabet had a row's height to share between its letters.
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 900f, bottomPx = 1000f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertEquals(400f, band.heightPx, 0.01f)
        // Grown around its own middle, so it stays where the favorites are.
        assertEquals(950f, band.topPx + band.heightPx / 2f, 0.01f)
    }

    @Test
    fun `growing never pushes the band off either end`() {
        val atTop = ScrubberGeometry.bandForFavorites(
            topPx = 0f, bottomPx = 50f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertEquals(0f, atTop.topPx, 0.01f)

        val atBottom = ScrubberGeometry.bandForFavorites(
            topPx = 1950f, bottomPx = 2000f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertEquals(2000f, atBottom.topPx + atBottom.heightPx, 0.01f)
    }

    @Test
    fun `a minimum taller than the screen is capped by the screen`() {
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 100f, bottomPx = 200f, viewportPx = 600f, minHeightPx = 900f,
        )
        assertEquals(600f, band.heightPx, 0.01f)
        assertEquals(0f, band.topPx, 0.01f)
    }

    @Test
    fun `no favorites measured yet is not grown into nonsense`() {
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 500f, bottomPx = 400f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertTrue(band.heightPx >= 0f)
    }

    @Test
    fun `favorites measured past the screen keep every letter on it`() {
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 800f, bottomPx = 3000f, viewportPx = 2000f, minHeightPx = 400f,
        )
        assertTrue(band.topPx >= 0f)
        assertTrue(band.bottomPx <= 2000f)
    }

    @Test
    fun `a band-only strip stops above the corner button`() {
        val band = ScrubBand(topPx = 1200f, heightPx = 1000f)
        assertEquals(700f, bandOnlyHeightPx(band, limitPx = 1900f), 0.01f)
        assertEquals(1000f, bandOnlyHeightPx(band, limitPx = 2400f), 0.01f)
        assertEquals(0f, bandOnlyHeightPx(band, limitPx = 1000f), 0.01f)
    }

    @Test
    fun `a short band grows below a widget above it, not into it`() {
        // Favorites 900..1000, a widget ending at 850: grown around the middle it would start
        // at 700, inside the widget.
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 900f, bottomPx = 1000f, viewportPx = 2000f, minHeightPx = 500f, ceilingPx = 850f,
        )
        assertEquals(850f, band.topPx, 0.01f)
        assertEquals(500f, band.heightPx, 0.01f)
    }

    @Test
    fun `with no room between widgets it starts at the one above`() {
        val band = ScrubberGeometry.bandForFavorites(
            topPx = 900f, bottomPx = 1000f, viewportPx = 2000f, minHeightPx = 500f,
            ceilingPx = 850f, floorPx = 1100f,
        )
        assertEquals(850f, band.topPx, 0.01f)
    }
}
