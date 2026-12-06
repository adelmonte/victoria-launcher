// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMarkTest {

    private val rows = listOf(AppListRow.Header("A"), AppListRow.Header("B"), AppListRow.Header("Private"))

    @Test
    fun `a section after the letters gets the settings row a mark of its own`() {
        val model = AppListModel(rows, listOf('A' to 0, 'B' to 1), tailStart = 2).withSettingsMark()
        assertEquals(listOf('A', 'B', SETTINGS_LETTER), model.letters)
        assertEquals(SETTINGS_LETTER to 3, model.letterIndex.last())
    }

    @Test
    fun `nothing after the letters leaves the strip as it was`() {
        val model = AppListModel(rows, listOf('A' to 0, 'B' to 1, 'C' to 2))
        assertEquals(model, model.withSettingsMark())
    }
}
