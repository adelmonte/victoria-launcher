// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PassingRowsTest {
    private fun keep(previous: String, current: String, passing: String) = keepLeaving(
        previous.map { it.toString() },
        current.map { it.toString() },
        { it },
        passing.mapTo(HashSet()) { it.toString() },
    ).joinToString("")

    @Test
    fun `a passing row that left stays where it was`() {
        assertEquals("abc", keep("abc", "ac", "b"))
        assertEquals("abc", keep("abc", "bc", "a"))
        assertEquals("abcd", keep("abcd", "ad", "bc"))
    }

    @Test
    fun `any other row that left is dropped at once`() {
        assertEquals("ac", keep("abc", "ac", ""))
    }

    @Test
    fun `new rows and order come from the current list`() {
        // The one leaving follows the row it sat under.
        assertEquals("cxab", keep("abc", "cxa", "b"))
    }
}
