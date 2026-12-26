// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagFolderTest {

    @Test
    fun `tag folders round-trip through JSON`() {
        val folders = listOf(
            TagFolder("1", "Work", listOf("work", "urgent")),
            TagFolder("2", "Fun", listOf("games")),
        )
        assertEquals(folders, tagFoldersFromJson(tagFoldersToJson(folders)))
    }

    @Test
    fun `malformed or incomplete tag folders are ignored`() {
        assertTrue(tagFoldersFromJson(null).isEmpty())
        assertTrue(tagFoldersFromJson("").isEmpty())
        assertTrue(tagFoldersFromJson("{not json").isEmpty())
        val restored = tagFoldersFromJson(
            """[{"name":"No id","tags":["a"]},{"id":"2","name":"Real","tags":["a","A"," b "]}]"""
        )
        assertEquals(listOf(TagFolder("2", "Real", listOf("a", "b"))), restored)
    }
}
