// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.time.LocalDate
import java.util.Calendar

/**
 * Today's foreground time for the apps the usage breaker watches (#usage breaker).
 *
 * Usage access is a special permission the user grants by hand, so every read is guarded: with
 * it off the manager returns nothing and the breaker simply stays quiet rather than guessing.
 */
object UsageWatcher {

    /** Whether this app has been granted usage access. */
    fun hasPermission(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Sends the user to the system's own screen for granting usage access. */
    fun openAccessSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /** Foreground minutes today for [packages]; packages with no usage are left out. */
    fun todayMinutes(context: Context, packages: Set<String>): Map<String, Int> {
        if (packages.isEmpty() || !hasPermission(context)) return emptyMap()
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val now = System.currentTimeMillis()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        // Events rather than queryUsageStats: its daily buckets do not start at local midnight, and
        // a bucket that merely overlaps today brings yesterday evening's use along with it.
        val events = runCatching {
            val query = manager.queryEvents(start, now) ?: return@runCatching emptyList()
            val event = UsageEvents.Event()
            var previousTime: Long? = null
            buildList {
                while (query.getNextEvent(event)) {
                    val read = UsageEvent(
                        event.timeStamp, event.packageName, event.className.orEmpty(), event.eventType,
                    )
                    keptEvent(read, packages, previousTime)?.let { add(it) }
                    previousTime = read.time
                }
            }
        }.getOrDefault(emptyList())
        return foregroundMillis(events, start, now).mapValues { (it.value / 60_000L).toInt() }
    }

    /** Packages brought to the front since [since], the latest first. Empty without access. */
    fun recentPackages(context: Context, since: Long): List<String> =
        packagesByLastResume(resumes(context, since, System.currentTimeMillis()))

    /** Every activity resume between [since] and [until], in time order. Empty without access. */
    internal fun resumes(context: Context, since: Long, until: Long): List<UsageEvent> {
        if (!hasPermission(context)) return emptyList()
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        return runCatching {
            val query = manager.queryEvents(since, until) ?: return emptyList()
            val event = UsageEvents.Event()
            buildList {
                while (query.getNextEvent(event)) {
                    if (event.eventType != ACTIVITY_RESUMED) continue
                    add(UsageEvent(event.timeStamp, event.packageName, "", event.eventType))
                }
            }
        }.getOrDefault(emptyList())
    }

    /** Watched packages whose usage today has reached [limitMinutes]. */
    fun overLimit(context: Context, packages: Set<String>, limitMinutes: Int): Map<String, Int> {
        if (limitMinutes <= 0) return emptyMap()
        return todayMinutes(context, packages).filterValues { it >= limitMinutes }
    }

    /** An app's label from its package name, falling back to the package for anything gone. */
    fun appLabel(context: Context, packageName: String): String = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)
}

/** [dismissals] with [packageName]'s nudge put away for [today], and earlier days' dropped. */
internal fun withDismissal(dismissals: Set<String>, packageName: String, today: LocalDate): Set<String> =
    dismissals.filterTo(HashSet()) { it.endsWith("|$today") } + "$packageName|$today"

/** Whether [packageName]'s nudge has been put away for [today]. */
internal fun isDismissed(dismissals: Set<String>, packageName: String, today: LocalDate): Boolean =
    "$packageName|$today" in dismissals

/** The fields of a [UsageEvents.Event] that foreground time is worked out from. */
internal data class UsageEvent(val time: Long, val packageName: String, val activity: String, val type: Int)

// The values of ACTIVITY_RESUMED, ACTIVITY_PAUSED and ACTIVITY_STOPPED, spelled out because the
// names arrived in API 29; before it the first two were MOVE_TO_FOREGROUND and MOVE_TO_BACKGROUND.
internal const val ACTIVITY_RESUMED = 1
private const val PAUSED = 2
private const val STOPPED = 23
// Hidden constants, logged under the package "android".
private const val DEVICE_SHUTDOWN = 26
private const val DEVICE_STARTUP = 27

/**
 * What [foregroundMillis] needs of [event]: the watched packages' own, and the device going
 * down or coming up. A forced reboot logs no shutdown, so a startup is dated [previousTime],
 * the last thing logged before it, rather than counting the hours the phone was off.
 */
internal fun keptEvent(event: UsageEvent, packages: Set<String>, previousTime: Long?): UsageEvent? = when {
    event.type == DEVICE_STARTUP -> event.copy(time = previousTime ?: event.time)
    event.type == DEVICE_SHUTDOWN || event.packageName in packages -> event
    else -> null
}

/**
 * Time each package spent in front between [start] and [now], from [events] in time order.
 *
 * A package is in front while any of its activities is resumed. Activities are told apart
 * because moving between two of them stops the old one only after the new one has resumed.
 * The device shutting down or starting up ends everything: an app in front then gets no pause.
 */
internal fun foregroundMillis(events: List<UsageEvent>, start: Long, now: Long): Map<String, Long> {
    val total = HashMap<String, Long>()
    val resumed = HashMap<String, MutableSet<String>>()
    val since = HashMap<String, Long>()
    // The stop that follows a pause says nothing new, and by then the same activity class may
    // have been resumed again, so it must not end that.
    val awaitingStop = HashMap<Pair<String, String>, Int>()
    val seen = HashSet<String>()
    fun count(packageName: String, millis: Long) {
        total[packageName] = (total[packageName] ?: 0L) + millis
    }
    fun countOpen(until: Long) {
        resumed.forEach { (name, open) -> if (open.isNotEmpty()) count(name, until - since.getValue(name)) }
    }
    for (event in events) {
        if (event.type == DEVICE_SHUTDOWN || event.type == DEVICE_STARTUP) {
            countOpen(event.time)
            resumed.clear()
            awaitingStop.clear()
            continue
        }
        if (event.type != ACTIVITY_RESUMED && event.type != PAUSED && event.type != STOPPED) continue
        val name = event.packageName
        val first = seen.add(name)
        val open = resumed.getOrPut(name) { mutableSetOf() }
        if (event.type == ACTIVITY_RESUMED) {
            if (open.isEmpty()) since[name] = event.time
            open += event.activity
            continue
        }
        val activity = name to event.activity
        val pending = awaitingStop[activity] ?: 0
        if (event.type == STOPPED && pending > 0) {
            awaitingStop[activity] = pending - 1
            continue
        }
        if (event.type == PAUSED) awaitingStop[activity] = pending + 1
        if (open.remove(event.activity)) {
            if (open.isEmpty()) count(name, event.time - since.getValue(name))
        } else if (first && event.type == PAUSED) {
            // Already in front when the day began.
            count(name, event.time - start)
        }
    }
    countOpen(now)
    return total
}
