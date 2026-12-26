// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import androidx.compose.ui.geometry.Rect
import dev.victorialauncher.data.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What sliding off the letters and letting go does on rows that are not apps. */
class ReleaseOnRowTest {
    private val chips = listOf(
        "Finance" to Rect(left = 0f, top = 0f, right = 100f, bottom = 48f),
        "Food" to Rect(left = 110f, top = 0f, right = 200f, bottom = 48f),
    )
    private val selected = mutableListOf<String>()
    private val folderRow =
        AppListRow.FolderRow(Folder("1", "Games", emptyList()), emptyList(), expanded = false)
    private val toggled = mutableListOf<AppListRow.FolderRow>()
    private var settingsOpened = false
    private val scrub = ScrubState().apply {
        appAt = { null }
        tagAt = { x, y -> if (y == 1f) nearestTag(x, y, chips) else null }
        selectTag = { selected += it }
        folderRowAt = { y -> folderRow.takeIf { y == 4f } }
        toggleFolderRow = { toggled += it }
        settingsAt = { y -> y == 2f }
        openSettings = { settingsOpened = true }
    }

    @Test fun theChipUnderTheFingerIsHighlightedAndSelected() {
        assertEquals(tagHoverKey("Food"), scrub.hoverAt(150f, 1f))
        assertTrue(scrub.releaseAt(150f, 1f))
        assertEquals(listOf("Food"), selected)
        assertFalse(settingsOpened)
    }

    @Test fun besideTheChipsTheNearestOneIsTaken() {
        assertEquals("Finance", nearestTag(104f, 20f, chips))
        assertEquals("Food", nearestTag(106f, 20f, chips))
        assertEquals("Food", nearestTag(900f, 20f, chips))
        assertNull(nearestTag(5f, 5f, emptyList()))
    }

    @Test fun aWrappedChipIsFoundByItsLine() {
        val wrapped = listOf(chips[0], "Food" to Rect(left = 0f, top = 48f, right = 90f, bottom = 96f))
        assertEquals("Finance", nearestTag(20f, 30f, wrapped))
        assertEquals("Food", nearestTag(20f, 70f, wrapped))
    }

    @Test fun aFolderRowIsHighlightedAndOpened() {
        assertEquals(rowKey(folderRow), scrub.hoverAt(0f, 4f))
        assertTrue(scrub.releaseAt(0f, 4f))
        assertEquals(listOf(folderRow), toggled)
        assertEquals(emptyList<String>(), selected)
        assertFalse(settingsOpened)
    }

    @Test fun theSettingsRowStillOpens() {
        assertTrue(scrub.releaseAt(0f, 2f))
        assertTrue(settingsOpened)
        assertEquals(emptyList<String>(), selected)
    }

    @Test fun nothingUnderTheFingerIsLeftToCloseTheList() {
        assertNull(scrub.hoverAt(0f, 3f))
        assertFalse(scrub.releaseAt(0f, 3f))
    }
}
