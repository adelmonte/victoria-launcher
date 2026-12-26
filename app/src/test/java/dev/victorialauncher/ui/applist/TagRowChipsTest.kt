// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tapping a tag row's chips, and the rows that stay while their tags filter the list. */
class TagRowChipsTest {
    private val games = AppListRow.TagGroup('G', listOf("Games", "Google"))
    private val work = AppListRow.TagGroup('W', listOf("Work"))
    private val full = AppListModel(listOf(games, work), listOf('G' to 0, 'W' to 1))
    private val results = AppListModel(listOf(AppListRow.Header("M")), listOf('M' to 0))

    @Test fun tappingChipsStacksTheirTagsAndTappingAgainDropsOne() {
        val both = toggledTags(toggledTags(emptyList(), "Games"), "Google")
        assertEquals(listOf("Games", "Google"), both)
        assertEquals(listOf("Google"), toggledTags(both, "games"))
    }

    @Test fun onlyTheRowsWithASelectedTagLeadTheResults() {
        val shown = results.withTagRowsOf(full, listOf("google"))
        assertEquals(listOf(games) + results.rows, shown.rows)
        assertEquals(listOf('M' to 1), shown.letterIndex)
    }

    @Test fun aTagWithNoRowLeavesTheResultsAlone() {
        assertEquals(results, results.withTagRowsOf(full, listOf("Travel")))
    }
}
