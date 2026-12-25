// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import android.app.SearchManager
import android.content.Intent
import android.graphics.Rect
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.victorialauncher.TypedKey
import dev.victorialauncher.VictoriaApp
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.ui.common.LocalIconConfig
import dev.victorialauncher.ui.common.LocalFavoriteSwipes
import dev.victorialauncher.ui.common.rememberFavoriteSwipes
import androidx.compose.runtime.CompositionLocalProvider
import dev.victorialauncher.data.listedTagNames
import dev.victorialauncher.data.ContextMonitor
import dev.victorialauncher.data.MusicSuggestion
import dev.victorialauncher.data.ContextState
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.restoreConcealed
import dev.victorialauncher.data.AzStripVisibility
import dev.victorialauncher.data.EdgeSide
import dev.victorialauncher.data.RippleParams
import dev.victorialauncher.data.ScrubStyle
import dev.victorialauncher.data.ScrubBubbleShape
import dev.victorialauncher.data.FavoritesSource
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.data.IconSide
import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.HomePaddings
import dev.victorialauncher.data.QuickLaunchSlot
import dev.victorialauncher.data.PaddingSlot
import dev.victorialauncher.data.folderToken
import dev.victorialauncher.data.folderAndDescendants
import dev.victorialauncher.data.subfolderIds
import dev.victorialauncher.media.NowPlayingBus
import dev.victorialauncher.media.NotificationCountBus
import dev.victorialauncher.media.conversationKey
import dev.victorialauncher.media.isListenerEnabled
import dev.victorialauncher.data.EntryKeys
import dev.victorialauncher.service.SystemUi
import dev.victorialauncher.service.VictoriaAccessibilityService
import dev.victorialauncher.ui.applist.AppListModel
import dev.victorialauncher.ui.applist.withSettingsMark
import dev.victorialauncher.ui.applist.AppListScreen
import dev.victorialauncher.ui.applist.SearchFeatures
import dev.victorialauncher.ui.applist.BandEditOverlay
import dev.victorialauncher.ui.applist.EdgeScrubber
import dev.victorialauncher.ui.applist.EdgeTouchZone
import dev.victorialauncher.ui.applist.ScrubBand
import dev.victorialauncher.ui.applist.ScrubberGeometry
import dev.victorialauncher.ui.applist.ScrubState
import dev.victorialauncher.ui.applist.rememberRecentSearchApps
import dev.victorialauncher.ui.applist.buildAppListModel
import dev.victorialauncher.ui.applist.stripSidesToKeepClear
import dev.victorialauncher.ui.common.FocusGate
import dev.victorialauncher.ui.common.FolderPickerDialog
import dev.victorialauncher.ui.common.createTagFolder
import dev.victorialauncher.widget.WidgetSlotActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Immutable
import android.content.res.Configuration
import android.net.Uri
import dev.victorialauncher.R

/** Width of the invisible strip at each screen edge that opens the app list. */
/** Android only honors this much gesture exclusion per side, so spend it on the strip. */
private const val GESTURE_EXCLUSION_CAP_DP = 200

/** How long a launch is given to take us off screen before the overlay closes itself. */
private const val LAUNCH_CLOSE_TIMEOUT_MS = 2000L

/** Long enough to read as a settle, short enough not to stand between you and the icons. */
/** Room each letter wants on the strip before it stops being something anyone can hit. */
private val MIN_LETTER_HEIGHT = 15.dp
private val MIN_COLOR_STEP_HEIGHT = 5.dp

private const val HOME_FADE_MS = 220

/**
 * How far a swipe up carries the app list in. The same distance a pull collapses it over, so
 * opening is literally the closing animation run backwards.
 */
private val SWIPE_OPEN_DISTANCE = 150.dp

/**
 * The home destination: the home screen itself, the app-list overlay layered over it, and the
 * edge zones that move between them.
 *
 * The overlay is kept composed and measured even while hidden — just never placed — because
 * building the whole list from scratch on every open is what made it take a beat to appear.
 */
@Composable
fun HomeRoute(
    app: VictoriaApp,
    homeIntentTick: Int,
    /**
     * The app a corner button opens, or null for no button.
     *
     * Passed beside [settings] rather than inside it: HomeSettings is at the size a data
     * class constructor will still resolve — one more field and every argument to it fails
     * to typecheck against itself — and this is a resolved row rather than a stored value.
     */
    cornerButtonApp: AppInfo?,
    /** True when the corner opens the search instead of launching an app. */
    cornerButtonIsSearch: Boolean,
    /** True when the corner starts the voice assistant listening. */
    cornerButtonIsAssistant: Boolean,
    /** A folder chosen for the corner button. */
    cornerButtonFolder: Folder? = null,
    /** Whether opening the app list puts the cursor in its search box. */
    autoKeyboard: Boolean,
    /** Whether the last letters reach the same line as the first. */
    lastLetterToLine: Boolean,
    typedToSearch: List<TypedKey>,
    onTypedToSearchHandled: (List<TypedKey>) -> Unit,
    settings: HomeSettings,
    homePaddings: HomePaddings,
    favorites: List<FavoriteEntry>,
    appsByKey: Map<String, AppInfo>,
    folders: List<Folder>,
    favoriteKeys: List<String>,
    frequentPinned: Set<String> = emptySet(),
    hiddenApps: Set<String>,
    nameOverrides: Map<String, String>,
    widgetIds: List<Int>,
    widgetPosition: Int,
    widgetHeightDp: Int,
    widgetsStacked: Boolean,
    widgetHeightAuto: Boolean,
    widgetActions: WidgetSlotActions,
    launchCounts: Map<String, Int>,
    showWelcome: Boolean,
    onWelcomeDismissed: () -> Unit,
    scrubBandFractions: Pair<Float, Float>?,
    onSetScrubBand: (Float, Float) -> Unit,
    onClearScrubBand: () -> Unit,
    onPeekStatusBar: () -> Unit,
    onAppListVisibleChange: (Boolean) -> Unit,
    /** Locks an open private space or asks for a locked one to be opened, off this thread. */
    onTogglePrivateSpace: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    // Read here because the models are built off the main thread, where a string resource
    // cannot be asked for.
    val privateSectionLabel = stringResource(R.string.applist_private_space_section)
        .takeIf { settings.privateSpaceSection }
    val recentSectionArg = if (settings.recentSection) {
        stringResource(R.string.applist_recent_section) to settings.recentSectionCount
    } else {
        null
    }
    // Asked once: whether anything on this phone handles a web search at all.
    val webSearchAvailable = remember(context) {
        runCatching {
            context.packageManager.resolveActivity(Intent(Intent.ACTION_WEB_SEARCH), 0) != null
        }.getOrDefault(false)
    }
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Hidden apps are left out of the model the list draws from, so reaching them by name
    // needs a model of its own. Only built when the setting asks for it, and it falls back to
    // the list's own model otherwise, so nothing is grouped and sorted twice for nothing.
    val includeHiddenInSearch = settings.appListSearchHidden && hiddenApps.isNotEmpty()

    // Folders filed in the list, and which of them are open there. Kept apart from the home
    // screen's own open folders: the two are different places to have left one open.
    val listFolders = if (settings.foldersInAppList) folders else emptyList()
    var listOpenFolders by remember { mutableStateOf(setOf<String>()) }
    val foldersSection = stringResource(R.string.applist_folders_section).takeIf { settings.foldersAtTop }
    // Left out from under their letters, they are still found by a search, which needs a
    // model of its own for it, as hidden apps do.
    val hideFolderApps = settings.hideFolderApps && listFolders.isNotEmpty()
    val separateSearch = includeHiddenInSearch || hideFolderApps
    val storedTags by app.prefs.searchTags.collectAsState(initial = emptyMap())
    val tagsEnabled by app.prefs.tagsEnabled.collectAsState(initial = FeatureDefaults.TAGS_ENABLED)
    val tagRowsEnabled by app.prefs.tagRowsEnabled.collectAsState(initial = FeatureDefaults.TAG_ROWS_ENABLED)
    val tagSuggestionsEnabled by app.prefs.tagSuggestionsEnabled.collectAsState(initial = FeatureDefaults.TAG_SUGGESTIONS_ENABLED)
    val voiceSongButtons by app.prefs.voiceSongButtons.collectAsState(initial = FeatureDefaults.VOICE_SONG_BUTTONS)
    // Nothing downstream sees a tag while they are off; the stored ones are left alone.
    val searchTags = if (tagsEnabled) storedTags else emptyMap()
    // What a folder can be linked to; none while tags are off.
    val folderTags = remember(searchTags, appsByKey, hiddenApps) {
        listedTagNames(searchTags, appsByKey.keys - hiddenApps)
    }
    // The names that get rows in the A-Z list.
    val installedTagNames = remember(searchTags, tagRowsEnabled, appsByKey, hiddenApps) {
        if (tagRowsEnabled) listedTagNames(searchTags, appsByKey.keys - hiddenApps) else emptyList()
    }

    // Read from the configuration so a change of language, which recreates this, is picked up.
    val japanese = LocalConfiguration.current.locales[0].language == "ja"
    // The edges the strip may show on, which is not necessarily the edge that opens the list:
    // the two settings are separate, and a mirrored strip can sit across the screen from the
    // hand that opens it. Room is reserved on the side it shows on, never on the opening edge.
    val stripSide = stripSidesToKeepClear(settings.edgeSide, settings.stripMirror)

    // Grouping, sorting and flattening every installed app is too much to do in composition,
    // and it re-runs whenever a name override changes.
    val builtListModel by produceState(
        initialValue = AppListModel(emptyList(), emptyList()),
        appsByKey,
        hiddenApps,
        nameOverrides,
        // Empty unless the sort is on, so an ordinary launch doesn't rebuild the whole list.
        if (settings.sortByUsage) launchCounts else emptyMap(),
        settings.showListHeaders,
        listFolders,
        listOpenFolders,
        foldersSection,
        hideFolderApps,
        settings.iconColors,
        installedTagNames,
    ) {
        val apps = appsByKey.values.toList()
        val counts = if (settings.sortByUsage) launchCounts else emptyMap()
        value = withContext(Dispatchers.Default) {
            buildAppListModel(
                apps,
                hiddenApps,
                { nameOverrides[it.key] ?: it.label },
                counts,
                englishName = { app.appRepository.englishLabel(it) },
                showHeaders = settings.showListHeaders,
                renamed = { it.key in nameOverrides },
                privateSectionLabel = privateSectionLabel,
                recentSection = recentSectionArg,
                japanese = japanese,
                folders = listFolders,
                expandedFolders = listOpenFolders,
                foldersSection = foldersSection,
                hideFolderApps = hideFolderApps,
                iconColors = settings.iconColors,
                tagNames = installedTagNames,
            )
        }
    }

    val hiddenSearchModel by produceState<AppListModel?>(
        initialValue = null,
        appsByKey,
        nameOverrides,
        includeHiddenInSearch,
        separateSearch,
        hiddenApps,
        if (settings.sortByUsage) launchCounts else emptyMap(),
        settings.showListHeaders,
        listFolders,
        listOpenFolders,
        settings.iconColors,
        installedTagNames,
    ) {
        val apps = appsByKey.values.toList()
        val counts = if (settings.sortByUsage) launchCounts else emptyMap()
        value = if (!separateSearch) {
            null
        } else {
            withContext(Dispatchers.Default) {
                buildAppListModel(
                    apps,
                    if (includeHiddenInSearch) emptySet() else hiddenApps,
                    { nameOverrides[it.key] ?: it.label },
                    counts,
                    englishName = { app.appRepository.englishLabel(it) },
                    showHeaders = settings.showListHeaders,
                    renamed = { it.key in nameOverrides },
                    privateSectionLabel = privateSectionLabel,
                    recentSection = recentSectionArg,
                    japanese = japanese,
                    folders = listFolders,
                    expandedFolders = listOpenFolders,
                    iconColors = settings.iconColors,
                    tagNames = installedTagNames,
                )
            }
        }
    }
    // A long private space section otherwise stands between the strip and the settings row,
    // which pushing past the last letter can then no longer reach (#221).
    val listModel = remember(builtListModel, settings.showSettingsRow) {
        if (settings.showSettingsRow) builtListModel.withSettingsMark() else builtListModel
    }
    val searchModel = hiddenSearchModel ?: listModel

    var appListVisible by remember { mutableStateOf(false) }
    val focusHeld by rememberFocusHeld(app)
    // The launch waiting on a yes, for an app focus hours hold back.
    var focusAsk by remember { mutableStateOf<(() -> Unit)?>(null) }
    // The apps with a row of their own on the home screen, which recent apps leave out.
    var homeRowKeys by remember { mutableStateOf(emptySet<String>()) }
    var cornerButtonBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val scrub = remember { ScrubState() }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var favBounds by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var widgetBlocks by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    val homeLayoutRaw by app.prefs.homeLayout.collectAsState(initial = null)
    val loneWidgetHeights by app.prefs.loneWidgetHeights.collectAsState(initial = emptyMap())
    val loneWidgetSides by app.prefs.loneWidgetSides.collectAsState(initial = emptyMap())
    val homeIconOverrides by app.prefs.homeIconOverrides.collectAsState(initial = emptyMap())
    val scrollTopOnLock by app.prefs.scrollTopOnLock.collectAsState(initial = true)
    val azClearOfWidgets by app.prefs.azClearOfWidgets.collectAsState(initial = true)
    val contextRules by app.prefs.contextRules.collectAsState(initial = emptyMap())
    val switchesOn by app.prefs.externalSwitchesOn.collectAsState(initial = emptySet())
    val switchesEnabled by app.prefs.externalSwitchesEnabled.collectAsState(initial = false)
    val musicSuggestEnabled by app.prefs.musicSuggestEnabled.collectAsState(initial = FeatureDefaults.MUSIC_SUGGEST_ENABLED)
    val musicAppKeys by app.prefs.musicApps.collectAsState(initial = emptySet())
    val musicActive by MusicSuggestion.active.collectAsState()
    val usualAppKeys = rememberUsualAppKeys(app, appsByKey)
    var contextRuleFor by remember { mutableStateOf<FavoriteEntry?>(null) }
    // Asked again on every return, since a permission can be taken away in system settings.
    var contextPermissionTick by remember { mutableIntStateOf(0) }
    val contextRulesInUse = remember(contextRules) { contextRules.values.flatten() }
    val contextWatchKey = remember(contextRulesInUse, contextPermissionTick) {
        Triple(
            contextRulesInUse.map { it::class }.toSet(),
            ContextMonitor.hasBluetoothPermission(context),
            ContextMonitor.hasWifiNamePermission(context),
        )
    }
    val contextState by remember(contextWatchKey) { ContextMonitor.watch(context, contextRulesInUse) }
        .collectAsState(initial = ContextState())
    // Enough height for every letter to be worth aiming at. Counted per letter rather than set
    // as one number, since an alphabet with accents in it has more letters to find room for.
    val minBandHeightPx = with(LocalDensity.current) {
        // The color strip has many more steps than the alphabet has letters, and a step of it
        // only needs to be big enough to slide through, not to read.
        (listModel.letters.size * (if (settings.iconColors != null) MIN_COLOR_STEP_HEIGHT else MIN_LETTER_HEIGHT).toPx())
    }
    var homeEditMode by remember { mutableStateOf(false) }
    val editActions = rememberEditActions(app, homeEditMode, onExit = { homeEditMode = false })
    // The removal waiting to be confirmed.
    var widgetRemoval by remember { mutableStateOf<(() -> Unit)?>(null) }
    // While editing, a removed widget keeps its id until edit layout closes; see rememberEditActions.
    val homeWidgetActions = remember(widgetActions) {
        widgetActions.copy(
            onRemoveWidget = { id ->
                widgetRemoval = {
                    if (homeEditMode) scope.launch { app.prefs.removeWidgetId(id) } else widgetActions.onRemoveWidget(id)
                }
            },
            onRemoveFolderWidget = { folderId, id ->
                widgetRemoval = { widgetActions.onRemoveFolderWidget(folderId, id) }
            },
        )
    }
    widgetRemoval?.let { remove -> RemoveWidgetDialog(onConfirm = remove, onDismiss = { widgetRemoval = null }) }
    var folderPickerFor by remember { mutableStateOf<AppInfo?>(null) }
    // The folder an app is being moved out of, when it is in one (#218).
    var folderPickerFrom by remember { mutableStateOf<String?>(null) }
    var folderEditFor by remember { mutableStateOf<Folder?>(null) }
    var folderMoveFor by remember { mutableStateOf<Folder?>(null) }
    val searchNicknames by app.prefs.searchNicknames.collectAsState(initial = emptyMap())
    val tagAliases by app.prefs.tagAliases.collectAsState(initial = emptyMap())
    val tagFolders by app.prefs.tagFolders.collectAsState(initial = emptyList())
    // Asked first: it sits at the bottom of the menu where the other menus keep settings, and
    // a folder's arrangement and widgets cannot be had back.
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }

    // The chats on the home screen, in a folder or not, so their notifications show on them
    // rather than on the app (#181).
    LaunchedEffect(favorites, folders) {
        NotificationCountBus.pinnedConversations.value = favorites.flatMap { entry ->
            when (entry) {
                is FavoriteEntry.App -> listOf(entry.app)
                is FavoriteEntry.FolderRef -> folderAndDescendants(entry.folder.id, folders.associateBy { it.id })
                    .flatMap { id -> folders.firstOrNull { it.id == id }?.apps.orEmpty() }
                    .mapNotNull { appsByKey[it] }
            }
        }.mapNotNullTo(HashSet()) { app ->
            app.shortcutId?.takeIf { app.kind == EntryKind.SHORTCUT }?.let { conversationKey(app.packageName, it) }
        }
    }

    val nowPlaying by NowPlayingBus.state.collectAsState()
    val listenerGranted = remember(homeIntentTick) { isListenerEnabled(context) }
    // Don't reserve the block (or its padding) unless there is something to render.
    val nowPlayingHasContent = nowPlayingHasContent(
        enabled = settings.nowPlayingEnabled,
        live = nowPlaying != null,
        listenerGranted = listenerGranted,
        onlyLive = LocalIconConfig.current.nowPlayingOnlyLive,
    )
    // While the band is being edited the live value wins; otherwise a range the user set by
    // hand wins over the measured favorites, which is what makes it stop following them.
    var bandEditMode by remember { mutableStateOf(false) }
    val homeContentAlpha by animateFloatAsState(
        if (bandEditMode) 0f else 1f,
        label = "homeContentAlpha",
    )
    // Edit mode borrows the app list's dim. Its controls are small text over whatever the
    // wallpaper happens to be, and on a busy one they were barely readable — the home screen's
    // own dim is usually off, since nothing normally sits there needing to be read.
    val homeDim =
        if (homeEditMode) maxOf(settings.dimHomeAlpha, settings.dimWallpaperAlpha) else settings.dimHomeAlpha
    var liveBand by remember { mutableStateOf<ScrubBand?>(null) }
    // Clamped on the way back in as well as on the way out: a range stored from a bad
    // measurement would otherwise put the strip off screen for good, with no gesture left to
    // reach it and fix it.
    val storedBand = scrubBandFractions
        ?.takeIf { (top, height) -> top.isFinite() && height.isFinite() && height > 0f }
        ?.let { (top, height) ->
            val bandHeight = (viewportHeightPx * height).coerceIn(0f, viewportHeightPx.toFloat())
            val bandTop = (viewportHeightPx * top)
                .coerceIn(0f, (viewportHeightPx - bandHeight).coerceAtLeast(0f))
            ScrubBand(topPx = bandTop, heightPx = bandHeight)
        }
    // Derived rather than stored, so it is worked out again when the letters arrive. Stored, it
    // kept the minimum of the moment it was measured: on a cold start the favorites can be laid
    // out before the app list has loaded, there are no letters yet to need room, and the strip
    // stayed the height of the favorites until they next moved (#171).
    val favBand = favBounds?.let { (top, bottom) ->
        // The widgets and Now Playing nearest the favorites above and below, if any (#209).
        val clear = azClearOfWidgets
        val ceiling = if (!clear) 0f else widgetBlocks
            .filter { (t, b) -> (t + b) / 2f < top }.maxOfOrNull { it.second } ?: 0f
        val floor = if (!clear) viewportHeightPx.toFloat() else widgetBlocks
            .filter { (t, b) -> (t + b) / 2f > bottom }.minOfOrNull { it.first } ?: viewportHeightPx.toFloat()
        ScrubberGeometry.bandForFavorites(
            topPx = top,
            bottomPx = bottom,
            viewportPx = viewportHeightPx.toFloat(),
            minHeightPx = minBandHeightPx,
            ceilingPx = ceiling,
            floorPx = floor,
        )
    }
    // Where the system's edge gestures are, plus a margin; the strip's ends stay clear of them (#240).
    val gestureDensity = LocalDensity.current
    val safeTopPx = with(gestureDensity) {
        maxOf(WindowInsets.systemGestures.getTop(this), WindowInsets.statusBars.getTop(this)) + 16.dp.toPx()
    }
    val safeBottomPx = with(gestureDensity) {
        maxOf(WindowInsets.systemGestures.getBottom(this), WindowInsets.navigationBars.getBottom(this)) + 16.dp.toPx()
    }
    fun ScrubBand.clearOfGestures() = within(safeTopPx, viewportHeightPx - safeBottomPx, minBandHeightPx)
    val band = liveBand ?: storedBand ?: favBand?.clearOfGestures() ?: ScrubBand.fallbackFor(viewportHeightPx)

    /** Locking is a strip gesture now, so the toast that explains it lives with the strip. */
    fun lockOrExplain() {
        if (!SystemUi.lockScreen()) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_enable_accessibility_lock),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    // How far in the overlay is: 0 sitting off the bottom, the full distance fully open. The
    // edge zones jump it straight to open, a swipe drags it there by hand.
    val openDistancePx = with(LocalDensity.current) { SWIPE_OPEN_DISTANCE.toPx() }
    val openAnim = remember { Animatable(0f) }
    val appListState = rememberLazyListState()
    // Set once a swipe has carried past fully open and started scrolling the list, so the
    // flick that ends it can be handed on rather than stopping dead.
    var swipeScrolledList by remember { mutableStateOf(false) }
    val flingDecay = rememberSplineBasedDecay<Float>()

    // Set while a launched app is expected to take over the screen; see closeAfterLaunch.
    var launchClose by remember { mutableStateOf<Job?>(null) }

    // The home screen fades back in when we put the list away ourselves, but not when the
    // system did it for us: laying our own fade over Android's home transition — or running it
    // on resume for a close that happened while we were backgrounded — just reads as noise.
    var snapHome by remember { mutableStateOf(false) }

    // Hoisted so closing the list clears it; the overlay stays composed while hidden, so a
    // query left behind would still be filtering the next time it opened.
    var appListQuery by remember { mutableStateOf("") }
    // Bumped to ask the list for the cursor, for the openings that are a search rather than
    // a look — the corner button set to it. A count because the same request can come twice.
    var searchFocusTick by remember { mutableIntStateOf(0) }
    // Set when the overlay should be just the search box until something is typed.
    var directSearch by remember { mutableStateOf(false) }
    // Distance pulled during a swipe that goes straight to search rather than dragging the list.
    var swipeUpPull by remember { mutableStateOf(0f) }
    val searchBoxOnly by app.prefs.searchBoxOnly.collectAsState(initial = FeatureDefaults.SEARCH_BOX_ONLY)
    // Only then does a swipe up skip the list following the finger.
    val swipeUpToSearchBox = searchBoxOnly && settings.swipeUpOpensSearch && settings.appListSearch

    // A keystroke on the home screen opens the list already searching for it. Only when there
    // is a search field to type into: without one the query filters a list showing no sign of
    // why, and there would be nothing on screen to clear it with.
    LaunchedEffect(typedToSearch) {
        if (typedToSearch.isEmpty()) return@LaunchedEffect
        val taken = typedToSearch
        onTypedToSearchHandled(taken)
        if (!settings.appListSearch || homeEditMode || bandEditMode) return@LaunchedEffect
        if (!appListVisible) {
            directSearch = false
            appListVisible = true
            openAnim.snapTo(openDistancePx)
        }
        appListQuery = taken.fold(appListQuery) { text, key ->
            if (key.char == null) text.dropLast(1) else text + key.char
        }
    }

    fun closeAppList(snap: Boolean = false) {
        appListQuery = ""
        directSearch = false
        swipeUpPull = 0f
        scope.launch { openAnim.snapTo(0f) }
        launchClose?.cancel()
        launchClose = null
        snapHome = snap
        appListVisible = false
        scrub.cancel()
        focusAsk = null
    }

    // Closing the overlay the moment an app is launched puts the home screen on screen for
    // the few frames before that app's window arrives, which reads as a jolt back to home.
    // Leave the list up and let it go when we are actually backgrounded instead: by then
    // nothing of ours is visible, so the close costs nothing and can snap.
    fun closeAfterLaunch() {
        launchClose?.cancel()
        launchClose = scope.launch {
            // Nothing ever came to the foreground. Rather than leave the list stuck open,
            // put it away the ordinary animated way.
            delay(LAUNCH_CLOSE_TIMEOUT_MS)
            launchClose = null
            closeAppList()
        }
    }

    // The one place a row press is turned into something happening. Every row in the launcher
    // arrives here, so a row that is not an app is recognised once, here, rather than in each
    // of the four places a press is wired up.
    fun launchNow(entry: AppInfo): Boolean = when (entry.kind) {
        // Handed off rather than done here: locking or unlocking is several binder calls and
        // possibly the system's own authentication screen, which is not a press's work to do
        // on the main thread. True because the press was acted on — there is simply nothing
        // coming to the foreground to wait for.
        EntryKind.PRIVATE_SPACE -> {
            onTogglePrivateSpace()
            true
        }
        else -> app.appRepository.launch(entry)
    }

    /** Runs [open], asking first for an app focus hours hold back. */
    fun askIfHeld(packageName: String, open: () -> Unit) {
        if (packageName in focusHeld) focusAsk = open else open()
    }
    DisposableEffect(Unit) {
        FocusGate.ask = ::askIfHeld
        onDispose { FocusGate.reset() }
    }

    /** [launchNow], by way of [askIfHeld]. [after] hears if it acted. */
    fun launchEntry(entry: AppInfo, after: (Boolean) -> Unit = {}) {
        askIfHeld(entry.packageName) { after(launchNow(entry)) }
    }

    /** Swipe up's and swipe down's choices besides their usual jobs (#194, #225). */
    fun runGestureAction(action: String) {
        when (action) {
            EntryKeys.RECENTS -> if (!VictoriaAccessibilityService.openRecents()) {
                Toast.makeText(context, R.string.swipe_up_recents_needs_accessibility, Toast.LENGTH_LONG).show()
            }
            EntryKeys.ASSISTANT -> if (!SystemUi.startVoiceAssistant(context)) {
                Toast.makeText(context, R.string.corner_assistant_missing, Toast.LENGTH_SHORT).show()
            }
            else -> appsByKey[action]?.let { launchEntry(it) }
        }
    }


    LaunchedEffect(settings.edgeSide, settings.stripMirror) {
        scrub.syncRestingSide(settings.edgeSide, settings.stripMirror)
    }

    // BACK on the home screen must do nothing whatsoever.
    //
    // Without this it reaches the activity and finishes it, which is the default. A home
    // activity that finishes leaves the system to show whatever home-ish task is underneath
    // — and when the default launcher was switched *to* Victoria, the previous launcher's
    // task is still sitting there, so it comes back to the front. That looks like Victoria
    // handing control over, but it is simply this one exiting. A reboot clears the old task,
    // which is why it seemed to come and go, and why killing that launcher's process drops
    // to the system one instead.
    //
    // Registered before the handlers below so it stays the lowest priority: the dispatcher
    // runs the most recently added enabled callback first, so the overlay, edit mode and the
    // band editor all still get their turn at BACK before this swallows it.
    BackHandler(enabled = true) {}

    LaunchedEffect(appListVisible) { onAppListVisibleChange(appListVisible) }
    LaunchedEffect(appListVisible) {
        if (!appListVisible && settings.closeListFolders) listOpenFolders = emptySet()
    }
    // Leaving the home destination entirely takes the overlay with it.
    DisposableEffect(Unit) { onDispose { onAppListVisibleChange(false) } }

    BackHandler(enabled = appListVisible) { closeAppList() }

    // Every stepper commits as it is tapped, so there is nothing to save on the way out —
    // but leaving edit mode had to be done through the Done button, and BACK simply escaped
    // to the system and left the home screen stuck in it.
    BackHandler(enabled = homeEditMode) { homeEditMode = false }

    fun commitBand() {
        liveBand?.let { edited ->
            if (viewportHeightPx > 0) {
                onSetScrubBand(edited.topPx / viewportHeightPx, edited.heightPx / viewportHeightPx)
            }
        }
        liveBand = null
        bandEditMode = false
    }

    BackHandler(enabled = bandEditMode) { commitBand() }

    // Set for the length of a private space unlock that was asked to keep the list open.
    var keepListThroughPause by remember { mutableStateOf(false) }

    // Leaving the launcher (screen off, another app) should always drop us back to the home
    // screen rather than reopening onto the overlay.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // The one pause we caused ourselves is let through: unlocking the private
                // space puts the system's own lock screen in front, and that is not leaving
                // the launcher. Spent as soon as we are back, so it can never excuse the next
                // real departure.
                // Used up by the pause it was set for, so it excuses that one and never a
                // later departure.
                Lifecycle.Event.ON_PAUSE ->
                    if (keepListThroughPause) keepListThroughPause = false else closeAppList(snap = true)
                Lifecycle.Event.ON_RESUME -> {
                    keepListThroughPause = false
                    contextPermissionTick++
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(homeIntentTick) {
        if (homeIntentTick > 0) {
            closeAppList(snap = true)
            // Leaves edit layout as Done does, keeping what was changed.
            if (bandEditMode) commitBand()
            homeEditMode = false
            widgetRemoval = null
        }
    }

    // The gap left for the back gesture, per side. Followed from the system when automatic,
    // since it reports how far its gesture reaches on each edge and reports nothing with
    // button navigation; the set number otherwise.
    val gestureInsets = WindowInsets.systemGestures
    val layoutDirection = LocalLayoutDirection.current
    val densityNow = LocalDensity.current
    val insetLeftDp = if (settings.edgeZoneInsetAuto) {
        with(densityNow) { gestureInsets.getLeft(this, layoutDirection).toDp().value.roundToInt() }
    } else {
        settings.edgeZoneInsetDp
    }
    val insetRightDp = if (settings.edgeZoneInsetAuto) {
        with(densityNow) { gestureInsets.getRight(this, layoutDirection).toDp().value.roundToInt() }
    } else {
        settings.edgeZoneInsetDp
    }
    // The widest of the live sides, for the content that has to clear whichever it is near.
    val insetLiveDp = when (settings.edgeSide) {
        EdgeSide.LEFT -> insetLeftDp
        EdgeSide.RIGHT -> insetRightDp
        EdgeSide.BOTH -> maxOf(insetLeftDp, insetRightDp)
    }

    LaunchedEffect(settings.edgeSide, settings.edgeZoneWidthDp, insetLeftDp, insetRightDp, view, band) {
        view.post {
            val density = view.resources.displayMetrics.density
            val widthPx = (settings.edgeZoneWidthDp * density).toInt()
            val insetLeftPx = (insetLeftDp * density).toInt()
            val insetRightPx = (insetRightDp * density).toInt()
            val h = view.height
            val w = view.width
            if (h > 0 && w > 0) {
                // Android's back-gesture claims the outer edges, and only honors 200dp of
                // exclusion per side — so spend it on the scrub band rather than spreading it
                // uselessly over the whole screen height.
                val capPx = (GESTURE_EXCLUSION_CAP_DP * density).toInt()
                val top = band.topPx.toInt().coerceIn(0, h)
                val bottom = band.bottomPx.toInt().coerceIn(top, h)
                // The band is usually taller than the cap, and whatever is left over stays
                // the system's: a touch there waits on the back-gesture detector before it
                // reaches us, which is the delay at the very edge. Centering what we are
                // given splits the unprotected remainder between the two ends rather than
                // leaving all of it below the halfway mark.
                val height = bottom - top
                val exTop = if (height > capPx) top + (height - capPx) / 2 else top
                val exBottom = if (height > capPx) exTop + capPx else bottom
                // Starting where the strip now starts. Excluding from the very edge while the
                // strip itself has been held inward is what made the setting do nothing: the
                // touch area moved, and the system was still being told to keep its back
                // gesture out of the pixels the setting had just handed back to it.
                val rects = buildList {
                    if (settings.edgeSide != EdgeSide.RIGHT) {
                        add(Rect(insetLeftPx, exTop, insetLeftPx + widthPx, exBottom))
                    }
                    if (settings.edgeSide != EdgeSide.LEFT) {
                        add(Rect(w - widthPx - insetRightPx, exTop, w - insetRightPx, exBottom))
                    }
                }
                ViewCompat.setSystemGestureExclusionRects(view, rects)
            }
        }
    }
    DisposableEffect(view) {
        // Settings and the other screens must get the system back-gesture back.
        onDispose { ViewCompat.setSystemGestureExclusionRects(view, emptyList()) }
    }

    // Worked out once, because two things need it: the strip itself, and the home content
    // that has to keep clear of a strip which is always there. A widget runs the full width,
    // so without this the strip simply sits on top of one.
    val stripAlwaysVisible = when (settings.azStripVisibility) {
        AzStripVisibility.NEVER -> false
        AzStripVisibility.ALWAYS -> true
        AzStripVisibility.LANDSCAPE ->
            LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportHeightPx = it.height },
    ) {
        // Hidden entirely while the list is up, so only the wallpaper sits behind it — and
        // kept composed the same way, so coming back is instant.
        // Opening answers a finger on the edge and must not lag behind it, so it snaps. Coming
        // back gets a short decelerating fade: the wallpaper is already there, so this is only
        // the icons settling in, and cutting them in on a single frame is what read as a jolt.
        val homeAlpha by animateFloatAsState(
            targetValue = if (appListVisible) 0f else 1f,
            animationSpec = if (appListVisible || snapHome) {
                snap()
            } else {
                tween(HOME_FADE_MS, easing = LinearOutSlowInEasing)
            },
            label = "homeAlpha",
        )

        // One dim for the wallpaper, belonging to neither screen and drawn under both.
        //
        // Each screen used to carry its own, which meant a handover rather than a change: on
        // the way back the list's faded out with the list while the home screen's was still
        // faded in, so a home dim of 80% and a list dim of 25% went 25 to nothing to 80. One
        // layer moving between the two values has nothing to hand over.
        val wallpaperDim = animateFloatAsState(
            targetValue = when {
                // The range is set against the wallpaper itself.
                bandEditMode -> 0f
                appListVisible -> settings.dimWallpaperAlpha
                else -> homeDim
            },
            animationSpec = if (appListVisible || snapHome) {
                snap()
            } else {
                tween(HOME_FADE_MS, easing = LinearOutSlowInEasing)
            },
            label = "wallpaperDim",
        )
        // Read while drawing: in composition, each frame of the fade back from the list
        // recomposed this whole destination.
        val dimColor = Color(settings.dimColor)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val dim = wallpaperDim.value
                    if (dim > 0f) drawRect(dimColor.copy(alpha = dim))
                },
        )
        Box(
            modifier = Modifier
                .graphicsLayer { alpha = homeAlpha }
                .then(
                    // Hidden, but still laid out: an AppWidgetHostView that is never placed
                    // loses its layout and comes back with its text collapsed.
                    if (appListVisible) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                    if (event.changes.none { it.pressed }) break
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                // Setting the range takes the home screen out of the picture entirely, edit
                // layout's own controls with it. The band is judged against the wallpaper it
                // will sit on, not against the chrome it happens to overlap.
                .graphicsLayer { alpha = homeContentAlpha },
        ) {
            // A home-screen-only icon wins over the everywhere one, but only in here (#234).
            val iconConfig = LocalIconConfig.current
            val homeIconConfig = remember(iconConfig, homeIconOverrides) {
                if (homeIconOverrides.isEmpty()) iconConfig else iconConfig.copy(overrides = iconConfig.overrides + homeIconOverrides)
            }
            // Held apps leave the home screen and its folders; edit layout still shows them.
            val homeHeld = if (homeEditMode) emptySet() else focusHeld
            val homeApps = remember(appsByKey, homeHeld) {
                if (homeHeld.isEmpty()) appsByKey else appsByKey.filterValues { it.packageName !in homeHeld }
            }
            val ruledFavorites = if (homeEditMode || contextRules.isEmpty()) {
                favorites
            } else {
                // Switches left on stop counting the moment other apps are no longer allowed to flip them.
                val state = contextState.copy(switches = if (switchesEnabled) switchesOn else emptySet())
                favorites.filter { entry -> contextRules[entry.token]?.any { it.holds(state) } ?: true }
            }
            val shownFavorites = ruledFavorites.filterNot { it is FavoriteEntry.App && it.app.packageName in homeHeld }
            val musicRows = surfaceMusicApps(
                favorites = shownFavorites,
                musicKeys = musicAppKeys,
                appsByKey = homeApps,
                active = musicActive && !homeEditMode,
                enabled = musicSuggestEnabled,
            )
            val suggested = withUsualApps(
                music = musicRows,
                usualKeys = if (homeEditMode) emptyList() else usualAppKeys,
                favorites = shownFavorites,
                // Apps held back by focus hours are not suggested either.
                appsByKey = homeApps,
                hiddenApps = hiddenApps,
                ownPackage = context.packageName,
            )
            SideEffect {
                homeRowKeys = (shownFavorites + suggested).filterIsInstance<FavoriteEntry.App>()
                    .mapTo(HashSet()) { it.app.key }
            }
            val foldersById = remember(folders) { folders.associateBy { it.id } }
            val favoriteSwipes = rememberFavoriteSwipes(appsByKey, hiddenApps, nameOverrides) { launchEntry(it) }
            CompositionLocalProvider(LocalIconConfig provides homeIconConfig, LocalFavoriteSwipes provides favoriteSwipes) {
                HomeScreen(
                    stripInsetSide = if (!stripAlwaysVisible) null else stripSide,
                    edgeZoneSide = settings.edgeSide,
                    edgeZoneExtentDp = settings.edgeZoneWidthDp + insetLiveDp,
                    homeIntentTick = homeIntentTick,
                    closeFolderOnLaunch = settings.closeFolderOnLaunch,
                    oneFolderOpen = settings.oneFolderOpen,
                    showFavoriteIcons = settings.showFavoriteIcons,
                    // Only while it would still be telling someone something they do not know.
                    showEmptyHint = !settings.favoritesEverSet &&
                        settings.favoritesSource == FavoritesSource.MANUAL,
                    markWorkApps = settings.markWorkApps,
                    textShadow = settings.textShadow,
                    textShadowStrength = settings.textShadowStrength,
                    compactTapArea = settings.compactTapArea,
                    cornerButtonApp = cornerButtonApp,
                    onOpenCornerApp = { launchEntry(it) },
                    cornerButtonIsSearch = cornerButtonIsSearch,
                    cornerButtonIsAssistant = cornerButtonIsAssistant,
                    cornerButtonFolder = cornerButtonFolder,
                    onOpenCornerAssistant = {
                        if (!SystemUi.startVoiceAssistant(context)) {
                            Toast.makeText(context, R.string.corner_assistant_missing, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenCornerSearch = {
                        directSearch = searchBoxOnly && settings.appListSearch
                        appListVisible = true
                        appListQuery = ""
                        // Opened the whole way, as tapping the edge does. Marking it visible is
                        // not opening it: the list is drawn against this, so without it the
                        // button produced the half-faded list of a swipe abandoned part way.
                        scope.launch { openAnim.snapTo(openDistancePx) }
                        searchFocusTick++
                    },
                    onCornerButtonBounds = { cornerButtonBounds = it },
                    favoritesReorderable = settings.favoritesSource == FavoritesSource.MANUAL,
                    shortcutSwipe = settings.shortcutSwipe,
                    // Edit layout shows every favorite, so one waiting on its network can still be moved.
                    favorites = shownFavorites,
                    suggested = suggested,
                    heldKeys = if (homeHeld.isEmpty()) {
                        emptySet()
                    } else {
                        (ruledFavorites - shownFavorites.toSet()).mapTo(HashSet()) { it.token }
                    },
                    onShowOnlyWhen = { contextRuleFor = it },
                    nameOverrides = nameOverrides,
                    iconSizeDp = settings.iconSizeDp,
                    labelSizeSp = settings.labelSizeSp,
                    itemSpacingDp = settings.itemSpacingDp,
                    sidePaddingDp = settings.sidePaddingDp,
                    widgetSidePaddingDp = settings.widgetSidePaddingDp,
                    widgetOffsetXDp = settings.widgetOffsetXDp,
                    onSetSidePadding = { scope.launch { app.prefs.setSidePaddingDp(it) } },
                    onSetWidgetSidePadding = { scope.launch { app.prefs.setWidgetSidePaddingDp(it) } },
                    onSetWidgetOffsetX = { scope.launch { app.prefs.setWidgetOffsetXDp(it) } },
                    paddings = homePaddings,
                    widgetIds = widgetIds,
                    widgetPosition = widgetPosition,
                    widgetHeightDp = widgetHeightDp,
                    widgetsStacked = widgetsStacked,
                    widgetHeightAuto = widgetHeightAuto,
                    hapticsEnabled = settings.hapticsEnabled,
                    nowPlayingEnabled = settings.nowPlayingEnabled,
                    nowPlayingHeightDp = settings.nowPlayingHeightDp,
                    onResizeNowPlaying = { scope.launch { app.prefs.setNowPlayingHeightDp(it) } },
                    widgetActions = homeWidgetActions,
                    onLaunch = { launchEntry(it) },
                    // Remove means the same thing to whoever taps it either way: take this off my
                    // home screen. Which list it writes to depends on which list is being shown —
                    // against the computed favorites it used to edit the manual list nobody could
                    // see, so the row stayed put and the menu item did nothing at all.
                    onRemoveFavorite = {
                        scope.launch {
                            if (settings.favoritesSource == FavoritesSource.FREQUENT) {
                                if (it.key in frequentPinned) {
                                    app.prefs.setFrequentPinned(it.key, pinned = false)
                                } else {
                                    app.prefs.setFrequentExcluded(it.key, excluded = true)
                                }
                            } else {
                                app.prefs.removeFavorite(it.key)
                            }
                        }
                    },
                    onOpenFolderApp = { launchEntry(it) },
                    onRenameFolder = { folder, name ->
                        scope.launch { app.prefs.renameFolder(folder.id, name) }
                    },
                    onDeleteFolder = { folderToDelete = it },
                    onChangeFolderIcon = { folder -> onNavigate(iconPickerRoute(folderToken(folder.id))) },
                    onResetFolderIcon = { folder -> scope.launch { app.prefs.setFolderIcon(folder.id, null) } },
                    onManageFolder = { folder -> onNavigate("folder/" + folder.id) },
                    onRemoveFolderFromHome = if (!settings.foldersInAppList) null else { folder ->
                        scope.launch { app.prefs.removeFavorite(folderToken(folder.id)) }
                    },
                    onRemoveFromFolder = { folder, appInfo ->
                        scope.launch { app.prefs.removeAppFromFolder(folder.id, appInfo.key) }
                    },
                    appsByKey = homeApps,
                    foldersById = foldersById,
                    onMoveFolder = { folderMoveFor = it },
                    onMoveFolderToHome = { folder -> scope.launch { app.prefs.moveFolder(folder.id, null) } },
                    onMoveToFolder = { folderPickerFrom = null; folderPickerFor = it },
                    onMoveFolderApp = { folder, appInfo -> folderPickerFrom = folder.id.takeIf { folder.tag == null }; folderPickerFor = appInfo },
                    keptFavorites = frequentPinned,
                    onKeepFavorite = if (settings.favoritesSource == FavoritesSource.FREQUENT) {
                        { appInfo -> scope.launch { app.prefs.setFrequentPinned(appInfo.key, true) } }
                    } else {
                        null
                    },
                    onReorderHome = { newFavKeys, newLayout, newWidgetPos ->
                        scope.launch {
                            // The home screen draws only the favorites that resolve to a row, and
                            // this hands back the order of what it drew. Written as it stands, that
                            // would replace the stored list and delete every favorite that drew
                            // nothing — which is exactly what a locked private space's favorites
                            // do. Whatever drew no row goes back where it was.
                            val drawn = newFavKeys.toSet()
                            val order = restoreConcealed(favoriteKeys, newFavKeys) { it !in drawn }
                                .takeIf { settings.favoritesSource == FavoritesSource.MANUAL }
                            app.prefs.reorderHome(order, newLayout, newWidgetPos)
                        }
                    },
                    homeLayoutRaw = homeLayoutRaw,
                    loneWidgetHeights = loneWidgetHeights,
                    onSetLoneWidgetHeight = { id, h -> scope.launch { app.prefs.setLoneWidgetHeight(id, h) } },
                    loneWidgetSides = loneWidgetSides,
                scrollTopOnLock = scrollTopOnLock,
                    onSetLoneWidgetSides = { id, pad, offset -> scope.launch { app.prefs.setLoneWidgetSides(id, pad, offset) } },
                    onSetWidgetLone = { id, lone -> scope.launch { app.prefs.setWidgetLone(id, lone) } },
                    onBlocksChanged = { blocks ->
                        // Held while the list is up or the layout is being edited, as the
                        // favorites' own bounds are below.
                        if (!appListVisible && !homeEditMode) widgetBlocks = blocks
                    },
                    onCommitPadding = { slot: PaddingSlot, value: Int ->
                        scope.launch { app.prefs.setHomePadding(slot, value) }
                    },
                    onFavoritesBoundsChanged = { top, bottom ->
                        // Measured in window space, so a home screen still travelling under the
                        // open overlay would drag the alphabet along with it. Whatever the band
                        // was when the list opened is what it stays.
                        //
                        // Edit mode is ignored for the same reason and a better one: it lays the
                        // favorites out differently, and the strip should match where they
                        // actually sit rather than where they sit while being rearranged.
                        if (appListVisible || homeEditMode) return@HomeScreen
                        // Not the favorites' own span when that is too short to divide between
                        // the letters — see ScrubberGeometry.bandForFavorites.
                        favBounds = top to bottom
                    },
                    nowPlayingHasContent = nowPlayingHasContent,
                    contentColor = settings.contentColor,
                    showFavoriteLabels = settings.showFavoriteLabels,
                    alignment = settings.alignment,
                    iconSide = settings.iconSide,
                    editMode = homeEditMode,
                    editActions = editActions,
                    onEditModeChange = { homeEditMode = it },
                    onEditScrubBand = { liveBand = band.clearOfGestures(); bandEditMode = true },
                    centerFavorites = settings.centerFavorites,
                    swipeUpOpensAppList = settings.swipeUpOpensAppList,
                    onSwipeUpAction = when (val action = settings.swipeUpAction) {
                        null, EntryKeys.APP_LIST -> null
                        else -> { { runGestureAction(action) } }
                    },
                    onSwipeUpDrag = { total, delta ->
                        if (swipeUpToSearchBox) {
                            swipeUpPull = total
                        } else {
                            directSearch = false
                            appListVisible = true
                            scope.launch { openAnim.snapTo(total.coerceAtMost(openDistancePx)) }
                            // Once it is all the way in the finger is usually still moving, so the
                            // rest of the drag goes to the list rather than stopping dead against it.
                            if (total > openDistancePx) {
                                swipeScrolledList = true
                                appListState.dispatchRawDelta(delta)
                            }
                        }
                    },
                    onSwipeUpEnd = { velocity, draggedBack ->
                        if (swipeUpToSearchBox) {
                            val pulled = swipeUpPull
                            swipeUpPull = 0f
                            if (swipeUpOpensSearch(pulled, draggedBack, velocity, openDistancePx)) {
                                directSearch = true
                                swipeScrolledList = false
                                appListVisible = true
                                searchFocusTick++
                                scope.launch { openAnim.snapTo(openDistancePx) }
                            }
                        } else {
                            scope.launch {
                                val settled = openAnim.value > openDistancePx * 0.4f || velocity < -1200f
                                if (settled) {
                                    // Asked for once the list is nearly there, not on the way: a keyboard
                                    // arriving mid-animation fights the list for the same space. Nearly
                                    // rather than fully, because the spring's last few pixels take most
                                    // of a second, and that was the keyboard's delay (#151).
                                    val wantsSearch = settings.swipeUpOpensSearch && !swipeScrolledList
                                    var asked = false
                                    openAnim.animateTo(
                                        targetValue = openDistancePx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ) {
                                        if (wantsSearch && !asked && value >= openDistancePx * 0.9f) {
                                            asked = true
                                            searchFocusTick++
                                        }
                                    }
                                    if (wantsSearch && !asked) searchFocusTick++
                                } else {
                                    openAnim.animateTo(0f, tween(160, easing = FastOutLinearInEasing))
                                    closeAppList()
                                }
                            }
                            // The scrolling half of this gesture was fed the drag raw, which carries
                            // no momentum of its own — so a flick that starts after the list is
                            // already moving has to have its velocity handed over explicitly, or the
                            // list stops the instant the finger leaves.
                            if (swipeScrolledList && velocity < 0f) {
                                scope.launch {
                                    appListState.scroll {
                                        var travelled = 0f
                                        AnimationState(initialValue = 0f, initialVelocity = -velocity)
                                            .animateDecay(flingDecay) {
                                                scrollBy(value - travelled)
                                                travelled = value
                                            }
                                    }
                                }
                            }
                            swipeScrolledList = false
                        }
                    },
                    quickLaunchEnabled = settings.quickLaunchLeft != null || settings.quickLaunchRight != null,
                    onQuickLaunch = { slot ->
                        val target = when (slot) {
                            QuickLaunchSlot.LEFT -> settings.quickLaunchLeft
                            QuickLaunchSlot.RIGHT -> settings.quickLaunchRight
                        }
                        target?.let { launchEntry(it) }
                    },
                    onPeekStatusBar = onPeekStatusBar,
                    onExpandShade = {
                        when (val action = settings.swipeDownAction) {
                            null -> Unit
                            EntryKeys.NOTIFICATIONS -> {
                                // Say so rather than failing silently — that way a pull that does
                                // nothing tells you whether the gesture or the permission is at fault.
                                if (!SystemUi.expandNotificationShade(context)) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.toast_enable_accessibility_shade),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                            else -> runGestureAction(action)
                        }
                    },
                    onManageFavorites = { onNavigate("favorites") },
                    onSetName = { appInfo, name -> scope.launch { app.prefs.setNameOverride(appInfo.key, name) } },
                    searchNicknames = searchNicknames,
                    onSetNickname = { appInfo, nick -> scope.launch { app.prefs.setSearchNickname(appInfo.key, nick) } },
                    searchTags = searchTags.takeIf { tagsEnabled },
                    onSetTags = { appInfo, tags -> scope.launch { app.prefs.setSearchTags(appInfo.key, tags) } },
                    onChangeIcon = { appInfo -> onNavigate(iconPickerRoute(appInfo.key)) },
                    onAppInfo = { app.appRepository.openAppInfo(it) },
                    onUnpinShortcut = { app.appRepository.unpin(it) },
                    onOpenSettings = { onNavigate("settings") },
                )
            }
        }

        // Kept composed and measured even while hidden, just never placed. Not placing it
        // means it neither draws nor receives touches.
        val overlayAlpha = if (appListVisible) 1f else 0f
        Box(
            modifier = Modifier
                .graphicsLayer { alpha = overlayAlpha }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    if (appListVisible) {
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    } else {
                        layout(0, 0) {}
                    }
                },
        ) {
            AppListScreen(
                model = listModel,
                nameOverrides = nameOverrides,
                scrub = scrub,
                iconSizeDp = settings.iconSizeDp,
                labelSizeSp = settings.labelSizeSp,
                band = band,
                viewportHeightPx = viewportHeightPx,
                visible = appListVisible,
                // Against the computed favorites, Add to favorites is what keeps an app there.
                favoriteKeys = remember(favoriteKeys, frequentPinned, settings.favoritesSource) {
                    if (settings.favoritesSource == FavoritesSource.FREQUENT) frequentPinned else favoriteKeys.toSet()
                },
                onLaunch = { appInfo ->
                    // A launch that never got off the ground leaves nothing to wait for, and
                    // the private-space row has nothing coming to the foreground either — it
                    // changes what this very list holds, so it wants the list out of the way.
                    // Unless asked to stay, in which case the list is where the space's apps
                    // are about to appear, and closing it means opening it again to see them.
                    val stay = appInfo.kind == EntryKind.PRIVATE_SPACE && settings.stayAfterPrivateUnlock
                    if (stay) {
                        keepListThroughPause = true
                        // A phone with no screen lock unlocks without showing anything, so no
                        // pause comes to use this up. Left standing it would let the next real
                        // departure keep the list open, so it lapses if the lock screen has not
                        // appeared by now — which it does at once when there is one.
                        scope.launch {
                            delay(PRIVATE_UNLOCK_PROMPT_MS)
                            keepListThroughPause = false
                        }
                    }
                    launchEntry(appInfo) { acted ->
                        when {
                            stay -> Unit
                            acted && appInfo.kind == EntryKind.APP -> closeAfterLaunch()
                            else -> closeAppList()
                        }
                    }
                },
                onSetFavorite = { appInfo, add ->
                    scope.launch {
                        when {
                            settings.favoritesSource == FavoritesSource.FREQUENT ->
                                app.prefs.setFrequentPinned(appInfo.key, add)
                            add -> app.prefs.addFavorite(appInfo.key)
                            else -> app.prefs.removeFavorite(appInfo.key)
                        }
                    }
                },
                onSetName = { appInfo, name -> scope.launch { app.prefs.setNameOverride(appInfo.key, name) } },
                searchNicknames = searchNicknames,
                onSetNickname = { appInfo, nick -> scope.launch { app.prefs.setSearchNickname(appInfo.key, nick) } },
                searchFeatures = SearchFeatures(
                    tags = tagsEnabled,
                    tagSuggestions = tagSuggestionsEnabled,
                    voiceSongButtons = voiceSongButtons,
                ),
                searchTags = searchTags,
                tagAliases = tagAliases,
                onSetTags = { appInfo, tags -> scope.launch { app.prefs.setSearchTags(appInfo.key, tags) } },
                allApps = remember(appsByKey) { appsByKey.values.toList() },
                onSetTagApps = { previous, name, keys ->
                    // Null aliases: the app list's editor has no field for them.
                    scope.launch { app.prefs.saveTag(previous, name, keys, aliases = null) }
                },
                savedTagFolders = tagFolders,
                onSaveTagFolder = { name, tags -> scope.launch { app.prefs.saveTagFolder(name, tags) } },
                onDeleteTagFolder = { id -> scope.launch { app.prefs.deleteTagFolder(id) } },
                onDeleteTag = { name ->
                    // Alphabetical, the order a linked folder keeps what it held in.
                    val orderedKeys = appsByKey.values
                        .sortedBy { (nameOverrides[it.key] ?: it.label).lowercase() }
                        .map { it.key }
                    scope.launch { app.prefs.deleteTag(name, orderedKeys) }
                },
                onChangeIcon = { appInfo ->
                    closeAppList()
                    onNavigate(iconPickerRoute(appInfo.key))
                },
                onAppInfo = { app.appRepository.openAppInfo(it) },
                onUnpinShortcut = { appInfo -> closeAppList(); app.appRepository.unpin(appInfo) },
                onHideApp = { appInfo, hide -> scope.launch { app.prefs.setHidden(appInfo.key, hide) } },
                hiddenApps = hiddenApps,
                heldPackages = focusHeld,
                onMoveToFolder = { appInfo -> closeAppList(); folderPickerFrom = null; folderPickerFor = appInfo },
                onMoveFolderApp = { folder, appInfo ->
                    closeAppList(); folderPickerFrom = folder.id.takeIf { folder.tag == null }; folderPickerFor = appInfo
                },
                onEditFolder = { folder -> closeAppList(); folderEditFor = folder },
                onToggleFolder = { folder ->
                    listOpenFolders = if (folder.id in listOpenFolders) listOpenFolders - folder.id else listOpenFolders + folder.id
                },
                onManageFolder = { folder -> closeAppList(); onNavigate("folder/" + folder.id) },
                onDeleteFolder = { folderToDelete = it },
                onSetFolderOnHome = { folder, onHome ->
                    scope.launch {
                        if (onHome) app.prefs.addFavorite(folderToken(folder.id))
                        else app.prefs.removeFavorite(folderToken(folder.id))
                    }
                },
                onRemoveFromFolder = { folder, appInfo ->
                    scope.launch { app.prefs.removeAppFromFolder(folder.id, appInfo.key) }
                },
                onOpenSettings = { closeAppList(); onNavigate("settings") },
                onDismiss = { closeAppList() },
                contentColor = settings.contentColor,
                showAlphabet = settings.showAlphabet,
                stripSide = stripSide,
                scrubStyle = settings.scrubStyle,
                scrubBubbleShape = settings.scrubBubbleShape,
                rippleParams = settings.rippleParams,
                scrubReach = settings.scrubReachPercent / 100f,
                statusBarHidden = settings.hideStatusBarAppList,
                searchModel = searchModel,
                shortcutSwipe = settings.shortcutSwipe,
                // Under Most used, this is what keeps an app on the home screen (#214).
                favoritesEditable = true,
                showSettingsRow = settings.showSettingsRow,
                autoKeyboard = autoKeyboard,
                searchFocusTick = searchFocusTick,
                searchOnly = directSearch,
                recentApps = rememberRecentSearchApps(
                    app = app,
                    open = appListVisible && directSearch,
                    appsByKey = appsByKey,
                    hiddenApps = hiddenApps,
                    homeKeys = homeRowKeys,
                ),
                holdScrollSpeed = settings.holdScrollSpeed,
                dimOthers = settings.dimOthersScrubbing,
                markWorkApps = settings.markWorkApps,
                textShadow = settings.textShadow,
                textShadowStrength = settings.textShadowStrength,
                hapticsEnabled = settings.hapticsEnabled,
                edgeZoneWidthDp = settings.edgeZoneWidthDp + insetLiveDp,
                // A full-height zone on the right runs across the search field.
                searchTrailingInset = if (settings.edgeZoneBandOnly || settings.edgeSide == EdgeSide.LEFT) {
                    0.dp
                } else {
                    (settings.edgeZoneWidthDp + insetRightDp).dp
                },
                // Offered only where something can take it, or the row is a dead end.
                webSearchFallback = settings.webSearchFallback && webSearchAvailable,
                onWebSearch = { term ->
                    val intent = Intent(Intent.ACTION_WEB_SEARCH)
                        .putExtra(SearchManager.QUERY, term)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                    closeAppList()
                },
                lastLetterToLine = lastLetterToLine,
                searchEnabled = settings.appListSearch,
                searchAtBottom = settings.appListSearchBottom,
                sectionTopPercent = settings.sectionTopPercent,
                listState = appListState,
                // Distance still to travel, which is exactly what the collapse transform
                // takes: the list arrives scaled down and faded, and grows into place.
                enterPullPx = { openDistancePx - openAnim.value },
                query = appListQuery,
                onQueryChange = { appListQuery = it },
                onAwaitSpeech = { keepListThroughPause = true },
                alignment = settings.appListAlignment,
                iconSide = settings.iconSide,
            )
        }

        // The band editor draws no letters of its own: the strip is what shows the range
        // being dragged, so it is given whether or not the always-on setting asked for it.
        // Edit layout is the other way round — its own controls sit where the strip does, and
        // the two were drawn on top of each other.
        // Sideways the strip is worth the room it takes; upright the same setting can be too
        // much, so a phone in a car mount can have it there without carrying it everywhere.
        val showIdleStripNow = when {
            appListVisible -> false
            bandEditMode -> true
            homeEditMode -> false
            else -> stripAlwaysVisible
        }
        if (showIdleStripNow) {
            EdgeScrubber(
                letters = listModel.letters,
                scrubY = { null },
                pullPx = { 0f },
                band = band,
                side = scrub.side,
                style = settings.scrubStyle,
                ripple = settings.rippleParams,
                color = settings.contentColor,
                modifier = Modifier.align(
                    if (scrub.side == EdgeSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd
                ),
            )
        }

        contextRuleFor?.let { entry ->
            ContextRuleDialog(
                label = when (entry) {
                    is FavoriteEntry.App -> nameOverrides[entry.app.key] ?: entry.app.label
                    is FavoriteEntry.FolderRef -> entry.folder.name
                },
                current = contextRules[entry.token].orEmpty(),
                onConfirm = { rules ->
                    contextRuleFor = null
                    scope.launch { app.prefs.setContextRules(entry.token, rules) }
                },
                onDismiss = { contextRuleFor = null },
            )
        }

        focusAsk?.let { launch ->
            FocusAskDialog(
                onOpen = { focusAsk = null; launch() },
                onDismiss = { focusAsk = null },
            )
        }

        if (showWelcome) {
            WelcomeDialog(onDismiss = onWelcomeDismissed)
        }

        folderToDelete?.let { folder ->
            AlertDialog(
                onDismissRequest = { folderToDelete = null },
                title = { Text(stringResource(R.string.home_folder_delete_confirm, folder.name)) },
                text = { Text(stringResource(R.string.home_folder_delete_confirm_body)) },
                confirmButton = {
                    TextButton(onClick = {
                        // Its widgets go with it, released so their apps stop updating them.
                        folder.widgets.forEach { runCatching { app.widgetHost.deleteAppWidgetId(it.id) } }
                        scope.launch { app.prefs.deleteFolder(folder.id) }
                        folderToDelete = null
                    }) { Text(stringResource(R.string.home_folder_delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { folderToDelete = null }) { Text(stringResource(R.string.action_cancel)) }
                },
            )
        }

        folderPickerFor?.let { target ->
            FolderPickerDialog(
                appLabel = nameOverrides[target.key] ?: target.label,
                // A linked folder's apps are chosen by its tag, not from here.
                folders = folders.filter { it.id != folderPickerFrom && it.tag == null },
                // The rows this launcher can actually draw, which is what the home screen's
                // own badge counts. A folder's stored keys include whatever a locked private
                // space is hiding.
                memberCount = { folder -> folder.apps.count { it in appsByKey } },
                onPickFolder = { folder ->
                    val from = folderPickerFrom
                    scope.launch {
                        app.prefs.addAppToFolder(folder.id, target.key)
                        if (from != null) app.prefs.removeAppFromFolder(from, target.key)
                    }
                    folderPickerFor = null
                },
                onCreateFolder = { name ->
                    val from = folderPickerFrom
                    scope.launch {
                        val folder = Folder(
                            id = System.currentTimeMillis().toString(36),
                            name = name,
                            apps = listOf(target.key),
                        )
                        app.prefs.upsertFolder(folder)
                        // Drop the app's own row and give the folder one in its place.
                        app.prefs.removeFavorite(target.key)
                        app.prefs.addFavorite(folderToken(folder.id))
                        from?.let { app.prefs.removeAppFromFolder(it, target.key) }
                    }
                    folderPickerFor = null
                },
                tags = folderTags,
                onCreateTagFolder = { tag ->
                    scope.launch { createTagFolder(app.prefs, tag) }
                    folderPickerFor = null
                },
                onDismiss = { folderPickerFor = null },
            )
        }

        folderEditFor?.let { folder ->
            FolderEditDialog(
                currentName = folder.name,
                hasCustomIcon = folder.icon != null,
                onConfirm = { name ->
                    scope.launch { app.prefs.renameFolder(folder.id, name) }
                    folderEditFor = null
                },
                onChangeIcon = { name ->
                    if (name.isNotBlank() && name.trim() != folder.name) {
                        scope.launch { app.prefs.renameFolder(folder.id, name.trim()) }
                    }
                    folderEditFor = null
                    onNavigate(iconPickerRoute(folderToken(folder.id)))
                },
                onResetIcon = {
                    scope.launch { app.prefs.setFolderIcon(folder.id, null) }
                    folderEditFor = null
                },
                onDismiss = { folderEditFor = null },
            )
        }

        folderMoveFor?.let { target ->
            // Not into itself or any folder inside it, which would put it out of reach.
            val excluded = folderAndDescendants(target.id, folders.associateBy { it.id })
            FolderPickerDialog(
                appLabel = target.name,
                folders = folders.filter { it.id !in excluded },
                memberCount = { folder -> folder.apps.count { it in appsByKey } + folder.subfolderIds.size },
                onPickFolder = { folder ->
                    scope.launch { app.prefs.moveFolder(target.id, folder.id) }
                    folderMoveFor = null
                },
                onCreateFolder = { name ->
                    scope.launch {
                        val folder = Folder(id = System.currentTimeMillis().toString(36), name = name, apps = emptyList())
                        app.prefs.upsertFolder(folder)
                        app.prefs.addFavorite(folderToken(folder.id))
                        app.prefs.moveFolder(target.id, folder.id)
                    }
                    folderMoveFor = null
                },
                tags = folderTags,
                onCreateTagFolder = { tag ->
                    scope.launch {
                        val id = createTagFolder(app.prefs, tag)
                        app.prefs.moveFolder(target.id, id)
                    }
                    folderMoveFor = null
                },
                onDismiss = { folderMoveFor = null },
            )
        }

        if (bandEditMode) {
            BandEditOverlay(
                band = liveBand ?: band,
                side = scrub.side,
                viewportHeightPx = viewportHeightPx,
                letters = listModel.letters,
                onBandChange = { liveBand = it },
                // Stays open rather than exiting: dropping the stored range hands the
                // strip back to the favorites, and the point of a reset is watching it land
                // there. Done then leaves without storing anything, since there is nothing
                // being edited any more.
                onReset = { liveBand = null; onClearScrubBand() },
                onDone = { commitBand() },
                safeTopPx = safeTopPx,
                safeBottomPx = safeBottomPx,
            )
        }

        // Edge zones sit on top of everything, so one unbroken touch opens the list and then
        // scrubs it as the finger moves.
        if (!homeEditMode && !bandEditMode && appListQuery.isEmpty() && !scrub.tagPickerOpen) {
            val sides = remember(settings.edgeSide) {
                when (settings.edgeSide) {
                    EdgeSide.LEFT -> listOf(EdgeSide.LEFT)
                    EdgeSide.RIGHT -> listOf(EdgeSide.RIGHT)
                    EdgeSide.BOTH -> listOf(EdgeSide.LEFT, EdgeSide.RIGHT)
                }
            }
            sides.forEach { side ->
                val insetDp = if (side == EdgeSide.LEFT) insetLeftDp else insetRightDp
                // The strip runs the full height, and the corner button can sit under it;
                // so it stops above the button whenever the two share any width.
                val keepOut = cornerButtonBounds?.takeIf { !appListVisible }?.let { b ->
                    val d = densityNow.density
                    val reach = (insetDp + settings.edgeZoneWidthDp) * d
                    val overlaps = if (side == EdgeSide.LEFT) b.left < reach else b.right > view.width - reach
                    if (overlaps) ((view.height - b.top) / d).dp else null
                } ?: 0.dp
                EdgeTouchZone(
                    side = side,
                    widthDp = settings.edgeZoneWidthDp.dp,
                    insetDp = insetDp.dp,
                    bottomKeepOut = keepOut,
                    // The letters the list is drawing, which a tag filter cuts down.
                    letters = scrub.filteredLetters ?: listModel.letters,
                    band = band,
                    bandOnly = settings.edgeZoneBandOnly,
                    holdScroll = settings.holdScroll,
                    followPastEnds = settings.stripFollowsPastEnds,
                    releaseToLaunch = settings.releaseToLaunch,
                    hapticsEnabled = settings.hapticsEnabled,
                    state = scrub,
                    widgets = app.hostedWidgets,
                    listOpen = appListVisible,
                    onDismiss = { closeAppList() },
                    onOpen = {
                        directSearch = false
                        appListVisible = true
                        // Opened by touching the edge, so there is nothing to animate in.
                        scope.launch { openAnim.snapTo(openDistancePx) }
                    },
                    onDoubleTap = if (settings.doubleTapToLock) ({ lockOrExplain() }) else null,
                    // Aligned to the top when it is confined, because the offset that puts it
                    // against the band is measured from there. Centred, it would be placed by
                    // half the leftover height and then pushed down again by the whole of the
                    // band's top.
                    modifier = Modifier.align(
                        when {
                            settings.edgeZoneBandOnly && side == EdgeSide.LEFT -> Alignment.TopStart
                            settings.edgeZoneBandOnly -> Alignment.TopEnd
                            side == EdgeSide.LEFT -> Alignment.CenterStart
                            else -> Alignment.CenterEnd
                        }
                    ),
                )
            }
        }
    }
}

private fun iconPickerRoute(key: String) = "iconpicker/" + Uri.encode(key)

/** Display and behavior settings the home destination reads, grouped so they travel as one. */
@Immutable
data class HomeSettings(
    val iconSizeDp: Int,
    val labelSizeSp: Int,
    val itemSpacingDp: Int,
    val sidePaddingDp: Int,
    val nowPlayingHeightDp: Int,
    val nowPlayingEnabled: Boolean,
    val edgeSide: EdgeSide,
    /** Where the strip shows: the edge in use, or the far edge of it. */
    val stripMirror: Boolean,
    val scrubStyle: ScrubStyle,
    val scrubBubbleShape: ScrubBubbleShape,
    val scrubReachPercent: Int,
    val rippleParams: RippleParams,
    val azStripVisibility: AzStripVisibility,
    val shortcutSwipe: ShortcutSwipe,
    val showAlphabet: Boolean,
    val alignment: HomeAlignment,
    val appListAlignment: HomeAlignment,
    val iconSide: IconSide,
    val widgetSidePaddingDp: Int,
    val widgetOffsetXDp: Int,
    val edgeZoneWidthDp: Int,
    val swipeUpOpensAppList: Boolean,
    val swipeUpAction: String? = null,
    val swipeDownAction: String? = EntryKeys.NOTIFICATIONS,
    val appListSearch: Boolean,
    val appListSearchBottom: Boolean,
    val sectionTopPercent: Int,
    val closeFolderOnLaunch: Boolean,
    val oneFolderOpen: Boolean = false,
    val showListHeaders: Boolean,
    val showSettingsRow: Boolean,
    val showFavoriteIcons: Boolean,
    val favoritesEverSet: Boolean,
    val edgeZoneBandOnly: Boolean,
    val holdScroll: Boolean,
    val stripFollowsPastEnds: Boolean,
    val releaseToLaunch: Boolean,
    val holdScrollSpeed: Int,
    val dimOthersScrubbing: Boolean,
    val markWorkApps: Boolean,
    val textShadow: Boolean,
    val textShadowStrength: Int,
    val compactTapArea: Boolean,
    val privateSpaceSection: Boolean,
    val foldersInAppList: Boolean,
    val foldersAtTop: Boolean,
    val hideFolderApps: Boolean,
    val closeListFolders: Boolean = false,
    val recentSection: Boolean,
    val recentSectionCount: Int,
    val edgeZoneInsetDp: Int,
    val edgeZoneInsetAuto: Boolean,
    val stayAfterPrivateUnlock: Boolean,
    val webSearchFallback: Boolean,
    val swipeUpOpensSearch: Boolean,
    val favoritesSource: FavoritesSource,
    val appListSearchHidden: Boolean,
    val hideStatusBarAppList: Boolean,
    val sortByUsage: Boolean,
    /** Icon color keys while the list is sorted by color, null for A-Z. */
    val iconColors: Map<String, Int>? = null,
    val quickLaunchLeft: AppInfo?,
    val quickLaunchRight: AppInfo?,
    /** Place the favorites by measurement, until the user sets a padding of their own. */
    val centerFavorites: Boolean,
    val dimWallpaperAlpha: Float,
    val dimHomeAlpha: Float,
    val dimColor: Int,
    val hapticsEnabled: Boolean,
    val showFavoriteLabels: Boolean,
    val doubleTapToLock: Boolean,
    val contentColor: Color,
)

/** How long a private space unlock has to put the system's lock screen up before giving up. */
private const val PRIVATE_UNLOCK_PROMPT_MS = 1500L
