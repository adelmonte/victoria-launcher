// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

private const val HOME = "home"

class SuggestedAppsTest {
    // A Friday, so the days before it are weekdays back to Monday and then a weekend.
    private val today = LocalDate.of(2026, 1, 16)

    private fun at(daysAgo: Long, hour: Int, name: String, minute: Int = 0) = UsageEvent(
        today.minusDays(daysAgo).atTime(hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli(),
        name,
        "",
        ACTIVITY_RESUMED,
    )

    private fun rankedAsRead(hour: Int, events: List<UsageEvent>, date: LocalDate = today): List<String> =
        usageHistogram(events.sortedBy { it.time }, today, ZoneOffset.UTC)
            .rankedAt(LocalDateTime.of(date.year, date.month, date.dayOfMonth, hour, 30))

    /** [events] with the home screen in front before each, as when every one is opened from it. */
    private fun ranked(hour: Int, vararg events: UsageEvent, date: LocalDate = today): List<String> =
        rankedAsRead(hour, events.flatMap { listOf(it.copy(time = it.time - 1, packageName = HOME), it) }, date) - HOME

    @Test
    fun `this hour outweighs the hours beside it`() {
        val result = ranked(
            9,
            at(1, 8, "beside"), at(2, 8, "beside"),
            at(1, 9, "now"), at(2, 9, "now"),
        )
        assertEquals(listOf("now", "beside"), result)
    }

    @Test
    fun `an app opened on one day only is left out however often`() {
        val result = ranked(
            9,
            at(1, 9, "once"), at(1, 9, "other", 1), at(1, 9, "once", 2), at(1, 10, "other", 3),
            at(1, 10, "once", 4),
        )
        assertEquals(emptyList<String>(), result)
    }

    @Test
    fun `hours further off do not count`() {
        assertEquals(emptyList<String>(), ranked(9, at(1, 11, "later"), at(2, 11, "later")))
    }

    @Test
    fun `the hours wrap around midnight`() {
        assertEquals(listOf("night"), ranked(0, at(1, 23, "night"), at(2, 23, "night")))
    }

    @Test
    fun `weekends and weekdays are apart`() {
        // Five and six days back are the weekend.
        val events = arrayOf(at(1, 9, "work"), at(2, 9, "work"), at(5, 9, "rest"), at(6, 9, "rest"))
        assertEquals(listOf("work"), ranked(9, *events))
        assertEquals(listOf("rest"), ranked(9, *events, date = today.plusDays(1)))
    }

    @Test
    fun `moving within an app is not opening it again`() {
        // Resumed on two days, but the second only carries on from the first.
        assertEquals(emptyList<String>(), rankedAsRead(9, listOf(at(2, 9, "app"), at(1, 9, "app"))))
    }

    @Test
    fun `today and anything before the window are not counted`() {
        val result = ranked(9, at(0, 9, "today"), at(1, 9, "x"), at(29, 9, "today"), at(36, 9, "x"))
        assertEquals(emptyList<String>(), result)
    }

    @Test
    fun `room is filled after music without repeats or what home already has`() {
        val keys = suggestedRowKeys(
            music = listOf("music"),
            usual = listOf("music", "favorite", "hidden", "gone", "a", "b", "c"),
            onHome = setOf("favorite"),
            hidden = setOf("hidden"),
            listable = { it != "gone" },
        )
        assertEquals(listOf("music", "a", "b"), keys)
    }

    @Test
    fun `chosen music apps are never cut`() {
        val music = listOf("m1", "m2", "m3", "m4")
        assertEquals(music, suggestedRowKeys(music, listOf("a"), emptySet(), emptySet()) { true })
    }
}
