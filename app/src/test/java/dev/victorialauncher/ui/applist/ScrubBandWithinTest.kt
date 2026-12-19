// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ScrubBandWithinTest {

    @Test
    fun `a full-height band is trimmed clear of both gesture edges`() {
        assertEquals(ScrubBand(100f, 1700f), ScrubBand(0f, 2000f).within(100f, 1800f, 300f))
    }

    @Test
    fun `a band already clear comes back as itself`() {
        val band = ScrubBand(400f, 800f)
        assertSame(band, band.within(100f, 1800f, 300f))
    }

    @Test
    fun `a sliver left at an edge grows back to the minimum inside it`() {
        assertEquals(ScrubBand(1500f, 300f), ScrubBand(1750f, 200f).within(100f, 1800f, 300f))
    }
}
