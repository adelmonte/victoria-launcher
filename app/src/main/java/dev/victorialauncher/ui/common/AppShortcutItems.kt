// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.media.MAX_NOTIFICATION_LINES
import dev.victorialauncher.media.NotificationCountBus
import dev.victorialauncher.media.NotificationLine
import dev.victorialauncher.media.appLines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Most an app is allowed to contribute, so a menu stays a menu rather than a list. */
private const val MAX_SHORTCUTS = 5

/**
 * The shortcuts an app publishes, as items at the top of its long-press menu.
 *
 * Read when the menu opens rather than with the app list: it is a call into the system per
 * app, and an app list is hundreds of apps of which one is ever asked about.
 *
 * Emits nothing at all when an app publishes none, so the menu is unchanged for most of them.
 */
@Composable
fun AppShortcutItems(
    app: AppInfo,
    expanded: Boolean,
    labelSizeSp: Int,
    /** Told whether there turned out to be any, once they have been read. */
    onLoaded: (Boolean) -> Unit = {},
    onStarted: () -> Unit,
) {
    val context = LocalContext.current
    val victoriaApp = context.applicationContext as VictoriaApp
    val density = LocalConfiguration.current.densityDpi
    var shortcuts by remember(app.key) { mutableStateOf<List<ShortcutInfo>>(emptyList()) }

    LaunchedEffect(app.key, expanded) {
        if (!expanded) return@LaunchedEffect
        shortcuts = withContext(Dispatchers.IO) {
            victoriaApp.appRepository.appShortcuts(app).take(MAX_SHORTCUTS)
        }
        onLoaded(shortcuts.isNotEmpty())
    }

    if (shortcuts.isEmpty()) return

    shortcuts.forEach { shortcut ->
        val label = (shortcut.shortLabel ?: shortcut.longLabel)?.toString().orEmpty()
        if (label.isBlank()) return@forEach
        val iconDp = iconSizeFor(labelSizeSp)
        val icon = remember(shortcut.id, density) {
            runCatching {
                victoriaApp.appRepository.shortcutIcon(shortcut, density)
                    ?.toBitmap(ICON_PX, ICON_PX)
                    ?.asImageBitmap()
            }.getOrNull()
        }
        DropdownMenuItem(
            text = { Text(label, fontSize = labelSizeSp.sp) },
            leadingIcon = icon?.let {
                { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(iconDp)) }
            },
            // Kept as an entry of its own, so it can be a favorite, go in a folder, and so on.
            trailingIcon = {
                IconButton(onClick = {
                    victoriaApp.appRepository.pinAppShortcut(app, shortcut)
                    onStarted()
                }) {
                    Icon(Icons.Filled.StarBorder, contentDescription = stringResource(R.string.applist_add_favorite))
                }
            },
            onClick = {
                FocusGate.ask(app.packageName) { victoriaApp.appRepository.startAppShortcut(shortcut) }
                onStarted()
            },
        )
    }
}

/** Rasterised at menu-icon size; the drawable itself is whatever density the publisher had. */
private const val ICON_PX = 72

/**
 * The icon beside a shortcut, sized from the label it sits next to.
 *
 * Tied to the launcher's own label size rather than given a setting of its own: this is the
 * same list of app names as everywhere else, and a panel that ignored the size set for those
 * was the thing worth fixing. Bounded so it stays an icon in a menu at either extreme.
 */
private fun iconSizeFor(labelSizeSp: Int): Dp =
    (labelSizeSp * 1.5f).dp.coerceIn(20.dp, 44.dp)

/**
 * Swipe a row sideways to reach what the app publishes.
 *
 * A separate gesture from the long press on purpose: shortcuts are used daily and the menu
 * behind a long press is set-up-and-done, so they do not belong in the same place.
 *
 * One direction, chosen in settings, so the other stays free to mean something later. It fires
 * once per drag rather than per pixel, and only past a distance no tap wanders.
 *
 * Nothing happens on a row whose app publishes none. There is no way to know that before
 * asking, and asking every row up front is a call into the system per app.
 */
fun Modifier.swipeForShortcuts(
    mode: ShortcutSwipe,
    enabled: Boolean,
    onSwipe: () -> Unit,
): Modifier =
    if (mode == ShortcutSwipe.OFF || !enabled) this else this.pointerInput(mode) {
        var travelled = 0f
        var fired = false
        detectHorizontalDragGestures(
            onDragStart = { travelled = 0f; fired = false },
            onDragEnd = { },
            onDragCancel = { },
        ) { change, amount ->
            travelled += amount
            val far = when (mode) {
                ShortcutSwipe.RIGHT -> travelled > SWIPE_THRESHOLD_PX
                ShortcutSwipe.LEFT -> travelled < -SWIPE_THRESHOLD_PX
                ShortcutSwipe.OFF -> false
            }
            if (!fired && far) {
                fired = true
                change.consume()
                onSwipe()
            }
        }
    }

/** Far enough not to fire on a tap that wandered, short enough to feel like a flick. */
private const val SWIPE_THRESHOLD_PX = 90f

/**
 * The shortcuts on their own, for the swipe. Renders nothing when the app publishes none, so
 * a swipe on such a row opens an empty popup rather than a stray one.
 *
 * Anchored to the row and not to the finger, unlike the long-press menu. That one is opened
 * from somewhere on a row that may be as tall as a widget, so it has to find the finger; this
 * one is always a swipe across a row one line high, and following the finger only meant it
 * landed somewhere slightly different every time. Against the row it is in the same place at
 * the same size on every use, which is what makes it something you reach for rather than read.
 */
@Composable
fun AppShortcutMenu(app: AppInfo, expanded: Boolean, labelSizeSp: Int, onDismiss: () -> Unit) {
    var replyingTo by remember { mutableStateOf<NotificationLine?>(null) }
    val config = LocalIconConfig.current
    // With both kinds switched off there is nothing to show, so a swipe opens nothing.
    val nothingOn = !config.popupShowNotifications && !config.popupShowShortcuts
    val lines = if (expanded && config.popupShowNotifications) popupLines(app) else emptyList()
    var hasShortcuts by remember(app.key) { mutableStateOf(false) }
    var hadLines by remember { mutableStateOf(false) }
    // Dismissing the last notification with no shortcuts below it would leave a blank popup.
    LaunchedEffect(expanded, nothingOn, lines.isEmpty()) {
        val emptied = hadLines && lines.isEmpty() && !hasShortcuts
        hadLines = expanded && lines.isNotEmpty()
        if (expanded && (nothingOn || emptied)) onDismiss()
    }
    DropdownMenu(expanded = expanded && !nothingOn, onDismissRequest = onDismiss) {
        if (lines.isNotEmpty()) {
            AppNotificationItems(
                app = app,
                all = lines,
                labelSizeSp = labelSizeSp,
                showActions = config.popupShowActions,
                showDigest = config.notificationDigest,
                onReply = { line ->
                    replyingTo = line
                    onDismiss()
                },
                onStarted = onDismiss,
            )
        }
        if (config.popupShowShortcuts) {
            AppShortcutItems(app, expanded, labelSizeSp, onLoaded = { hasShortcuts = it }) { onDismiss() }
        }
    }
    replyingTo?.let { line ->
        NotificationReplyDialog(line, onDismiss = { replyingTo = null })
    }
}

/** The app's notifications as its popup lists them: the same ones as under its row. */
@Composable
private fun popupLines(app: AppInfo): List<NotificationLine> {
    val previews by NotificationCountBus.previews.collectAsState()
    val pinned by NotificationCountBus.pinnedConversations.collectAsState()
    return appLines(previews[app.packageName].orEmpty(), app.userSerial, pinned)
}

/**
 * The app's newest pinned notifications at the top of its swipe popup (#popup).
 *
 * Only present while the optional notification listener is connected and the app has a
 * clearable notification on the shade: tapping opens it as the shade would, and the trailing
 * button clears it. Ongoing notifications are left out by the listener service already, so
 * this is the same set the home-screen previews show.
 */
@Composable
private fun AppNotificationItems(
    app: AppInfo,
    all: List<NotificationLine>,
    labelSizeSp: Int,
    showActions: Boolean,
    showDigest: Boolean,
    onReply: (NotificationLine) -> Unit,
    onStarted: () -> Unit,
) {
    val context = LocalContext.current
    val victoriaApp = context.applicationContext as VictoriaApp
    val lines = all.take(MAX_NOTIFICATION_LINES)
    if (showDigest && lines.size > 1) {
        DropdownMenuItem(
            text = {
                Text(
                    pluralStringResource(R.plurals.notification_digest_count, all.size, all.size),
                    fontSize = labelSizeSp.sp,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(iconSizeFor(labelSizeSp)),
                )
            },
            onClick = {},
        )
    }
    lines.forEach { line ->
        val text = (line.detail ?: line.text).takeIf { it.isNotBlank() } ?: return@forEach
        DropdownMenuItem(
            text = { Text(text, fontSize = labelSizeSp.sp, maxLines = if (line.detail != null) 4 else 2) },
            leadingIcon = {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(iconSizeFor(labelSizeSp)),
                )
            },
            trailingIcon = {
                IconButton(onClick = { NotificationCountBus.dismiss(line.key) }) {
                    Icon(
                        Icons.Filled.Clear,
                        contentDescription = stringResource(R.string.popup_dismiss_notification),
                    )
                }
            },
            onClick = {
                // As the line under the row does: with nothing to open, the app itself.
                FocusGate.ask(app.packageName) {
                    if (!NotificationCountBus.open(context, line)) victoriaApp.appRepository.launch(app)
                }
                onStarted()
            },
        )
        if (showActions && line.replyLabel != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        line.replyLabel.ifBlank { stringResource(R.string.notification_reply) },
                        fontSize = labelSizeSp.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(iconSizeFor(labelSizeSp)),
                    )
                },
                onClick = { onReply(line) },
            )
        }
        if (showActions) line.actions.take(3).forEach { action ->
            DropdownMenuItem(
                text = { Text(action.title, fontSize = labelSizeSp.sp) },
                onClick = {
                    NotificationCountBus.sendAction(context, action)
                    onStarted()
                },
            )
        }
    }
}

/**
 * Swiping a folder sideways opens its apps as a menu, so one can be started without opening
 * the folder first (#popup). Empty folders offer nothing, and the gesture stays out of edit mode.
 */
@Composable
fun FolderSwipeMenu(
    members: List<AppInfo>,
    expanded: Boolean,
    labelSizeSp: Int,
    labelOf: (AppInfo) -> String,
    onOpen: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        members.forEach { member ->
            DropdownMenuItem(
                text = { Text(labelOf(member), fontSize = labelSizeSp.sp) },
                onClick = { onOpen(member) },
            )
        }
    }
}
