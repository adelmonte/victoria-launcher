// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

/**
 * What swiping one favorite does instead of opening its popup. No action is the popup, so
 * that choice is stored as no entry at all.
 *
 * Stored as app key to encoded action. Kept free of Android types so all of it can be tested
 * on the JVM.
 */
sealed interface SwipeAction {
    /** One of the favorite's own app's shortcuts. */
    data class Shortcut(val id: String) : SwipeAction

    /** Another app, by key. */
    data class OpenApp(val key: String) : SwipeAction

    fun encode(): String = when (this) {
        is Shortcut -> SHORTCUT_PREFIX + id
        is OpenApp -> APP_PREFIX + key
    }

    companion object {
        private const val SHORTCUT_PREFIX = "shortcut:"
        private const val APP_PREFIX = "app:"

        /** Null, meaning the popup, for nothing stored or anything this build cannot read. */
        fun decode(raw: String?): SwipeAction? = when {
            raw == null -> null
            raw.startsWith(SHORTCUT_PREFIX) ->
                raw.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotEmpty() }?.let(::Shortcut)
            raw.startsWith(APP_PREFIX) ->
                raw.removePrefix(APP_PREFIX).takeIf { it.isNotEmpty() }?.let(::OpenApp)
            else -> null
        }
    }
}

/**
 * [action] if what it points at can be reached right now, otherwise null for the popup. A
 * shortcut its app withdrew, or an app since removed or locked away, must not leave a dead
 * swipe; the stored choice is kept in case it comes back.
 */
fun usableSwipeAction(
    action: SwipeAction?,
    shortcutIds: Collection<String>,
    appKeys: Set<String>,
): SwipeAction? = when (action) {
    null -> null
    is SwipeAction.Shortcut -> action.takeIf { it.id in shortcutIds }
    is SwipeAction.OpenApp -> action.takeIf { it.key in appKeys }
}

/** Every app key [actions] names, as the favorite swiped or as the app opened. */
fun swipeActionKeys(actions: Map<String, String>): List<String> =
    actions.keys.toList() + actions.values.mapNotNull { (SwipeAction.decode(it) as? SwipeAction.OpenApp)?.key }

/** [actions] after the activities in [moves] (old key to new) were renamed, on both sides. */
fun followSwipeActions(actions: Map<String, String>, moves: Map<String, String>): Map<String, String> {
    val followed = actions.mapValues { (_, raw) ->
        val target = SwipeAction.decode(raw) as? SwipeAction.OpenApp
        moves[target?.key]?.let { SwipeAction.OpenApp(it).encode() } ?: raw
    }.toMutableMap()
    moves.forEach { (old, new) ->
        followed.remove(old)?.let { if (new !in followed) followed[new] = it }
    }
    return followed
}

/** [actions] without the one on [key], or any that would open it. */
fun forgetSwipeActions(actions: Map<String, String>, key: String): Map<String, String> =
    actions.filter { (favorite, raw) -> favorite != key && SwipeAction.decode(raw) != SwipeAction.OpenApp(key) }
