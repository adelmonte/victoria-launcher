// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

/** Changes to the same values closer together than this are one step: a held stepper, a slider. */
private const val MERGE_WINDOW_MS = 600L

/**
 * The states an edit passed through, one step per change, fed by watching the stored values
 * rather than by each control announcing itself.
 */
class UndoHistory<K, V>(start: Map<K, V>) {
    var start: Map<K, V> = start
        private set
    var current: Map<K, V> = start
        private set
    private val steps = ArrayList<Map<K, V>>()
    private var lastChanged: Set<K> = emptySet()
    private var lastAtMs = 0L

    val canUndo: Boolean get() = steps.isNotEmpty()

    /** Whether leaving now without undoing would leave something different behind. */
    val isChanged: Boolean get() = current != start

    fun record(next: Map<K, V>, nowMs: Long) {
        // Also how an undo's own write comes back, which is not a change to undo.
        if (next == current) return
        val changed = (current.keys + next.keys).filterTo(HashSet()) { current[it] != next[it] }
        val merge = changed == lastChanged && nowMs - lastAtMs < MERGE_WINDOW_MS
        if (!merge) steps += current
        current = next
        lastChanged = changed
        lastAtMs = nowMs
        // A merged run that ended where it began leaves nothing to take back.
        if (merge && steps.lastOrNull() == next) {
            steps.removeAt(steps.lastIndex)
            // With its step gone there is nothing for the next change to merge into.
            lastChanged = emptySet()
        }
    }

    /** Carries a change made from outside the editor into every state, so none of them takes it back. */
    fun amend(change: (Map<K, V>) -> Map<K, V>) {
        start = change(start)
        current = change(current)
        for (i in steps.indices) steps[i] = change(steps[i])
    }

    /** The state to write back, or null when there is nothing to undo. */
    fun undo(): Map<K, V>? {
        val previous = if (steps.isEmpty()) return null else steps.removeAt(steps.lastIndex)
        current = previous
        lastChanged = emptySet()
        return previous
    }
}
