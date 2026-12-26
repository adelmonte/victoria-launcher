// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.victorialauncher.data.AppFont
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.IconShape
import dev.victorialauncher.media.NowPlayingListenerService
import dev.victorialauncher.service.StatusBarFader
import dev.victorialauncher.widget.ClockWidgetProvider
import dev.victorialauncher.ui.VictoriaNavHost
import dev.victorialauncher.ui.common.IconConfig
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.victorialauncher.ui.common.UsageNudge
import dev.victorialauncher.ui.common.LocalIconConfig
import dev.victorialauncher.ui.theme.VictoriaTheme
import dev.victorialauncher.ui.theme.widgetTypeface
import kotlinx.coroutines.delay

/** One keystroke taken on the home screen; a null character is a backspace. */
data class TypedKey(val seq: Long, val char: Char?)

/** Smallest width that counts as a tablet, which is the platform's own threshold. */
private const val TABLET_WIDTH_DP = 600

class MainActivity : ComponentActivity() {

    /** Bumped whenever HOME is pressed while we're already showing, so overlays can close. */
    private var homeIntentTick by mutableStateOf(0)

    /**
     * What the status bar was last asked to be, so it can be asked again if it stopped obeying.
     *
     * Fully expanding the notification shade hands the system bars to the system, which cancels
     * the control this app holds over them. Collapsing the shade does not hand them back, and
     * nothing here had changed its mind — so the bar stayed up with the app still believing it
     * was hidden, until some setting changed and the request was made afresh.
     */
    private var desiredStatusBarVisible: Boolean? = null
    private var desiredNavBarHidden = false

    /** Hidden until swiped back in for a moment, the way the status bar is (#195). */
    private fun applyNavBar(hidden: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (hidden) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    /** A peek of 0: the bar is hidden at once rather than faded out. */
    private var hideStatusBarInstantly = false

    /**
     * Keystrokes taken on the home screen, as a growing list so none is dropped.
     *
     * Each is stamped with a count rather than replacing the last: typing quickly produced two
     * characters before the first had been read, and the second overwrote it.
     */
    private var typedToSearch by mutableStateOf<List<TypedKey>>(emptyList())
    private var nextTypedSeq = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        allowDrawingBehindTheCutout()
        // Portrait until told otherwise on a phone, free on a tablet: this is a list down the
        // side of the screen, and a phone sideways has about a third of the height it needs.
        // The setting exists because that is a judgement about a screen rather than about a
        // person — a phone in a car mount wants it anyway.
        val rotatesByDefault = resources.configuration.smallestScreenWidthDp >= TABLET_WIDTH_DP
        val app = application as VictoriaApp

        setContent {
            val hideStatusBar by app.prefs.hideStatusBar.collectAsState(initial = false)
            val hideStatusBarAppList by app.prefs.hideStatusBarAppList.collectAsState(initial = false)
            val hideNavBar by app.prefs.hideNavBar.collectAsState(initial = false)
            LaunchedEffect(hideNavBar) {
                desiredNavBarHidden = hideNavBar
                applyNavBar(hideNavBar)
            }
            val peekSeconds by app.prefs.statusBarPeekSeconds.collectAsState(initial = 5)
            // A short pull-down peeks the status bar, then it slides away again.
            var statusBarPeek by remember { mutableStateOf(false) }
            // The two surfaces choose separately, so the overlay can keep the bar the home
            // screen hides.
            var appListOpen by remember { mutableStateOf(false) }
            LaunchedEffect(statusBarPeek, peekSeconds) {
                if (statusBarPeek) {
                    delay(peekSeconds * 1000L)
                    statusBarPeek = false
                }
            }
            val hideHere = if (appListOpen) hideStatusBarAppList else hideStatusBar
            val statusBarVisible = !hideHere || statusBarPeek
            // Keyed on the answer, not on what went into it. Re-asking for a state the bar is
            // already in restarts the fade, and a fade out begins by holding the bar fully
            // shown — so opening the list with both set to hide flashed it into view.
            // A peek of 0 is someone who wants the bar gone, and a fade is the bar lingering.
            hideStatusBarInstantly = peekSeconds == 0
            LaunchedEffect(statusBarVisible) {
                desiredStatusBarVisible = statusBarVisible
                StatusBarFader.setVisible(window, visible = statusBarVisible, instant = hideStatusBarInstantly)
            }

            val font by app.prefs.font.collectAsState(initial = AppFont.SYSTEM)
            val fontFile by app.prefs.fontFile.collectAsState(initial = null)
            LaunchedEffect(font, fontFile) { app.widgetHost.typeface = widgetTypeface(font, fontFile) }
            val allowRotation by app.prefs.allowRotation.collectAsState(initial = null)
            LaunchedEffect(allowRotation, rotatesByDefault) {
                requestedOrientation = if (allowRotation ?: rotatesByDefault) {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            val iconPackPackage by app.prefs.iconPackPackage.collectAsState(initial = null)
            val iconOverrides by app.prefs.iconOverrides.collectAsState(initial = emptyMap())
            val showAppIcons by app.prefs.showAppIcons.collectAsState(initial = true)
            val dotsMode by app.prefs.dotsMode.collectAsState(initial = FeatureDefaults.DOTS_MODE)
            val themedIcons by app.prefs.themedIcons.collectAsState(initial = false)
            val notificationBadges by app.prefs.notificationBadges.collectAsState(initial = false)
            val notificationPreviews by app.prefs.notificationPreviews.collectAsState(initial = false)
            val notificationTextSp by app.prefs.notificationTextSp.collectAsState(initial = 12)
            val badgeColor by app.prefs.notificationBadgeColor.collectAsState(initial = null)
            val iconShape by app.prefs.iconShape.collectAsState(initial = IconShape.SYSTEM)
            val themePreset by app.prefs.themePreset.collectAsState(initial = FeatureDefaults.THEME_PRESET)
            val popupShowNotifications by app.prefs.popupShowNotifications.collectAsState(initial = FeatureDefaults.POPUP_SHOW_NOTIFICATIONS)
            val popupShowShortcuts by app.prefs.popupShowShortcuts.collectAsState(initial = true)
            val popupShowActions by app.prefs.popupShowActions.collectAsState(initial = FeatureDefaults.POPUP_SHOW_ACTIONS)
            val popupShowFavorite by app.prefs.popupShowFavorite.collectAsState(initial = true)
            val popupShowEdit by app.prefs.popupShowEdit.collectAsState(initial = true)
            val popupShowAppInfo by app.prefs.popupShowAppInfo.collectAsState(initial = true)
            val popupShowMoveFolder by app.prefs.popupShowMoveFolder.collectAsState(initial = true)
            val popupShowHide by app.prefs.popupShowHide.collectAsState(initial = true)
            val notificationDigest by app.prefs.notificationDigest.collectAsState(initial = FeatureDefaults.NOTIFICATION_DIGEST)
            val nowPlayingOnlyLive by app.prefs.nowPlayingOnlyLive.collectAsState(initial = FeatureDefaults.NOW_PLAYING_ONLY_LIVE)
            val notificationLineReply by app.prefs.notificationLineReply.collectAsState(initial = FeatureDefaults.NOTIFICATION_LINE_REPLY)
            val folderSwipeMenu by app.prefs.folderSwipeMenu.collectAsState(initial = FeatureDefaults.FOLDER_SWIPE_MENU)
            val limitWidgets by app.prefs.limitWidgets.collectAsState(initial = FeatureDefaults.LIMIT_WIDGETS)
            val iconConfig = remember(
                iconPackPackage,
                iconOverrides,
                showAppIcons,
                dotsMode,
                themedIcons,
                notificationBadges,
                notificationPreviews,
                notificationTextSp,
                badgeColor,
                iconShape,
                popupShowNotifications,
                popupShowShortcuts,
                popupShowActions,
                popupShowFavorite,
                popupShowEdit,
                popupShowAppInfo,
                popupShowMoveFolder,
                popupShowHide,
                notificationDigest,
                nowPlayingOnlyLive,
                notificationLineReply,
                folderSwipeMenu,
                limitWidgets,
            ) {
                IconConfig(
                    pack = iconPackPackage,
                    overrides = iconOverrides,
                    showIcons = showAppIcons,
                    dots = dotsMode,
                    themed = themedIcons,
                    notificationBadges = notificationBadges,
                    notificationPreviews = notificationPreviews,
                    notificationTextSp = notificationTextSp,
                    badgeColor = badgeColor,
                    shape = iconShape,
                    popupShowNotifications = popupShowNotifications,
                    popupShowShortcuts = popupShowShortcuts,
                    popupShowActions = popupShowActions,
                    popupShowFavorite = popupShowFavorite,
                    popupShowEdit = popupShowEdit,
                    popupShowAppInfo = popupShowAppInfo,
                    popupShowMoveFolder = popupShowMoveFolder,
                    popupShowHide = popupShowHide,
                    notificationDigest = notificationDigest,
                    nowPlayingOnlyLive = nowPlayingOnlyLive,
                    notificationLineReply = notificationLineReply,
                    folderSwipeMenu = folderSwipeMenu,
                    limitWidgets = limitWidgets,
                )
            }

            VictoriaTheme(font = font, fontFile = fontFile, preset = themePreset) {
                CompositionLocalProvider(LocalIconConfig provides iconConfig) {
                    Box(Modifier.fillMaxSize()) {
                        VictoriaNavHost(
                        app = app,
                        homeIntentTick = homeIntentTick,
                        typedToSearch = typedToSearch,
                        onTypedToSearchHandled = { handled -> typedToSearch = typedToSearch - handled.toSet() },
                        font = font,
                        hideStatusBar = hideStatusBar,
                        hideStatusBarAppList = hideStatusBarAppList,
                        iconPackPackage = iconPackPackage,
                        iconOverrides = iconOverrides,
                        onPeekStatusBar = { if (peekSeconds > 0) statusBarPeek = true },
                        onAppListVisibleChange = { appListOpen = it },
                    )
                        UsageNudge(
                            app = app,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
        }
    }

    /**
     * Lets the window reach the whole screen, cutout included.
     *
     * Drawing edge to edge is not on its own enough to be allowed up there. The default rule is
     * that a window may extend into the cutout only while the cutout is covered by a system bar
     * — so with the status bar hidden the window is pushed below it instead, and the strip it
     * leaves behind belongs to nobody: the wallpaper shows through the dim on the home screen
     * and through the settings screen's own background.
     *
     * ALWAYS rather than SHORT_EDGES wherever there is one, because this rotates: sideways the
     * cutout is on a long edge, which SHORT_EDGES does not cover and which would letterbox the
     * window all over again. What the insets mean is unchanged — the screens that must keep
     * clear of the cutout already pad themselves by it.
     */
    private fun allowDrawingBehindTheCutout() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    /**
     * Typing on a hardware keyboard opens the app list and starts searching.
     *
     * A phone with keys has nowhere else for a keystroke to go on a home screen, and reaching
     * for the search field first is the long way round to the thing you already started
     * spelling. Only printable characters count: the volume keys, the arrows and everything
     * else keep doing their own jobs.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
            return super.onKeyDown(keyCode, event)
        }
        // Backspace once something has been typed, or the only way to fix a typo is to throw
        // the whole search away and start it again.
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            typedToSearch = typedToSearch + TypedKey(nextTypedSeq++, null)
            return true
        }
        val typed = event.unicodeChar.takeIf { it != 0 }?.toChar()
        if (typed == null || typed.isISOControl()) return super.onKeyDown(keyCode, event)
        // A space is a character in half the app names there are, but it is not something to
        // open a search with — on its own it would start a query that looks like nothing.
        if (typed == ' ' && typedToSearch.isEmpty()) return super.onKeyDown(keyCode, event)
        typedToSearch = typedToSearch + TypedKey(nextTypedSeq++, typed)
        return true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Focus comes back when the shade closes, which is exactly when the bar may have been
        // left behind. Asked again only when it is actually wrong: asking for the state it is
        // already in restarts the fade, and a fade out begins by showing the bar in full.
        if (!hasFocus) return
        // Coming back from an app that showed it, the bar would otherwise stay.
        if (desiredNavBarHidden) applyNavBar(true)
        val want = desiredStatusBarVisible ?: return
        // Coming back from an app, the system hides the bar again with a fade of its own, and
        // the insets already read as hidden while it plays. An instant hide cuts that fade
        // short, and costs nothing when the bar is already gone.
        if (!want && hideStatusBarInstantly) {
            StatusBarFader.setVisible(window, visible = false, instant = true)
            return
        }
        val actual = ViewCompat.getRootWindowInsets(window.decorView)
            ?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: return
        if (actual != want) StatusBarFader.setVisible(window, visible = want, instant = hideStatusBarInstantly)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing HOME re-delivers the intent to us; treat it as "go back to the home screen".
        homeIntentTick++
    }

    override fun onStart() {
        super.onStart()
        (application as VictoriaApp).widgetHost.startListening()
        NowPlayingListenerService.rebindIfPermitted(this)
        // The clock widget's own rows go stale on their own — an event passes, an alarm is
        // set, "in 20 minutes" stops being true. Half an hour is the shortest the system will
        // wake a widget on a schedule, so the other half of keeping it honest is redrawing it
        // whenever the home screen is actually being looked at, which costs nothing when it
        // has not changed.
        ClockWidgetProvider.renderAll(this)
    }

    override fun onStop() {
        (application as VictoriaApp).widgetHost.stopListening()
        // The fader holds a static controller for this window; don't outlive the Activity.
        StatusBarFader.release()
        super.onStop()
    }
}