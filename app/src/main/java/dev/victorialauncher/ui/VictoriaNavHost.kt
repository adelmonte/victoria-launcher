// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui

import android.app.Activity.RESULT_OK
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.service.HapticUtil
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.isSystemInDarkTheme
import android.content.ContextWrapper
import android.app.Activity
import dev.victorialauncher.TypedKey
import dev.victorialauncher.VictoriaApp
import android.widget.Toast
import androidx.compose.runtime.produceState
import dev.victorialauncher.data.IconShape
import dev.victorialauncher.data.AppFont
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.PrivateSpace
import dev.victorialauncher.data.AzStripVisibility
import dev.victorialauncher.data.EdgeSide
import dev.victorialauncher.data.RippleParams
import dev.victorialauncher.data.ScrubStyle
import dev.victorialauncher.data.ScrubBubbleShape
import dev.victorialauncher.data.EntryKeys
import dev.victorialauncher.data.FavoritesSource
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.data.IconSide
import dev.victorialauncher.data.HomePaddings
import dev.victorialauncher.data.QuickLaunchSlot
import dev.victorialauncher.data.TextColorMode
import androidx.compose.ui.res.stringResource
import dev.victorialauncher.R
import dev.victorialauncher.data.folderIdFromToken
import dev.victorialauncher.data.listedTagNames
import dev.victorialauncher.data.resolveLinkedFolder
import dev.victorialauncher.data.folderToken
import dev.victorialauncher.data.stripsOtherProfiles
import dev.victorialauncher.media.isListenerEnabled
import dev.victorialauncher.service.SystemUi
import dev.victorialauncher.ui.common.IconPickerScreen
import dev.victorialauncher.ui.common.IconStyle
import dev.victorialauncher.ui.common.LocalIconConfig
import dev.victorialauncher.ui.common.clearIconCache
import dev.victorialauncher.ui.common.encodePackOverride
import dev.victorialauncher.ui.common.warmIconCache
import dev.victorialauncher.ui.common.iconCacheGeneration
import dev.victorialauncher.ui.common.iconColorKeys
import dev.victorialauncher.ui.home.FavoriteEntry
import dev.victorialauncher.ui.home.HomeRoute
import dev.victorialauncher.ui.home.HomeSettings
import dev.victorialauncher.ui.settings.AppPickerScreen
import dev.victorialauncher.ui.settings.FolderAppsScreen
import dev.victorialauncher.ui.settings.HiddenAppsScreen
import dev.victorialauncher.ui.theme.DEFAULT_SHADOW_STRENGTH
import dev.victorialauncher.ui.settings.ManageFavoritesScreen
import dev.victorialauncher.ui.settings.SettingsScreen
import dev.victorialauncher.ui.settings.TagsScreen
import dev.victorialauncher.ui.theme.rememberContentColor
import dev.victorialauncher.widget.ClockWidgetProvider
import dev.victorialauncher.widget.WidgetPickerActivity
import dev.victorialauncher.widget.WidgetSlotActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Collects the stored settings once and hosts the navigation graph.
 *
 * Everything the destinations need is read here rather than in each screen, so the DataStore
 * is collected once per key instead of once per consumer.
 */
@Composable
fun VictoriaNavHost(
    app: VictoriaApp,
    homeIntentTick: Int,
    typedToSearch: List<TypedKey>,
    onTypedToSearchHandled: (List<TypedKey>) -> Unit,
    font: AppFont,
    hideStatusBar: Boolean,
    hideStatusBarAppList: Boolean,
    iconPackPackage: String?,
    iconOverrides: Map<String, String>,
    onPeekStatusBar: () -> Unit,
    /** Reported up so the status bar can stay put while the overlay is showing. */
    onAppListVisibleChange: (Boolean) -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Enumerating every installed app costs a PackageManager round trip per app; doing it in
    // the first composition is what stalled the cold start. Load it off the main thread and
    // let the home screen render against an empty list for the first frame.
    var appsAndSpace by remember { mutableStateOf(AppsAndSpace(PrivateSpace.Absent, emptyList())) }
    val allApps = appsAndSpace.apps
    // An update that renames an app's activity changes its key; carry what was stored under
    // the old one across, or the app drops out of favorites and loses its name (#198).
    LaunchedEffect(allApps) {
        val keys = allApps.filter { it.kind == EntryKind.APP }.map { it.key }
        if (keys.isNotEmpty()) app.prefs.followMovedActivities(keys)
    }
    // Kept beside the list because the settings screens need it for keys whose rows are
    // deliberately absent: a favorite inside a locked private space has nothing to look up.
    val privateSpace = appsAndSpace.privateSpace
    // Reloads are started from half a dozen independent places and overlap; this is what keeps
    // the most recently read answer the one on screen. See [ReloadOrder].
    val reloadOrder = remember { ReloadOrder() }

    /**
     * [known] is the state to enumerate against when the caller already has one it trusts more
     * than a fresh read would be — a lock it has just been granted, which the system has not
     * finished applying and would still describe as an open space.
     *
     * [pass] is the number this reload took from [reloadOrder] before it read anything.
     */
    suspend fun reloadApps(known: PrivateSpace?, pass: Long) {
        val (state, apps) = withContext(Dispatchers.Default) {
            // Resolved once and handed on, so the list and what the settings screens conceal
            // can never disagree about whether the space was open when it was read.
            val state = known ?: app.appRepository.privateSpace()
            state to app.appRepository.queryAllApps(state)
        }
        // Overtaken while it ran: this list was enumerated against a state that is no longer
        // the newest thing known about the device, and publishing it would put a locked
        // space's apps back under an open padlock. Nothing is lost by dropping it — the pass
        // that overtook this one publishes a list of its own.
        if (reloadOrder.mayPublish(pass)) appsAndSpace = AppsAndSpace(state, apps)
    }

    // A shortcut pinned through the confirm screen, or unpinned from a menu, changes what
    // there is to list without any package changing — so nothing here would otherwise notice.
    val shortcutChanges by app.appRepository.shortcutChanges.collectAsState()
    LaunchedEffect(shortcutChanges) { reloadApps(known = null, pass = reloadOrder.begin()) }

    /**
     * Takes a state that has just been resolved and acts on what it conceals at once, on the
     * list already in hand, before the reload that will take a moment.
     *
     * The reload is a full enumeration: every profile, every activity, an icon cache thrown
     * away and rebuilt. That is long enough to read the names off a home screen, and a lock
     * that only takes effect at the end of it has left them there for exactly that long.
     *
     * Publishes nothing once [pass] has been superseded, for the same reason the reload does
     * not: this state was read before a newer one, and the direction a stale state goes wrong
     * in is the one that un-conceals.
     */
    fun adoptPrivateSpace(state: PrivateSpace, pass: Long) {
        if (!reloadOrder.mayPublish(pass)) return
        appsAndSpace = AppsAndSpace(
            state,
            appsAndSpace.apps.filterNot { it.kind == EntryKind.PRIVATE_SPACE || state.conceals(it.key) } +
                app.appRepository.privateSpaceRow(state),
        )
    }
    LaunchedEffect(Unit) { reloadApps(known = null, pass = reloadOrder.begin()) }

    // Before anything the user does can write to the store, so "the store is empty" still
    // means "this is a first run" when it is read.
    LaunchedEffect(Unit) { app.prefs.ensureInstallMarker() }

    DisposableEffect(Unit) {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        fun refresh() {
            scope.launch {
                // Taken before the read, so anything already enumerating is superseded by the
                // moment this pass looked rather than by the moment it finished.
                val pass = reloadOrder.begin()
                // The private space first and on its own: whatever it conceals leaves the list
                // that is on screen now, rather than when the enumeration below comes back.
                val state = withContext(Dispatchers.Default) { app.appRepository.privateSpace() }
                adoptPrivateSpace(state, pass)
                // An app that ships a new icon in an update changes none of the cache
                // key's components, so nothing else would invalidate the stale bitmap.
                clearIconCache()
                reloadApps(state, pass)
            }
        }

        // An icon pack's own changes also mean reading it again, not only redrawing from it.
        fun refreshPackage(packageName: String?) {
            packageName?.let(app.iconPackRepository::invalidate)
            refresh()
        }

        // LauncherApps reports package changes across every profile. The PACKAGE_* broadcasts
        // only ever describe the profile we run in, so an app installed into a work profile or
        // a private space would never reach the list.
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = refreshPackage(packageName)
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refreshPackage(packageName)
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = refreshPackage(packageName)
            override fun onPackagesAvailable(names: Array<out String>?, user: UserHandle?, replacing: Boolean) {
                names?.forEach(app.iconPackRepository::invalidate)
                refresh()
            }
            override fun onPackagesUnavailable(names: Array<out String>?, user: UserHandle?, replacing: Boolean) {
                names?.forEach(app.iconPackRepository::invalidate)
                refresh()
            }
            override fun onPackagesSuspended(names: Array<out String>?, user: UserHandle?) = refresh()
            override fun onPackagesUnsuspended(names: Array<out String>?, user: UserHandle?) = refresh()
            // A shortcut can be added, renamed, re-iconed or switched off while we are
            // showing it, none of which is a package change.
            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: MutableList<ShortcutInfo>,
                user: UserHandle,
            ) = refresh()
        }
        runCatching { launcherApps.registerCallback(callback) }

        // Locking or unlocking a private space changes no package, so no package callback
        // ever fires for it — it arrives as one of these instead. Android 15 sends PROFILE_-
        // UNAVAILABLE then PROFILE_INACCESSIBLE on locking and the matching pair on
        // unlocking, including when the screen going off re-locks the space on its own.
        // Written as strings because the Intent constants are newer than this app's minimum.
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction("android.intent.action.PROFILE_AVAILABLE")
            addAction("android.intent.action.PROFILE_UNAVAILABLE")
            addAction("android.intent.action.PROFILE_ACCESSIBLE")
            addAction("android.intent.action.PROFILE_INACCESSIBLE")
            addAction("android.intent.action.PROFILE_ADDED")
            addAction("android.intent.action.PROFILE_REMOVED")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = refresh()
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        onDispose {
            runCatching { launcherApps.unregisterCallback(callback) }
            context.unregisterReceiver(receiver)
        }
    }

    // A broadcast is the only other thing that ever says the space has locked, and it is one
    // thing: it is only heard while this is composed, the system re-locks the space by itself
    // whenever the screen goes off, and a lock that was missed stays missed until something
    // else happens to reload. Coming back to the launcher is the moment that matters, so the
    // state is read again there — a handful of binder calls, with the enumeration behind it
    // only when the answer actually changed.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_START) return@LifecycleEventObserver
            scope.launch {
                val probe = withContext(Dispatchers.Default) { app.appRepository.privateSpace() }
                if (probe == appsAndSpace.privateSpace) {
                    // Android's "hide when locked" is set in Settings while the space stays
                    // locked, so the state reads the same and only the padlock row differs.
                    val row = withContext(Dispatchers.Default) { app.appRepository.privateSpaceRow(probe) }
                    val shown = appsAndSpace.apps.filter { it.kind == EntryKind.PRIVATE_SPACE }
                    if (row.map { it.componentName } == shown.map { it.componentName }) return@launch
                    val pass = reloadOrder.begin()
                    val state = withContext(Dispatchers.Default) { app.appRepository.privateSpace() }
                    adoptPrivateSpace(state, pass)
                    return@launch
                }
                // Only once there is something to do: a number taken to decide nothing changed
                // would supersede a reload already running and leave the list as it was. But
                // the read above was made before the number, so something newer may have
                // published in between — a lock, say — and acting on it now would outrank that.
                // So the number is taken first and the space is read again under it.
                val pass = reloadOrder.begin()
                val state = withContext(Dispatchers.Default) { app.appRepository.privateSpace() }
                adoptPrivateSpace(state, pass)
                clearIconCache()
                reloadApps(state, pass)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hiddenApps by app.prefs.hiddenApps.collectAsState(initial = emptySet())
    val favoriteKeys by app.prefs.favorites.collectAsState(initial = emptyList())
    val frequentExcluded by app.prefs.frequentExcluded.collectAsState(initial = emptySet())
    val frequentPinned by app.prefs.frequentPinned.collectAsState(initial = emptySet())
    val favoritesEverSet by app.prefs.favoritesEverSet.collectAsState(initial = true)
    val edgeZoneBandOnly by app.prefs.edgeZoneBandOnly.collectAsState(initial = false)
    val holdScroll by app.prefs.holdScroll.collectAsState(initial = false)
    val stripFollowsPastEnds by app.prefs.stripFollowsPastEnds.collectAsState(initial = false)
    val releaseToLaunch by app.prefs.releaseToLaunch.collectAsState(initial = FeatureDefaults.RELEASE_TO_LAUNCH)
    val dimOthersScrubbing by app.prefs.dimOthersScrubbing.collectAsState(initial = true)
    val markWorkApps by app.prefs.markWorkApps.collectAsState(initial = true)
    val textShadow by app.prefs.textShadow.collectAsState(initial = false)
    val textShadowStrength by app.prefs.textShadowStrength.collectAsState(initial = DEFAULT_SHADOW_STRENGTH)
    val compactTapArea by app.prefs.compactTapArea.collectAsState(initial = false)
    val stayAfterPrivateUnlock by app.prefs.stayAfterPrivateUnlock.collectAsState(initial = false)
    val privateSpaceSection by app.prefs.privateSpaceSection.collectAsState(initial = false)
    val foldersInAppList by app.prefs.foldersInAppList.collectAsState(initial = false)
    val foldersAtTop by app.prefs.foldersAtTop.collectAsState(initial = false)
    val hideFolderApps by app.prefs.hideFolderApps.collectAsState(initial = false)
    val closeListFolders by app.prefs.closeListFolders.collectAsState(initial = false)
    val recentSection by app.prefs.recentSection.collectAsState(initial = false)
    val recentSectionCount by app.prefs.recentSectionCount.collectAsState(initial = 5)
    val edgeZoneInsetDp by app.prefs.edgeZoneInsetDp.collectAsState(initial = 0)
    val edgeZoneInsetAuto by app.prefs.edgeZoneInsetAuto.collectAsState(initial = true)
    val webSearchFallback by app.prefs.webSearchFallback.collectAsState(initial = false)
    val swipeUpOpensSearch by app.prefs.swipeUpOpensSearch.collectAsState(initial = FeatureDefaults.SWIPE_UP_OPENS_SEARCH)
    val holdScrollSpeed by app.prefs.holdScrollSpeed.collectAsState(initial = 4)
    // Noted the first time there is one, and never unset. Whether the hint is still wanted is a
    // question about whether someone has done this before, not about the list being empty now.
    LaunchedEffect(favoriteKeys.isNotEmpty()) {
        if (favoriteKeys.isNotEmpty()) app.prefs.markFavoritesEverSet()
    }
    val nameOverrides by app.prefs.nameOverrides.collectAsState(initial = emptyMap())
    val searchTags by app.prefs.searchTags.collectAsState(initial = emptyMap())
    val tagAliases by app.prefs.tagAliases.collectAsState(initial = emptyMap())
    val iconSizeDp by app.prefs.iconSizeDp.collectAsState(initial = 56)
    val labelSizeSp by app.prefs.labelSizeSp.collectAsState(initial = 16)
    val itemSpacingDp by app.prefs.itemSpacingDp.collectAsState(initial = 10)
    val sidePaddingDp by app.prefs.sidePaddingDp.collectAsState(initial = 20)
    val nowPlayingHeightDp by app.prefs.nowPlayingHeightDp.collectAsState(initial = 64)
    val homePaddings by app.prefs.homePaddings.collectAsState(initial = HomePaddings.Default)
    val edgeSide by app.prefs.edgeSide.collectAsState(initial = EdgeSide.RIGHT)
    val stripMirror by app.prefs.stripMirror.collectAsState(initial = false)
    val scrubStyle by app.prefs.scrubStyle.collectAsState(initial = ScrubStyle.BELL)
    val scrubBubbleShape by app.prefs.scrubBubbleShape.collectAsState(initial = ScrubBubbleShape.ROUNDED)
    val scrubReachPercent by app.prefs.scrubReachPercent.collectAsState(initial = 100)
    val rippleParams by app.prefs.rippleParams.collectAsState(initial = RippleParams())
    val azStripVisibility by app.prefs.azStripVisibility.collectAsState(initial = AzStripVisibility.NEVER)
    val showAlphabet by app.prefs.showAlphabet.collectAsState(initial = true)
    val alignRight by app.prefs.alignRight.collectAsState(initial = false)
    val dimWallpaperAlpha by app.prefs.dimWallpaperAlpha.collectAsState(initial = 0.35f)
    val hapticsEnabled by app.prefs.hapticsEnabled.collectAsState(initial = true)
    val hapticsIgnoreSystem by app.prefs.hapticsIgnoreSystem.collectAsState(initial = false)
    SideEffect { HapticUtil.ignoreSystemSetting = hapticsIgnoreSystem }
    val dimHomeAlpha by app.prefs.dimHomeAlpha.collectAsState(initial = 0f)
    val showFavoriteLabels by app.prefs.showFavoriteLabels.collectAsState(initial = true)
    val textColorMode by app.prefs.textColorMode.collectAsState(initial = TextColorMode.AUTO)
    val doubleTapToLock by app.prefs.doubleTapToLock.collectAsState(initial = false)
    val widgetId by app.prefs.widgetId.collectAsState(initial = -1)
    val widgetPosition by app.prefs.widgetPosition.collectAsState(initial = 0)
    val widgetHeightDp by app.prefs.widgetHeightDp.collectAsState(initial = 180)
    val widgetsStacked by app.prefs.widgetsStacked.collectAsState(initial = false)
    val widgetHeightAuto by app.prefs.widgetHeightAuto.collectAsState(initial = false)
    val nowPlayingEnabled by app.prefs.nowPlayingEnabled.collectAsState(initial = FeatureDefaults.NOW_PLAYING_ENABLED)
    val storedFolders by app.prefs.folders.collectAsState(initial = emptyList())
    val alphabeticalKeys = remember(allApps, nameOverrides) {
        allApps.sortedBy { (nameOverrides[it.key] ?: it.label).lowercase() }.map { it.key }
    }
    // Linked folders get their members here, so everything that draws a folder sees them. The
    // stored tags, not the gated ones: switching tags off does not empty a folder.
    val folders = remember(storedFolders, searchTags, alphabeticalKeys, hiddenApps) {
        storedFolders.map { resolveLinkedFolder(it, searchTags, alphabeticalKeys, hiddenApps) }
    }
    val widgetIds by app.prefs.widgetIds.collectAsState(initial = emptyList())
    val widgetSidePaddingDp by app.prefs.widgetSidePaddingDp.collectAsState(initial = sidePaddingDp)
    val widgetOffsetXDp by app.prefs.widgetOffsetXDp.collectAsState(initial = 0)
    val swipeUpOpensList by app.prefs.swipeUpOpensList.collectAsState(initial = FeatureDefaults.SWIPE_UP_OPENS_LIST)
    val swipeUpAction by app.prefs.swipeUpAction.collectAsState(
        initial = EntryKeys.APP_LIST.takeIf { FeatureDefaults.SWIPE_UP_OPENS_LIST },
    )
    val swipeDownAction by app.prefs.swipeDownAction.collectAsState(initial = EntryKeys.NOTIFICATIONS)
    val appListSearchEnabled by app.prefs.appListSearchEnabled.collectAsState(initial = FeatureDefaults.APPLIST_SEARCH_ENABLED)
    val appListSearchBottom by app.prefs.appListSearchBottom.collectAsState(initial = false)
    val sectionTopPercent by app.prefs.sectionTopPercent.collectAsState(initial = 26)
    val closeFolderOnLaunch by app.prefs.closeFolderOnLaunch.collectAsState(initial = false)
    val oneFolderOpen by app.prefs.oneFolderOpen.collectAsState(initial = false)
    val azClearOfWidgets by app.prefs.azClearOfWidgets.collectAsState(initial = true)
    val hideNavBar by app.prefs.hideNavBar.collectAsState(initial = false)
    val showListHeaders by app.prefs.showListHeaders.collectAsState(initial = true)
    val showSettingsRow by app.prefs.showSettingsRow.collectAsState(initial = true)
    val cornerButtonKey by app.prefs.cornerButtonKey.collectAsState(initial = null)
    val autoKeyboard by app.prefs.autoKeyboard.collectAsState(initial = false)
    val lastLetterToLine by app.prefs.lastLetterToLine.collectAsState(initial = false)
    val showFavoriteIcons by app.prefs.showFavoriteIcons.collectAsState(initial = true)
    val favoritesSource by app.prefs.favoritesSource.collectAsState(initial = FavoritesSource.MANUAL)
    val frequentCount by app.prefs.frequentCount.collectAsState(initial = 6)
    val appListSearchHidden by app.prefs.appListSearchHidden.collectAsState(initial = false)
    val sortByUsage by app.prefs.sortByUsage.collectAsState(initial = false)
    val sortByIconColor by app.prefs.sortByIconColor.collectAsState(initial = false)
    val launchCounts by app.prefs.launchCounts.collectAsState(initial = emptyMap())
    val edgeZoneWidthDp by app.prefs.edgeZoneWidthDp.collectAsState(initial = 56)
    val quickLaunchLeftKey by app.prefs.quickLaunchLeft.collectAsState(initial = null)
    val quickLaunchRightKey by app.prefs.quickLaunchRight.collectAsState(initial = null)
    val showAppIcons by app.prefs.showAppIcons.collectAsState(initial = true)
    val notificationBadges by app.prefs.notificationBadges.collectAsState(initial = false)
    val notificationPreviews by app.prefs.notificationPreviews.collectAsState(initial = false)
    val notificationTextSp by app.prefs.notificationTextSp.collectAsState(initial = 12)
    val notificationBadgeColor by app.prefs.notificationBadgeColor.collectAsState(initial = null)
    val fontFile by app.prefs.fontFile.collectAsState(initial = null)
    val textColorCustom by app.prefs.textColorCustom.collectAsState(initial = 0xFFFFFFFF.toInt())
    val dimColor by app.prefs.dimColor.collectAsState(initial = 0xFF000000.toInt())
    val rotatesByDefault = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val allowRotationPref by app.prefs.allowRotation.collectAsState(initial = null)
    val shortcutSwipe by app.prefs.shortcutSwipe.collectAsState(initial = ShortcutSwipe.RIGHT)
    val allowRotation = allowRotationPref ?: rotatesByDefault
    val iconShape by app.prefs.iconShape.collectAsState(initial = IconShape.SYSTEM)
    val themedIcons by app.prefs.themedIcons.collectAsState(initial = false)
    val alignment by app.prefs.alignment.collectAsState(initial = HomeAlignment.LEFT)
    val appListAlignment by app.prefs.appListAlignment.collectAsState(initial = HomeAlignment.LEFT)
    val iconSide by app.prefs.iconSide.collectAsState(initial = IconSide.LEFT)
    val statusBarPeekSeconds by app.prefs.statusBarPeekSeconds.collectAsState(initial = 5)
    val scrubBand by app.prefs.scrubBand.collectAsState(initial = null)
    val layoutDefaultsVersion by app.prefs.layoutDefaultsVersion.collectAsState(initial = null)

    // A brand new launcher gets its own clock, so the home screen is not simply empty on first
    // sight. Only ever on an install that has never been set up — the marker is written once,
    // before anything the user does — and only while there is no widget at all, so nobody's
    // arrangement is added to and a widget they removed does not come back.
    LaunchedEffect(layoutDefaultsVersion, widgetIds) {
        if (layoutDefaultsVersion != 1 || widgetIds.isNotEmpty()) return@LaunchedEffect
        val manager = AppWidgetManager.getInstance(context)
        val id = app.widgetHost.allocateAppWidgetId()
        val bound = runCatching {
            manager.bindAppWidgetIdIfAllowed(id, ClockWidgetProvider.componentName(context))
        }.getOrDefault(false)
        if (!bound) {
            // Binding is refused unless this launcher holds the home role, which it may not
            // yet on the very first run. The id is given back rather than left stranded.
            runCatching { app.widgetHost.deleteAppWidgetId(id) }
            return@LaunchedEffect
        }
        ClockWidgetProvider.render(context, manager, id)
        if (!app.prefs.addWidgetId(id)) runCatching { app.widgetHost.deleteAppWidgetId(id) }
    }
    val welcomeSeen by app.prefs.welcomeSeen.collectAsState(initial = true)
    val hasCustomLayout by app.prefs.hasCustomLayout.collectAsState(initial = true)
    val hasCustomFavoritesTop by app.prefs.hasCustomFavoritesTop.collectAsState(initial = true)
    var settingsTick by remember { mutableIntStateOf(0) }
    val contentColor = rememberContentColor(textColorMode, textColorCustom)
    val homeIconOverrides by app.prefs.homeIconOverrides.collectAsState(initial = emptyMap())

    // The status bar icons were always light, which a light wallpaper swallows (#229). Over the
    // home screen they take the text's lead; over the settings screens, the theme's. The
    // navigation bar is left alone: asking it for dark icons has some phones paint an opaque
    // light strip behind it (#232), and its gesture handle already adapts on its own.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val onHome = backStackEntry?.destination?.route == "home"
    val systemDark = isSystemInDarkTheme()
    val barView = LocalView.current
    SideEffect {
        var ctx: Context? = barView.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        val window = (ctx as? Activity)?.window ?: return@SideEffect
        val darkIcons = if (onHome) contentColor.luminance() < 0.5f else !systemDark
        WindowCompat.getInsetsController(window, barView).isAppearanceLightStatusBars = darkIcons
    }

    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    // The number the hidden-apps screen itself arrives at, rather than the size of the stored
    // set: that screen lists rows, and a hidden app inside a locked private space has no row.
    // Counting the stored set in the subtitle says out loud how many apps are in there.
    val hiddenShownCount = remember(allApps, hiddenApps) { allApps.count { it.key in hiddenApps } }
    val foldersById = remember(folders) { folders.associateBy { it.id } }

    // A favorites row is an app or a folder; both come out of the same ordered token list.
    //
    // Or out of what has actually been opened, when the section is set to keep itself. The rows
    // are the same rows either way — it is the list that is computed, not what is drawn from it
    // — so nothing downstream knows or cares which of the two it was handed.
    //
    // Folders are not in the computed list: a folder is something someone made, and there is no
    // count of openings that would put one together.
    val favoriteEntries = remember(
        favoritesSource,
        favoriteKeys,
        appsByKey,
        foldersById,
        if (favoritesSource == FavoritesSource.FREQUENT) launchCounts else emptyMap(),
        frequentCount,
        frequentExcluded,
        frequentPinned,
    ) {
        if (favoritesSource == FavoritesSource.FREQUENT) {
            // Kept apps first, then the count's worth of most used on top of them.
            val pinned = frequentPinned.mapNotNull { appsByKey[it] }
                .sortedBy { it.label.lowercase() }
                .map { FavoriteEntry.App(it) }
            pinned + launchCounts.asSequence()
                .filter { it.value > 0 }
                // Before take, so the next most-used app moves up into the slot rather than
                // the row simply going missing.
                .filter { it.key !in frequentExcluded && it.key !in frequentPinned }
                .mapNotNull { (key, count) -> appsByKey[key]?.let { it to count } }
                .sortedWith(
                    compareByDescending<Pair<AppInfo, Int>> { it.second }
                        .thenBy { it.first.label.lowercase() }
                )
                .take(frequentCount)
                .map { FavoriteEntry.App(it.first) }
                .toList()
        } else {
            favoriteKeys.mapNotNull { token ->
                val folderId = folderIdFromToken(token)
                if (folderId != null) {
                    foldersById[folderId]?.let { FavoriteEntry.FolderRef(it) }
                } else {
                    appsByKey[token]?.let { FavoriteEntry.App(it) }
                }
            }
        }
    }

    // Rasterise icons in the background so opening the A-Z list doesn't have to. Favorites and
    // folder members go first: they are what the home screen needs before anything else.
    val listIconPx = with(LocalDensity.current) { iconSizeDp.dp.roundToPx() }
    val priorityKeys = remember(favoriteKeys, folders) {
        favoriteKeys.toSet() + folders.flatMap { it.apps }
    }
    // Same style the rows will ask for, or the warm pass fills the cache under keys nothing
    // then looks up, and every icon is rasterised twice.
    val iconCfg = LocalIconConfig.current
    val scheme = MaterialTheme.colorScheme
    val iconStyle = remember(iconCfg, scheme) {
        IconStyle(
            shape = iconCfg.shape,
            themed = iconCfg.themed,
            background = scheme.primaryContainer.toArgb(),
            foreground = scheme.onPrimaryContainer.toArgb(),
        )
    }
    val cacheGeneration by iconCacheGeneration.collectAsState()
    LaunchedEffect(
        allApps, iconPackPackage, iconOverrides, listIconPx, priorityKeys, iconStyle, cacheGeneration, iconCfg.dots,
    ) {
        // Dots are drawn in place of the icons, so there is nothing to have ready.
        if (iconCfg.dots) return@LaunchedEffect
        warmIconCache(context, allApps, iconPackPackage, iconOverrides, listIconPx, iconStyle, priorityKeys)
    }
    // Only worked out while the list is sorted by color; null puts it back to A-Z.
    val iconColors by produceState<Map<String, Int>?>(
        null, sortByIconColor, allApps, iconPackPackage, iconOverrides, cacheGeneration,
    ) {
        value = if (sortByIconColor) iconColorKeys(context, allApps, iconPackPackage, iconOverrides) else null
    }

    // Written through the document picker rather than to a path of our own: the file is the
    // user's to keep, and this way it lands wherever they keep things without the app asking
    // for storage it otherwise never needs.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            // Every state but Absent strips, including the ones with no serial to strip by:
            // an unreadable space is the case most in need of it, and it is the case a strip
            // keyed on the serial does nothing in.
            val stripOtherProfiles = privateSpace.stripsOtherProfiles
            val omittedPrivateSpace = withContext(Dispatchers.IO) {
                runCatching {
                    val result = app.prefs.exportJson(stripOtherProfiles)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(result.json.toByteArray()) }
                        ?: return@runCatching null
                    result.omittedPrivateSpace
                }.getOrNull()
            }
            Toast.makeText(
                context,
                when (omittedPrivateSpace) {
                    null -> R.string.settings_backup_failed
                    true -> R.string.settings_export_done_private_omitted
                    false -> R.string.settings_export_done
                },
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            val ok = text != null && app.prefs.importJson(text)
            Toast.makeText(
                context,
                if (ok) R.string.settings_import_done else R.string.settings_backup_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val settings = HomeSettings(
        iconSizeDp = iconSizeDp,
        labelSizeSp = labelSizeSp,
        itemSpacingDp = itemSpacingDp,
        sidePaddingDp = sidePaddingDp,
        nowPlayingHeightDp = nowPlayingHeightDp,
        nowPlayingEnabled = nowPlayingEnabled,
        edgeSide = edgeSide,
        stripMirror = stripMirror,
        scrubStyle = scrubStyle,
        scrubBubbleShape = scrubBubbleShape,
        scrubReachPercent = scrubReachPercent,
        rippleParams = rippleParams,
        azStripVisibility = azStripVisibility,
        shortcutSwipe = shortcutSwipe,
        showAlphabet = showAlphabet,
        alignment = alignment,
        appListAlignment = appListAlignment,
        iconSide = iconSide,
        widgetSidePaddingDp = widgetSidePaddingDp,
        widgetOffsetXDp = widgetOffsetXDp,
        edgeZoneWidthDp = edgeZoneWidthDp,
        swipeUpOpensAppList = swipeUpOpensList,
        swipeUpAction = swipeUpAction,
        swipeDownAction = swipeDownAction,
        appListSearch = appListSearchEnabled,
        appListSearchBottom = appListSearchBottom,
        sectionTopPercent = sectionTopPercent,
        closeFolderOnLaunch = closeFolderOnLaunch,
        oneFolderOpen = oneFolderOpen,
        showListHeaders = showListHeaders,
        showSettingsRow = showSettingsRow,
        showFavoriteIcons = showFavoriteIcons,
        favoritesEverSet = favoritesEverSet,
        edgeZoneBandOnly = edgeZoneBandOnly,
        holdScroll = holdScroll,
        stripFollowsPastEnds = stripFollowsPastEnds,
        releaseToLaunch = releaseToLaunch,
        dimOthersScrubbing = dimOthersScrubbing,
        markWorkApps = markWorkApps,
        textShadow = textShadow,
        textShadowStrength = textShadowStrength,
        compactTapArea = compactTapArea,
        stayAfterPrivateUnlock = stayAfterPrivateUnlock,
        privateSpaceSection = privateSpaceSection,
        foldersInAppList = foldersInAppList,
        foldersAtTop = foldersAtTop,
        hideFolderApps = hideFolderApps,
        closeListFolders = closeListFolders,
        recentSection = recentSection,
        recentSectionCount = recentSectionCount,
        edgeZoneInsetDp = edgeZoneInsetDp,
        edgeZoneInsetAuto = edgeZoneInsetAuto,
        webSearchFallback = webSearchFallback,
        swipeUpOpensSearch = swipeUpOpensSearch,
        holdScrollSpeed = holdScrollSpeed,
        favoritesSource = favoritesSource,
        appListSearchHidden = appListSearchHidden,
        hideStatusBarAppList = hideStatusBarAppList,
        sortByUsage = sortByUsage,
        iconColors = iconColors,
        quickLaunchLeft = quickLaunchLeftKey?.let { appsByKey[it] },
        quickLaunchRight = quickLaunchRightKey?.let { appsByKey[it] },
        // Both flows start null/true so nothing is centered or offered before the stored
        // answer arrives; a legacy install is stamped 0 and never enters either path.
        centerFavorites = layoutDefaultsVersion == 1 && !hasCustomFavoritesTop,
        dimWallpaperAlpha = dimWallpaperAlpha,
        dimHomeAlpha = dimHomeAlpha,
        dimColor = dimColor,
        hapticsEnabled = hapticsEnabled,
        showFavoriteLabels = showFavoriteLabels,
        doubleTapToLock = doubleTapToLock,
        contentColor = contentColor,
    )

    var pendingIconTarget by remember { mutableStateOf<String?>(null) }
    var pendingIconHomeOnly by remember { mutableStateOf(false) }

    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = pendingIconTarget
        if (uri != null && target != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val folderId = folderIdFromToken(target)
            scope.launch {
                if (folderId != null) {
                    app.prefs.setFolderIcon(folderId, uri.toString())
                } else if (pendingIconHomeOnly) {
                    app.prefs.setHomeIconOverride(target, uri.toString())
                } else {
                    app.prefs.setIconOverride(target, uri.toString())
                }
            }
        }
        pendingIconTarget = null
    }

    val widgetPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
            // Appended rather than replacing: picking a widget now adds a page.
            if (id != -1) scope.launch {
                if (!app.prefs.addWidgetId(id)) app.widgetHost.deleteAppWidgetId(id)
            }
        }
    }

    // The folder a widget being picked is for. Held here rather than passed through the
    // picker, which only knows about widget ids.
    var folderWidgetTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val folderWidgetPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val folderId = folderWidgetTarget
        folderWidgetTarget = null
        if (result.resultCode == RESULT_OK && folderId != null) {
            val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
            if (id != -1) scope.launch {
                if (!app.prefs.addFolderWidget(folderId, id)) app.widgetHost.deleteAppWidgetId(id)
            }
        }
    }

    val widgetActions = remember {
        WidgetSlotActions(
            onAddWidget = { widgetPickerLauncher.launch(Intent(context, WidgetPickerActivity::class.java)) },
            onRemoveWidget = { id ->
                scope.launch {
                    // Releasing the host id matters: left allocated, its provider keeps
                    // broadcasting updates to a widget nobody can see.
                    if (id > 0) app.widgetHost.deleteAppWidgetId(id)
                    app.prefs.removeWidgetId(id)
                }
            },
            onWidgetSettings = { id ->
                val configure = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.configure
                if (configure != null) {
                    val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                        component = configure
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    }
                    runCatching { context.startActivity(intent) }
                }
            },
            onAppInfo = { id ->
                AppWidgetManager.getInstance(context).getAppWidgetInfo(id)
                    ?.let { app.appRepository.openAppInfo(it.provider.packageName) }
            },
            onResize = { newHeight -> scope.launch { app.prefs.setWidgetHeightDp(newHeight) } },
            onSetAutoHeight = { on -> scope.launch { app.prefs.setWidgetHeightAuto(on) } },
            onSwapWidgets = { a, b -> scope.launch { app.prefs.swapWidgetIds(a, b) } },
            onOpenSettings = { navController.navigate("settings") },
            onAddWidgetToFolder = { folderId ->
                folderWidgetTarget = folderId
                folderWidgetPickerLauncher.launch(Intent(context, WidgetPickerActivity::class.java))
            },
            onRemoveFolderWidget = { folderId, id ->
                scope.launch {
                    if (id > 0) runCatching { app.widgetHost.deleteAppWidgetId(id) }
                    app.prefs.removeFolderWidget(folderId, id)
                }
            },
            onResizeFolderWidget = { folderId, id, height ->
                scope.launch { app.prefs.setFolderWidgetHeight(folderId, id, height) }
            },
            onSetFolderNowPlaying = { folderId, on ->
                scope.launch { app.prefs.setFolderNowPlaying(folderId, on) }
            },
        )
    }

    // HOME has to unwind the whole stack. The equivalent effect inside the home destination
    // can't do this: that destination isn't composed while Settings is on screen.
    LaunchedEffect(homeIntentTick) {
        if (homeIntentTick > 0 && navController.currentDestination?.route != "home") {
            navController.popBackStack("home", inclusive = false)
        }
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeRoute(
                cornerButtonApp = cornerButtonKey
                    ?.takeIf { it != EntryKeys.SEARCH && it != EntryKeys.ASSISTANT }
                    ?.let { appsByKey[it] },
                cornerButtonIsSearch = cornerButtonKey == EntryKeys.SEARCH,
                cornerButtonIsAssistant = cornerButtonKey == EntryKeys.ASSISTANT,
                cornerButtonFolder = cornerButtonKey
                    ?.let { folderIdFromToken(it) }
                    ?.let { id -> foldersById[id] },
                autoKeyboard = autoKeyboard,
                lastLetterToLine = lastLetterToLine,
                app = app,
                homeIntentTick = homeIntentTick,
                typedToSearch = typedToSearch,
                onTypedToSearchHandled = onTypedToSearchHandled,
                settings = settings,
                homePaddings = homePaddings,
                favorites = favoriteEntries,
                appsByKey = appsByKey,
                folders = folders,
                favoriteKeys = favoriteKeys,
                frequentPinned = frequentPinned,
                hiddenApps = hiddenApps,
                nameOverrides = nameOverrides,
                widgetIds = widgetIds,
                widgetPosition = widgetPosition,
                widgetHeightDp = widgetHeightDp,
                widgetsStacked = widgetsStacked,
                widgetHeightAuto = widgetHeightAuto,
                widgetActions = widgetActions,
                launchCounts = launchCounts,
                // Both flows start at a value that shows nothing, so the dialog can't flash
                // before the stored answer arrives. A legacy install is stamped 0 and never
                // qualifies.
                showWelcome = layoutDefaultsVersion == 1 && !welcomeSeen,
                onWelcomeDismissed = {
                    scope.launch {
                        app.prefs.applyNewInstallDefaults()
                        app.prefs.setWelcomeSeen(true)
                    }
                },
                scrubBandFractions = scrubBand,
                onSetScrubBand = { top, height -> scope.launch { app.prefs.setScrubBand(top, height) } },
                onClearScrubBand = { scope.launch { app.prefs.clearScrubBand() } },
                onPeekStatusBar = onPeekStatusBar,
                onAppListVisibleChange = onAppListVisibleChange,
                onTogglePrivateSpace = {
                    scope.launch {
                        val locked = app.appRepository.togglePrivateSpace()
                        // Taken after the system has answered, not before: on a phone with a
                        // screen lock the authentication in front of an unlock takes as long
                        // as the person does, and a pass held open across it would supersede
                        // every reload started while the dialog was up.
                        val pass = reloadOrder.begin()
                        // Granted means locked, and locked is concealed here and now: the
                        // broadcast that says so arrives well after the profile has stopped.
                        if (locked != null) adoptPrivateSpace(locked, pass)
                        clearIconCache()
                        // Enumerated against the lock rather than against what the system says
                        // this instant, which for the next moment is still an open space.
                        reloadApps(locked, pass)
                    }
                },
                onNavigate = { route -> navController.navigate(route) },
            )
        }

        composable("settings") {
            val iconPacks = remember { app.iconPackRepository.getInstalledIconPacks() }
            val listenerEnabled = remember(homeIntentTick) { isListenerEnabled(context) }
            SettingsScreen(
                hiddenCount = hiddenShownCount,
                iconPacks = iconPacks,
                iconPackPackage = iconPackPackage,
                showAppIcons = showAppIcons,
                showFavoriteIcons = showFavoriteIcons,
                onSetShowFavoriteIcons = { scope.launch { app.prefs.setShowFavoriteIcons(it) } },
                showListHeaders = showListHeaders,
                showSettingsRow = showSettingsRow,
                edgeZoneBandOnly = edgeZoneBandOnly,
                holdScroll = holdScroll,
                stripFollowsPastEnds = stripFollowsPastEnds,
                releaseToLaunch = releaseToLaunch,
                dimOthersScrubbing = dimOthersScrubbing,
                markWorkApps = markWorkApps,
                textShadow = textShadow,
                textShadowStrength = textShadowStrength,
                onSetTextShadowStrength = { scope.launch { app.prefs.setTextShadowStrength(it) } },
                compactTapArea = compactTapArea,
                stayAfterPrivateUnlock = stayAfterPrivateUnlock,
                onSetStayAfterPrivateUnlock = { scope.launch { app.prefs.setStayAfterPrivateUnlock(it) } },
                onSetCompactTapArea = { scope.launch { app.prefs.setCompactTapArea(it) } },
                privateSpaceSection = privateSpaceSection,
                onSetPrivateSpaceSection = { scope.launch { app.prefs.setPrivateSpaceSection(it) } },
                foldersInAppList = foldersInAppList,
                onSetFoldersInAppList = { scope.launch { app.prefs.setFoldersInAppList(it) } },
                foldersAtTop = foldersAtTop,
                onSetFoldersAtTop = { scope.launch { app.prefs.setFoldersAtTop(it) } },
                hideFolderApps = hideFolderApps,
                onSetHideFolderApps = { scope.launch { app.prefs.setHideFolderApps(it) } },
                closeListFolders = closeListFolders,
                onSetCloseListFolders = { scope.launch { app.prefs.setCloseListFolders(it) } },
                recentSection = recentSection,
                onSetRecentSection = { scope.launch { app.prefs.setRecentSection(it) } },
                recentSectionCount = recentSectionCount,
                onSetRecentSectionCount = { scope.launch { app.prefs.setRecentSectionCount(it) } },
                onSetTextShadow = { scope.launch { app.prefs.setTextShadow(it) } },
                edgeZoneInsetDp = edgeZoneInsetDp,
                edgeZoneInsetAuto = edgeZoneInsetAuto,
                onSetEdgeZoneInsetAuto = { scope.launch { app.prefs.setEdgeZoneInsetAuto(it) } },
                onSetEdgeZoneInsetDp = { scope.launch { app.prefs.setEdgeZoneInsetDp(it) } },
                onSetMarkWorkApps = { scope.launch { app.prefs.setMarkWorkApps(it) } },
                onSetDimOthersScrubbing = { scope.launch { app.prefs.setDimOthersScrubbing(it) } },
                webSearchFallback = webSearchFallback,
                onSetWebSearchFallback = { scope.launch { app.prefs.setWebSearchFallback(it) } },
                swipeUpOpensSearch = swipeUpOpensSearch,
                onSetSwipeUpOpensSearch = { scope.launch { app.prefs.setSwipeUpOpensSearch(it) } },
                onSetHoldScroll = { scope.launch { app.prefs.setHoldScroll(it) } },
                onSetStripFollowsPastEnds = { scope.launch { app.prefs.setStripFollowsPastEnds(it) } },
                onSetReleaseToLaunch = { scope.launch { app.prefs.setReleaseToLaunch(it) } },
                holdScrollSpeed = holdScrollSpeed,
                onSetHoldScrollSpeed = { scope.launch { app.prefs.setHoldScrollSpeed(it) } },
                onSetEdgeZoneBandOnly = { scope.launch { app.prefs.setEdgeZoneBandOnly(it) } },
                onSetShowSettingsRow = { scope.launch { app.prefs.setShowSettingsRow(it) } },
                onSetShowListHeaders = { scope.launch { app.prefs.setShowListHeaders(it) } },
                notificationBadges = notificationBadges,
                onSetNotificationBadges = { scope.launch { app.prefs.setNotificationBadges(it) } },
                notificationPreviews = notificationPreviews,
                onSetNotificationPreviews = { scope.launch { app.prefs.setNotificationPreviews(it) } },
                notificationTextSp = notificationTextSp,
                onSetNotificationTextSp = { scope.launch { app.prefs.setNotificationTextSp(it) } },
                notificationBadgeColor = notificationBadgeColor,
                onSetNotificationBadgeColor = { scope.launch { app.prefs.setNotificationBadgeColor(it) } },
                sectionTopPercent = sectionTopPercent,
                onSetSectionTopPercent = { scope.launch { app.prefs.setSectionTopPercent(it) } },
                closeFolderOnLaunch = closeFolderOnLaunch,
                onSetCloseFolderOnLaunch = { scope.launch { app.prefs.setCloseFolderOnLaunch(it) } },
                azClearOfWidgets = azClearOfWidgets,
                onSetAzClearOfWidgets = { scope.launch { app.prefs.setAzClearOfWidgets(it) } },
                oneFolderOpen = oneFolderOpen,
                onSetOneFolderOpen = { scope.launch { app.prefs.setOneFolderOpen(it) } },
                hideNavBar = hideNavBar,
                onSetHideNavBar = { scope.launch { app.prefs.setHideNavBar(it) } },
                favoritesSource = favoritesSource,
                onSetFavoritesSource = { scope.launch { app.prefs.setFavoritesSource(it) } },
                frequentCount = frequentCount,
                onSetFrequentCount = { scope.launch { app.prefs.setFrequentCount(it) } },
                // The Settings app rather than whatever happens to sort first: a stable,
                // recognizable icon to judge a size against on every device.
                previewApp = remember(allApps) {
                    val settingsPkg = runCatching {
                        @Suppress("DEPRECATION")
                        context.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)
                            ?.activityInfo?.packageName
                    }.getOrNull()
                    allApps.firstOrNull { it.packageName == settingsPkg }
                        ?: allApps.firstOrNull { it.packageName == "com.android.settings" }
                        ?: allApps.firstOrNull()
                },
                iconSizeDp = iconSizeDp,
                labelSizeSp = labelSizeSp,
                itemSpacingDp = itemSpacingDp,
                font = font,
                hideStatusBar = hideStatusBar,
                widgetsStacked = widgetsStacked,
                hideStatusBarAppList = hideStatusBarAppList,
                statusBarPeekSeconds = statusBarPeekSeconds,
                dimWallpaperAlpha = dimWallpaperAlpha,
                hapticsEnabled = hapticsEnabled,
                dimHomeAlpha = dimHomeAlpha,
                showFavoriteLabels = showFavoriteLabels,
                textColorMode = textColorMode,
                textColorCustom = textColorCustom,
                dimColor = dimColor,
                allowRotation = allowRotation,
                shortcutSwipe = shortcutSwipe,
                fontFile = fontFile,
                iconShape = iconShape,
                themedIcons = themedIcons,
                doubleTapToLock = doubleTapToLock,
                edgeSide = edgeSide,
                scrubStyle = scrubStyle,
                scrubBubbleShape = scrubBubbleShape,
                scrubReachPercent = scrubReachPercent,
                rippleParams = rippleParams,
                edgeZoneWidthDp = edgeZoneWidthDp,
                azStripVisibility = azStripVisibility,
                showAlphabet = showAlphabet,
                sortByUsage = sortByUsage,
                sortByIconColor = sortByIconColor,
                appListSearch = appListSearchEnabled,
                appListSearchBottom = appListSearchBottom,
                appListSearchHidden = appListSearchHidden,
                swipeUpOpensList = swipeUpOpensList,
                alignment = alignment,
                appListAlignment = appListAlignment,
                iconSide = iconSide,
                nowPlayingEnabled = nowPlayingEnabled,
                nowPlayingListenerEnabled = listenerEnabled,
                onSetIconPack = { scope.launch { app.prefs.setIconPackPackage(it) } },
                onSetShowAppIcons = { scope.launch { app.prefs.setShowAppIcons(it) } },
                onSetIconSize = { scope.launch { app.prefs.setIconSizeDp(it) } },
                onSetLabelSize = { scope.launch { app.prefs.setLabelSizeSp(it) } },
                onSetItemSpacing = { scope.launch { app.prefs.setItemSpacingDp(it) } },
                onSetFont = { scope.launch { app.prefs.setFont(it) } },
                onSetHideStatusBar = { scope.launch { app.prefs.setHideStatusBar(it) } },
                onSetWidgetsStacked = { scope.launch { app.prefs.setWidgetsStacked(it) } },
                onSetHideStatusBarAppList = { scope.launch { app.prefs.setHideStatusBarAppList(it) } },
                onSetStatusBarPeekSeconds = { scope.launch { app.prefs.setStatusBarPeekSeconds(it) } },
                onSetDimWallpaper = { scope.launch { app.prefs.setDimWallpaperAlpha(it) } },
                onSetHaptics = { scope.launch { app.prefs.setHapticsEnabled(it) } },
                hapticsIgnoreSystem = hapticsIgnoreSystem,
                onSetHapticsIgnoreSystem = { scope.launch { app.prefs.setHapticsIgnoreSystem(it) } },
                onSetDimHome = { scope.launch { app.prefs.setDimHomeAlpha(it) } },
                onSetShowFavoriteLabels = { scope.launch { app.prefs.setShowFavoriteLabels(it) } },
                onSetTextColorMode = { scope.launch { app.prefs.setTextColorMode(it) } },
                onSetTextColorCustom = { scope.launch { app.prefs.setTextColorCustom(it) } },
                onSetDimColor = { scope.launch { app.prefs.setDimColor(it) } },
                onSetAllowRotation = { scope.launch { app.prefs.setAllowRotation(it) } },
                onSetShortcutSwipe = { scope.launch { app.prefs.setShortcutSwipe(it) } },
                        onExportSettings = { exportLauncher.launch("victoria-launcher-settings.json") },
                onImportSettings = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onSetIconShape = { scope.launch { app.prefs.setIconShape(it); clearIconCache() } },
                onSetThemedIcons = { scope.launch { app.prefs.setThemedIcons(it); clearIconCache() } },
                // Copied in rather than referenced: a document URI is only as durable as the
                // file behind it, and a font picked from Downloads would break the moment it
                // was moved or cleaned up.
                //
                // A new name every time: the font on screen is mapped from its file, so
                // writing the next one over it garbled the text until a restart (#110).
                onPickFontFile = { uri -> scope.launch { importCustomFont(context, app, uri) } },
                onSetDoubleTapToLock = { scope.launch { app.prefs.setDoubleTapToLock(it) } },
                onSetEdgeSide = { scope.launch { app.prefs.setEdgeSide(it) } },
                onSetScrubStyle = { scope.launch { app.prefs.setScrubStyle(it) } },
                onSetScrubBubbleShape = { scope.launch { app.prefs.setScrubBubbleShape(it) } },
                onSetScrubReachPercent = { scope.launch { app.prefs.setScrubReachPercent(it) } },
                onSetRippleParams = { scope.launch { app.prefs.setRippleParams(it) } },
                onSetEdgeZoneWidth = { scope.launch { app.prefs.setEdgeZoneWidthDp(it) } },
                onSetAzStripVisibility = { scope.launch { app.prefs.setAzStripVisibility(it) } },
                onSetShowAlphabet = { scope.launch { app.prefs.setShowAlphabet(it) } },
                onSetSortByUsage = { scope.launch { app.prefs.setSortByUsage(it) } },
                onSetSortByIconColor = { scope.launch { app.prefs.setSortByIconColor(it) } },
                onSetAppListSearch = { scope.launch { app.prefs.setAppListSearchEnabled(it) } },
                onSetAppListSearchBottom = { scope.launch { app.prefs.setAppListSearchBottom(it) } },
                onSetAppListSearchHidden = { scope.launch { app.prefs.setAppListSearchHidden(it) } },
                onSetSwipeUpOpensList = { scope.launch { app.prefs.setSwipeUpOpensList(it) } },
                swipeUpLabel = when (swipeUpAction) {
                    null -> null
                    EntryKeys.APP_LIST -> stringResource(R.string.swipe_up_app_list)
                    EntryKeys.RECENTS -> stringResource(R.string.swipe_up_recents)
                    EntryKeys.ASSISTANT -> stringResource(R.string.settings_corner_assistant)
                    else -> appsByKey[swipeUpAction]?.let { nameOverrides[it.key] ?: it.label }
                },
                onOpenSwipeUpPicker = { navController.navigate("swipeuppicker") },
                swipeDownLabel = when (swipeDownAction) {
                    null -> null
                    EntryKeys.NOTIFICATIONS -> stringResource(R.string.swipe_down_notifications)
                    EntryKeys.RECENTS -> stringResource(R.string.swipe_up_recents)
                    EntryKeys.ASSISTANT -> stringResource(R.string.settings_corner_assistant)
                    else -> appsByKey[swipeDownAction]?.let { nameOverrides[it.key] ?: it.label }
                },
                swipeDownIsShade = swipeDownAction == EntryKeys.NOTIFICATIONS,
                onOpenSwipeDownPicker = { navController.navigate("swipedownpicker") },
                quickLaunchLeftLabel = quickLaunchLeftKey?.let { key ->
                    appsByKey[key]?.let { nameOverrides[it.key] ?: it.label }
                },
                quickLaunchRightLabel = quickLaunchRightKey?.let { key ->
                    appsByKey[key]?.let { nameOverrides[it.key] ?: it.label }
                },
                onOpenQuickLaunchPicker = { slot -> navController.navigate("apppicker/" + slot.name) },
                cornerButtonLabel = when (cornerButtonKey) {
                    null -> null
                    EntryKeys.SEARCH -> stringResource(R.string.settings_corner_search)
                    EntryKeys.ASSISTANT -> stringResource(R.string.settings_corner_assistant)
                    else -> cornerButtonKey?.let { key ->
                        folderIdFromToken(key)
                            ?.let { id -> foldersById[id]?.name }
                            ?: appsByKey[key]?.let { nameOverrides[it.key] ?: it.label }
                    }
                },
                onOpenCornerPicker = { navController.navigate("cornerpicker") },
                autoKeyboard = autoKeyboard,
                lastLetterToLine = lastLetterToLine,
                onSetLastLetterToLine = { scope.launch { app.prefs.setLastLetterToLine(it) } },
                onSetAutoKeyboard = { scope.launch { app.prefs.setAutoKeyboard(it) } },
                onSetAlignment = { scope.launch { app.prefs.setAlignment(it) } },
                onSetAppListAlignment = { scope.launch { app.prefs.setAppListAlignment(it) } },
                onSetIconSide = { scope.launch { app.prefs.setIconSide(it) } },
                onSetNowPlayingEnabled = { scope.launch { app.prefs.setNowPlayingEnabled(it) } },
                shadeGestureReady = remember(homeIntentTick) { SystemUi.canExpandShade() },
                lockGestureReady = remember(homeIntentTick) { SystemUi.canLockScreen() },
                onOpenAccessibilitySettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onOpenAppInfo = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onOpenPage = { route -> navController.navigate(route) },
                // Asked again whenever the launcher is returned to, since changing it is the
                // whole point of the row and the answer changes outside this app.
                isDefaultLauncher = remember(homeIntentTick, settingsTick) {
                    runCatching {
                        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        context.packageManager
                            .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                            ?.activityInfo?.packageName == context.packageName
                    }.getOrDefault(false)
                },
                onOpenHomeSettings = {
                    settingsTick++
                    // The system screen, never a silent switch: which launcher runs is the
                    // user's to say and Android asks them properly.
                    val opened = runCatching {
                        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                        true
                    }.getOrDefault(false)
                    if (!opened) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }
                },
                frequentExcludedCount = frequentExcluded.size,
                frequentExcludedVisible = favoritesSource == FavoritesSource.FREQUENT,
                onOpenFrequentExcluded = { navController.navigate("settings/frequentexcluded") },
                onOpenNotificationSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("tags") {
            TagsScreen(
                allApps = allApps,
                searchTags = searchTags,
                tagAliases = tagAliases,
                nameOverrides = nameOverrides,
                hiddenApps = hiddenApps,
                iconSizeDp = iconSizeDp,
                onSaveTag = { previousName, name, keys, aliases ->
                    scope.launch { app.prefs.saveTag(previousName, name, keys, aliases) }
                },
                onDeleteTag = { name -> scope.launch { app.prefs.deleteTag(name, alphabeticalKeys) } },
                onBack = { navController.popBackStack() },
            )
        }

        composable("favorites") {
            ManageFavoritesScreen(
                allApps = allApps,
                favoriteKeys = favoriteKeys,
                folders = folders,
                privateSpace = privateSpace,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onReorder = { keys -> scope.launch { app.prefs.setFavorites(keys) } },
                onSetFavorite = { appInfo, add ->
                    scope.launch {
                        if (add) app.prefs.addFavorite(appInfo.key) else app.prefs.removeFavorite(appInfo.key)
                    }
                },
                // Missing here can just mean a locked private space or a paused work profile,
                // both of which come back — so this only drops the favorite, the same as
                // unticking a row that IS resolved. forgetEntry's wider wipe (rename, icon,
                // folder, hidden, launch count) is for a shortcut that is actually gone for
                // good, which AppRepository.unpin already calls on its own.
                onForget = { key -> scope.launch { app.prefs.removeFavorite(key) } },
                onBack = { navController.popBackStack() },
            )
        }

        composable("folder/{id}") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val tagsEnabled by app.prefs.tagsEnabled.collectAsState(initial = FeatureDefaults.TAGS_ENABLED)
            FolderAppsScreen(
                folder = foldersById[id],
                allApps = allApps,
                privateSpace = privateSpace,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onSetInFolder = { appInfo, inFolder ->
                    scope.launch {
                        if (inFolder) {
                            app.prefs.addAppToFolder(id, appInfo.key)
                        } else {
                            app.prefs.removeAppFromFolder(id, appInfo.key)
                        }
                    }
                },
                onReorder = { keys -> scope.launch { app.prefs.setFolderApps(id, keys) } },
                onForget = { key -> scope.launch { app.prefs.removeAppFromFolder(id, key) } },
                onBack = { navController.popBackStack() },
                foldersById = foldersById,
                onMoveFolderOut = { sub -> scope.launch { app.prefs.moveFolder(sub, null) } },
                tags = if (tagsEnabled) listedTagNames(searchTags, appsByKey.keys - hiddenApps) else emptyList(),
                onLinkTag = { tag -> scope.launch { app.prefs.linkFolderTag(id, tag) } },
                onUnlinkTag = { scope.launch { app.prefs.unlinkFolderTag(id, alphabeticalKeys) } },
            )
        }

        composable("apppicker/{slot}") { entry ->
            val slot = runCatching {
                QuickLaunchSlot.valueOf(entry.arguments?.getString("slot").orEmpty())
            }.getOrDefault(QuickLaunchSlot.LEFT)
            AppPickerScreen(
                title = stringResource(
                    if (slot == QuickLaunchSlot.LEFT) R.string.settings_quick_launch_left
                    else R.string.settings_quick_launch_right
                ),
                allApps = allApps,
                selectedKey = if (slot == QuickLaunchSlot.LEFT) quickLaunchLeftKey else quickLaunchRightKey,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onPick = { picked ->
                    scope.launch { app.prefs.setQuickLaunch(slot, picked?.key) }
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("swipeuppicker") {
            AppPickerScreen(
                title = stringResource(R.string.settings_swipe_up),
                allApps = allApps,
                selectedKey = swipeUpAction,
                extraChoices = listOf(
                    EntryKeys.APP_LIST to stringResource(R.string.swipe_up_app_list),
                    EntryKeys.RECENTS to stringResource(R.string.swipe_up_recents),
                    EntryKeys.ASSISTANT to stringResource(R.string.settings_corner_assistant),
                ),
                onPickExtra = { key ->
                    scope.launch { app.prefs.setSwipeUpAction(key) }
                    navController.popBackStack()
                },
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onPick = { picked ->
                    scope.launch { app.prefs.setSwipeUpAction(picked?.key) }
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("swipedownpicker") {
            AppPickerScreen(
                title = stringResource(R.string.settings_swipe_down),
                allApps = allApps,
                selectedKey = swipeDownAction,
                extraChoices = listOf(
                    EntryKeys.NOTIFICATIONS to stringResource(R.string.swipe_down_notifications),
                    EntryKeys.RECENTS to stringResource(R.string.swipe_up_recents),
                    EntryKeys.ASSISTANT to stringResource(R.string.settings_corner_assistant),
                ),
                onPickExtra = { key ->
                    scope.launch { app.prefs.setSwipeDownAction(key) }
                    navController.popBackStack()
                },
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onPick = { picked ->
                    scope.launch { app.prefs.setSwipeDownAction(picked?.key) }
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("cornerpicker") {
            AppPickerScreen(
                title = stringResource(R.string.settings_corner_button),
                allApps = allApps,
                selectedKey = cornerButtonKey,
                extraChoices = listOf(
                    EntryKeys.SEARCH to stringResource(R.string.settings_corner_search),
                    EntryKeys.ASSISTANT to stringResource(R.string.settings_corner_assistant),
                ) + folders.map { folder -> folderToken(folder.id) to folder.name },
                onPickExtra = { key ->
                    scope.launch { app.prefs.setCornerButton(key) }
                    navController.popBackStack()
                },
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onPick = { picked ->
                    scope.launch { app.prefs.setCornerButton(picked?.key) }
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("settings/hidden") {
            HiddenAppsScreen(
                allApps = allApps,
                hiddenApps = hiddenApps,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onToggleHidden = { appInfo, hidden ->
                    scope.launch { app.prefs.setHidden(appInfo.key, hidden) }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable("settings/frequentexcluded") {
            HiddenAppsScreen(
                allApps = allApps,
                hiddenApps = frequentExcluded,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onToggleHidden = { appInfo, excluded ->
                    scope.launch { app.prefs.setFrequentExcluded(appInfo.key, excluded) }
                },
                onBack = { navController.popBackStack() },
                titleRes = R.string.settings_frequent_excluded,
                countRes = R.string.frequent_excluded_count,
                addRes = R.string.frequent_excluded_add,
            )
        }

        composable("iconpicker/{key}") { entry ->
            val key = entry.arguments?.getString("key")?.let { Uri.decode(it) }.orEmpty()
            val folderId = folderIdFromToken(key)
            val targetApp = allApps.find { it.key == key }
            val label = when {
                folderId != null -> foldersById[folderId]?.name.orEmpty()
                else -> nameOverrides[key] ?: targetApp?.label.orEmpty()
            }

            // Starts on whichever icon the app already has its own of, so Reset clears that one.
            var homeOnly by rememberSaveable { mutableStateOf(key in homeIconOverrides) }

            fun applyIcon(value: String?) {
                scope.launch {
                    if (folderId != null) {
                        app.prefs.setFolderIcon(folderId, value)
                    } else if (homeOnly) {
                        app.prefs.setHomeIconOverride(key, value)
                    } else {
                        app.prefs.setIconOverride(key, value)
                    }
                }
            }

            IconPickerScreen(
                appLabel = label,
                onPickPackIcon = { packPkg, drawableName ->
                    applyIcon(encodePackOverride(packPkg, drawableName))
                    navController.popBackStack()
                },
                onPickFromGallery = {
                    pendingIconTarget = key
                    pendingIconHomeOnly = homeOnly && folderId == null
                    pickImageLauncher.launch(arrayOf("image/*"))
                },
                onResetIcon = {
                    applyIcon(null)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
                homeOnly = homeOnly.takeIf { folderId == null },
                onHomeOnlyChange = { homeOnly = it },
            )
        }
    }
}

/**
 * The app list and the private-space state it was enumerated against, held as one value.
 *
 * Two pieces of state would let a composition see a list from one read beside a state from
 * another, and every consumer needs them to agree: the settings screens decide what to conceal
 * from the state and then look the rest up in the list, and the home screen draws the padlock
 * from one and the rows from the other. Published together, there is no such moment.
 */
private data class AppsAndSpace(val privateSpace: PrivateSpace, val apps: List<AppInfo>)

/**
 * Copy a font picked through the storage picker into this app's own files and select it.
 *
 * Copied in rather than referenced: a document URI is only as durable as the file behind it,
 * and a font picked from Downloads would break the moment it was moved or cleaned up. A new
 * name every time: the font on screen is mapped from its file, so writing the next one over it
 * garbled the text until a restart (#110).
 */
private suspend fun importCustomFont(context: android.content.Context, app: VictoriaApp, uri: Uri) {
    val path = withContext(Dispatchers.IO) {
        runCatching {
            val out = java.io.File(context.filesDir, "custom_font_${System.currentTimeMillis()}")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: return@runCatching null
            // Proves it parses before anything starts drawing with it.
            runCatching { android.graphics.Typeface.createFromFile(out) }
                .onFailure { out.delete() }.getOrThrow()
            context.filesDir.listFiles()
                ?.filter { it.name.startsWith("custom_font") && it != out }
                ?.forEach { it.delete() }
            out.absolutePath
        }.getOrNull()
    }
    if (path == null) {
        Toast.makeText(context, R.string.font_custom_failed, Toast.LENGTH_SHORT).show()
    } else {
        app.prefs.setFontFile(path)
        app.prefs.setFont(AppFont.CUSTOM)
    }
}
