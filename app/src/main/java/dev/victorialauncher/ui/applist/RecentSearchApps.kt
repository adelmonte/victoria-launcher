// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.RecentAppsSource
import dev.victorialauncher.data.UsageWatcher
import dev.victorialauncher.data.packageEntryKeys
import dev.victorialauncher.data.recentSource
import dev.victorialauncher.data.shownRecentKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** How far back the usage history is read. */
private const val RECENT_WINDOW_MILLIS = 7 * 24 * 60 * 60 * 1000L

/**
 * The apps an empty search lists, newest first; none while the setting is off. Read once as
 * the search opens ([open]), so nothing moves under a finger while it is up.
 */
@Composable
internal fun rememberRecentSearchApps(
    app: VictoriaApp,
    open: Boolean,
    appsByKey: Map<String, AppInfo>,
    hiddenApps: Set<String>,
    homeKeys: Set<String>,
): List<AppInfo> {
    val enabled by app.prefs.recentsInSearch.collectAsState(initial = FeatureDefaults.RECENTS_IN_SEARCH)
    val currentApps by rememberUpdatedState(appsByKey)
    val recent by produceState(emptyList<String>(), open, enabled) {
        // Dropped on close, or the last opening's apps would show until this one's are read.
        value = emptyList()
        if (open && enabled) value = withContext(Dispatchers.IO) { readRecentKeys(app, currentApps) }
    }
    return remember(recent, appsByKey, hiddenApps, homeKeys) {
        shownRecentKeys(
            recent,
            excluded = hiddenApps + homeKeys,
            // Gone from the map is uninstalled or locked away. Our own package is the
            // private space row as much as the launcher.
            listable = { key -> appsByKey[key].let { it != null && it.packageName != app.packageName } },
        ).mapNotNull { appsByKey[it] }
    }
}

private suspend fun readRecentKeys(app: VictoriaApp, appsByKey: Map<String, AppInfo>): List<String> {
    val source = recentSource(app.prefs.recentsInSearchSource.first(), UsageWatcher.hasPermission(app))
    if (source == RecentAppsSource.LAUNCHER) return app.prefs.recentLaunches.first()
    val packages = UsageWatcher.recentPackages(app, System.currentTimeMillis() - RECENT_WINDOW_MILLIS)
    return mainProfileKeys(app, packages, appsByKey)
}

/** The row of each of [packages] in the main profile, for those that have one. */
internal fun mainProfileKeys(context: Context, packages: List<String>, appsByKey: Map<String, AppInfo>): List<String> {
    // The history is this profile's alone, so its packages name this profile's rows.
    val keysByPackage = appsByKey.values
        .filter { it.kind == EntryKind.APP && it.userSerial == 0L }
        .groupBy({ it.packageName }, { it.key })
    return packageEntryKeys(packages, keysByPackage) { name ->
        context.packageManager.getLaunchIntentForPackage(name)?.component?.flattenToString()
    }
}
