// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.SuggestedApps
import dev.victorialauncher.data.suggestedRowKeys
import dev.victorialauncher.ui.applist.mainProfileKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** How often the suggestions are worked out again while the home screen stays in front. */
private const val SUGGESTION_REFRESH_MILLIS = 15 * 60 * 1000L

/**
 * The keys of the apps usually opened around now, likeliest first; none while the setting is
 * off. Worked out as the home screen comes to the front, and now and then while it stays there.
 */
@Composable
internal fun rememberUsualAppKeys(app: VictoriaApp, appsByKey: Map<String, AppInfo>): List<String> {
    val enabled by app.prefs.suggestedApps.collectAsState(initial = FeatureDefaults.SUGGESTED_APPS)
    val lifecycleOwner = LocalLifecycleOwner.current
    val keys by produceState(emptyList<String>(), enabled, appsByKey, lifecycleOwner) {
        if (!enabled) {
            value = emptyList()
            return@produceState
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = withContext(Dispatchers.IO) {
                    mainProfileKeys(app, SuggestedApps.usualNow(app), appsByKey)
                }
                delay(SUGGESTION_REFRESH_MILLIS)
            }
        }
    }
    return keys
}

/** [music]'s rows, followed by those of [usualKeys] that there is room for. */
internal fun withUsualApps(
    music: List<FavoriteEntry.App>,
    usualKeys: List<String>,
    favorites: List<FavoriteEntry>,
    appsByKey: Map<String, AppInfo>,
    hiddenApps: Set<String>,
    ownPackage: String,
): List<FavoriteEntry.App> = suggestedRowKeys(
    music = music.map { it.app.key },
    usual = usualKeys,
    onHome = favorites.mapTo(HashSet()) { it.token },
    hidden = hiddenApps,
    // Gone from the map is uninstalled or locked away. Our own package is the private space
    // row as much as the launcher.
    listable = { key -> appsByKey[key].let { it != null && it.packageName != ownPackage } },
).mapNotNull { key -> appsByKey[key]?.let { FavoriteEntry.App(it) } }
