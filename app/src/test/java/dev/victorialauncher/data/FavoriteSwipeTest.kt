// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteSwipeTest {
    private val compose = SwipeAction.Shortcut("compose")
    private val openB = SwipeAction.OpenApp("b/.Main")

    @Test
    fun `an action survives being stored`() {
        assertEquals(compose, SwipeAction.decode(compose.encode()))
        assertEquals(openB, SwipeAction.decode(openB.encode()))
        // A publisher chooses the id, so it may look like anything.
        val odd = SwipeAction.Shortcut("app:x/y")
        assertEquals(odd, SwipeAction.decode(odd.encode()))
    }

    @Test
    fun `nothing stored or unreadable is the popup`() {
        assertNull(SwipeAction.decode(null))
        assertNull(SwipeAction.decode("dial:123"))
        assertNull(SwipeAction.decode("shortcut:"))
    }

    @Test
    fun `a target that is gone falls back to the popup`() {
        assertEquals(compose, usableSwipeAction(compose, listOf("compose"), emptySet()))
        assertNull(usableSwipeAction(compose, emptyList(), emptySet()))
        assertEquals(openB, usableSwipeAction(openB, emptyList(), setOf("b/.Main")))
        assertNull(usableSwipeAction(openB, emptyList(), emptySet()))
        assertNull(usableSwipeAction(null, listOf("compose"), setOf("b/.Main")))
    }

    @Test
    fun `both the favorite and the app it opens are named`() {
        val actions = mapOf("a/.Main" to openB.encode(), "c/.Main" to compose.encode())
        assertEquals(listOf("a/.Main", "c/.Main", "b/.Main"), swipeActionKeys(actions))
    }

    @Test
    fun `a renamed activity is followed on both sides`() {
        val actions = mapOf("a/.Old" to compose.encode(), "c/.Main" to SwipeAction.OpenApp("b/.Old").encode())
        val moves = mapOf("a/.Old" to "a/.New", "b/.Old" to "b/.New")
        assertEquals(
            mapOf("a/.New" to compose.encode(), "c/.Main" to SwipeAction.OpenApp("b/.New").encode()),
            followSwipeActions(actions, moves),
        )
    }

    @Test
    fun `the new key's own action wins`() {
        val actions = mapOf("a/.Old" to compose.encode(), "a/.New" to openB.encode())
        assertEquals(mapOf("a/.New" to openB.encode()), followSwipeActions(actions, mapOf("a/.Old" to "a/.New")))
    }

    @Test
    fun `a removed app takes its own action and the ones opening it`() {
        val actions = mapOf(
            "b/.Main" to compose.encode(),
            "a/.Main" to openB.encode(),
            "c/.Main" to compose.encode(),
        )
        assertEquals(mapOf("c/.Main" to compose.encode()), forgetSwipeActions(actions, "b/.Main"))
    }
}
