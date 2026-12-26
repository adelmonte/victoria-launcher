// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ParsedPrefTest {

    /** The stored string and some other setting that changes beside it. */
    private data class Store(val text: String?, val other: Int = 0)

    @Test
    fun `a value is parsed once however often the rest of the store changes`() = runBlocking {
        val parsed = mutableListOf<String?>()
        val emitted = flowOf(Store(null), Store(null, 1), Store("a"), Store("a", 1), Store("a", 2), Store("b", 2))
            .parsed({ it.text }) { text ->
                parsed += text
                text.orEmpty()
            }
            .toList()

        assertEquals(listOf(null, "a", "b"), parsed)
        assertEquals(listOf("", "a", "b"), emitted)
    }

    @Test
    fun `different text that parses the same is not emitted again`() = runBlocking {
        val emitted = flowOf(Store(null), Store(""), Store("a")).parsed({ it.text }) { it.orEmpty() }.toList()

        assertEquals(listOf("", "a"), emitted)
    }

    @Test
    fun `parsing is off the collecting thread`() = runBlocking {
        var parsedOn: Thread? = null
        flowOf(Store("a")).parsed({ it.text }, Dispatchers.Default) { parsedOn = Thread.currentThread() }.toList()

        assertNotNull(parsedOn)
        assertNotEquals(Thread.currentThread(), parsedOn)
    }
}
