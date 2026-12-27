// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.media

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationLinesTest {

    private fun line(key: String, userSerial: Long?, conversation: String? = null) = NotificationLine(
        key = key,
        text = key,
        intent = null,
        autoCancel = false,
        conversation = conversation,
        userSerial = userSerial,
    )

    private val lines = listOf(
        line("personal", 0),
        line("work", 10),
        line("everyone", null),
        line("pinned", 0, conversation = "app/chat"),
    )

    @Test
    fun `an app shows its own profile's lines, less its pinned chats`() {
        assertEquals(listOf("personal", "everyone"), appLines(lines, 0, setOf("app/chat")).map { it.key })
        assertEquals(listOf("work", "everyone"), appLines(lines, 10, setOf("app/chat")).map { it.key })
    }

    @Test
    fun `an unpinned chat stays with its app`() {
        assertEquals(listOf("personal", "everyone", "pinned"), appLines(lines, 0, emptySet()).map { it.key })
    }
}
