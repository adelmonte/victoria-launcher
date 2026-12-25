// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.json.JSONArray
import org.json.JSONObject

// What a backup leaves out so it never names a private app or says how often it was opened —
// whether or not the space happens to be unlocked at the moment someone exports, and whether
// or not the launcher can say which profile the private one is. A profile's serial is useless
// in a backup on its own terms: it will not match on another device, or even this one after
// the profile is recreated, so there is nothing to gain by keeping it and a privacy cost to
// keeping it anyway.
//
// Kept free of Android/DataStore types, like the rest of this file's neighbors, so the decision
// can be tested on the JVM; Prefs.exportJson is the only caller.

// The names live here rather than in Prefs, and Prefs builds its keys from them, because these
// are the settings whose contents are app keys — which is this file's whole subject, and only
// incidentally the store's. Written out in both places they could drift apart with every test
// still green, and the drift would silently put the private space back into the backups.
internal const val PREF_FAVORITES = "favorites_order"
internal const val PREF_FOLDERS = "folders_json"
internal const val PREF_HIDDEN_APPS = "hidden_apps"
internal const val PREF_MUSIC_APPS = "music_apps"
internal const val PREF_FREQUENT_EXCLUDED = "frequent_excluded"
internal const val PREF_FREQUENT_PINNED = "frequent_pinned"
internal const val PREF_NAME_OVERRIDES = "name_overrides_json"
internal const val PREF_SEARCH_NICKNAMES = "search_nicknames_json"
internal const val PREF_SEARCH_TAGS = "search_tags_json"
internal const val PREF_TAG_ALIASES = "tag_aliases_json"
internal const val PREF_TAG_FOLDERS = "saved_tag_folders_json"
internal const val PREF_ICON_OVERRIDES = "icon_overrides_json"
internal const val PREF_HOME_ICON_OVERRIDES = "home_icon_overrides_json"
internal const val PREF_LAUNCH_COUNTS = "launch_counts_json"
internal const val PREF_RECENT_LAUNCHES = "recent_launches"
internal const val PREF_FAVORITE_SWIPES = "favorite_swipe_actions_json"
internal const val PREF_CONTEXT_RULES = "context_rules_json"
internal const val PREF_QUICK_LAUNCH_LEFT = "quick_launch_left_key"
internal const val PREF_QUICK_LAUNCH_RIGHT = "quick_launch_right_key"
internal const val PREF_SWIPE_UP_ACTION = "swipe_up_action"
internal const val PREF_SWIPE_DOWN_ACTION = "swipe_down_action"

/**
 * Strips every second profile's keys out of one stored preference's value, given the DataStore
 * name that names its shape. [stripOtherProfiles] false strips nothing and hands the value
 * back untouched; every export passes true, see [stripsOtherProfiles].
 *
 * Which serial is the private one is deliberately not part of this. The state that most needs
 * stripping is the one where that serial is unknown — a space this launcher can see is there,
 * or might be, and cannot describe — and a strip keyed on the serial does nothing at all in
 * exactly that state, writing every `…|u<serial>` key and its launch count into a file the
 * user is then told was saved. Matching the suffix instead needs nothing to be known.
 *
 * A work profile's keys go with them. They could not be restored anywhere either — serials are
 * per-device and do not survive the profile being recreated — so an export that keeps them
 * gains an entry that will never match, at the cost of a rule that has to be sure which second
 * profile is which before it can be safe.
 *
 * Returns the value to export, or null when the whole entry should be dropped rather than kept
 * empty — a quick-launch slot pointed at a private app has nothing left to point at once that
 * app is gone from the backup. Every other shape stays present even when everything is stripped
 * out of it: an all-private favorites list exports as an empty one, and a folder every one of
 * whose members was private stays a folder, just an empty one, because the folder itself (its
 * name, its icon) is the user's, not a secret.
 *
 * A preference name this doesn't recognize, and a value with no second profile's key in it,
 * comes back as exactly the object it was handed — never a rebuilt copy — so an export from a
 * device with no private space is byte-for-byte what it always was.
 *
 * Tag aliases, saved tag folders and folders linked to a tag name tags rather than apps, so
 * they need [storedTags], the
 * unstripped app tags, to tell which names leave the file with a second profile's apps.
 */
fun stripPrivateSpaceFromExport(
    name: String,
    value: Any,
    stripOtherProfiles: Boolean,
    storedTags: String? = null,
): Any? {
    if (!stripOtherProfiles) return value
    // The main profile's keys have never carried a suffix, so this is every key that belongs
    // to any other profile — which is what a backup has to leave behind, and all of it.
    val isPrivate = { key: String -> EntryKeys.userSerial(key) != 0L }

    return when (name) {
        PREF_FAVORITES, PREF_RECENT_LAUNCHES -> (value as? String)?.let { stripNewlineList(it, isPrivate) } ?: value
        PREF_HIDDEN_APPS, PREF_FREQUENT_EXCLUDED, PREF_FREQUENT_PINNED, PREF_MUSIC_APPS ->
            (value as? Set<*>)?.let { stripStringSet(it, isPrivate) } ?: value
        PREF_FOLDERS -> (value as? String)?.let {
            stripFoldersJson(it, isPrivate, tagsLostToExport(storedTags, isPrivate))
        } ?: value
        PREF_NAME_OVERRIDES, PREF_SEARCH_NICKNAMES, PREF_SEARCH_TAGS, PREF_ICON_OVERRIDES, PREF_HOME_ICON_OVERRIDES, PREF_LAUNCH_COUNTS, PREF_CONTEXT_RULES ->
            (value as? String)?.let { stripJsonMap(it, isPrivate) } ?: value
        PREF_FAVORITE_SWIPES -> (value as? String)?.let { stripSwipeActionsJson(it, isPrivate) } ?: value
        PREF_TAG_ALIASES -> (value as? String)?.let { raw ->
            val lost = tagsLostToExport(storedTags, isPrivate)
            stripJsonMap(raw) { it in lost }
        } ?: value
        PREF_TAG_FOLDERS -> (value as? String)?.let {
            stripTagFoldersJson(it, tagsLostToExport(storedTags, isPrivate))
        } ?: value
        PREF_QUICK_LAUNCH_LEFT, PREF_QUICK_LAUNCH_RIGHT, PREF_SWIPE_UP_ACTION, PREF_SWIPE_DOWN_ACTION -> {
            // Not `?.let { ... } ?: value`: that Elvis would mistake the deliberate null this
            // branch can return (drop the slot) for the cast having failed, and hand the
            // private key straight back out.
            val key = value as? String ?: return value
            if (isPrivate(key)) null else key
        }
        else -> value
    }
}

/** Favorites and recent launches are newline-joined keys; a folder token never matches, so folders pass through. */
private fun stripNewlineList(raw: String, isPrivate: (String) -> Boolean): String {
    val lines = raw.split("\n")
    val kept = lines.filterNot(isPrivate)
    // Same list back out when nothing was removed, rather than a rejoin that could reformat it.
    return if (kept.size == lines.size) raw else kept.joinToString("\n")
}

private fun stripStringSet(raw: Set<*>, isPrivate: (String) -> Boolean): Set<*> {
    val kept = raw.filterNot { it is String && isPrivate(it) }
    return if (kept.size == raw.size) raw else kept.toSet()
}

/**
 * Each folder keeps its id, name and icon untouched; only its `apps` array loses private
 * members, and an array that loses every member is left in place as an empty one. A folder
 * linked to a tag in [lostTags] loses the link, which would otherwise name it. Malformed
 * JSON, or a folder entry with no `apps` array, is left exactly as found rather than crashing —
 * [Prefs.importJson] is what validates a file on the way back in, not this.
 */
private fun stripFoldersJson(raw: String, isPrivate: (String) -> Boolean, lostTags: Set<String>): String {
    val array = runCatching { JSONArray(raw) }.getOrNull() ?: return raw
    var changed = false
    for (i in 0 until array.length()) {
        val folder = array.optJSONObject(i) ?: continue
        if (folder.has("tag") && tagKey(folder.optString("tag")) in lostTags) {
            folder.remove("tag")
            changed = true
        }
        val apps = folder.optJSONArray("apps") ?: continue
        val kept = JSONArray()
        var droppedAny = false
        for (j in 0 until apps.length()) {
            val key = apps.optString(j)
            if (isPrivate(key)) droppedAny = true else kept.put(key)
        }
        if (droppedAny) {
            folder.put("apps", kept)
            changed = true
        }
    }
    return if (changed) array.toString() else raw
}

/**
 * Name overrides, icon overrides and launch counts are all a JSON object keyed by app key; this
 * drops the entries whose key belongs to a second profile.
 */
private fun stripJsonMap(raw: String, isPrivate: (String) -> Boolean): String {
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return raw
    val toDrop = obj.keys().asSequence().filter(isPrivate).toList()
    if (toDrop.isEmpty()) return raw
    toDrop.forEach { obj.remove(it) }
    return obj.toString()
}

/** A swipe action names an app twice over: the favorite swiped, and the app it opens. */
private fun stripSwipeActionsJson(raw: String, isPrivate: (String) -> Boolean): String {
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return raw
    val toDrop = obj.keys().asSequence().filter { key ->
        val target = SwipeAction.decode(obj.optString(key)) as? SwipeAction.OpenApp
        isPrivate(key) || target != null && isPrivate(target.key)
    }.toList()
    if (toDrop.isEmpty()) return raw
    toDrop.forEach { obj.remove(it) }
    return obj.toString()
}

/** Keys of the tags, parents included, that only a second profile's apps carry. */
private fun tagsLostToExport(storedTags: String?, isPrivate: (String) -> Boolean): Set<String> {
    val obj = storedTags?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptySet()
    val apps = obj.keys().asSequence().toList()
    val tagsOf = { keys: List<String> -> realTagKeys(keys.map { obj.optString(it) }) }
    return tagsOf(apps) - tagsOf(apps.filterNot(isPrivate))
}

/** A saved folder loses the tags in [lost], and goes altogether when that leaves it none. */
private fun stripTagFoldersJson(raw: String, lost: Set<String>): String {
    if (lost.isEmpty()) return raw
    val folders = tagFoldersFromJson(raw)
    val kept = folders.mapNotNull { folder ->
        val tags = folder.tags.filterNot { tagKey(it) in lost }
        if (tags.size == folder.tags.size) folder
        else folder.copy(tags = tags).takeIf { tags.isNotEmpty() }
    }
    return if (kept == folders) raw else tagFoldersToJson(kept)
}

/**
 * Whether an export has to leave every second profile's keys out of itself. Always.
 *
 * It used to be true in every state but [PrivateSpace.Absent], on the reasoning that Absent is a
 * positive answer that there is no private space to protect. It is not always that: a launcher
 * that is not the default home is shown no private profile at all, reads that as Absent, can
 * still be opened from another launcher's drawer and asked to export — with a private space's
 * favorites, renames and launch counts sitting in its storage.
 *
 * Nothing is lost by always doing it. A profile's serial does not survive to another device or
 * a recreated profile, so such a key could never have matched anything on restore; and where
 * there genuinely is no second profile there are no such keys, and the export comes out
 * byte-for-byte as it always did.
 */
@Suppress("UnusedReceiverParameter")
val PrivateSpace.stripsOtherProfiles: Boolean get() = true
