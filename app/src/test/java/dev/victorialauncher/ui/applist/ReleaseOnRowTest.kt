// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What sliding off the letters and letting go does on rows that are not apps. */
class ReleaseOnRowTest {
    private val row = AppListRow.TagGroup('F', listOf("Finance", "Food"))
    private val selected = mutableListOf<AppListRow.TagGroup>()
    private val folderRow =
        AppListRow.FolderRow(Folder("1", "Games", emptyList()), emptyList(), expanded = false)
    private val toggled = mutableListOf<AppListRow.FolderRow>()
    private var settingsOpened = false
    private val scrub = ScrubState().apply {
        appAt = { null }
        tagRowAt = { y -> row.takeIf { y == 1f } }
        selectTagRow = { selected += it }
        folderRowAt = { y -> folderRow.takeIf { y == 4f } }
        toggleFolderRow = { toggled += it }
        settingsAt = { y -> y == 2f }
        openSettings = { settingsOpened = true }
    }

    @Test fun aTagRowIsHighlightedAndSelected() {
        assertEquals(rowKey(row), scrub.hoverAt(1f))
        assertTrue(scrub.releaseAt(1f))
        assertEquals(listOf(row), selected)
        assertFalse(settingsOpened)
    }

    @Test fun aFolderRowIsHighlightedAndOpened() {
        assertEquals(rowKey(folderRow), scrub.hoverAt(4f))
        assertTrue(scrub.releaseAt(4f))
        assertEquals(listOf(folderRow), toggled)
        assertEquals(emptyList<AppListRow.TagGroup>(), selected)
        assertFalse(settingsOpened)
    }

    @Test fun theSettingsRowStillOpens() {
        assertTrue(scrub.releaseAt(2f))
        assertTrue(settingsOpened)
        assertEquals(emptyList<AppListRow.TagGroup>(), selected)
    }

    @Test fun nothingUnderTheFingerIsLeftToCloseTheList() {
        assertNull(scrub.hoverAt(3f))
        assertFalse(scrub.releaseAt(3f))
    }
}
