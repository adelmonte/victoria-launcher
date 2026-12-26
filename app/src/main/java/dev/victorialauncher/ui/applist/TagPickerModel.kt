// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import dev.victorialauncher.data.tagKey
import dev.victorialauncher.data.tagMatchesSelection
import dev.victorialauncher.data.tagSearchNames

/** More tags than this and the picker offers a field to narrow them by. */
internal const val TAG_FILTER_THRESHOLD = 12

/**
 * How many of the [listed] apps each of the [tags] would show, keyed by tagKey. An app counts
 * once for a tag however many of its sub-tags it carries.
 */
internal fun tagAppCounts(
    tags: List<String>,
    searchTags: Map<String, String>,
    listed: Set<String>,
): Map<String, Int> {
    val carried = searchTags.filterKeys { it in listed }.values.map { parseSearchTags(it) }
    return tags.associate { tag ->
        tagKey(tag) to carried.count { own -> own.any { tagMatchesSelection(it, tag) } }
    }
}

/**
 * The picker's chips: the tags that were [pinned] (selected when it opened) lead, the rest keep
 * their order. Ticking one does not move it, which would pull the chips from under the finger.
 * A [selected] tag no app carries any more, out of a saved folder, is listed so it can be
 * unticked.
 */
internal fun tagPickerOrder(tags: List<String>, selected: List<String>, pinned: List<String>): List<String> {
    val known = tags.mapTo(mutableSetOf()) { tagKey(it) }
    val pinnedKeys = pinned.mapTo(mutableSetOf()) { tagKey(it) }
    val missing = selected.filter { tagKey(it) !in known }
    return missing + tags.sortedBy { tagKey(it) !in pinnedKeys }
}

/** The [tags] whose name or another name of theirs holds what was typed. */
internal fun tagsNamed(tags: List<String>, query: String, aliases: Map<String, List<String>>): List<String> {
    val term = query.trim()
    if (term.isEmpty()) return tags
    return tags.filter { tag -> tagSearchNames(tag, aliases).any { it.contains(term, ignoreCase = true) } }
}
