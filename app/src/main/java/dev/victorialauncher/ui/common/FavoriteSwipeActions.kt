// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.data.SwipeAction
import dev.victorialauncher.data.usableSwipeAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the favorite rows need to know about swipe actions, while the feature is on. */
class FavoriteSwipes(
    private val actions: Map<String, String>,
    private val apps: Map<String, AppInfo>,
    private val nameOverrides: Map<String, String>,
    /** Runs a swipe: the favorite's own action, or [showPopup] where it has none that works. */
    val run: (app: AppInfo, showPopup: () -> Unit) -> Unit,
    /** Opens the chooser for a favorite. */
    val choose: (AppInfo) -> Unit,
) {
    fun actionFor(app: AppInfo): SwipeAction? = SwipeAction.decode(actions[app.key])
    fun target(key: String): AppInfo? = apps[key]
    fun nameOf(app: AppInfo): String = nameOverrides[app.key] ?: app.label
}

/** Null while the feature is off, so a row behaves as it did without it. */
val LocalFavoriteSwipes = compositionLocalOf<FavoriteSwipes?> { null }

/** What to provide as [LocalFavoriteSwipes]; also shows the chooser while one is open. */
@Composable
fun rememberFavoriteSwipes(
    appsByKey: Map<String, AppInfo>,
    hiddenApps: Set<String>,
    nameOverrides: Map<String, String>,
    onLaunch: (AppInfo) -> Unit,
): FavoriteSwipes? {
    val victoriaApp = LocalContext.current.applicationContext as VictoriaApp
    val scope = rememberCoroutineScope()
    val enabled by victoriaApp.prefs.favoriteSwipeActions.collectAsState(initial = FeatureDefaults.FAVORITE_SWIPE_ACTIONS)
    val actions by victoriaApp.prefs.favoriteSwipes.collectAsState(initial = emptyMap())
    var choosingFor by remember { mutableStateOf<AppInfo?>(null) }
    val launchApp by rememberUpdatedState(onLaunch)

    // Kept until an input changes, or every row would recompose whenever the home screen does.
    val swipes = remember(enabled, actions, appsByKey, nameOverrides) {
        if (!enabled) null else FavoriteSwipes(
            actions = actions,
            apps = appsByKey,
            nameOverrides = nameOverrides,
            run = { app, showPopup ->
                val action = SwipeAction.decode(actions[app.key])
                if (action == null) {
                    showPopup()
                } else {
                    scope.launch {
                        // Asked at the moment of the swipe: an app can withdraw a shortcut any time.
                        val shortcuts = if (action is SwipeAction.Shortcut) {
                            withContext(Dispatchers.IO) { victoriaApp.appRepository.swipeShortcuts(app) }
                        } else {
                            emptyList()
                        }
                        when (val usable = usableSwipeAction(action, shortcuts.map { it.id }, appsByKey.keys)) {
                            null -> showPopup()
                            is SwipeAction.OpenApp -> launchApp(appsByKey.getValue(usable.key))
                            is SwipeAction.Shortcut -> {
                                val shortcut = shortcuts.first { it.id == usable.id }
                                FocusGate.ask(app.packageName) {
                                    if (!victoriaApp.appRepository.startAppShortcut(shortcut)) showPopup()
                                }
                            }
                        }
                    }
                }
            },
            choose = { choosingFor = it },
        )
    }

    val app = choosingFor
    if (swipes != null && app != null) {
        SwipeActionDialog(
            app = app,
            current = swipes.actionFor(app),
            otherApps = appsByKey.values
                .filter { it.kind == EntryKind.APP && it.key != app.key && it.key !in hiddenApps }
                .sortedBy { swipes.nameOf(it).lowercase() },
            nameOf = swipes::nameOf,
            onChoose = { action ->
                choosingFor = null
                scope.launch { victoriaApp.prefs.setFavoriteSwipe(app.key, action) }
            },
            onDismiss = { choosingFor = null },
        )
    }
    return swipes
}

/**
 * The swipe handler for a favorite's row. One lambda for the row's lifetime, since the gesture
 * detector keeps the one it started with, reading the app and action as they are when swiped.
 */
@Composable
fun favoriteSwipeHandler(app: AppInfo, showPopup: () -> Unit): () -> Unit {
    val swipes by rememberUpdatedState(LocalFavoriteSwipes.current)
    val current by rememberUpdatedState(app)
    val popup by rememberUpdatedState(showPopup)
    return remember {
        {
            val on = swipes
            if (on == null) popup() else on.run(current, popup)
        }
    }
}

/** "Swipe action…" in a favorite's long-press menu, with what it is set to underneath. */
@Composable
fun FavoriteSwipeMenuItem(app: AppInfo, mode: ShortcutSwipe, onDismissMenu: () -> Unit) {
    val swipes = LocalFavoriteSwipes.current ?: return
    if (app.kind != EntryKind.APP) return
    val off = mode == ShortcutSwipe.OFF
    val action = swipes.actionFor(app)
    val shortcuts = swipeShortcutsOf(app, wanted = !off && action is SwipeAction.Shortcut)
    val state = when {
        off -> stringResource(R.string.swipe_action_off)
        action == null -> stringResource(R.string.swipe_action_popup)
        action is SwipeAction.OpenApp -> swipes.target(action.key)
            ?.let { stringResource(R.string.swipe_action_open, swipes.nameOf(it)) }
            ?: stringResource(R.string.swipe_action_missing)
        // Still being read: saying it is missing would flash on every open.
        shortcuts == null -> ""
        else -> shortcuts.firstOrNull { it.id == (action as SwipeAction.Shortcut).id }?.label()
            ?: stringResource(R.string.swipe_action_missing)
    }
    DropdownMenuItem(
        text = {
            Column {
                Text(stringResource(R.string.action_swipe_action))
                Text(state, style = MaterialTheme.typography.bodySmall)
            }
        },
        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
        enabled = !off,
        onClick = {
            onDismissMenu()
            swipes.choose(app)
        },
    )
}

/** Null until read; a call into the system, so only made when [wanted]. */
@Composable
private fun swipeShortcutsOf(app: AppInfo, wanted: Boolean): List<ShortcutInfo>? {
    val victoriaApp = LocalContext.current.applicationContext as VictoriaApp
    val shortcuts by produceState<List<ShortcutInfo>?>(null, app.key, wanted) {
        if (wanted) value = withContext(Dispatchers.IO) { victoriaApp.appRepository.swipeShortcuts(app) }
    }
    return shortcuts
}

private fun ShortcutInfo.label(): String = (shortLabel ?: longLabel)?.toString()?.takeIf { it.isNotBlank() } ?: id

/** The popup, one of the app's shortcuts, or (on a second page) another app. */
@Composable
private fun SwipeActionDialog(
    app: AppInfo,
    current: SwipeAction?,
    otherApps: List<AppInfo>,
    nameOf: (AppInfo) -> String,
    onChoose: (SwipeAction?) -> Unit,
    onDismiss: () -> Unit,
) {
    val shortcuts = swipeShortcutsOf(app, wanted = true)
    var pickingApp by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.swipe_action_title)) },
        text = {
            LazyColumn {
                if (pickingApp) {
                    items(otherApps, key = { it.key }) { other ->
                        SwipeChoice(nameOf(other), current == SwipeAction.OpenApp(other.key)) {
                            onChoose(SwipeAction.OpenApp(other.key))
                        }
                    }
                } else {
                    item {
                        SwipeChoice(stringResource(R.string.swipe_action_popup), current == null) { onChoose(null) }
                    }
                    items(shortcuts.orEmpty(), key = { it.id }) { shortcut ->
                        SwipeChoice(shortcut.label(), current == SwipeAction.Shortcut(shortcut.id)) {
                            onChoose(SwipeAction.Shortcut(shortcut.id))
                        }
                    }
                    if (shortcuts?.isEmpty() == true) {
                        item {
                            Text(
                                stringResource(R.string.swipe_action_no_shortcuts),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                    item {
                        SwipeChoice(stringResource(R.string.swipe_action_other_app), current is SwipeAction.OpenApp) {
                            pickingApp = true
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun SwipeChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}
