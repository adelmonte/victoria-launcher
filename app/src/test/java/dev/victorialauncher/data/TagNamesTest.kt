// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TagNamesTest {

    @Test
    fun `separators and runs of whitespace in a name become single spaces`() {
        assertEquals("Games Fun", normalizeTagPath("Games, Fun"))
        assertEquals("Games Fun/Old stuff", normalizeTagPath(" Games;\nFun / Old \t  stuff "))
        assertEquals("", normalizeTagPath(" , ; "))
    }

    @Test
    fun `a typed list is split before its names are normalized`() {
        assertEquals(listOf("work", "Old games", "fun"), splitTagList("work, Old   games;\nfun,"))
    }

    @Test
    fun `real tags include the parents of nested ones`() {
        assertEquals(setOf("work", "work/client", "games"), realTagKeys(listOf("Work/Client", "games")))
    }

    @Test
    fun `parents with no apps of their own are listed, directly above their children`() {
        assertEquals(
            listOf("Work", "Work/Chat", "Work/Mail", "Work old"),
            tagPathsOf(listOf("Work/Mail, Work old", "Work/Chat")),
        )
        assertEquals(listOf("work", "Work/Mail"), tagPathsOf(listOf("Work/Mail", "work", "work/Mail")))
    }

    @Test
    fun `only the tags of listed apps are shown`() {
        val tags = mapOf("a" to "Work/Mail", "gone" to "Secret, Work")
        assertEquals(listOf("Work", "Work/Mail"), listedTagNames(tags, setOf("a", "untagged")))
    }

    @Test
    fun `a new tag pre-ticked from an existing one is saved as an edit of it`() {
        assertEquals("Work", previousNameForSave("", "Work", "work"))
        assertEquals("", previousNameForSave("", "Work", ""))
        assertEquals("", previousNameForSave("", "Play", "work"))
        assertEquals("Work", previousNameForSave("Work", "Office", "work"))
    }

    @Test
    fun `pruning drops orphaned entries and aliases that name a real tag`() {
        val aliases = mapOf(
            "work" to listOf("Job", "Office"),
            "gone" to listOf("Old"),
            "games" to listOf("job"),
        )
        assertEquals(
            mapOf("work" to listOf("Office")),
            pruneTagAliases(aliases, setOf("work", "games", "job")),
        )
    }

    @Test
    fun `a real tag wins over another tag's alias`() {
        val aliases = mapOf("work" to listOf("Job"))
        assertEquals("work", resolveTagKey("job", aliases))
        assertEquals("job", resolveTagKey("Job", aliases, setOf("work", "job")))
    }

    @Test
    fun `an alias removed in the same save as a rename stays removed`() {
        val before = mapOf("work" to listOf("Job", "Gig"), "work/client" to listOf("Acme"))
        assertEquals(
            mapOf("office" to listOf("Gig"), "office/client" to listOf("Acme")),
            aliasesAfterSave(before, "Work", "Office", listOf("Gig")),
        )
        assertEquals(
            mapOf("office/client" to listOf("Acme")),
            aliasesAfterSave(before, "Work", "Office", emptyList()),
        )
    }

    @Test
    fun `renaming onto an existing tag keeps that tag's aliases`() {
        val before = mapOf("work" to listOf("Job"), "office" to listOf("Desk"))
        assertEquals(
            mapOf("office" to listOf("Desk", "Job")),
            aliasesAfterSave(before, "Work", "Office", listOf("Job")),
        )
    }

    @Test
    fun `an editor without an alias field keeps them through edits renames and merges`() {
        val before = mapOf("work" to listOf("Job"), "office" to listOf("Desk"))
        assertEquals(before, aliasesAfterSave(before, "Work", "work", null))
        assertEquals(before, aliasesAfterSave(before, "", "Work", null))
        assertEquals(
            mapOf("office" to listOf("Desk", "Job")),
            aliasesAfterSave(before, "Work", "Office", null),
        )
    }

    @Test
    fun `editing a tag in place replaces its aliases while a new tag merges them`() {
        val before = mapOf("work" to listOf("Job"))
        assertEquals(mapOf("work" to listOf("Gig")), aliasesAfterSave(before, "work", "work", listOf("Gig")))
        assertEquals(mapOf("work" to listOf("Job", "Gig")), aliasesAfterSave(before, "", "work", listOf("Gig")))
    }
}
