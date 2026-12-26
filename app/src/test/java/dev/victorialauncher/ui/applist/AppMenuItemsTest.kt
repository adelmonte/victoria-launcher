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
}
