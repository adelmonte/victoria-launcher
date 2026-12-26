// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.media

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.provider.Settings
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.victorialauncher.widget.ClockWidgetProvider

class NowPlayingListenerService : NotificationListenerService() {

    companion object {
        /**
         * Asks the system to bind us again, when it is willing to and has not.
         *
         * Replacing the app kills the binding but leaves the permission switched on, so the
         * Now Playing card quietly stops updating and the setting still reads as granted —
         * there is nothing to turn back on, which makes it look like the feature broke. That
         * happens on every update, not only a sideload. requestRebind is the sanctioned way
         * back and does nothing if the permission was never given.
         */
        fun rebindIfPermitted(context: Context) {
            val component = ComponentName(context, NowPlayingListenerService::class.java)
            val enabled = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners",
                )
            }.getOrNull().orEmpty()
            if (!enabled.contains(component.flattenToString()) &&
                !enabled.contains(component.packageName + "/" + component.className)
            ) {
                return
            }
            runCatching { requestRebind(component) }
        }
    }

    private lateinit var sessionManager: MediaSessionManager
    private lateinit var componentName: ComponentName

    private var watched: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = republish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = republish()
        override fun onSessionDestroyed() {
            detach()
            republish()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachTo(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationCountBus.canceller = { key -> cancelNotification(key) }
        NotificationCountBus.replier = { key, text -> replyTo(key, text) }
        publishCounts()
        sessionManager = getSystemService(MediaSessionManager::class.java)
        componentName = ComponentName(this, NowPlayingListenerService::class.java)
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, componentName)
            attachTo(sessionManager.getActiveSessions(componentName))
        } catch (e: SecurityException) {
            NowPlayingBus.update(null)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationCountBus.canceller = null
        NotificationCountBus.replier = null
        runCatching { sessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
        detach()
        NowPlayingBus.update(null)
        NotificationCountBus.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        if (::sessionManager.isInitialized) {
            runCatching { attachTo(sessionManager.getActiveSessions(componentName)) }
        }
        publishCounts()
    }

    /**
     * What is on the shade right now, counted by the app that put it there.
     *
     * Recounted from scratch rather than added to and subtracted from: a posted notification
     * can replace one already there without a removal ever arriving, and a count kept by
     * arithmetic drifts upward until something clears it.
     *
     * Ongoing notifications are left out — a music player or a running download is a state,
     * not something waiting to be read — and so are group summaries, which would count the
     * same messages a second time.
     */
    private fun publishCounts() {
        val active = runCatching { activeNotifications }.getOrNull()
        if (active == null) {
            NotificationCountBus.clear()
            ClockWidgetProvider.renderAll(this)
            return
        }
        val counts = HashMap<String, Int>()
        val conversationCounts = HashMap<String, Int>()
        val shown = HashMap<String, MutableList<StatusBarNotification>>()
        active.forEach { sbn ->
            if (!sbn.isClearable) return@forEach
            val notification = sbn.notification ?: return@forEach
            if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@forEach
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + 1
            conversationOf(sbn)?.let { conversationCounts[it] = (conversationCounts[it] ?: 0) + 1 }
            if (notification.visibility == Notification.VISIBILITY_SECRET) return@forEach
            shown.getOrPut(sbn.packageName) { mutableListOf() }.add(sbn)
        }
        val previews = shown.mapValues { (_, list) ->
            list.sortedByDescending { it.postTime }.mapNotNull { lineOf(it) }
        }.filterValues { it.isNotEmpty() }
        val before = NotificationCountBus.counts.value.values.sum()
        NotificationCountBus.update(counts, previews, conversationCounts)
        // A widget is drawn only when something asks. The home screen follows the bus on its
        // own; a RemoteViews cannot, so the total changing is what has to ask for it.
        if (counts.values.sum() != before) ClockWidgetProvider.renderAll(this)
    }

    /** The chat a message belongs to, by the shortcut the app tags it with (Android 10 on). */
    private fun conversationOf(sbn: StatusBarNotification): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val id = sbn.notification?.shortcutId ?: return null
        return conversationKey(sbn.packageName, id)
    }

    /** Everything the pop-up needs: collapsed line, expanded body, and the notification's buttons. */
    private fun lineOf(sbn: StatusBarNotification): NotificationLine? {
        val notification = sbn.notification ?: return null
        val text = previewOf(notification) ?: return null
        return NotificationLine(
            key = sbn.key,
            text = text,
            intent = notification.contentIntent,
            autoCancel = notification.flags and Notification.FLAG_AUTO_CANCEL != 0,
            conversation = conversationOf(sbn),
            postTime = sbn.postTime,
            detail = detailOf(notification, text),
            actions = actionsOf(notification),
            replyLabel = replyLabelOf(notification),
            // Negative for one posted to every user, which has no serial of its own.
            userSerial = getSystemService(UserManager::class.java)
                ?.getSerialNumberForUser(sbn.user)
                ?.takeIf { it >= 0 },
        )
    }

    /** "Title: text" on one line, or whichever of the two the notification has. */
    private fun previewOf(notification: Notification): String? {
        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val line = when {
            title.isNotEmpty() && text.isNotEmpty() -> "$title: $text"
            else -> title + text
        }
        return line.replace('\n', ' ').takeIf { it.isNotEmpty() }
    }

    /** The expanded body (BigText or InboxStyle) when it says more than the collapsed line. */
    private fun detailOf(notification: Notification, collapsed: String): String? {
        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()
        val body = when {
            big.isNotEmpty() -> big
            lines.isNotEmpty() -> lines.joinToString("\n")
            else -> return null
        }
        val full = if (title.isNotEmpty()) "$title: $body" else body
        return full.takeIf { it.replace('\n', ' ') != collapsed }
    }

    /** Action buttons the app put beside the notification, leaving out the reply action. */
    private fun actionsOf(notification: Notification): List<dev.victorialauncher.media.NotificationAction> =
        notification.actions.orEmpty().mapNotNull { action ->
            if (!action.remoteInputs.isNullOrEmpty()) return@mapNotNull null
            val title = action.title?.toString()?.trim().orEmpty()
            if (title.isEmpty() || action.actionIntent == null) return@mapNotNull null
            dev.victorialauncher.media.NotificationAction(title, action.actionIntent)
        }.take(4)

    /** Non-null (possibly empty for an untitled action) when the notification accepts a reply. */
    private fun replyLabelOf(notification: Notification): String? {
        val (action, _) = replyActionOf(notification) ?: return null
        return action.title?.toString()?.trim().orEmpty()
    }

    /**
     * The action that takes typed text, with the inputs that take it. One offering only set
     * choices, or only data, would accept free text and drop it without saying so.
     */
    private fun replyActionOf(notification: Notification): Pair<Notification.Action, Array<RemoteInput>>? =
        notification.actions.orEmpty().firstNotNullOfOrNull { action ->
            val typed = action.remoteInputs.orEmpty().filter { it.allowFreeFormInput }
            if (typed.isEmpty()) null else action to typed.toTypedArray()
        }

    /** Routes a reply through the notification's own RemoteInput action. */
    private fun replyTo(key: String, text: String): Boolean {
        val sbn = runCatching { activeNotifications }.getOrNull()
            ?.firstOrNull { it.key == key } ?: return false
        val (action, inputs) = sbn.notification?.let { replyActionOf(it) } ?: return false
        val intent = Intent()
        val results = Bundle()
        inputs.forEach { input -> results.putCharSequence(input.resultKey, text) }
        RemoteInput.addResultsToIntent(inputs, intent, results)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                action.actionIntent.send(this, 0, intent, null, null, null, options.toBundle())
            } else {
                action.actionIntent.send(this, 0, intent)
            }
        }.isSuccess
    }

    /** Follow whichever session is worth showing, and watch it for changes. */
    private fun attachTo(controllers: List<MediaController>?) {
        val next = controllers?.firstOrNull { isLive(it.playbackState) }
            ?: controllers?.firstOrNull { it.playbackState != null }

        if (next?.sessionToken != watched?.sessionToken) {
            detach()
            watched = next
            next?.registerCallback(controllerCallback)
        }
        republish()
    }

    private fun detach() {
        watched?.let { runCatching { it.unregisterCallback(controllerCallback) } }
        watched = null
    }

    private fun republish() {
        val controller = watched
        val state = controller?.playbackState
        if (controller == null || !isLive(state)) {
            NowPlayingBus.update(null)
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        if (title.isBlank() && artist.isBlank()) {
            NowPlayingBus.update(null)
            return
        }

        NowPlayingBus.update(
            NowPlaying(
                title = title,
                artist = artist,
                isPlaying = state?.state == PlaybackState.STATE_PLAYING,
                art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART),
                controller = controller,
            )
        )
    }

    /** Playing, paused or buffering counts; stopped, errored or idle does not. */
    private fun isLive(state: PlaybackState?): Boolean = when (state?.state) {
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_PAUSED,
        PlaybackState.STATE_BUFFERING,
        -> true

        else -> false
    }
}