// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.content.Context
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** How many suggested rows there are at most, music suggestions included. */
const val SUGGESTED_ROWS = 3

/** How far back the usage history is asked for. The system may keep less of it. */
private const val HISTORY_DAYS = 28L

/** An app opened around this hour on fewer days than this was a one-off, not a habit. */
private const val MIN_DAYS = 2

private const val HOUR_WEIGHT = 2
private const val NEIGHBOUR_WEIGHT = 1

/**
 * Which days each package was opened on, by weekday or weekend and hour of day. One bit per
 * day, so that opening an app ten times in one sitting counts the same as opening it once.
 */
internal class UsageHistogram(private val days: Map<String, LongArray>) {

    /** The packages usually opened at [now]'s time of day, the likeliest first. */
    fun rankedAt(now: LocalDateTime): List<String> {
        val offset = if (isWeekend(now.toLocalDate())) 24 else 0
        fun hour(shift: Int) = offset + (now.hour + shift + 24) % 24
        return days.mapNotNull { (name, hours) ->
            val here = hours[hour(0)]
            val before = hours[hour(-1)]
            val after = hours[hour(1)]
            if ((here or before or after).countOneBits() < MIN_DAYS) return@mapNotNull null
            val score = HOUR_WEIGHT * here.countOneBits() +
                NEIGHBOUR_WEIGHT * (before.countOneBits() + after.countOneBits())
            name to score
        }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { it.first }
    }
}

private fun isWeekend(date: LocalDate): Boolean =
    date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

/**
 * The histogram of [events], in time order, from the days before [today]. A resume counts as
 * the app being opened only when something else was in front before it: moving between an
 * app's own screens resumes it again and again.
 */
internal fun usageHistogram(events: List<UsageEvent>, today: LocalDate, zone: ZoneId): UsageHistogram {
    val days = HashMap<String, LongArray>()
    var front: String? = null
    for (event in events) {
        if (event.type != ACTIVITY_RESUMED || event.packageName == front) continue
        front = event.packageName
        val at = Instant.ofEpochMilli(event.time).atZone(zone)
        val age = today.toEpochDay() - at.toLocalDate().toEpochDay()
        if (age !in 1..HISTORY_DAYS) continue
        val hour = at.hour + if (isWeekend(at.toLocalDate())) 24 else 0
        val hours = days.getOrPut(event.packageName) { LongArray(48) }
        hours[hour] = hours[hour] or (1L shl (age - 1).toInt())
    }
    return UsageHistogram(days)
}

/**
 * The keys of the suggested rows: all of [music], which the user chose, then as many of
 * [usual] as there is room for that are not on the home screen already, hidden or unlistable.
 */
internal fun suggestedRowKeys(
    music: List<String>,
    usual: List<String>,
    onHome: Set<String>,
    hidden: Set<String>,
    listable: (String) -> Boolean,
): List<String> = music + shownRecentKeys(
    usual,
    excluded = hidden + onHome + music,
    listable = listable,
    limit = (SUGGESTED_ROWS - music.size).coerceAtLeast(0),
)

/** The packages usually opened around now, read from this profile's usage history. */
object SuggestedApps {
    // Only finished days are counted, so what was read holds until the date changes.
    @Volatile
    private var cached: Pair<Pair<LocalDate, ZoneId>, UsageHistogram>? = null

    /** Reads the history at most once a day: call off the main thread. Empty without access. */
    fun usualNow(context: Context): List<String> {
        if (!UsageWatcher.hasPermission(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        val today = now.toLocalDate()
        val day = today to zone
        cached?.takeIf { it.first == day }?.let { return it.second.rankedAt(now) }
        val events = UsageWatcher.resumes(
            context,
            since = today.minusDays(HISTORY_DAYS).atStartOfDay(zone).toInstant().toEpochMilli(),
            until = today.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        val histogram = usageHistogram(events, today, zone)
        // Nothing read may be a passing failure, so it is asked for again next time.
        if (events.isNotEmpty()) cached = day to histogram
        return histogram.rankedAt(now)
    }
}
