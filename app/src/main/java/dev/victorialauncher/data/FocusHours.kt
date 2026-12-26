// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * A stretch of the week focus hours are on. A window that ends at or before its start runs past
 * midnight, and [days] are the days it starts on; the same start and end is the whole day round.
 *
 * Not a [ContextRule]: those say what the phone is connected to and are watched as flows of
 * that, with no notion of the clock. The Wi-Fi side of focus hours does use them.
 */
data class FocusWindow(val days: Set<DayOfWeek>, val startMinute: Int, val endMinute: Int) {

    fun holds(now: LocalDateTime): Boolean {
        val minute = now.toLocalTime().toSecondOfDay() / 60
        val today = now.dayOfWeek in days
        return if (startMinute < endMinute) {
            today && minute >= startMinute && minute < endMinute
        } else {
            (today && minute >= startMinute) || (now.dayOfWeek - 1L in days && minute < endMinute)
        }
    }

    fun encode(): String = days.sorted().joinToString(",") { it.value.toString() } + "|$startMinute|$endMinute"

    companion object {
        private const val MINUTES_A_DAY = 24 * 60

        fun parse(raw: String): FocusWindow? {
            val parts = raw.split('|')
            if (parts.size != 3) return null
            val days = parts[0].split(',').mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }
                .map { DayOfWeek.of(it) }.toSet()
            val start = parts[1].toIntOrNull()?.takeIf { it in 0 until MINUTES_A_DAY }
            val end = parts[2].toIntOrNull()?.takeIf { it in 0 until MINUTES_A_DAY }
            return if (days.isEmpty() || start == null || end == null) null else FocusWindow(days, start, end)
        }

        fun parseAll(raw: String?): List<FocusWindow> = raw?.split('\n')?.mapNotNull(::parse).orEmpty()

        fun encodeAll(windows: List<FocusWindow>): String = windows.joinToString("\n") { it.encode() }
    }
}

/** The next time after [now] that any window starts or ends, or null when there are none. */
fun nextFocusBoundary(windows: List<FocusWindow>, now: LocalDateTime): LocalDateTime? =
    // Yesterday for a window still running past midnight, and a week ahead for a weekly one.
    (-1L..7L).flatMap { offset ->
        val date = now.toLocalDate().plusDays(offset)
        windows.filter { date.dayOfWeek in it.days }.flatMap { window ->
            val endDate = if (window.startMinute < window.endMinute) date else date.plusDays(1)
            listOf(
                date.atTime(LocalTime.ofSecondOfDay(window.startMinute * 60L)),
                endDate.atTime(LocalTime.ofSecondOfDay(window.endMinute * 60L)),
            )
        }
    }.filter { it.isAfter(now) }.minOrNull()

/** The packages held back right now: the distracting ones, while a window or a network holds. */
fun focusHeldPackages(enabled: Boolean, active: Boolean, distracting: Set<String>): Set<String> =
    if (enabled && active) distracting else emptySet()
