// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.cleanTagAliases
import dev.victorialauncher.data.normalizeTagPath
import dev.victorialauncher.data.renameTagPath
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

    @Test
    fun `query matches tags by exact prefix or substring`() {
        val tags = listOf("Work", "Workout", "Network", "Games")
        assertEquals(listOf("Work"), matchSearchTags("work", tags))
        assertEquals(listOf("Work", "Workout"), matchSearchTags("WO", tags))
        assertEquals(listOf("Network"), matchSearchTags("net", tags))
        assertEquals(listOf("Network"), matchSearchTags("ork", listOf("Network")))
        assertEquals(emptyList<String>(), matchSearchTags("", tags))
        assertEquals(emptyList<String>(), matchSearchTags("  ", tags))
        assertEquals(emptyList<String>(), matchSearchTags("zzz", tags))
    }

    @Test
    fun `parent tag matches descendants`() {
        assertTrue(searchTagsMatch("Work/Client A", listOf("Work")))
        assertTrue(searchTagsMatch("work/client a", listOf("WORK")))
        assertFalse(searchTagsMatch("Workshop", listOf("Work")))
    }

    @Test
    fun `alias query and selection resolve to canonical tag`() {
        val aliases = mapOf("health" to listOf("Workout"))
        assertEquals(listOf("Health"), matchSearchTags("workout", listOf("Health", "Medical"), aliases))
        assertTrue(searchTagsMatch("Health", listOf("Workout"), aliases))
        assertFalse(searchTagsMatch("Medical", listOf("Workout"), aliases))
    }

    @Test
    fun `tag paths normalize and subtree rename preserves children`() {
        assertEquals("Work/Client", normalizeTagPath(" Work / Client / "))
        assertEquals("Office/Client", renameTagPath("Work/Client", "Work", "Office"))
        assertEquals("Office", renameTagPath("work", "Work", "Office"))
        assertEquals("Workshop", renameTagPath("Workshop", "Work", "Office"))
        assertEquals(listOf("Job"), cleanTagAliases("Office", listOf(" Job ", "office", "JOB", "Office")))
    }
}
