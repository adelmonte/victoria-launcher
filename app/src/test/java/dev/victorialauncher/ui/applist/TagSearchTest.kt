// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagSearchTest {

    @Test
    fun `no tag is acted on while an app matches`() {
        assertEquals(emptyList<String>(), tagsToOffer(listOf("Work"), anyAppMatches = true))
        assertEquals(emptyList<String>(), tagsToOffer(listOf("Work", "Workout"), anyAppMatches = true))
    }

    @Test
    fun `matching tags are offered when no app matches`() {
        assertEquals(listOf("Work"), tagsToOffer(listOf("Work"), anyAppMatches = false))
        assertEquals(listOf("Work", "Workout"), tagsToOffer(listOf("Work", "Workout"), anyAppMatches = false))
        assertEquals(emptyList<String>(), tagsToOffer(emptyList(), anyAppMatches = false))
    }

    @Test
    fun `an app matches by name package or nickname`() {
        assertTrue(appMatchesQuery("Gallery", "com.example.photos", null, "ga"))
        assertTrue(appMatchesQuery("設定", "com.android.settings", null, "Settings"))
        assertTrue(appMatchesQuery("Signal", "org.thoughtcrime.securesms", "chat", "cha"))
        assertFalse(appMatchesQuery("Calendar", "com.example.calendar", null, "work"))
    }

    @Test
    fun `parents of an assigned tag are selectable`() {
        assertEquals(
            setOf("work", "work/client", "work/client/a", "games"),
            selectableTagKeys(listOf("Work / Client/A", "Games")),
        )
        assertEquals(emptySet<String>(), selectableTagKeys(listOf("", " / ")))
    }

    @Test
    fun `only tags that narrow to something are stacked`() {
        val apps = listOf("Office, Mail", "Office/Remote", "Games Fun")
        val tags = listOf("Games Fun", "Mail", "Office", "Office/Remote")
        assertEquals(tags, stackableTags(tags, emptyList(), apps))
        assertEquals(listOf("Mail", "Office/Remote"), stackableTags(tags, listOf("office"), apps))
        // The parent of a chosen tag adds nothing.
        assertEquals(emptyList<String>(), stackableTags(tags, listOf("Office/Remote"), apps))
    }

    @Test
    fun `a tag chosen by its alias is not offered again`() {
        val aliases = mapOf("office" to listOf("Job"))
        assertEquals(
            emptyList<String>(),
            stackableTags(listOf("Office"), listOf("Job"), listOf("Office"), aliases, setOf("office")),
        )
    }

    @Test
    fun `only a tag that has just gone is dropped from the selection`() {
        assertEquals(
            listOf("Work", "Missing"),
            withoutRemovedTags(listOf("Work", "Old", "Missing"), setOf("work", "old"), setOf("work")),
        )
    }
}
