// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import org.junit.Assert.assertEquals
import org.junit.Test

class TagPickerModelTest {
    @Test fun countsListedAppsOncePerTag() {
        val tags = mapOf("a" to "Work/Mail, Work/Chat", "b" to "work", "hidden" to "Work", "c" to "Games")
        val counts = tagAppCounts(listOf("Work", "Work/Mail", "Travel"), tags, setOf("a", "b", "c"))
        assertEquals(mapOf("work" to 2, "work/mail" to 1, "travel" to 0), counts)
    }

    @Test fun tagsSelectedOnOpeningLeadAndTheRestKeepTheirOrder() {
        val tags = listOf("Auth", "Banking", "Food", "Work")
        assertEquals(
            listOf("Food", "Work", "Auth", "Banking"),
            tagPickerOrder(tags, selected = listOf("work"), pinned = listOf("work", "Food")),
        )
        // Ticked while open: stays where it was.
        assertEquals(tags, tagPickerOrder(tags, selected = listOf("Food"), pinned = emptyList()))
    }

    @Test fun aSelectedTagNoAppCarriesIsStillListed() {
        assertEquals(
            listOf("Gone", "Auth"),
            tagPickerOrder(listOf("Auth"), selected = listOf("Gone"), pinned = emptyList()),
        )
    }

    @Test fun narrowsByNameOrAlias() {
        val tags = listOf("Banking", "Food", "Work")
        val aliases = mapOf("banking" to listOf("Money"))
        assertEquals(listOf("Food"), tagsNamed(tags, " oo ", aliases))
        assertEquals(listOf("Banking"), tagsNamed(tags, "mon", aliases))
        assertEquals(tags, tagsNamed(tags, "", aliases))
    }
}
