// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.EdgeSide
import org.junit.Assert.assertEquals
import org.junit.Test

class StripSideTest {

    @Test
    fun `the strip follows the touching edge with the mirror off`() {
        assertEquals(EdgeSide.LEFT, stripSideFor(EdgeSide.LEFT, mirror = false))
        assertEquals(EdgeSide.RIGHT, stripSideFor(EdgeSide.RIGHT, mirror = false))
    }

    @Test
    fun `the strip takes the far edge with the mirror on`() {
        assertEquals(EdgeSide.RIGHT, stripSideFor(EdgeSide.LEFT, mirror = true))
        assertEquals(EdgeSide.LEFT, stripSideFor(EdgeSide.RIGHT, mirror = true))
    }

    @Test
    fun `room is kept on the side the strip shows on, whichever edge opens the list`() {
        assertEquals(EdgeSide.LEFT, stripSidesToKeepClear(EdgeSide.LEFT, mirror = false))
        assertEquals(EdgeSide.RIGHT, stripSidesToKeepClear(EdgeSide.LEFT, mirror = true))
        assertEquals(EdgeSide.LEFT, stripSidesToKeepClear(EdgeSide.RIGHT, mirror = true))
        // Both edges can put the strip on either side, mirrored or not.
        assertEquals(EdgeSide.BOTH, stripSidesToKeepClear(EdgeSide.BOTH, mirror = false))
        assertEquals(EdgeSide.BOTH, stripSidesToKeepClear(EdgeSide.BOTH, mirror = true))
    }

    @Test
    fun `the resting side follows the mirror when one edge is in use`() {
        assertEquals(EdgeSide.LEFT, stripRestingSide(EdgeSide.LEFT, mirror = false))
        assertEquals(EdgeSide.RIGHT, stripRestingSide(EdgeSide.LEFT, mirror = true))
        assertEquals(EdgeSide.LEFT, stripRestingSide(EdgeSide.RIGHT, mirror = true))
        assertEquals(EdgeSide.RIGHT, stripRestingSide(EdgeSide.BOTH, mirror = true))
    }
}
