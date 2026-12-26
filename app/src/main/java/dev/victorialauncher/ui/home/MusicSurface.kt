// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind

/**
 * The chosen music apps to show above the favorites while headphones are connected (#music
 * suggestion). Already-favorited apps are left where they are, so the list never grows a
 * duplicate; with the suggestion off there are none.
 */
fun surfaceMusicApps(
    favorites: List<FavoriteEntry>,
    musicKeys: Set<String>,
    appsByKey: Map<String, AppInfo>,
    active: Boolean,
    enabled: Boolean,
): List<FavoriteEntry.App> {
    if (!active || !enabled || musicKeys.isEmpty()) return emptyList()
    val existing = favorites.mapTo(HashSet()) { it.token }
    return musicKeys.mapNotNull { appsByKey[it] }
        .filter { it.kind == EntryKind.APP && existing.add(it.key) }
        .sortedBy { it.label.lowercase() }
        .map { FavoriteEntry.App(it) }
}
