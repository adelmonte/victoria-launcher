// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UsageNudgeDismissalTest {

    private val today = LocalDate.of(2026, 3, 2)

    @Test
    fun `a dismissal lasts the day it was made on`() {
        val dismissals = withDismissal(emptySet(), "app", today)
        assertTrue(isDismissed(dismissals, "app", today))
        assertFalse(isDismissed(dismissals, "other", today))
        assertFalse(isDismissed(dismissals, "app", today.plusDays(1)))
    }

    @Test
    fun `earlier days are dropped as a new one is added`() {
        assertEquals(
            setOf("a|2026-03-02", "b|2026-03-02"),
            withDismissal(setOf("old|2026-03-01", "a|2026-03-02"), "b", today),
        )
    }
}
