// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class NowPlayingContentTest {
    @Test
    fun `without access the prompt takes the block unless only live sessions show`() {
        assertEquals(true, nowPlayingHasContent(enabled = true, live = false, listenerGranted = false, onlyLive = false))
        assertEquals(false, nowPlayingHasContent(enabled = true, live = false, listenerGranted = false, onlyLive = true))
    }

    @Test
    fun `with access only a live session fills it`() {
        for (onlyLive in listOf(false, true)) {
            assertEquals(true, nowPlayingHasContent(true, live = true, listenerGranted = true, onlyLive = onlyLive))
            assertEquals(false, nowPlayingHasContent(true, live = false, listenerGranted = true, onlyLive = onlyLive))
        }
    }

    @Test
    fun `switched off it never shows`() {
        assertEquals(false, nowPlayingHasContent(false, live = true, listenerGranted = false, onlyLive = false))
    }
}
