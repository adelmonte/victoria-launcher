// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.LayoutSnapshot
import dev.victorialauncher.data.Prefs
import dev.victorialauncher.data.lines
import dev.victorialauncher.data.withLines
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.launch

/** What the home screen's edit bar can do and needs to know. */
data class EditActions(
    val canUndo: Boolean = false,
    /** Anything differs from when edit layout opened, so cancelling has something to lose. */
    val changed: Boolean = false,
    /** Bumped each time stored values are put back, so values held on screen are let go. */
    val revision: Int = 0,
    val onUndo: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

private class EditSession {
    var history: UndoHistory<Preferences.Key<*>, Any>? = null
    var canUndo by mutableStateOf(false)
    var changed by mutableStateOf(false)
    var revision by mutableIntStateOf(0)

    /** An undo's write is still on its way; another before it lands would read as a new change. */
    var restoring = false

    fun record(snapshot: LayoutSnapshot) {
        val history = history
        if (history == null) {
            this.history = UndoHistory(snapshot)
        } else {
            // Edit layout only reorders and removes favorites, so one that turns up was added
            // from outside, a shortcut pinned by another app say, and is not to be taken back.
            val key = Prefs.FAVORITES_KEY
            val added = snapshot.lines(key) - history.current.lines(key).toSet()
            if (added.isNotEmpty()) history.amend { it.withLines(key, added) }
            history.record(snapshot, SystemClock.uptimeMillis())
        }
        refresh()
    }

    fun refresh() {
        canUndo = history?.canUndo == true
        changed = history?.isChanged == true
    }
}

/**
 * Watches what edit layout changes for as long as [editing], for Undo and Cancel.
 *
 * A widget removed meanwhile keeps its host id until edit layout closes, or there would be
 * nothing to bring back.
 */
@Composable
fun rememberEditActions(app: VictoriaApp, editing: Boolean, onExit: () -> Unit): EditActions {
    val scope = rememberCoroutineScope()
    val session = remember(editing) { if (editing) EditSession() else null }
    if (session == null) return EditActions()

    LaunchedEffect(session) {
        launch { app.prefs.layoutSnapshot.collect { session.record(it) } }
        launch { app.prefs.widgetIds.collect { app.prefs.noteEditWidgets(it) } }
    }
    DisposableEffect(session) {
        // The app's own scope: this also runs when the home screen itself goes away.
        onDispose { app.appScope.launch { releaseRemovedWidgets(app) } }
    }

    return EditActions(
        canUndo = session.canUndo,
        changed = session.changed,
        revision = session.revision,
        onUndo = {
            val previous = if (session.restoring) null else session.history?.undo()
            if (previous != null) {
                session.restoring = true
                session.refresh()
                scope.launch {
                    app.prefs.restoreLayout(previous)
                    session.revision++
                    session.restoring = false
                }
            }
        },
        onCancel = {
            val start = session.history?.start
            scope.launch {
                if (start != null) app.prefs.restoreLayout(start)
                onExit()
            }
        },
    )
}

/** Also run at start-up, for an edit session the process did not live to close. */
internal suspend fun releaseRemovedWidgets(app: VictoriaApp) {
    app.prefs.takeRemovedEditWidgets().forEach { id -> runCatching { app.widgetHost.deleteAppWidgetId(id) } }
}
