// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SettledTest {
    private val movement = flow {
        emit(1)
        emit(2)
        delay(20)
        emit(3)
        delay(20)
        emit(4)
    }

    private fun collected(settleMillis: Long): List<Int> = runBlocking {
        buildList { movement.collectSettled(settleMillis) { add(it) } }
    }

    @Test
    fun `while moving only the first value and where it ends are handed on`() {
        assertEquals(listOf(1, 4), collected(settleMillis = 500))
    }

    @Test
    fun `with no settling time every value is handed on`() {
        assertEquals(listOf(1, 2, 3, 4), collected(settleMillis = 0))
    }
}
