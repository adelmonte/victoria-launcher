// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.EntryKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMenuItemsTest {
    private fun menu(kind: EntryKind, appInfo: Boolean = false, removeFromFolder: Boolean = false) = hasAppMenuItems(
        kind, favorite = false, edit = false, appInfo = appInfo,
        moveToFolder = false, hide = false, removeFromFolder = removeFromFolder,
    )

    @Test
    fun `an app menu with every item switched off does not open`() {
        assertFalse(menu(EntryKind.APP))
        assertFalse(menu(EntryKind.SEARCH, appInfo = true))
    }

    @Test
    fun `an item that is left on or cannot be switched off keeps the menu`() {
        assertTrue(menu(EntryKind.APP, appInfo = true))
        assertTrue(menu(EntryKind.APP, removeFromFolder = true))
        assertTrue(menu(EntryKind.SHORTCUT))
        assertTrue(menu(EntryKind.PRIVATE_SPACE))
    }

    @Test
    fun `any one switchable item is enough to open the menu`() {
        fun only(item: Int) = hasAppMenuItems(
            EntryKind.APP, favorite = item == 0, edit = item == 1, appInfo = item == 2,
            moveToFolder = item == 3, hide = item == 4, removeFromFolder = false,
        )
        (0..4).forEach { assertTrue("item $it", only(it)) }
    }
}
