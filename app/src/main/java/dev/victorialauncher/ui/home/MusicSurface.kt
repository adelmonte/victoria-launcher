// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind

/**
 * The favorites with the chosen music apps moved to the top while headphones are connected
 * (#music suggestion). Already-favorited apps are left where they are, so the list never
 * grows a duplicate; with the suggestion off it is the plain list back.
 */
fun surfaceMusicApps(
    favorites: List<FavoriteEntry>,
    musicKeys: Set<String>,
    appsByKey: Map<String, AppInfo>,
    active: Boolean,
    enabled: Boolean,
): List<FavoriteEntry> {
    if (!active || !enabled || musicKeys.isEmpty()) return favorites
    val existing = favorites.mapTo(HashSet()) { it.token }
    val suggested = musicKeys.mapNotNull { appsByKey[it] }
        .filter { it.kind == EntryKind.APP && existing.add(it.key) }
        .sortedBy { it.label.lowercase() }
        .map { FavoriteEntry.App(it) }
    return if (suggested.isEmpty()) favorites else suggested + favorites
}
