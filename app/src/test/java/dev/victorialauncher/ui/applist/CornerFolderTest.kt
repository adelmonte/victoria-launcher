// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.folderToken
import org.junit.Assert.assertEquals
import org.junit.Test

class CornerFolderTest {

    private val inner = Folder("inner", "Inner", emptyList())
    private val outer = Folder("outer", "Outer", listOf(folderToken("inner")))
    private val other = Folder("other", "Other", emptyList())
    private val folders = listOf(inner, outer, other)

    @Test
    fun `a list that shows folders lists them all`() {
        assertEquals(folders, listedFolders(folders, showFolders = true, cornerFolder = "outer"))
    }

    @Test
    fun `a list without folders lists none of them`() {
        assertEquals(emptyList<Folder>(), listedFolders(folders, showFolders = false, cornerFolder = null))
    }

    @Test
    fun `the corner button's folder is listed with the ones inside it`() {
        assertEquals(listOf(inner, outer), listedFolders(folders, showFolders = false, cornerFolder = "outer"))
    }

    @Test
    fun `its row is listed even with no apps, and found once open`() {
        val model = buildAppListModel(
            apps = emptyList(),
            hidden = emptySet(),
            displayName = { it.label },
            folders = listOf(outer),
            expandedFolders = setOf("outer"),
            keptFolder = "outer",
        )
        val row = model.openFolderRow("outer")
        assertEquals("outer", (model.rows[row] as AppListRow.FolderRow).folder.id)
        assertEquals(-1, model.openFolderRow("other"))
    }

    @Test
    fun `a closed folder row is not one to scroll to yet`() {
        val model = buildAppListModel(
            apps = emptyList(),
            hidden = emptySet(),
            displayName = { it.label },
            folders = listOf(outer),
            keptFolder = "outer",
        )
        assertEquals(-1, model.openFolderRow("outer"))
    }
}
