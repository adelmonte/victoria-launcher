// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.EntryKind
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
    fun `typing applies a tag only once its whole name is typed`() {
        val tags = listOf("Personal")
        // Pausing on the way to "Phone" must not take the search over.
        assertEquals(emptyList<String>(), tagsToApplyWhileTyping(tags, "p", emptyMap(), anyAppMatches = false))
        assertEquals(emptyList<String>(), tagsToApplyWhileTyping(tags, "pers", emptyMap(), anyAppMatches = false))
        assertEquals(tags, tagsToApplyWhileTyping(tags, "personal ", emptyMap(), anyAppMatches = false))
        assertEquals(emptyList<String>(), tagsToApplyWhileTyping(tags, "personal", emptyMap(), anyAppMatches = true))
    }

    @Test
    fun `a typed alias or last part of a path applies its tag`() {
        val aliases = mapOf("work/client" to listOf("acme"))
        assertEquals(listOf("Work/Client"), tagsToApplyWhileTyping(listOf("Work/Client"), "ACME", aliases, false))
        assertEquals(listOf("Work/Client"), tagsToApplyWhileTyping(listOf("Work/Client"), "client", aliases, false))
        assertEquals(emptyList<String>(), tagsToApplyWhileTyping(listOf("Work/Client"), "cli", aliases, false))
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

    @Test
    fun `a tag hit ranks below any hit on the app itself`() {
        val byName = appSearchRank("SoundCloud", "com.soundcloud.android", null, emptyList(), "so")
        val byPackage = appSearchRank("Player", "com.sonos.app", null, emptyList(), "so")
        val byTag = appSearchRank("Facebook", "com.facebook.katana", null, listOf("Social"), "so")
        assertTrue(byName < byPackage)
        assertTrue(byPackage < byTag)
        assertTrue(byTag < appSearchRank("Maps", "com.example.maps", null, emptyList(), "so"))
    }

    @Test
    fun `each tag name is ranked on its own`() {
        assertEquals(
            appSearchRank("Facebook", "com.facebook.katana", null, listOf("Social"), "so"),
            appSearchRank("Facebook", "com.facebook.katana", null, listOf("Friends", "Social"), "so"),
        )
    }

    @Test
    fun `an app menu with every item switched off does not open`() {
        fun menu(kind: EntryKind, appInfo: Boolean = false) = hasAppMenuItems(
            kind, favorite = false, edit = false, appInfo = appInfo,
            moveToFolder = false, hide = false, removeFromFolder = false,
        )
        assertFalse(menu(EntryKind.APP))
        assertTrue(menu(EntryKind.APP, appInfo = true))
        assertFalse(menu(EntryKind.SEARCH, appInfo = true))
        assertTrue(menu(EntryKind.SHORTCUT))
        assertTrue(menu(EntryKind.PRIVATE_SPACE))
    }

    @Test
    fun `a short query only matches the start of a tag's words`() {
        val tags = listOf("Office", "Work/Client", "Card Games")
        assertEquals(listOf("Card Games"), matchSearchTags("c", tags))
        assertEquals(listOf("Work/Client"), matchSearchTags("cl", tags))
        assertEquals(listOf("Card Games"), matchSearchTags("ga", tags))
        assertEquals(emptyList<String>(), matchSearchTags("ff", tags))
        assertEquals(listOf("Office"), matchSearchTags("ffi", tags))
        assertEquals(listOf("Office"), matchSearchTags("jo", tags, mapOf("office" to listOf("Day Job"))))
    }
}
