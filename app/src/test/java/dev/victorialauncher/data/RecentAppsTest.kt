// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentAppsTest {

    @Test
    fun `a launch goes to the front without repeating`() {
        assertEquals(listOf("b", "a", "c"), withRecentLaunch(listOf("a", "b", "c"), "b"))
        assertEquals(listOf("d", "a"), withRecentLaunch(listOf("a"), "d"))
    }

    @Test
    fun `only the last twenty launches are kept`() {
        val full = (1..20).map { "app$it" }
        val next = withRecentLaunch(full, "new")
        assertEquals(20, next.size)
        assertEquals("new", next.first())
        assertEquals("app19", next.last())
    }

    @Test
    fun `without usage access the launcher's own history is used`() {
        assertEquals(RecentAppsSource.LAUNCHER, recentSource(RecentAppsSource.ANYWHERE, hasUsageAccess = false))
        assertEquals(RecentAppsSource.ANYWHERE, recentSource(RecentAppsSource.ANYWHERE, hasUsageAccess = true))
        assertEquals(RecentAppsSource.LAUNCHER, recentSource(RecentAppsSource.LAUNCHER, hasUsageAccess = true))
    }

    @Test
    fun `packages are ordered by when they were last resumed`() {
        fun event(time: Long, name: String, type: Int = ACTIVITY_RESUMED) = UsageEvent(time, name, "", type)
        val events = listOf(event(1, "a"), event(2, "b"), event(3, "c"), event(4, "a"), event(5, "b", type = 2))
        assertEquals(listOf("a", "c", "b"), packagesByLastResume(events))
    }

    @Test
    fun `a package is listed once, by its main row`() {
        val keys = mapOf("a" to listOf("a/One"), "b" to listOf("b/One", "b/Two"), "c" to listOf("c/One", "c/Two"))
        val main = mapOf("b" to "b/Two", "c" to "c/Elsewhere")
        assertEquals(
            listOf("b/Two", "a/One", "c/One"),
            packageEntryKeys(listOf("b", "nothing", "a", "c"), keys) { main[it] },
        )
    }

    @Test
    fun `excluded and unlisted apps make room for older ones`() {
        assertEquals(
            listOf("c", "d"),
            shownRecentKeys(listOf("a", "b", "c", "c", "d", "e"), excluded = setOf("a"), listable = { it != "b" }, limit = 2),
        )
    }
}
