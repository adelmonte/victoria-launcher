// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagFilterTest {

    @Test
    fun `tags split on commas semicolons and newlines`() {
        assertEquals(listOf("work", "urgent", "games"), parseSearchTags("work, urgent; games"))
        assertEquals(listOf("one", "two"), parseSearchTags(" one \n two "))
        assertEquals(emptyList<String>(), parseSearchTags(null))
    }

    @Test
    fun `stacked tags all have to match`() {
        assertTrue(searchTagsMatch("Work, Urgent", listOf("work")))
        assertTrue(searchTagsMatch("Work, Urgent", listOf("urgent", "WORK")))
        assertFalse(searchTagsMatch("Work, Urgent", listOf("work", "games")))
        assertFalse(searchTagsMatch(null, listOf("work")))
    }

    @Test
    fun `no selected tags matches everything`() {
        assertTrue(searchTagsMatch(null, emptyList()))
    }
}
