// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoHistoryTest {
    private fun history() = UndoHistory(mapOf("a" to 0, "b" to 0))

    @Test
    fun `nothing to undo at the start`() {
        val history = history()
        assertFalse(history.canUndo)
        assertFalse(history.isChanged)
        assertNull(history.undo())
    }

    @Test
    fun `each change is a step back`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 0)
        history.record(mapOf("a" to 1, "b" to 1), 10)
        assertEquals(mapOf("a" to 1, "b" to 0), history.undo())
        assertEquals(mapOf("a" to 0, "b" to 0), history.undo())
        assertFalse(history.canUndo)
        assertFalse(history.isChanged)
    }

    @Test
    fun `a run of changes to one value is one step`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 1_000)
        history.record(mapOf("a" to 2, "b" to 0), 1_450)
        history.record(mapOf("a" to 3, "b" to 0), 1_505)
        assertEquals(mapOf("a" to 0, "b" to 0), history.undo())
        assertFalse(history.canUndo)
    }

    @Test
    fun `a later change to the same value is a step of its own`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 1_000)
        history.record(mapOf("a" to 2, "b" to 0), 5_000)
        assertEquals(mapOf("a" to 1, "b" to 0), history.undo())
    }

    @Test
    fun `what an undo writes back is not recorded`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 0)
        history.record(history.undo()!!, 10)
        assertFalse(history.canUndo)
    }

    @Test
    fun `a run that returns to where it began leaves no step`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 1_000)
        history.record(mapOf("a" to 0, "b" to 0), 1_100)
        assertFalse(history.canUndo)
        assertTrue(history.start == history.current)
    }

    @Test
    fun `a change right after a run returned can still be undone`() {
        val history = history()
        history.record(mapOf("a" to 1, "b" to 0), 1_000)
        history.record(mapOf("a" to 0, "b" to 0), 1_100)
        history.record(mapOf("a" to 1, "b" to 0), 1_200)
        assertEquals(mapOf("a" to 0, "b" to 0), history.undo())
    }

    @Test
    fun `a change from outside is in every state and is not a step`() {
        val history = UndoHistory(mapOf("order" to "a"))
        history.record(mapOf("order" to "b"), 0)
        history.amend { it + ("pinned" to "x") }
        assertEquals(mapOf("order" to "a", "pinned" to "x"), history.start)
        assertEquals(mapOf("order" to "a", "pinned" to "x"), history.undo())
        assertFalse(history.canUndo)
        assertFalse(history.isChanged)
    }
}
