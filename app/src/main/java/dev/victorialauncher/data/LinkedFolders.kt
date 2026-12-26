// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

// A folder linked to a tag holds no apps of its own: its members are whatever carries the tag
// or one below it, worked out each time it is read. Only the folders kept inside it (#188) are
// still stored in it. "Tag folder" is taken by the app list's saved filters, hence "linked".

/** Whether the app stored as [key] carries [tag] or a tag below it. */
private fun carries(searchTags: Map<String, String>, key: String, tag: String): Boolean =
    splitTagList(searchTags[key]).any { tagMatchesSelection(it, tag) }

/**
 * [folder] with its members filled in from its tag, in the order of [orderedKeys] (every app
 * the launcher can see, by name). A folder with no tag comes back as it is.
 */
fun resolveLinkedFolder(
    folder: Folder,
    searchTags: Map<String, String>,
    orderedKeys: List<String>,
    hidden: Set<String>,
): Folder {
    val tag = folder.tag ?: return folder
    val members = orderedKeys.filter { it !in hidden && carries(searchTags, it, tag) }
    return folder.copy(apps = folder.subfolderIds.map(::folderToken) + members)
}

/**
 * [folder] turned back into a normal folder that keeps what it was showing. Carriers the
 * launcher cannot see just now (a locked private space, a paused profile) go after them, so
 * they are still in the folder when they come back.
 */
fun unlinkFolder(
    folder: Folder,
    searchTags: Map<String, String>,
    orderedKeys: List<String>,
    hidden: Set<String>,
): Folder {
    val tag = folder.tag ?: return folder
    val shown = resolveLinkedFolder(folder, searchTags, orderedKeys, hidden).apps
    val unseen = searchTags.keys.filter { it !in shown && it !in hidden && carries(searchTags, it, tag) }
    return folder.copy(tag = null, apps = shown + unseen)
}

/** Folders linked to [old], or to a tag below it, follow it to [new]. */
fun foldersAfterTagRename(folders: List<Folder>, old: String, new: String): List<Folder> =
    folders.map { folder ->
        folder.tag?.let { folder.copy(tag = renameTagPath(it, old, new)) } ?: folder
    }

/**
 * Folders whose tag is being deleted become normal folders holding the apps they had, so a
 * folder on the home screen never empties itself. [searchTags] is from before the deletion.
 */
fun foldersAfterTagDelete(
    folders: List<Folder>,
    deleted: String,
    searchTags: Map<String, String>,
    orderedKeys: List<String>,
    hidden: Set<String>,
): List<Folder> = folders.map { folder ->
    if (folder.tag != null && tagMatchesSelection(folder.tag, deleted)) {
        unlinkFolder(folder, searchTags, orderedKeys, hidden)
    } else {
        folder
    }
}
