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
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.first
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

    /** Every widget there was at any point, to release the ones not there at the end. */
    val widgetsSeen = HashSet<Int>()

    fun record(snapshot: LayoutSnapshot) {
        val history = history
        if (history == null) {
            this.history = UndoHistory(snapshot)
        } else {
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
        launch { app.prefs.widgetIds.collect { session.widgetsSeen += it } }
    }
    DisposableEffect(session) {
        // The app's own scope: this also runs when the home screen itself goes away.
        onDispose { app.appScope.launch { releaseRemovedWidgets(app, session.widgetsSeen.toSet()) } }
    }

    return EditActions(
        canUndo = session.canUndo,
        changed = session.changed,
        revision = session.revision,
        onUndo = {
            session.history?.undo()?.let { previous ->
                session.refresh()
                scope.launch {
                    app.prefs.restoreLayout(previous)
                    session.revision++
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

private suspend fun releaseRemovedWidgets(app: VictoriaApp, seen: Set<Int>) {
    val prefs: Prefs = app.prefs
    val kept = prefs.widgetIds.first() + prefs.folders.first().flatMap { folder -> folder.widgets.map { it.id } }
    (seen - kept.toSet()).forEach { id -> runCatching { app.widgetHost.deleteAppWidgetId(id) } }
}
