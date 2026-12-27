// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

/**
 * Where the home screen's rows that are not favorites sit among them (#208): the widget slot,
 * Now Playing, and any widget given a place of its own.
 *
 * Each is a token and a position, the position being how many favorites come before it. Kept
 * as a list rather than a map, because two of them can share a position and the list is what
 * says which comes first. The favorites keep their own order wherever these go, so nothing
 * here can lose one.
 */
object HomeLayout {
    const val WIDGETS = "widgets"
    const val NOW_PLAYING = "nowplaying"
    private const val LONE_PREFIX = "widget:"

    fun lone(widgetId: Int) = "$LONE_PREFIX$widgetId"

    fun loneId(token: String): Int? =
        if (token.startsWith(LONE_PREFIX)) token.removePrefix(LONE_PREFIX).toIntOrNull() else null

    /**
     * What a home screen looked like before any of this could move: Now Playing right under
     * the widget slot, or at the top when there is no widget to sit under.
     */
    fun default(widgetPosition: Int, hasWidget: Boolean): List<Pair<String, Int>> =
        listOf(WIDGETS to widgetPosition, NOW_PLAYING to if (hasWidget) widgetPosition else 0)

    /** Null for nothing stored; the widget slot and Now Playing are always in what comes back. */
    fun parse(raw: String?, widgetPosition: Int, hasWidget: Boolean): List<Pair<String, Int>> {
        val stored = raw?.lineSequence()?.mapNotNull { line ->
            val tab = line.lastIndexOf('\t')
            if (tab <= 0) return@mapNotNull null
            val pos = line.substring(tab + 1).toIntOrNull() ?: return@mapNotNull null
            line.substring(0, tab) to pos.coerceAtLeast(0)
        }?.distinctBy { it.first }?.toList()
        if (stored.isNullOrEmpty()) return default(widgetPosition, hasWidget)
        val missing = default(widgetPosition, hasWidget).filter { (token, _) -> stored.none { it.first == token } }
        return stored + missing
    }

    fun encode(layout: List<Pair<String, Int>>): String =
        layout.joinToString("\n") { (token, pos) -> "$token\t$pos" }

    /**
     * The rows in order: before favorite i, every token placed at i, in the layout's order;
     * past the last favorite, whatever is placed there or beyond. [special] says what to draw
     * for a token, or null to leave it out (a widget since removed, Now Playing switched off).
     */
    fun <R> interleave(
        favorites: List<R>,
        layout: List<Pair<String, Int>>,
        special: (String) -> R?,
    ): List<R> {
        val out = ArrayList<R>(favorites.size + layout.size)
        for (i in 0..favorites.size) {
            layout.forEach { (token, pos) ->
                val at = pos.coerceAtMost(favorites.size)
                if (at == i) special(token)?.let(out::add)
            }
            if (i < favorites.size) out += favorites[i]
        }
        return out
    }

    /**
     * The layout read back off a reordered list. Tokens not on screen to be moved keep where
     * they were, after the ones that were. So does one still at the end that was placed past
     * it: the list on screen is shorter than the one it was placed in.
     */
    fun <R> fromOrder(
        order: List<R>,
        tokenOf: (R) -> String?,
        previous: List<Pair<String, Int>>,
    ): List<Pair<String, Int>> {
        var favoritesSoFar = 0
        val placed = ArrayList<Pair<String, Int>>()
        order.forEach { item ->
            val token = tokenOf(item)
            if (token == null) favoritesSoFar++ else placed += token to favoritesSoFar
        }
        val shown = placed.map { it.first }.toSet()
        val was = previous.toMap()
        val kept = placed.map { (token, pos) ->
            val old = was[token]
            token to if (old != null && pos == favoritesSoFar && old > pos) old else pos
        }
        return kept + previous.filter { it.first !in shown }
    }

    /** Gives [widgetId] its own place, just after the widget slot it came out of. */
    fun detach(layout: List<Pair<String, Int>>, widgetId: Int): List<Pair<String, Int>> {
        val token = lone(widgetId)
        if (layout.any { it.first == token }) return layout
        val slot = layout.indexOfFirst { it.first == WIDGETS }
        if (slot < 0) return layout + (token to 0)
        return layout.toMutableList().apply { add(slot + 1, token to layout[slot].second) }
    }

    fun attach(layout: List<Pair<String, Int>>, widgetId: Int): List<Pair<String, Int>> =
        layout.filterNot { it.first == lone(widgetId) }

    /** The widgets that have a place of their own, in the layout's order. */
    fun loneIds(layout: List<Pair<String, Int>>): List<Int> = layout.mapNotNull { loneId(it.first) }
}
