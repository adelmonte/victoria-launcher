// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.util.Locale

/** Normalizes a hierarchical tag path (`Parent/Child`) by trimming each segment. */
fun normalizeTagPath(raw: String): String =
    raw.split('/').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("/")

/** Case-insensitive comparison key for a tag path. */
fun tagKey(raw: String): String = normalizeTagPath(raw).lowercase(Locale.ROOT)

/** How many levels below the top-level a tag sits. */
fun tagDepth(raw: String): Int = normalizeTagPath(raw).count { it == '/' }

/**
 * Renames [tag] when it is [old] itself or sits below it, preserving the child path.
 * Unrelated tags come back unchanged.
 */
fun renameTagPath(tag: String, old: String, new: String): String {
    val normalized = normalizeTagPath(tag)
    val oldPath = normalizeTagPath(old)
    val oldKey = tagKey(oldPath)
    val newPath = normalizeTagPath(new)
    if (oldKey.isEmpty() || newPath.isEmpty()) return normalized
    val key = tagKey(normalized)
    if (key == oldKey) return newPath
    if (key.startsWith("$oldKey/")) {
        val depth = oldPath.split('/').size
        val rest = normalized.split('/').drop(depth).joinToString("/")
        return "$newPath/$rest"
    }
    return normalized
}

/** Whether [tag] is [selected] or one of its descendants. */
fun tagMatchesSelection(tag: String, selected: String): Boolean {
    val key = tagKey(tag)
    val selectedKey = tagKey(selected)
    if (selectedKey.isEmpty()) return false
    return key == selectedKey || key.startsWith("$selectedKey/")
}

/** Cleans a tag's alias list, dropping blanks, duplicates, and its own canonical name. */
fun cleanTagAliases(canonical: String, aliases: Collection<String>): List<String> {
    val own = tagKey(canonical)
    return aliases
        .map { normalizeTagPath(it) }
        .filter { it.isNotEmpty() && tagKey(it) != own }
        .distinctBy { tagKey(it) }
}

/** Maps a selected name, which may be an alias, to the canonical tag's comparison key. */
fun resolveTagKey(selected: String, aliases: Map<String, List<String>>): String {
    val key = tagKey(selected)
    if (aliases.containsKey(key)) return key
    return aliases.entries.firstOrNull { (_, names) ->
        names.any { tagKey(it) == key }
    }?.key ?: key
}

/** All names search can match a canonical tag by: the tag itself followed by its aliases. */
fun tagSearchNames(tag: String, aliases: Map<String, List<String>>): List<String> =
    listOf(tag) + aliases[tagKey(tag)].orEmpty()
