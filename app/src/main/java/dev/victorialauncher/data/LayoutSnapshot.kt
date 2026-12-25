// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences

/** What edit layout can change, as stored. A key with no entry was not set at all. */
typealias LayoutSnapshot = Map<Preferences.Key<*>, Any>

fun Preferences.layoutSnapshot(keys: Collection<Preferences.Key<*>>): LayoutSnapshot =
    asMap().filterKeys { it in keys }

/** Puts [keys] back exactly as [snapshot] had them, unset ones included, and touches no other. */
@Suppress("UNCHECKED_CAST")
fun MutablePreferences.restoreLayout(keys: Collection<Preferences.Key<*>>, snapshot: LayoutSnapshot) {
    keys.forEach { remove(it as Preferences.Key<Any>) }
    snapshot.forEach { (key, value) -> set(key as Preferences.Key<Any>, value) }
}
