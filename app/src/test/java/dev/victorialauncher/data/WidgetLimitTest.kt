// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLimitTest {
    @Test
    fun `without the limit a stack always takes another`() {
        assertEquals(true, canAddWidget(count = 40, limited = false))
    }

    @Test
    fun `with the limit the stack stops at the cap`() {
        assertEquals(true, canAddWidget(count = MAX_STACKED_WIDGETS - 1, limited = true))
        assertEquals(false, canAddWidget(count = MAX_STACKED_WIDGETS, limited = true))
    }
}
