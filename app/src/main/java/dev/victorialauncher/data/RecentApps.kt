// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

/** Where an empty search gets its recently used apps from. */
enum class RecentAppsSource {
    /** Android's usage history, which needs usage access. */
    ANYWHERE,

    /** Only what this launcher started itself. */
    LAUNCHER,
}

/** How many an empty search lists. */
const val RECENT_SEARCH_COUNT = 8

/** How many launches are remembered: well past the count, as home screen apps are left out. */
private const val RECENT_LAUNCHES_KEPT = 20

/** [recent], newest first, with [key] moved or added to the front. */
internal fun withRecentLaunch(recent: List<String>, key: String): List<String> =
    (listOf(key) + (recent - key)).take(RECENT_LAUNCHES_KEPT)

/** The source to read: usage history can only be read with access to it. */
internal fun recentSource(chosen: RecentAppsSource, hasUsageAccess: Boolean): RecentAppsSource =
    if (hasUsageAccess) chosen else RecentAppsSource.LAUNCHER

/** The packages something was resumed in, the latest first. [events] are in time order. */
internal fun packagesByLastResume(events: List<UsageEvent>): List<String> {
    val last = LinkedHashSet<String>()
    events.forEach {
        if (it.type != ACTIVITY_RESUMED) return@forEach
        // Removed first, or the set would keep the place of the earlier resume.
        last.remove(it.packageName)
        last.add(it.packageName)
    }
    return last.toList().asReversed()
}

/**
 * One row's key for each of [packages] that has a row at all. Where a package has several,
 * [mainKey] says which is its main one.
 */
internal fun packageEntryKeys(
    packages: List<String>,
    keysByPackage: Map<String, List<String>>,
    mainKey: (String) -> String?,
): List<String> = packages.mapNotNull { name ->
    val keys = keysByPackage[name] ?: return@mapNotNull null
    keys.singleOrNull() ?: mainKey(name)?.takeIf { it in keys } ?: keys.first()
}

/** The first [limit] of [recent] that can be listed and are not in [excluded]. */
internal fun shownRecentKeys(
    recent: List<String>,
    excluded: Set<String>,
    listable: (String) -> Boolean,
    limit: Int = RECENT_SEARCH_COUNT,
): List<String> = recent.asSequence()
    .distinct()
    .filter { it !in excluded && listable(it) }
    .take(limit)
    .toList()
