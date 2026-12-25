// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkedFoldersTest {

    private val tags = mapOf(
        "a" to "Work",
        "b" to "work/Client, Fun",
        "c" to "Workshop",
        "d" to "Work",
    )
    private val linked = Folder(id = "1", name = "W", apps = listOf("folder:2"), tag = "Work")
    private val ordered = listOf("d", "c", "b", "a")

    @Test
    fun `members are the tag's and its children's, in the given order, without hidden apps`() {
        val resolved = resolveLinkedFolder(linked, tags, ordered, hidden = setOf("d"))
        assertEquals(listOf("folder:2", "b", "a"), resolved.apps)
    }

    @Test
    fun `a folder with no tag is left alone`() {
        val plain = Folder(id = "1", name = "P", apps = listOf("c"))
        assertEquals(plain, resolveLinkedFolder(plain, tags, ordered, emptySet()))
    }

    @Test
    fun `unlinking keeps what was shown, and carriers out of sight after it`() {
        val unlinked = unlinkFolder(linked, tags, orderedKeys = listOf("b", "a"), hidden = emptySet())
        assertNull(unlinked.tag)
        assertEquals(listOf("folder:2", "b", "a", "d"), unlinked.apps)
    }

    @Test
    fun `renaming a tag takes linked folders along, children included`() {
        val child = linked.copy(id = "3", tag = "Work/Client")
        val other = linked.copy(id = "4", tag = "Workshop")
        val renamed = foldersAfterTagRename(listOf(linked, child, other), "Work", "Job")
        assertEquals(listOf("Job", "Job/Client", "Workshop"), renamed.map { it.tag })
    }

    @Test
    fun `deleting a tag turns its folders into normal ones with the same apps`() {
        val child = linked.copy(id = "3", apps = emptyList(), tag = "Work/Client")
        val other = linked.copy(id = "4", tag = "Fun")
        val after = foldersAfterTagDelete(listOf(linked, child, other), "Work", tags, ordered, emptySet())
        assertEquals(listOf(null, null, "Fun"), after.map { it.tag })
        assertEquals(listOf("folder:2", "d", "b", "a"), after[0].apps)
        assertEquals(listOf("b"), after[1].apps)
        assertEquals(other, after[2])
    }

    @Test
    fun `the tag is stored with the folder`() {
        assertEquals(listOf(linked), foldersFromJson(foldersToJson(listOf(linked))))
    }

    @Test
    fun `an export drops a link to a tag only another profile's apps have`() {
        val stored = """{"a":"Work","p|u10":"Secret"}"""
        val folders = foldersToJson(listOf(linked, linked.copy(id = "3", tag = "Secret")))
        val exported = stripPrivateSpaceFromExport(PREF_FOLDERS, folders, true, stored) as String
        assertEquals(listOf("Work", null), foldersFromJson(exported).map { it.tag })
    }
}
