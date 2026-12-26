// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.util.Locale

// Tags are stored comma-joined and split on ',' and ';', so a name holding either would come
// back as two tags.
private val TAG_NAME_BREAKS = Regex("[,;\\s]+")

/** Normalizes a hierarchical tag path (`Parent/Child`) by cleaning each segment. */
fun normalizeTagPath(raw: String): String =
    raw.split('/')
        .map { it.replace(TAG_NAME_BREAKS, " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("/")

/** The tags in one app's stored value, or in what was typed into a comma-separated field. */
fun splitTagList(raw: String?): List<String> =
    raw.orEmpty()
        .split(',', ';', '\n')
        .map { normalizeTagPath(it) }
        .filter { it.isNotEmpty() }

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

/**
 * Every tag in the stored values plus each of their parents, which need no app of their own.
 * Sorted so that a tag's children follow it directly.
 */
fun tagPathsOf(tagValues: Collection<String>): List<String> {
    val tags = tagValues.flatMap { splitTagList(it) }
    val parents = tags.flatMap { tag ->
        val segments = tag.split('/')
        (1 until segments.size).map { segments.take(it).joinToString("/") }
    }
    // Carried tags first, so a parent is spelled the way an app that has it spells it.
    return (tags + parents)
        .distinctBy { tagKey(it) }
        // A space sorts before '/', which would put "Work old" between "Work" and "Work/Mail".
        .sortedBy { tagKey(it).replace('/', '\u0000') }
}

/**
 * The tags to show, given the apps that can be: one carried only by uninstalled, hidden or
 * locked-away apps would filter to nothing, and name what a locked private space holds.
 */
fun listedTagNames(searchTags: Map<String, String>, listedKeys: Set<String>): List<String> =
    tagPathsOf(searchTags.filterKeys { it in listedKeys }.values)

/** Keys of every tag some app carries, parents included: selecting a parent is meaningful too. */
fun realTagKeys(tagValues: Collection<String>): Set<String> =
    tagPathsOf(tagValues).mapTo(mutableSetOf()) { tagKey(it) }

/**
 * Drops the aliases of tags that no longer exist, so they cannot reattach to a later tag of
 * the same name, and the aliases that a real tag now goes by.
 */
fun pruneTagAliases(
    aliases: Map<String, List<String>>,
    realTags: Set<String>,
): Map<String, List<String>> =
    aliases.filterKeys { it in realTags }
        .mapValues { (canonical, names) ->
            cleanTagAliases(canonical, names).filter { tagKey(it) !in realTags }
        }
        .filterValues { it.isNotEmpty() }

/**
 * The previous name a tag editor saves under. One opened on no tag still counts as an edit of
 * [name] when it was pre-ticked from it ([seededKey]): an app unticked there has to lose the
 * tag, where members never shown are merged in.
 */
fun previousNameForSave(openedOn: String, name: String, seededKey: String): String =
    openedOn.ifBlank { if (tagKey(name) == seededKey) name else "" }

/**
 * The alias table after a tag is saved as [name], having been [previousName] before (blank for
 * a new one). [aliases] is what the editor holds, or null when it does not edit aliases.
 *
 * A rename carries the aliases of the tag and its descendants along. The renamed tag itself
 * ends up with [aliases], so one deleted in the same save stays deleted, plus those of any
 * other tag it is being merged into.
 */
fun aliasesAfterSave(
    before: Map<String, List<String>>,
    previousName: String,
    name: String,
    aliases: List<String>?,
): Map<String, List<String>> {
    val tag = normalizeTagPath(name)
    val previous = normalizeTagPath(previousName)
    val targetKey = tagKey(tag)
    val renamedFrom = previous.takeIf { it.isNotEmpty() && tagKey(it) != targetKey }

    val after = mutableMapOf<String, List<String>>()
    if (renamedFrom == null) {
        after.putAll(before)
    } else {
        before.forEach { (canonical, names) ->
            val renamed = tagKey(renameTagPath(canonical, renamedFrom, tag))
            after[renamed] = cleanTagAliases(
                renamed,
                after[renamed].orEmpty() + names.map { renameTagPath(it, renamedFrom, tag) },
            )
        }
    }

    val edited = aliases ?: before[tagKey(previous.ifEmpty { tag })].orEmpty()
    val editedInPlace = previous.isNotEmpty() && renamedFrom == null
    val merged = if (editedInPlace) edited else before[targetKey].orEmpty() + edited
    after[targetKey] = cleanTagAliases(tag, merged)
    return after.filterValues { it.isNotEmpty() }
}

/**
 * Maps a selected name, which may be an alias, to the canonical tag's comparison key. A tag in
 * [realTags] is itself, whatever else lists its name as an alias.
 */
fun resolveTagKey(
    selected: String,
    aliases: Map<String, List<String>>,
    realTags: Set<String> = emptySet(),
): String {
    val key = tagKey(selected)
    if (key in realTags || aliases.containsKey(key)) return key
    return aliases.entries.firstOrNull { (_, names) ->
        names.any { tagKey(it) == key }
    }?.key ?: key
}

/** All names search can match a canonical tag by: the tag itself followed by its aliases. */
fun tagSearchNames(tag: String, aliases: Map<String, List<String>>): List<String> =
    listOf(tag) + aliases[tagKey(tag)].orEmpty()
