// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui

import dev.victorialauncher.ui.common.unavailableDotArgb
import org.junit.Assert.assertEquals
import org.junit.Test

class UnavailableDotTest {

    @Test
    fun `a colored dot turns grey and fades`() {
        assertEquals(0x99363636.toInt(), unavailableDotArgb(0xFFFF0000.toInt()))
    }

    @Test
    fun `a grey dot only fades`() {
        assertEquals(0x999E9E9E.toInt(), unavailableDotArgb(0xFF9E9E9E.toInt()))
    }
}
