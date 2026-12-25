// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import android.content.IntentFilter
import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import dev.victorialauncher.ui.common.MOTION_MS
import dev.victorialauncher.ui.common.topBarInsets
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import dev.victorialauncher.widget.WidgetPage
import dev.victorialauncher.data.FolderWidget
import dev.victorialauncher.data.canAddWidget
import dev.victorialauncher.widget.addWidgetLabel
import dev.victorialauncher.widget.isVictoriaClock
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalTextStyle
import dev.victorialauncher.ui.theme.launcherTextShadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EdgeSide
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.subfolderIds
import dev.victorialauncher.data.folderIdFromToken
import dev.victorialauncher.data.folderAndDescendants
import dev.victorialauncher.data.QuickLaunchSlot
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.data.IconSide
import dev.victorialauncher.data.HomePaddings
import dev.victorialauncher.data.folderToken
import dev.victorialauncher.data.PaddingSlot
import dev.victorialauncher.media.NowPlayingWidget
import dev.victorialauncher.media.openNowPlayingApp
import dev.victorialauncher.service.HapticUtil
import androidx.compose.runtime.CompositionLocalProvider
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.ui.common.NotificationBadge
import dev.victorialauncher.ui.common.NotificationReplyDialog
import dev.victorialauncher.ui.common.badgeFill
import dev.victorialauncher.ui.common.notificationBadgeCount
import dev.victorialauncher.ui.common.swipeForShortcuts
import dev.victorialauncher.ui.common.FavoriteSwipeMenuItem
import dev.victorialauncher.ui.common.favoriteSwipeHandler
import dev.victorialauncher.ui.common.AppShortcutMenu
import dev.victorialauncher.ui.common.FolderSwipeMenu
import dev.victorialauncher.ui.common.TouchAnchoredMenu
import dev.victorialauncher.ui.common.LocalIconConfig
import dev.victorialauncher.ui.common.EditAppDialog
import dev.victorialauncher.ui.common.FolderIconImage
import dev.victorialauncher.ui.common.recordTouchPosition
import dev.victorialauncher.widget.WidgetSlot
import dev.victorialauncher.widget.WidgetSlotActions
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs
import kotlin.math.roundToInt
import dev.victorialauncher.R
import dev.victorialauncher.media.NotificationCountBus
import dev.victorialauncher.media.NotificationLine
import dev.victorialauncher.media.appLines
import dev.victorialauncher.media.profileLines
import dev.victorialauncher.media.MAX_NOTIFICATION_LINES
import dev.victorialauncher.media.isListenerEnabled
import dev.victorialauncher.media.openListenerSettings
import dev.victorialauncher.media.conversationKey
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics

private sealed interface HomeItem {
    data object Widget : HomeItem
    data class Favorite(val app: AppInfo) : HomeItem
    data class FolderItem(val folder: Folder) : HomeItem
    /** Now Playing as a row of its own, placed like the widget slot (#208). */
    data object NowPlaying : HomeItem
    /** A widget given a place of its own, outside the widget slot (#208). */
    data class LoneWidget(val id: Int) : HomeItem
}

/** How long the home stack has to hold still before where it sits is passed on. */
private const val BOUNDS_SETTLE_MS = 100L

/** Where along a widget's bottom edge its height handle sits: clear of the middle and the sides. */
private const val HEIGHT_HANDLE_BIAS = -0.6f

/** Where a row that is not a favorite sits, or null for a favorite. */
private val HomeItem.layoutToken: String?
    get() = when (this) {
        HomeItem.Widget -> HomeLayout.WIDGETS
        HomeItem.NowPlaying -> HomeLayout.NOW_PLAYING
        is HomeItem.LoneWidget -> HomeLayout.lone(id)
        is HomeItem.Favorite, is HomeItem.FolderItem -> null
    }

/** What a row is called in the measurement maps, the widget slot included. */
private val HomeItem.measureKey: String
    get() = when (this) {
        is HomeItem.Favorite -> app.key
        is HomeItem.FolderItem -> folderToken(folder.id)
        HomeItem.Widget -> "widget"
        HomeItem.NowPlaying -> HomeLayout.NOW_PLAYING
        is HomeItem.LoneWidget -> HomeLayout.lone(id)
    }

/** A favorites row is either an app or a folder; both reorder through the same list. */
@Immutable
sealed interface FavoriteEntry {
    val token: String

    data class App(val app: AppInfo) : FavoriteEntry {
        override val token: String get() = app.key
    }

    data class FolderRef(val folder: Folder) : FavoriteEntry {
        override val token: String get() = folderToken(folder.id)
    }
}

private fun buildHomeItems(
    favorites: List<FavoriteEntry>,
    layout: List<Pair<String, Int>>,
    showWidgetSlot: Boolean,
    showNowPlaying: Boolean,
    loneIds: Set<Int>,
    suggested: List<FavoriteEntry.App>,
): List<HomeItem> = HomeLayout.interleave(
    favorites.map { entry ->
        when (entry) {
            is FavoriteEntry.App -> HomeItem.Favorite(entry.app)
            is FavoriteEntry.FolderRef -> HomeItem.FolderItem(entry.folder)
        }
    },
    layout,
    suggested = suggested.map { HomeItem.Favorite(it.app) },
) { token ->
    when (token) {
        HomeLayout.WIDGETS -> HomeItem.Widget.takeIf { showWidgetSlot }
        HomeLayout.NOW_PLAYING -> HomeItem.NowPlaying.takeIf { showNowPlaying }
        else -> HomeLayout.loneId(token)?.takeIf { it in loneIds }?.let { HomeItem.LoneWidget(it) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    /** The side an always-present A-Z strip occupies, so content can keep out from under it. */
    stripInsetSide: EdgeSide?,
    /** The side or sides the invisible edge zone is live on, drawn or not. */
    edgeZoneSide: EdgeSide,
    /** How far in from the screen edge that zone reaches, its own gap included. */
    edgeZoneExtentDp: Int,
    /** Bumped when HOME is pressed on a home screen already showing. */
    homeIntentTick: Int,
    /** Back to the top when the screen goes off, so unlocking finds it there too (#239). */
    scrollTopOnLock: Boolean = true,
    /** Whether opening an app from inside a folder closes the folder behind it. */
    closeFolderOnLaunch: Boolean,
    /** Opening a folder here closes the others, and whatever is open inside them (#196). */
    oneFolderOpen: Boolean = false,
    /** Whether the favorites draw icons, which is asked separately from the app list. */
    showFavoriteIcons: Boolean,
    /** Whether the empty home screen should still explain itself. */
    showEmptyHint: Boolean,
    /** Whether a work profile's apps say so after their name. */
    markWorkApps: Boolean,
    /** Whether the launcher's own text carries a shadow for legibility. */
    textShadow: Boolean,
    /** Whether a favorite answers a tap only on its icon and name. */
    compactTapArea: Boolean,
    /** How strong that shadow is. */
    textShadowStrength: Int,
    /** False when the favorites are computed from usage, so there is no order to drag. */
    favoritesReorderable: Boolean,
    /** Whether a sideways swipe on a row offers its app's shortcuts. */
    shortcutSwipe: ShortcutSwipe,
    favorites: List<FavoriteEntry>,
    /** Rows offered above the favorites without being among them, so there is nothing to remove. */
    suggested: List<FavoriteEntry.App> = emptyList(),
    /** Favorites left out of [favorites] for now by focus hours. */
    heldKeys: Set<String> = emptySet(),
    nameOverrides: Map<String, String>,
    iconSizeDp: Int,
    labelSizeSp: Int,
    itemSpacingDp: Int,
    sidePaddingDp: Int,
    widgetSidePaddingDp: Int,
    widgetOffsetXDp: Int,
    onSetSidePadding: (Int) -> Unit,
    onSetWidgetSidePadding: (Int) -> Unit,
    onSetWidgetOffsetX: (Int) -> Unit,
    paddings: HomePaddings,
    widgetIds: List<Int>,
    widgetPosition: Int,
    widgetHeightDp: Int,
    widgetsStacked: Boolean,
    widgetHeightAuto: Boolean,
    hapticsEnabled: Boolean,
    nowPlayingEnabled: Boolean,
    nowPlayingHeightDp: Int,
    onResizeNowPlaying: (Int) -> Unit,
    widgetActions: WidgetSlotActions,
    onLaunch: (AppInfo) -> Unit,
    onRemoveFavorite: (AppInfo) -> Unit,
    /** Under Most used, keeps a favorite there however rarely it is opened (#214); null when not offered. */
    onKeepFavorite: ((AppInfo) -> Unit)? = null,
    keptFavorites: Set<String> = emptySet(),
    /** Moves an app from the folder it is in to another (#218). */
    onMoveFolderApp: (Folder, AppInfo) -> Unit = { _, _ -> },
    /** Sets when a favorite shows: only on a VPN, a Bluetooth device, or a Wi-Fi network (#233). */
    onShowOnlyWhen: ((FavoriteEntry) -> Unit)? = null,
    onOpenFolderApp: (AppInfo) -> Unit,
    onRemoveFromFolder: (Folder, AppInfo) -> Unit,
    onRenameFolder: (Folder, String) -> Unit,
    onChangeFolderIcon: (Folder) -> Unit,
    onResetFolderIcon: (Folder) -> Unit,
    onDeleteFolder: (Folder) -> Unit,
    onManageFolder: (Folder) -> Unit,
    /** Set when folders are also in the app list, where one taken off here still lives. */
    onRemoveFolderFromHome: ((Folder) -> Unit)? = null,
    /** Every folder by id, for the ones kept inside others (#188). */
    foldersById: Map<String, Folder> = emptyMap(),
    onMoveFolder: ((Folder) -> Unit)? = null,
    onMoveFolderToHome: ((Folder) -> Unit)? = null,
    onMoveToFolder: (AppInfo) -> Unit,
    appsByKey: Map<String, AppInfo>,
    onReorderHome: (newFavoriteKeys: List<String>, layout: String, newWidgetPosition: Int) -> Unit,
    /** Where the widget slot, Now Playing and lone widgets sit, as stored (#208). */
    homeLayoutRaw: String? = null,
    loneWidgetHeights: Map<Int, Int> = emptyMap(),
    onSetLoneWidgetHeight: (Int, Int) -> Unit = { _, _ -> },
    /** Side padding and shift of a widget on its own, by id (#235); absent ones use the shared values. */
    loneWidgetSides: Map<Int, Pair<Int, Int>> = emptyMap(),
    onSetLoneWidgetSides: (id: Int, paddingDp: Int, offsetXDp: Int) -> Unit = { _, _, _ -> },
    onSetWidgetLone: (Int, Boolean) -> Unit = { _, _ -> },
    /** Where the widgets and Now Playing are on screen, for the strip to keep clear of (#209). */
    onBlocksChanged: (List<Pair<Float, Float>>) -> Unit = {},
    onCommitPadding: (PaddingSlot, Int) -> Unit,
    onFavoritesBoundsChanged: (topPx: Float, bottomPx: Float) -> Unit,
    nowPlayingHasContent: Boolean,
    contentColor: Color,
    showFavoriteLabels: Boolean,
    alignment: HomeAlignment,
    iconSide: IconSide,
    editMode: Boolean,
    editActions: EditActions = EditActions(),
    onEditModeChange: (Boolean) -> Unit,
    onEditScrubBand: () -> Unit,
    centerFavorites: Boolean,
    swipeUpOpensAppList: Boolean,
    /** Total distance dragged up past the end, and this frame's share of it. */
    onSwipeUpDrag: (total: Float, delta: Float) -> Unit,
    onSwipeUpEnd: (velocity: Float, draggedBack: Float) -> Unit,
    /** What a push up past the end does when it is not the app list (#194); null for nothing. */
    onSwipeUpAction: (() -> Unit)? = null,
    quickLaunchEnabled: Boolean,
    onQuickLaunch: (QuickLaunchSlot) -> Unit,
    onPeekStatusBar: () -> Unit,
    onExpandShade: () -> Unit,
    onManageFavorites: () -> Unit,
    onSetName: (AppInfo, String?) -> Unit,
    /** Other names search finds an app by (#206). */
    searchNicknames: Map<String, String> = emptyMap(),
    onSetNickname: (AppInfo, String?) -> Unit = { _, _ -> },
    /** Null while tags are off, which leaves the field out of the edit dialog. */
    searchTags: Map<String, String>? = null,
    onSetTags: (AppInfo, String?) -> Unit = { _, _ -> },
    onChangeIcon: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUnpinShortcut: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit,
    /** The app a button in the bottom corner opens, or null when there is no button. */
    cornerButtonApp: AppInfo?,
    onOpenCornerApp: (AppInfo) -> Unit,
    /** True when the corner opens the app list's search rather than launching anything. */
    cornerButtonIsSearch: Boolean,
    onOpenCornerSearch: () -> Unit,
    /** True when the corner starts the voice assistant listening. */
    cornerButtonIsAssistant: Boolean = false,
    onOpenCornerAssistant: () -> Unit = {},
    /** A folder chosen for the corner button, shown with its preview icon. */
    cornerButtonFolder: Folder? = null,
    /** Where the corner button is in the window, or null when there is none to keep clear. */
    onCornerButtonBounds: (Rect?) -> Unit = {},
) {    // Appended at the point of showing rather than stored in the label, so a rename still
    // wins and turning this off needs no re-reading of every app.
    val workSuffix = stringResource(R.string.app_work_suffix)
    fun displayName(app: AppInfo): String {
        val base = nameOverrides[app.key] ?: app.label
        return if (markWorkApps && app.work) base + workSuffix else base
    }

    var menuForKey by remember { mutableStateOf<String?>(null) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var renameDialogFor by remember { mutableStateOf<AppInfo?>(null) }
    var folderMenuFor by remember { mutableStateOf<String?>(null) }
    var folderRenameFor by remember { mutableStateOf<Folder?>(null) }
    var nowPlayingMenu by remember { mutableStateOf(false) }
    var cornerFolderMenu by remember { mutableStateOf(false) }
    var nowPlayingMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var expandedFolders by remember { mutableStateOf(setOf<String>()) }
    // The folder just opened, so the stack can move up enough to show all of it (#114).
    // Stamped, so opening the same folder again asks again.
    var revealFolder by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val touchPosition = remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // A stepped value shows immediately and is written at the same time; holding it locally
    // as well means repeated taps compound instead of each one reading back the stale stored
    // value while DataStore catches up.
    var backgroundMenu by remember { mutableStateOf(false) }
    var backgroundMenuOffset by remember { mutableStateOf(DpOffset.Zero) }

    var liveSlot by remember { mutableStateOf<PaddingSlot?>(null) }
    var liveValue by remember { mutableIntStateOf(0) }

    // On a fresh install the favorites are placed by measurement rather than by a stored
    // number: centered, which is where a thumb and the A-Z strip both want them. Landing at
    // the top of an empty screen is what new users kept reporting as the strip being too
    // high. Setting any padding by hand retires this for good.
    var centeredFavTopDp by remember { mutableIntStateOf(0) }
    var rootY by remember { mutableFloatStateOf(0f) }

    fun padOf(slot: PaddingSlot): Int = when {
        liveSlot == slot -> liveValue
        centerFavorites && slot == PaddingSlot.FAVORITES_TOP && centeredFavTopDp > 0 -> centeredFavTopDp
        else -> paddings[slot]
    }

    // A widget height under the finger, not yet stored.
    var liveHeight by remember { mutableStateOf<Pair<EditSection, Int>?>(null) }
    LaunchedEffect(widgetHeightDp, loneWidgetHeights, editActions.revision, editMode) { liveHeight = null }

    fun heldHeight(section: EditSection): Int? = liveHeight?.takeIf { it.first == section }?.second
    fun blockHeight(): Int = heldHeight(EditSection.Widgets) ?: widgetHeightDp
    fun loneHeight(id: Int): Int =
        heldHeight(EditSection.LoneWidget(id)) ?: loneWidgetHeights[id] ?: blockHeight()

    fun setPadding(slot: PaddingSlot, value: Int) {
        // Nothing to write out first. Only setting the favorites' own top gap retires the
        // computed center now, so adjusting anything else leaves the center to recompute
        // around it — which is what "centered" should have meant all along. Writing the
        // computed top out on every other slider is what used to send them up the screen.
        liveSlot = slot
        liveValue = value
        onCommitPadding(slot, value)
    }


    // The background drag is disabled while a padding is being adjusted; leaving edit mode
    // has to release that or the home screen stops scrolling entirely.
    LaunchedEffect(editMode) { if (!editMode) liveSlot = null }
    // A value held from the last tap would otherwise hide what an undo put back.
    LaunchedEffect(editActions.revision) { liveSlot = null }
    var editBarHeightPx by remember { mutableIntStateOf(0) }
    // The section whose panel is open, and the row tapped to open it.
    var openSection by remember { mutableStateOf<EditSection?>(null) }
    var tappedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(editMode) { if (!editMode) openSection = null }

    /** The handle on one of a section's gaps, there while the section is selected. */
    @Composable
    fun gapTarget(slot: PaddingSlot, section: EditSection, above: Boolean): DragTarget? {
        if (!editMode || openSection != section) return null
        return DragTarget(
            label = if (above) R.string.edit_space_above_of else R.string.edit_space_below_of,
            section = sectionTitle(section),
            value = padOf(slot),
            range = PADDING_RANGE,
            onDrag = { liveSlot = slot; liveValue = it },
            onCommit = { setPadding(slot, it) },
            onRevert = { liveSlot = null },
        )
    }

    /** The handle on the bottom edge of a selected widget slot, where its height does something. */
    @Composable
    fun HeightHandle(section: EditSection, ids: List<Int>, stacked: Boolean, modifier: Modifier) {
        if (!editMode || openSection != section) return
        val context = LocalContext.current
        val clocks = remember(ids) { ids.count { isVictoriaClock(context, it) } }
        val followers = heightFollowers(ids.size, clocks, widgetHeightAuto, stacked)
        if (followers == 0) return
        val lone = section as? EditSection.LoneWidget
        EditDragHandle(
            target = DragTarget(
                label = R.string.edit_height_of,
                section = sectionTitle(section),
                value = if (lone != null) loneHeight(lone.id) else blockHeight(),
                range = WIDGET_HEIGHT_RANGE,
                followers = followers,
                onDrag = { liveHeight = section to it },
                onCommit = {
                    liveHeight = section to it
                    if (lone != null) onSetLoneWidgetHeight(lone.id, it) else widgetActions.onResize(it)
                },
                onRevert = { liveHeight = null },
            ),
            hapticsEnabled = hapticsEnabled,
            // Inside the widget, clear of the gap handle below.
            bubbleOffset = DpOffset(0.dp, -EDIT_CONTROL_SIZE),
            // Centered on the edge, and to one side of the gap handle just under it.
            modifier = modifier.offset(y = EDIT_CONTROL_SIZE / 2),
        )
    }

    // Show the widget slot when a widget exists, and also in edit mode when there isn't one —
    // that placeholder is the only way back to the picker once a widget has been removed.
    val layout = remember(homeLayoutRaw, widgetPosition, widgetIds.isNotEmpty()) {
        HomeLayout.parse(homeLayoutRaw, widgetPosition, widgetIds.isNotEmpty())
    }
    // A widget given its own place is drawn there and nowhere else; the slot keeps the rest.
    val loneIds = remember(layout, widgetIds) { HomeLayout.loneIds(layout).filter { it in widgetIds }.toSet() }
    val slotIds = remember(widgetIds, loneIds) { widgetIds.filterNot { it in loneIds } }
    val hasWidget = slotIds.isNotEmpty()
    val showWidgetSlot = hasWidget || editMode
    // Kept in edit layout whether or not anything is playing: it has a height and paddings to
    // set, and silence is no reason to be unable to set them. It is most often adjusted when it
    // is in the way, which is exactly when the music has stopped.
    val showNowPlaying = nowPlayingHasContent || (editMode && nowPlayingEnabled)

    // Reordering runs against a local copy and is committed once on release; going through
    // storage on every swap would lag behind the finger.
    var dragOrder by remember { mutableStateOf<List<HomeItem>?>(null) }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // A drag only ever ends through its own release, and a gesture can be taken away before
    // that — when the row holding it is disposed, nothing is told, and the moved order, the
    // held row and its offset are all left behind. None of it belongs to edit mode, so it
    // stayed on the home screen as a row drawn across its neighbor, and only another
    // finished drag would clear it. Leaving edit mode drops anything a drag left standing,
    // back to the order that was actually saved.
    LaunchedEffect(editMode) {
        if (!editMode) {
            dragOrder = null
            draggingIndex = null
            dragOffset = 0f
        }
    }
    // Plain maps, deliberately. Every row writes its size and position here on every layout
    // pass; as snapshot state, read back during composition, each of those writes asked for a
    // recomposition that laid the rows out again and wrote again — which never settles, and
    // showed up as the favorites shivering in place.
    // Keyed by which row, not by where it sits. Positions are what a reorder changes, so a
    // height stored against one was read back for whichever row had since moved into it — and
    // the drag arithmetic below is all neighbor heights. Among rows of one kind every height
    // is the same and the mix-up is invisible; a folder and an app are different heights, which
    // is why reordering the two together threw them about and reordering either alone did not.
    val itemHeights = remember { HashMap<String, Int>() }
    val itemTops = remember { HashMap<String, Float>() }

    val homeItems = remember(favorites, suggested, layout, showWidgetSlot, showNowPlaying, loneIds) {
        buildHomeItems(favorites, layout, showWidgetSlot, showNowPlaying, loneIds, suggested)
    }
    val suggestedKeys = remember(suggested) { suggested.mapTo(HashSet()) { it.app.key } }
    // Suggestions and rows focus hours hold back come and go by themselves. Not in edit layout,
    // where a row on its way out could be dragged and saved as a favorite.
    val passing = rememberPassingRows(
        current = homeItems,
        key = { it.measureKey },
        passing = suggestedKeys + heldKeys,
        animate = !editMode,
    )
    val displayItems = dragOrder ?: passing.rows
    // Read by the drag handles rather than captured by them. A handle's pointerInput is keyed
    // on its index and the list's size, so a reorder — same size, new order — never restarts
    // it, and the block went on holding the list as it was when the handle was last built.
    // Starting a second drag from that stale order moved a row other than the one under the
    // finger and threw the rest around, which is exactly what #79 describes.
    val currentItems = rememberUpdatedState(displayItems)

    // Folders sit alongside apps in the favorites block, so both bound its padding.
    val firstRowIndex = displayItems.indexOfFirst { it.layoutToken == null }
    val lastRowIndex = displayItems.indexOfLast { it.layoutToken == null }

    fun tokensOf(items: List<HomeItem>) = items.mapNotNull {
        when (it) {
            is HomeItem.Favorite -> it.app.key
            is HomeItem.FolderItem -> folderToken(it.folder.id)
            else -> null
        }
    }

    // A handle's gesture keeps the commit it was built with, so what that reads has to be live:
    // an old layout put a widget placed back with the others out on its own again.
    val latestLayout by rememberUpdatedState(layout)
    val latestWidgetPosition by rememberUpdatedState(widgetPosition)
    val latestOnReorderHome by rememberUpdatedState(onReorderHome)

    fun commitDragOrder() {
        val order = dragOrder
        if (order != null) {
            val newLayout = HomeLayout.fromOrder(order, { it.layoutToken }, latestLayout)
            val widgetPos = newLayout.firstOrNull { it.first == HomeLayout.WIDGETS }?.second ?: latestWidgetPosition
            latestOnReorderHome(tokensOf(order), HomeLayout.encode(newLayout), widgetPos)
        }
        dragOrder = null
        draggingIndex = null
        dragOffset = 0f
    }

    /** One place up or down, for a screen reader, which cannot drag. */
    fun moveRow(key: String, by: Int): Boolean {
        val items = currentItems.value
        val from = items.indexOfFirst { it.measureKey == key }
        if (from < 0 || from + by !in items.indices) return false
        dragOrder = items.toMutableList().apply { add(from + by, removeAt(from)) }
        commitDragOrder()
        return true
    }

    /** Swap with the neighbor once the held row has traveled past its midpoint. */
    fun onDragBy(amount: Float) {
        val order = dragOrder ?: return
        val from = draggingIndex ?: return
        dragOffset += amount

        val below = order.getOrNull(from + 1)?.let { itemHeights[it.measureKey] }
        if (below != null && from + 1 <= order.lastIndex && dragOffset > below / 2f) {
            dragOrder = order.toMutableList().apply { add(from + 1, removeAt(from)) }
            draggingIndex = from + 1
            dragOffset -= below
            return
        }
        val above = order.getOrNull(from - 1)?.let { itemHeights[it.measureKey] }
        if (above != null && from - 1 >= 0 && dragOffset < -above / 2f) {
            dragOrder = order.toMutableList().apply { add(from - 1, removeAt(from)) }
            draggingIndex = from - 1
            dragOffset += above
        }
    }

    // Both maps are keyed by position in the list, so an entry for a position that no longer
    // exists is a lie about a row that is gone. Removing a widget is exactly that: every row
    // below it shifts up a place and the list ends one place shorter.
    LaunchedEffect(displayItems) {
        val present = displayItems.map { it.measureKey }.toSet()
        itemHeights.keys.retainAll { it in present }
        itemTops.keys.retainAll { it in present }
    }

    // Measured span of the favorites, handed up so the A-Z strip can match it.
    //
    // The only piece of the measurements that reaches composition, and only when it has really
    // moved — so a layout pass that lands everything where it already was ends there instead
    // of asking for another one.
    var favBounds by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    /** Recomputed after each row reports, against the list as it is now rather than as it was. */
    var widgetBlocks by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    fun refreshFavBounds() {
        val blocks = displayItems.filter { it.layoutToken != null }.mapNotNull { item ->
            val top = itemTops[item.measureKey] ?: return@mapNotNull null
            val height = itemHeights[item.measureKey] ?: return@mapNotNull null
            top to top + height
        }
        if (blocks != widgetBlocks) widgetBlocks = blocks
        // A row folding away still reports its full height, so the span leaves it out.
        val rows = displayItems.filter { it.layoutToken == null && it.measureKey !in passing.leaving }
        val first = rows.firstOrNull() ?: return
        val last = rows.lastOrNull() ?: return
        val top = itemTops[first.measureKey] ?: return
        val bottom = (itemTops[last.measureKey] ?: return) +
            (itemHeights[last.measureKey] ?: return)
        if (bottom <= top) return
        val current = favBounds
        if (current == null || abs(current.first - top) > 0.5f || abs(current.second - bottom) > 0.5f) {
            favBounds = top to bottom
        }
    }

    // Handed up once the stack has come to rest, unless a strip drawn here is following it:
    // every row reports on every frame of a drag or bounce, and passing each one on recomposed
    // both screens for the length of it. Read in effects only, for the same reason.
    val settleMillis = if (stripInsetSide == null) BOUNDS_SETTLE_MS else 0L
    val latestOnFavoritesBounds by rememberUpdatedState(onFavoritesBoundsChanged)
    val latestOnBlocks by rememberUpdatedState(onBlocksChanged)
    LaunchedEffect(settleMillis) {
        snapshotFlow { favBounds }.filterNotNull()
            .collectSettled(settleMillis) { (top, bottom) -> latestOnFavoritesBounds(top, bottom) }
    }
    LaunchedEffect(settleMillis) {
        snapshotFlow { widgetBlocks }.collectSettled(settleMillis) { latestOnBlocks(it) }
    }

    val peekPullPx = with(density) { 30.dp.toPx() }
    val deepPullPx = with(density) { 200.dp.toPx() }
    val swipeUpActionPx = with(density) { 120.dp.toPx() }
    val quickLaunchPx = with(density) { 80.dp.toPx() }
    var rawPullDown by remember { mutableFloatStateOf(0f) }
    var rawPullUp by remember { mutableFloatStateOf(0f) }
    // How much of that the finger has since taken back, for a swipe that changes its mind.
    var pulledBack by remember { mutableFloatStateOf(0f) }
    var pullActionFired by remember { mutableStateOf(false) }
    var peekFired by remember { mutableStateOf(false) }


    val baseIconConfig = LocalIconConfig.current
    val favoriteIconConfig = remember(baseIconConfig, showFavoriteIcons) {
        baseIconConfig.copy(showIcons = showFavoriteIcons)
    }

    // An always-on A-Z strip is drawn over this screen rather than beside it, so the side or
    // sides it can occupy have to be held clear — otherwise it sits on top of the favorites,
    // which is what it did while this was passed in and never read.
    //
    // And the invisible edge zone has to be cleared too, drawn or not: it is live on its side
    // the whole time the home screen is up, so a favorite under it gives its taps to the zone
    // and opens the app list instead of the app. Clearing only a visible strip left every
    // favorite on the swipe side under it, for anyone who had moved the swipe to their
    // favorites' side of the screen.
    //
    // Only on the side the favorites lean towards, though. That is the only place the zone can
    // be sitting over an icon; on the far side it covers the empty end of the row, and holding
    // that clear would cost every default setup — swipe on the right, favorites on the left —
    // shorter names and moved handles for a problem it does not have. Centered favorites are
    // held clear on both sides, or clearing one would pull them off center.
    val stripInset = remember(stripInsetSide, edgeZoneSide, edgeZoneExtentDp, alignment) {
        fun covers(side: EdgeSide?, which: EdgeSide) = side == which || side == EdgeSide.BOTH
        val zone = edgeZoneExtentDp.dp
        val leansLeft = alignment != HomeAlignment.RIGHT
        val leansRight = alignment != HomeAlignment.LEFT
        val zoneLeft = if (covers(edgeZoneSide, EdgeSide.LEFT)) zone else 0.dp
        val zoneRight = if (covers(edgeZoneSide, EdgeSide.RIGHT)) zone else 0.dp
        val centered = alignment == HomeAlignment.CENTER
        val zoneStart = when {
            centered -> maxOf(zoneLeft, zoneRight)
            leansLeft -> zoneLeft
            else -> 0.dp
        }
        val zoneEnd = when {
            centered -> maxOf(zoneLeft, zoneRight)
            leansRight -> zoneRight
            else -> 0.dp
        }
        val start = maxOf(if (covers(stripInsetSide, EdgeSide.LEFT)) STRIP_INSET else 0.dp, zoneStart)
        val end = maxOf(if (covers(stripInsetSide, EdgeSide.RIGHT)) STRIP_INSET else 0.dp, zoneEnd)
        if (start == 0.dp && end == 0.dp) Modifier else Modifier.padding(start = start, end = end)
    }
    // Controls in a folder — Now Playing's buttons, a widget's height stepper — reach the far
    // end, which is the end the inset above leaves under the zone, and there the zone takes
    // their taps. So they make up whatever the folder's own inset did not clear.
    val folderControlsInset = remember(edgeZoneSide, edgeZoneExtentDp, alignment) {
        fun covers(which: EdgeSide) = edgeZoneSide == which || edgeZoneSide == EdgeSide.BOTH
        val zone = edgeZoneExtentDp.dp
        val start = if (covers(EdgeSide.LEFT) && alignment == HomeAlignment.RIGHT) zone else 0.dp
        val end = if (covers(EdgeSide.RIGHT) && alignment == HomeAlignment.LEFT) zone else 0.dp
        if (start == 0.dp && end == 0.dp) Modifier else Modifier.padding(start = start, end = end)
    }

    // Free vertical drag with spring bounce at both ends, outside edit mode.
    val offsetY = remember { Animatable(0f) }
    var viewportHeight by remember { mutableIntStateOf(0) }
    var contentHeight by remember { mutableIntStateOf(0) }
    val minOffset = remember(viewportHeight, contentHeight) {
        minOf(0f, (viewportHeight - contentHeight).toFloat())
    }
    // Back to the top on HOME, for the same reason the app list closes on it: the home screen
    // you get back is the one you arranged, not the one you last dragged out of the way.
    LaunchedEffect(homeIntentTick) {
        if (homeIntentTick > 0 && offsetY.value != 0f) {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    // Done as the screen goes dark rather than at unlock, so the jump is never seen.
    val lockContext = LocalContext.current
    DisposableEffect(scrollTopOnLock, lockContext) {
        if (!scrollTopOnLock) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                scope.launch { offsetY.snapTo(0f) }
            }
        }
        ContextCompat.registerReceiver(
            lockContext, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { runCatching { lockContext.unregisterReceiver(receiver) } }
    }

    // Turning the phone changes how much there is to scroll through. A stack dragged up in
    // landscape kept that offset when the screen went tall again, which left it sitting above
    // the top of the display with nothing on screen to drag it back down by.
    val bottomInsetPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    LaunchedEffect(revealFolder) {
        val key = folderToken(revealFolder?.first ?: return@LaunchedEffect)
        // The folder opens with an animation, so its height is followed frame by frame until
        // it stops growing. Positions are plain maps, written as layout happens.
        //
        // The stack moves with it, frame by frame, rather than once it has finished. Waiting
        // for the folder to settle meant the list slid up a moment after it looked done —
        // just as a finger was coming down on one of its apps, which then got the wrong one
        // (#142).
        var last = -1
        var still = 0
        var frames = 0
        while (still < 3 && frames++ < 90) {
            withFrameNanos { }
            val height = itemHeights[key] ?: return@LaunchedEffect
            if (height == last) still++ else still = 0
            last = height
            val top = (itemTops[key] ?: return@LaunchedEffect) - rootY
            val overflow = top + height - (viewportHeight - bottomInsetPx)
            // Up by what is hidden, but never so far that the folder's own name leaves the top.
            if (overflow > 0f) {
                val floor = minOf(0f, (viewportHeight - contentHeight).toFloat())
                val target = (offsetY.value - minOf(overflow, top)).coerceIn(floor, 0f)
                if (target != offsetY.value) offsetY.snapTo(target)
            }
        }
    }

    LaunchedEffect(minOffset) {
        val settled = offsetY.value.coerceIn(minOffset, 0f)
        if (settled != offsetY.value) offsetY.snapTo(settled)
    }
    val editScrollState = rememberScrollState()

    LaunchedEffect(centerFavorites, viewportHeight, rootY, paddings) {
        if (!centerFavorites || viewportHeight <= 0) return@LaunchedEffect
        snapshotFlow { favBounds }.filterNotNull().collect { (top, bottom) ->
            if (bottom <= top) return@collect
            val blockHeight = bottom - top
            val appliedTopPx = with(density) { padOf(PaddingSlot.FAVORITES_TOP).dp.toPx() }
            // Everything stacked above the favorites' own gap — a widget, Now Playing, their
            // paddings — measured rather than assumed, so this works whatever is up there.
            val above = (top - rootY - offsetY.value) - appliedTopPx
            val desiredPx = ((viewportHeight - blockHeight) / 2f - above).coerceAtLeast(0f)
            val desiredDp = with(density) { desiredPx.toDp().value.roundToInt() }
            // Subtracting the applied gap makes this idempotent, so it settles in one pass; the
            // guard only stops a rounding wobble from looping.
            if (abs(desiredDp - centeredFavTopDp) > 1) centeredFavTopDp = desiredDp
        }
    }

    // The rows take their style from the ambient one rather than naming it, so the shadow can
    // be put behind all of them at once instead of at every call that draws a name.
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(
            shadow = launcherTextShadow(textShadow, contentColor, textShadowStrength),
        ),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportHeight = it.height }
            .onGloballyPositioned { rootY = it.positionInWindow().y }
            .draggable(
                orientation = Orientation.Vertical,
                enabled = !editMode && liveSlot == null,
                onDragStarted = {
                    rawPullDown = 0f
                    rawPullUp = 0f
                    pulledBack = 0f
                    pullActionFired = false
                    peekFired = false
                },
                state = rememberDraggableState { delta ->
                    // Undamped downward travel once already at the top drives the status-bar
                    // gestures; the damped offset would need more than a screen of dragging.
                    if (delta > 0f && offsetY.value >= -2f) {
                        rawPullDown += delta
                        if (!pullActionFired && rawPullDown > deepPullPx) {
                            pullActionFired = true
                            onExpandShade()
                        } else if (!peekFired && rawPullDown > peekPullPx) {
                            peekFired = true
                            onPeekStatusBar()
                        }
                    }
                    if (delta > 0f) pulledBack = (pulledBack + delta).coerceAtMost(rawPullUp)
                    // The mirror of the pull-down, measured from the bottom of the stack.
                    // Reported as it happens rather than fired once at a threshold, so the
                    // list can come in under the finger instead of appearing fully formed.
                    if (swipeUpOpensAppList && delta < 0f && offsetY.value <= minOffset + 2f) {
                        rawPullUp -= delta
                        onSwipeUpDrag(rawPullUp, -delta)
                    } else if (onSwipeUpAction != null && delta < 0f && offsetY.value <= minOffset + 2f) {
                        rawPullUp -= delta
                    }
                    scope.launch {
                        val next = offsetY.value + delta
                        val outOfBounds = next > 0f || next < minOffset
                        val applied = if (outOfBounds) offsetY.value + delta * 0.4f else next
                        offsetY.snapTo(applied)
                    }
                },
                onDragStopped = { velocity ->
                    if (!pullActionFired && rawPullDown > peekPullPx && velocity > 2200f) {
                        onExpandShade()
                    }
                    if (swipeUpOpensAppList && rawPullUp > 0f) onSwipeUpEnd(velocity, pulledBack)
                    // Fired on release, once: an app or the recents screen has nothing to show
                    // part of the way in, the way the list does.
                    val netPullUp = rawPullUp - pulledBack
                    if (!swipeUpOpensAppList && onSwipeUpAction != null &&
                        (netPullUp > swipeUpActionPx || (netPullUp > peekPullPx && velocity < -1200f))
                    ) {
                        onSwipeUpAction()
                    }
                    rawPullDown = 0f
                    rawPullUp = 0f
                    pullActionFired = false
                    peekFired = false

                    val decay = exponentialDecay<Float>(frictionMultiplier = 1.6f)
                    val target = decay.calculateTargetValue(offsetY.value, velocity)
                        .coerceIn(minOffset, 0f)
                    offsetY.animateTo(
                        targetValue = target,
                        initialVelocity = velocity,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                },
            )
            .then(
                // Only worth a pointer handler when something is actually bound to it.
                if (quickLaunchEnabled) {
                    Modifier.pointerInput(editMode, contentHeight) {
                        var eligible = false
                        var travelled = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { start ->
                                // The empty space under the whole stack, and the bottom of the
                                // screen even when favorites reach it, for a list too long to
                                // leave any space (#131). A row that swipes for its shortcuts
                                // still claims the gesture first.
                                eligible = !editMode && (
                                    start.y > offsetY.value + contentHeight ||
                                        start.y > size.height * (1f - QUICK_LAUNCH_BOTTOM_FRACTION)
                                    )
                                travelled = 0f
                            },
                            onDragEnd = {
                                if (eligible && abs(travelled) > quickLaunchPx) {
                                    onQuickLaunch(
                                        if (travelled < 0f) QuickLaunchSlot.LEFT else QuickLaunchSlot.RIGHT
                                    )
                                }
                                eligible = false
                            },
                            onDragCancel = { eligible = false },
                        ) { change, dx ->
                            if (eligible) {
                                change.consume()
                                travelled += dx
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            // Rows, the widget and the edge zones all claim their own presses, so the only
            // thing that reaches this is bare wallpaper — which until now was the one part of
            // the home screen that answered nothing at all.
            .pointerInput(editMode) {
                if (editMode) return@pointerInput
                detectTapGestures(
                    onLongPress = { offset ->
                        backgroundMenuOffset = with(density) { DpOffset(offset.x.toDp(), offset.y.toDp()) }
                        backgroundMenu = true
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                // Sideways the camera cutout is down one edge rather than along the top, and
                // it sat over the favorites. Only the horizontal sides are taken, so a phone
                // held upright — where the cutout is above everything anyway — is unchanged.
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                // A row of one short name stretched over a tablet is mostly empty space, and
                // the A-Z strip ends up a hand's width from the names it is scrubbing. The cap
                // only bites on a screen wider than a phone held upright, so nothing moves on
                // one that is not.
                .widthIn(max = MAX_CONTENT_WIDTH)
                .align(alignment.wideScreenAlignment())
                .fillMaxWidth()
                // The overlay draws under the status bar and the edit bar covers the bottom, so
                // the scrolling stack is held clear of both.
                .then(
                    if (editMode) {
                        Modifier
                            .windowInsetsPadding(topBarInsets.only(WindowInsetsSides.Top))
                            // As bottom padding, but read at layout: the bar's height moves
                            // for several frames while a panel opens.
                            .layout { measurable, constraints ->
                                val bar = editBarHeightPx
                                val stack = measurable.measure(constraints.offset(vertical = -bar))
                                layout(stack.width, constraints.constrainHeight(stack.height + bar)) {
                                    stack.place(0, 0)
                                }
                            }
                    } else {
                        Modifier
                    }
                )
                .then(
                    // Edit mode roughly doubles the stack's height and its handles are
                    // themselves drag targets, so it needs ordinary scrolling.
                    if (editMode) {
                        Modifier.verticalScroll(editScrollState)
                    } else {
                        // Unbounded: the stack is dragged rather than scrolled here, so it
                        // has to be allowed to measure taller than the screen. Without this
                        // anything past the bottom edge is squashed into the leftover space.
                        Modifier
                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                            .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    }
                )
                .onSizeChanged { contentHeight = it.height },
        ) {
            if (displayItems.isEmpty() && showEmptyHint) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.home_no_favorites_title), color = contentColor, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.home_no_favorites_body),
                        color = contentColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    if (favoritesReorderable) {
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onManageFavorites) { Text(stringResource(R.string.home_choose_favorites)) }
                    }
                }
            }

            // The favorites answer to their own icon setting, so a list of bare names here can
            // sit above an app list that still has icons. Remembered because LocalIconConfig is
            // a static local: a fresh instance each composition would invalidate every row
            // under it on every frame.
            CompositionLocalProvider(LocalIconConfig provides favoriteIconConfig) {
            displayItems.forEachIndexed { index, item ->
                // Identified by which row it is, not by where it sits. Without this, rows in a
                // loop are matched up by position from one composition to the next: reordering
                // feeds different data into the same node rather than moving the node. Two apps
                // swapping is invisible that way, since their rows are interchangeable — a
                // folder and an app swapping reuses each other's node, and the row keeps the
                // size its previous occupant had, which draws the icon clear of the slot its
                // own handle is still sitting in.
                key(item.measureKey) {
                // Reordering hangs off a visible grab handle now. It used to be a long press
                // anywhere on the row, which nothing on screen advertised and which fought
                // every other thing a long press could mean.
                // No handle on a computed list's own rows: their order is the count of openings, and
                // one dragged somewhere would be back where it was the next time anything launched.
                // The widgets and Now Playing are placed by hand whatever the favorites are.
                val itemKey = item.measureKey
                val itemName = when (item) {
                    is HomeItem.Favorite -> displayName(item.app)
                    is HomeItem.FolderItem -> item.folder.name
                    HomeItem.Widget -> sectionTitle(EditSection.Widgets)
                    HomeItem.NowPlaying -> sectionTitle(EditSection.NowPlaying)
                    is HomeItem.LoneWidget -> sectionTitle(EditSection.LoneWidget(item.id))
                }
                val moveLabel = stringResource(R.string.edit_move_item, itemName)
                val moveUp = stringResource(R.string.widget_move_up)
                val moveDown = stringResource(R.string.widget_move_down)
                val dragHandle = if (editMode && (favoritesReorderable || item.layoutToken != null)) {
                    // Keyed by which row this is, never by where it sits. Now that the rows
                    // are identified, a row that moves takes its node with it — so a key of
                    // the position restarts this the moment the held row swaps with its
                    // neighbor, which tears down the gesture half way through: the order is
                    // left shown but never committed, and the row keeps the offset it had
                    // when the finger was taken away from it.
                    Modifier.semantics {
                        contentDescription = moveLabel
                        customActions = listOf(
                            CustomAccessibilityAction(moveUp) { moveRow(itemKey, -1) },
                            CustomAccessibilityAction(moveDown) { moveRow(itemKey, 1) },
                        )
                    }.pointerInput(itemKey) {
                        try {
                        detectDragGestures(
                            onDragStart = {
                                // Where this row is now, rather than where it was when the
                                // handle was built, for the same reason.
                                val items = currentItems.value
                                val at = items.indexOfFirst { it.measureKey == itemKey }
                                if (at >= 0) {
                                    // The handle is small and the row does not move until the
                                    // finger does, so a tick is the only confirmation that the
                                    // grab took.
                                    HapticUtil.tick(view, hapticsEnabled)
                                    dragOrder = items
                                    draggingIndex = at
                                    dragOffset = 0f
                                }
                            },
                            onDragEnd = { commitDragOrder() },
                            onDragCancel = { commitDragOrder() },
                        ) { change, amount ->
                            change.consume()
                            onDragBy(amount.y)
                        }
                        } finally {
                            // detectDragGestures never returns, so this runs only when the
                            // gesture is taken away — and when that happens it says nothing:
                            // unlike its long-press sibling it does not catch cancellation,
                            // so neither end callback fires. Left alone, the held row's order
                            // and offset outlive the drag that set them. Put back to what was
                            // saved rather than kept, since nobody let go of it there.
                            val held = draggingIndex?.let { dragOrder?.getOrNull(it) }
                            if (held != null && held.measureKey == itemKey) {
                                dragOrder = null
                                draggingIndex = null
                                dragOffset = 0f
                            }
                        }
                    }
                } else {
                    null
                }

                // Spacing handles live outside the draggable wrapper: inside it they would
                // travel with a dragged row and skew the height the swap threshold uses.
                if (item is HomeItem.Widget) {
                    if (hasWidget) {
                        EditGap(
                            heightDp = padOf(PaddingSlot.WIDGET_TOP),
                            target = gapTarget(PaddingSlot.WIDGET_TOP, EditSection.Widgets, above = true),
                            hapticsEnabled = hapticsEnabled,
                            atTop = index == 0,
                            animate = editMode,
                        )
                    }
                } else if (index == firstRowIndex) {
                    EditGap(
                        heightDp = padOf(PaddingSlot.FAVORITES_TOP),
                        target = gapTarget(PaddingSlot.FAVORITES_TOP, EditSection.Favorites, above = true),
                        hapticsEnabled = hapticsEnabled,
                        atTop = index == 0,
                        animate = editMode,
                    )
                }

                // What tapping this row opens in edit layout; an empty widget slot keeps its own tap.
                val section = when (item) {
                    HomeItem.Widget -> EditSection.Widgets.takeIf { hasWidget }
                    HomeItem.NowPlaying -> EditSection.NowPlaying
                    is HomeItem.LoneWidget -> EditSection.LoneWidget(item.id)
                    is HomeItem.Favorite, is HomeItem.FolderItem -> EditSection.Favorites
                }
                val sectionModifier = if (editMode && section != null) {
                    Modifier.editSection(
                        selected = openSection == section,
                        hinted = item.layoutToken != null,
                        contentColor = contentColor,
                        label = sectionTitle(section),
                    ) {
                        openSection = section
                        tappedKey = itemKey
                    }
                } else {
                    Modifier
                }
                // The panel takes the bottom of the screen, so what was tapped moves up clear of it.
                val inView = remember { BringIntoViewRequester() }
                val tapped = openSection != null && tappedKey == itemKey
                LaunchedEffect(openSection, tapped) {
                    if (!tapped) return@LaunchedEffect
                    snapshotFlow { editBarHeightPx }.collectLatest {
                        // Once the new height has been laid out.
                        withFrameNanos { }
                        inView.bringIntoView()
                    }
                }

                val presence = with(passing) { Modifier.presence(itemKey) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(presence)
                        // Not the widget: it has a side padding of its own that someone has
                        // already set to taste, and moving it would be answering a complaint
                        // about the favorites by shifting something else.
                        .then(if (item.layoutToken != null) Modifier else stripInset)
                        .bringIntoViewRequester(inView)
                        .then(if (item.layoutToken != null) Modifier else sectionModifier)
                        .onGloballyPositioned { coords ->
                            val measured = item.measureKey
                            itemHeights[measured] = coords.size.height
                            itemTops[measured] = coords.positionInWindow().y
                            // Edit layout scrolls, so every row moves every frame; working the
                            // spans out then redrew the whole screen per frame (#236). Nothing
                            // reads them until edit layout closes, and that moves the rows anyway.
                            if (!editMode) refreshFavBounds()
                        }
                        // Selected, its handles reach past it and have to win over what follows.
                        .zIndex(
                            when {
                                draggingIndex == index -> 1f
                                editMode && openSection != null && openSection == section -> 0.5f
                                else -> 0f
                            },
                        )
                        .graphicsLayer {
                            if (draggingIndex == index) {
                                translationY = dragOffset
                                scaleX = 1.03f
                                scaleY = 1.03f
                                alpha = 0.9f
                            }
                        }
                ) {
                    when (item) {
                        HomeItem.Widget -> Box(sectionModifier) {
                            // A widget lays out its own contents and most clocks center
                            // theirs, which nothing out here can reach inside. Narrowing the
                            // slot and putting it against a side moves what it draws with it.
                            WidgetSlot(
                                widgetIds = slotIds,
                                // Empty, it is only there in edit layout to add one with.
                                heightDp = if (hasWidget) blockHeight() else EMPTY_SLOT_HEIGHT_DP,
                                stacked = widgetsStacked,
                                autoHeight = widgetHeightAuto,
                                onEditLayout = { onEditModeChange(true) },
                                actions = widgetActions,
                                homeIntentTick = homeIntentTick,
                                modifier = Modifier
                                    .offset(x = widgetOffsetXDp.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = widgetSidePaddingDp.dp),
                                // Only out of a slot that would still have one left.
                                onPlaceAlone = if (slotIds.size > 1) ({ id -> onSetWidgetLone(id, true) }) else null,
                                reorderable = true,
                                canAdd = canAddWidget(widgetIds.size, LocalIconConfig.current.limitWidgets),
                            )
                            if (hasWidget) {
                                HeightHandle(
                                    EditSection.Widgets, slotIds, widgetsStacked,
                                    Modifier.align(BiasAlignment(HEIGHT_HANDLE_BIAS, 1f)),
                                )
                            }
                            // The widget is a row in the order like any other, so it needs a
                            // handle of its own to be moved among them.
                            if (dragHandle != null) {
                                DragHandle(
                                    contentColor = contentColor,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = EDIT_CONTROL_END_INSET)
                                        .then(dragHandle),
                                )
                            }
                        }

                        HomeItem.NowPlaying -> Column {
                            NowPlayingBlock(
                                showPlaceholder = editMode,
                                heightDp = nowPlayingHeightDp,
                                contentColor = contentColor,
                                alignment = alignment,
                                iconSide = iconSide,
                                sidePaddingDp = sidePaddingDp,
                                gapAbove = {
                                    EditGap(
                                        heightDp = padOf(PaddingSlot.NOW_PLAYING_TOP),
                                        target = gapTarget(PaddingSlot.NOW_PLAYING_TOP, EditSection.NowPlaying, above = true),
                                        hapticsEnabled = hapticsEnabled,
                                        atTop = index == 0,
                                        animate = editMode,
                                    )
                                },
                                gapBelow = {
                                    EditGap(
                                        heightDp = padOf(PaddingSlot.NOW_PLAYING_BOTTOM),
                                        target = gapTarget(PaddingSlot.NOW_PLAYING_BOTTOM, EditSection.NowPlaying, above = false),
                                        hapticsEnabled = hapticsEnabled,
                                        atBottom = index == displayItems.lastIndex,
                                        animate = editMode,
                                    )
                                },
                                touchPosition = touchPosition,
                                menuExpanded = nowPlayingMenu,
                                menuOffset = nowPlayingMenuOffset,
                                onOpenMenu = { offset -> nowPlayingMenuOffset = offset; nowPlayingMenu = true },
                                onDismissMenu = { nowPlayingMenu = false },
                                onEditLayout = { nowPlayingMenu = false; onEditModeChange(true) },
                                onOpenSettings = { nowPlayingMenu = false; onOpenSettings() },
                                modifier = sectionModifier,
                                dragHandle = dragHandle,
                            )
                        }

                        is HomeItem.LoneWidget -> Box(sectionModifier) {
                            WidgetSlot(
                                widgetIds = listOf(item.id),
                                heightDp = loneHeight(item.id),
                                stacked = false,
                                autoHeight = widgetHeightAuto,
                                onEditLayout = { onEditModeChange(true) },
                                actions = widgetActions,
                                homeIntentTick = homeIntentTick,
                                modifier = Modifier
                                    .offset(x = (loneWidgetSides[item.id]?.second ?: widgetOffsetXDp).dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = (loneWidgetSides[item.id]?.first ?: widgetSidePaddingDp).dp),
                                onPlaceWithOthers = { id -> onSetWidgetLone(id, false) },
                                canAdd = canAddWidget(widgetIds.size, LocalIconConfig.current.limitWidgets),
                            )
                            HeightHandle(
                                EditSection.LoneWidget(item.id), listOf(item.id), stacked = false,
                                Modifier.align(BiasAlignment(HEIGHT_HANDLE_BIAS, 1f)),
                            )
                            if (dragHandle != null) {
                                DragHandle(
                                    contentColor = contentColor,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = EDIT_CONTROL_END_INSET)
                                        .then(dragHandle),
                                )
                            }
                        }

                        is HomeItem.FolderItem -> {
                            // Recursive for the folders kept inside folders (#188). [path] is
                            // the way down to this one, so a loop that got stored still ends.
                            @Composable
                            fun FolderTree(folder: Folder, depth: Int, parent: Folder?, path: Set<String>) {
                                val subs = folder.subfolderIds.filter { it !in path }.mapNotNull { foldersById[it] }
                                FolderRow(
                                compactTapArea = compactTapArea,
                                shortcutSwipe = shortcutSwipe,
                                folder = folder,
                                members = folder.apps.mapNotNull { appsByKey[it] },
                                expanded = folder.id in expandedFolders,
                                editMode = editMode,
                                dragHandle = if (depth == 0) dragHandle else null,
                                iconSizeDp = iconSizeDp,
                                labelSizeSp = labelSizeSp,
                                sidePaddingDp = sidePaddingDp + depth * 24,
                                itemSpacingDp = itemSpacingDp,
                                controlsInset = folderControlsInset,
                                contentColor = contentColor,
                                showLabels = showFavoriteLabels,
                                alignment = alignment,
                                iconSide = iconSide,
                                menuExpanded = folderMenuFor == folder.id,
                                menuOffset = menuOffset,
                                touchPosition = touchPosition,
                                displayName = { displayName(it) },
                                onToggleExpanded = {
                                    expandedFolders = if (folder.id in expandedFolders) {
                                        expandedFolders - folder.id
                                    } else {
                                        revealFolder = folder.id to System.nanoTime()
                                        // Only among folders on the same level: opening one
                                        // inside keeps the folder it is in open.
                                        val kept = if (oneFolderOpen) {
                                            val siblings = parent?.subfolderIds
                                                ?: favorites.mapNotNull { (it as? FavoriteEntry.FolderRef)?.folder?.id }
                                            val closing = siblings.filter { it != folder.id }
                                                .flatMap { folderAndDescendants(it, foldersById) }.toSet()
                                            expandedFolders - closing
                                        } else {
                                            expandedFolders
                                        }
                                        kept + folder.id
                                    }
                                },
                                onOpenMenu = { offset -> menuOffset = offset; folderMenuFor = folder.id },
                                onDismissMenu = { folderMenuFor = null },
                                onManage = { folderMenuFor = null; onManageFolder(folder) },
                                onEdit = { folderMenuFor = null; folderRenameFor = folder },
                                onEditLayout = { folderMenuFor = null; onEditModeChange(true) },
                                onDelete = { folderMenuFor = null; onDeleteFolder(folder) },
                                onRemoveFromHome = if (depth > 0) null else onRemoveFolderFromHome?.let { remove ->
                                    { folderMenuFor = null; remove(folder) }
                                },
                                onShowOnlyWhen = if (depth > 0) null else onShowOnlyWhen?.let { show ->
                                    { folderMenuFor = null; show(FavoriteEntry.FolderRef(folder)) }
                                },
                                widgetActions = widgetActions,
                                onOpenApp = { member ->
                                    // Closed as the app starts rather than on the way back: there
                                    // is nothing to come back to yet, and a folder that shuts while
                                    // you are still looking at it is the launcher fidgeting.
                                    if (closeFolderOnLaunch) {
                                        expandedFolders = expandedFolders - path
                                    }
                                    onOpenFolderApp(member)
                                },
                                onRemoveApp = if (folder.tag != null) null else { member -> onRemoveFromFolder(folder, member) },
                                onMoveMember = { member -> onMoveFolderApp(folder, member) },
                                onMemberAppInfo = onAppInfo,
                                onMemberUnpin = onUnpinShortcut,
                                onMemberEditIconName = { member -> renameDialogFor = member },
                                onOpenSettings = onOpenSettings,
                        
                                    subfolder = { id ->
                                        subs.firstOrNull { it.id == id }?.let { sub ->
                                            key(sub.id) { FolderTree(sub, depth + 1, folder, path + sub.id) }
                                        }
                                    },
                                    order = folder.apps,
                                    hasSubfolders = subs.isNotEmpty(),
                                    notifyMembers = folderAndDescendants(folder.id, foldersById)
                                        .flatMap { id -> foldersById[id]?.apps.orEmpty() }
                                        .mapNotNull { appsByKey[it] },
                                    onMoveToFolder = onMoveFolder?.let { move -> { move(folder) } },
                                    onMoveToHome = if (parent == null) null else onMoveFolderToHome?.let { move -> { move(folder) } },
                                )
                            }
                            FolderTree(item.folder, 0, null, setOf(item.folder.id))
                        }

                        is HomeItem.Favorite -> FavoriteRow(
                            compactTapArea = compactTapArea,
                            shortcutSwipe = shortcutSwipe,
                            app = item.app,
                            label = displayName(item.app),
                            editMode = editMode,
                            dragHandle = dragHandle,
                            iconSizeDp = iconSizeDp,
                            labelSizeSp = labelSizeSp,
                            sidePaddingDp = sidePaddingDp,
                            contentColor = contentColor,
                            showLabels = showFavoriteLabels,
                            alignment = alignment,
                            iconSide = iconSide,
                            menuExpanded = menuForKey == item.app.key,
                            menuOffset = menuOffset,
                            touchPosition = touchPosition,
                            onLaunch = { onLaunch(item.app) },
                            onOpenMenu = { offset -> menuOffset = offset; menuForKey = item.app.key },
                            onDismissMenu = { menuForKey = null },
                            onMoveToFolder = { menuForKey = null; onMoveToFolder(item.app) },
                            onEditLayout = { menuForKey = null; onEditModeChange(true) },
                            onAppInfo = { menuForKey = null; onAppInfo(item.app) },
                            onUnpin = { menuForKey = null; onUnpinShortcut(item.app) },
                            onRemove = if (item.app.key in suggestedKeys) {
                                null
                            } else {
                                { menuForKey = null; onRemoveFavorite(item.app) }
                            },
                            onKeep = onKeepFavorite?.takeIf { item.app.key !in keptFavorites }
                                ?.let { keep -> { menuForKey = null; keep(item.app) } },
                            onEditIconName = { menuForKey = null; renameDialogFor = item.app },
                            onOpenSettings = { menuForKey = null; onOpenSettings() },
                            onShowOnlyWhen = onShowOnlyWhen?.takeIf { item.app.key !in suggestedKeys }?.let { show ->
                                { menuForKey = null; show(FavoriteEntry.App(item.app)) }
                            },
                        )
                    }
                }

                if (item is HomeItem.Widget && !hasWidget) {
                    Spacer(Modifier.height(6.dp))
                } else if (item is HomeItem.Widget) {
                    EditGap(
                        heightDp = padOf(PaddingSlot.WIDGET_BOTTOM),
                        target = gapTarget(PaddingSlot.WIDGET_BOTTOM, EditSection.Widgets, above = false),
                        hapticsEnabled = hapticsEnabled,
                        atBottom = index == displayItems.lastIndex,
                        animate = editMode,
                    )
                } else if (item is HomeItem.NowPlaying) {
                    // Its own paddings are inside the block.
                } else if (item is HomeItem.LoneWidget) {
                    Spacer(Modifier.height(itemSpacingDp.dp))
                } else if (index == lastRowIndex) {
                    EditGap(
                        heightDp = padOf(PaddingSlot.FAVORITES_BOTTOM),
                        target = gapTarget(PaddingSlot.FAVORITES_BOTTOM, EditSection.Favorites, above = false),
                        hapticsEnabled = hapticsEnabled,
                        atBottom = index == displayItems.lastIndex,
                        animate = editMode,
                    )
                } else {
                    Spacer(presence.height(itemSpacingDp.dp))
                }
                }
            }
            }
        }

        // A button in the corner nearest the thumb, for the one app reached often enough to
        // deserve a target rather than a gesture. Nothing is drawn without an app chosen for
        // it, and it steps aside in edit mode, where that corner belongs to Done.
        if ((cornerButtonApp != null || cornerButtonIsSearch || cornerButtonIsAssistant || cornerButtonFolder != null) && !editMode) {
            val corner = if (alignment == HomeAlignment.RIGHT) Alignment.BottomStart else Alignment.BottomEnd
            DisposableEffect(Unit) { onDispose { onCornerButtonBounds(null) } }
            Box(
                modifier = Modifier
                    .align(corner)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    // Reported so the swipe edge can stop short of it, or a tap on it opens
                    // the list instead (#113).
                    .onGloballyPositioned { onCornerButtonBounds(it.boundsInWindow()) }
                    .clip(CircleShape)
                    .clickable {
                        when {
                            cornerButtonIsSearch -> onOpenCornerSearch()
                            cornerButtonIsAssistant -> onOpenCornerAssistant()
                            cornerButtonFolder != null -> cornerFolderMenu = true
                            else -> cornerButtonApp?.let { onOpenCornerApp(it) }
                        }
                    }
                    .padding(8.dp),
            ) {
                // Drawn whatever the icon settings say: the icon is all there is to this button,
                // and without it an invisible target is left behind.
                val iconConfig = remember(baseIconConfig) { baseIconConfig.copy(showIcons = true) }
                CompositionLocalProvider(LocalIconConfig provides iconConfig) {
                    if (cornerButtonIsSearch) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.applist_search),
                            tint = contentColor,
                            modifier = Modifier.size(iconSizeDp.dp),
                        )
                    } else if (cornerButtonIsAssistant) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.settings_corner_assistant),
                            tint = contentColor,
                            modifier = Modifier.size(iconSizeDp.dp),
                        )
                    } else if (cornerButtonFolder != null) {
                        FolderIcon(
                            cornerButtonFolder.apps.mapNotNull { appsByKey[it] },
                            iconSizeDp,
                            contentColor,
                            cornerButtonFolder.icon,
                        )
                    } else {
                        cornerButtonApp?.let { AppIcon(app = it, sizeDp = iconSizeDp) }
                    }
                }
                if (cornerButtonFolder != null) {
                    DropdownMenu(
                        expanded = cornerFolderMenu,
                        onDismissRequest = { cornerFolderMenu = false },
                    ) {
                        CornerFolderItems(
                            folder = cornerButtonFolder,
                            foldersById = foldersById,
                            appsByKey = appsByKey,
                            path = setOf(cornerButtonFolder.id),
                            iconSizeDp = minOf(iconSizeDp, 32),
                            displayName = { displayName(it) },
                            onLaunch = { member ->
                                cornerFolderMenu = false
                                onLaunch(member)
                            },
                            onDismiss = { cornerFolderMenu = false },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = editMode,
            enter = slideInVertically(tween(MOTION_MS)) { it } + fadeIn(tween(MOTION_MS)),
            exit = slideOutVertically(tween(MOTION_MS)) { it } + fadeOut(tween(MOTION_MS)),
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = MAX_CONTENT_WIDTH),
        ) {
            Column(Modifier.onSizeChanged { editBarHeightPx = it.height }) {
                // A section can go while its panel is open, by removing it or by undoing.
                val current = openSection?.takeIf { section ->
                    when (section) {
                        EditSection.Widgets -> hasWidget
                        is EditSection.LoneWidget -> section.id in loneIds
                        EditSection.NowPlaying -> showNowPlaying
                        EditSection.Favorites -> firstRowIndex >= 0
                        EditSection.Look -> true
                    }
                }
                // Only for a panel on screen: one whose section has gone must not eat a Back.
                // Nor while the bar is on its way out, with edit layout already closed.
                BackHandler(enabled = editMode && current != null) { openSection = null }
                // Grows out of the bar, and cross-fades from one section's settings to another's.
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        (fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)))
                            .using(SizeTransform { _, _ -> tween(MOTION_MS) })
                    },
                    contentAlignment = Alignment.BottomCenter,
                    label = "editPanel",
                ) { shown ->
                    if (shown == null) return@AnimatedContent
                    val canAdd = canAddWidget(widgetIds.size, LocalIconConfig.current.limitWidgets)
                    EditPanel(title = sectionTitle(shown), onClose = { openSection = null }) {
                        when (shown) {
                            EditSection.Widgets -> {
                                SpacingSettings(
                                    above = padOf(PaddingSlot.WIDGET_TOP),
                                    below = padOf(PaddingSlot.WIDGET_BOTTOM),
                                    onAbove = { setPadding(PaddingSlot.WIDGET_TOP, it) },
                                    onBelow = { setPadding(PaddingSlot.WIDGET_BOTTOM, it) },
                                )
                                WidgetSizeSettings(
                                    ids = slotIds,
                                    heightDp = blockHeight(),
                                    onHeight = widgetActions.onResize,
                                    autoHeight = widgetHeightAuto,
                                    onSetAutoHeight = widgetActions.onSetAutoHeight,
                                    sidePaddingDp = widgetSidePaddingDp,
                                    onSidePadding = onSetWidgetSidePadding,
                                    offsetXDp = widgetOffsetXDp,
                                    onOffsetX = onSetWidgetOffsetX,
                                )
                                slotIds.forEach { id ->
                                    WidgetPanelActions(
                                        widgetId = id,
                                        slotIds = slotIds,
                                        stacked = widgetsStacked,
                                        actions = widgetActions,
                                        // Only out of a slot that would still have one left.
                                        placeLabel = R.string.widget_place_alone.takeIf { slotIds.size > 1 },
                                        onPlace = { onSetWidgetLone(id, true) },
                                    )
                                }
                                AddWidgetButton(canAdd, widgetActions.onAddWidget)
                            }

                            is EditSection.LoneWidget -> {
                                val id = shown.id
                                val sides = loneWidgetSides[id] ?: (widgetSidePaddingDp to widgetOffsetXDp)
                                WidgetSizeSettings(
                                    ids = listOf(id),
                                    heightDp = loneHeight(id),
                                    onHeight = { onSetLoneWidgetHeight(id, it) },
                                    autoHeight = widgetHeightAuto,
                                    onSetAutoHeight = widgetActions.onSetAutoHeight,
                                    sidePaddingDp = sides.first,
                                    onSidePadding = { onSetLoneWidgetSides(id, it, sides.second) },
                                    offsetXDp = sides.second,
                                    onOffsetX = { onSetLoneWidgetSides(id, sides.first, it) },
                                )
                                WidgetPanelActions(
                                    widgetId = id,
                                    slotIds = listOf(id),
                                    stacked = widgetsStacked,
                                    actions = widgetActions,
                                    placeLabel = R.string.widget_place_with_others,
                                    onPlace = {
                                        onSetWidgetLone(id, false)
                                        openSection = EditSection.Widgets
                                    },
                                )
                                AddWidgetButton(canAdd, widgetActions.onAddWidget)
                            }

                            EditSection.NowPlaying -> {
                                SpacingSettings(
                                    above = padOf(PaddingSlot.NOW_PLAYING_TOP),
                                    below = padOf(PaddingSlot.NOW_PLAYING_BOTTOM),
                                    onAbove = { setPadding(PaddingSlot.NOW_PLAYING_TOP, it) },
                                    onBelow = { setPadding(PaddingSlot.NOW_PLAYING_BOTTOM, it) },
                                )
                                NowPlayingHeightSetting(nowPlayingHeightDp, onResizeNowPlaying)
                            }

                            EditSection.Favorites -> {
                                SpacingSettings(
                                    above = padOf(PaddingSlot.FAVORITES_TOP),
                                    below = padOf(PaddingSlot.FAVORITES_BOTTOM),
                                    onAbove = { setPadding(PaddingSlot.FAVORITES_TOP, it) },
                                    onBelow = { setPadding(PaddingSlot.FAVORITES_BOTTOM, it) },
                                )
                                SideMarginSetting(sidePaddingDp, onSetSidePadding)
                            }

                            EditSection.Look -> {
                                // Here too, so it is still reachable with no favorites to tap.
                                SideMarginSetting(sidePaddingDp, onSetSidePadding)
                                LookSettings(iconSizeDp, labelSizeSp, itemSpacingDp, alignment, widgetsStacked)
                            }
                        }
                    }
                }
                EditBar(
                    actions = editActions,
                    onDone = { onEditModeChange(false) },
                    // The range is set with everything else out of sight, an open panel too,
                    // which would otherwise still take the Back meant for the range.
                    onEditScrubBand = {
                        openSection = null
                        onEditScrubBand()
                    },
                    onLook = {
                        openSection = EditSection.Look
                        tappedKey = null
                    },
                    hint = current == null,
                )
            }
        }

        TouchAnchoredMenu(
            expanded = backgroundMenu,
            offset = backgroundMenuOffset,
            onDismissRequest = { backgroundMenu = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit_layout)) },
                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                onClick = { backgroundMenu = false; onEditModeChange(true) },
            )
            val canAdd = canAddWidget(widgetIds.size, LocalIconConfig.current.limitWidgets)
            DropdownMenuItem(
                text = { Text(addWidgetLabel(canAdd, R.string.widget_add)) },
                enabled = canAdd,
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                onClick = { backgroundMenu = false; widgetActions.onAddWidget() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_choose_favorites)) },
                leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                onClick = { backgroundMenu = false; onManageFavorites() },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_open_settings)) },
                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                onClick = { backgroundMenu = false; onOpenSettings() },
            )
        }
    }

    folderRenameFor?.let { folder ->
        FolderEditDialog(
            currentName = folder.name,
            hasCustomIcon = folder.icon != null,
            onConfirm = { name -> onRenameFolder(folder, name); folderRenameFor = null },
            onChangeIcon = { name ->
                // Picking an icon leaves this dialog for another screen, taking the half-typed
                // name with it unless it is saved on the way out.
                if (name.isNotBlank() && name.trim() != folder.name) onRenameFolder(folder, name.trim())
                onChangeFolderIcon(folder)
                folderRenameFor = null
            },
            onResetIcon = { onResetFolderIcon(folder); folderRenameFor = null },
            onDismiss = { folderRenameFor = null },
        )
    }

    renameDialogFor?.let { app ->
        EditAppDialog(
            currentName = displayName(app),
            onConfirmName = { name -> onSetName(app, name); renameDialogFor = null },
            onChangeIcon = { name ->
                if (name.trim() != displayName(app)) onSetName(app, name.trim())
                onChangeIcon(app)
                renameDialogFor = null
            },
            onDismiss = { renameDialogFor = null },
            currentNickname = searchNicknames[app.key].orEmpty(),
            onConfirmNickname = { onSetNickname(app, it) },
            currentTags = searchTags?.let { it[app.key].orEmpty() },
            onConfirmTags = { onSetTags(app, it) },
        )
    }
    }
}

/** What an open folder with nothing in it says. */
private val Folder.emptyText: Int
    get() = if (tag == null) R.string.home_folder_empty else R.string.folder_tag_empty

/**
 * The corner folder's menu entries in the folder's own order. A folder inside opens in place,
 * as on the home row; [path] is the way down to this one, so a loop that got stored still ends.
 */
@Composable
private fun CornerFolderItems(
    folder: Folder,
    foldersById: Map<String, Folder>,
    appsByKey: Map<String, AppInfo>,
    path: Set<String>,
    iconSizeDp: Int,
    displayName: (AppInfo) -> String,
    onLaunch: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    // Forgotten with the menu, so it opens closed up again.
    var open by remember { mutableStateOf(setOf<String>()) }
    val indent = Modifier.padding(start = ((path.size - 1) * 24).dp)
    val entries = folder.apps.filter { entry ->
        val id = folderIdFromToken(entry)
        if (id == null) entry in appsByKey else id !in path && id in foldersById
    }
    if (entries.isEmpty()) {
        DropdownMenuItem(
            text = { Text(stringResource(folder.emptyText)) },
            onClick = onDismiss,
            modifier = indent,
        )
    }
    entries.forEach { entry ->
        val sub = folderIdFromToken(entry)?.let { foldersById[it] }
        if (sub != null) {
            key(sub.id) {
                DropdownMenuItem(
                    text = { Text(sub.name) },
                    leadingIcon = {
                        FolderIcon(sub.apps.mapNotNull { appsByKey[it] }, iconSizeDp, LocalContentColor.current, sub.icon)
                    },
                    onClick = { open = if (sub.id in open) open - sub.id else open + sub.id },
                    modifier = indent,
                )
                if (sub.id in open) {
                    CornerFolderItems(
                        sub, foldersById, appsByKey, path + sub.id, iconSizeDp, displayName, onLaunch, onDismiss,
                    )
                }
            }
        } else {
            val member = appsByKey.getValue(entry)
            DropdownMenuItem(
                text = { Text(displayName(member)) },
                leadingIcon = { AppIcon(app = member, sizeDp = iconSizeDp) },
                onClick = { onLaunch(member) },
                modifier = indent,
            )
        }
    }
}

/** One favorite: icon, optional name, press highlight and its context menu. */
@Composable
private fun FavoriteRow(
    /** Whether only the icon and name answer a tap, rather than the whole line. */
    compactTapArea: Boolean,
    shortcutSwipe: ShortcutSwipe,
    app: AppInfo,
    label: String,
    editMode: Boolean,
    /** Non-null in edit mode: the gesture that reorders, attached to this row's grab handle. */
    dragHandle: Modifier?,
    iconSizeDp: Int,
    labelSizeSp: Int,
    sidePaddingDp: Int,
    contentColor: Color,
    showLabels: Boolean,
    alignment: HomeAlignment,
    iconSide: IconSide,
    menuExpanded: Boolean,
    menuOffset: DpOffset,
    touchPosition: MutableState<Offset>,
    onLaunch: () -> Unit,
    onOpenMenu: (DpOffset) -> Unit,
    onDismissMenu: () -> Unit,
    onMoveToFolder: () -> Unit,
    onEditLayout: () -> Unit,
    onAppInfo: () -> Unit,
    onUnpin: () -> Unit,
    onRemove: (() -> Unit)?,
    onEditIconName: () -> Unit,
    onOpenSettings: () -> Unit,
    onKeep: (() -> Unit)? = null,
    onShowOnlyWhen: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val density = LocalDensity.current
    var shortcutMenu by remember { mutableStateOf(false) }
    val popupConfig = LocalIconConfig.current
    val onSwipe = favoriteSwipeHandler(app) { shortcutMenu = true }

    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                // Only the icon and name answer a tap when the row is narrowed to them; the
                // rest of the line is the home screen again, not a button nobody can see.
                .then(if (compactTapArea) Modifier.align(alignment.boxAlignment()) else Modifier.fillMaxWidth())
                .padding(horizontal = (sidePaddingDp - 8).coerceAtLeast(0).dp)
                .background(
                    color = if (pressed) contentColor.copy(alpha = 0.15f) else Color.Transparent,
                    shape = RoundedCornerShape(18.dp),
                )
                .then(
                    // In edit mode the row must not claim the long press, or the reorder
                    // drag above it never starts.
                    if (editMode) {
                        Modifier
                    } else {
                        Modifier
                            .recordTouchPosition(touchPosition)
                            .swipeForShortcuts(shortcutSwipe, app.kind == EntryKind.APP, onSwipe)
                            .combinedClickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = onLaunch,
                                onLongClick = {
                                    onOpenMenu(
                                        with(density) {
                                            DpOffset(touchPosition.value.x.toDp(), touchPosition.value.y.toDp())
                                        }
                                    )
                                },
                            )
                    }
                )
                .padding(start = 8.dp, end = handleReserve(dragHandle, sidePaddingDp), top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = alignment.arrangement(),
        ) {
            // Held by the row: the line being answered can drop out of the few listed while typing.
            var replyingTo by remember { mutableStateOf<NotificationLine?>(null) }
            replyingTo?.let { NotificationReplyDialog(it, onDismiss = { replyingTo = null }) }
            val preview = notificationPreview(app)
            AlignedIconLabel(
                alignment = alignment,
                // Names off still leaves room for what a notification says, when it says
                // something (#226).
                showLabel = showLabels || preview.isNotEmpty(),
                iconSide = iconSide,
                iconWidth = iconSizeDp.dp,
                icon = { AppIcon(app = app, sizeDp = iconSizeDp) },
            ) { labelModifier ->
                Column(labelModifier, horizontalAlignment = alignment.columnAlignment()) {
                    if (showLabels) Text(
                        label,
                        // Same dimming a hidden app gets in the A-Z list: a shortcut its
                        // publisher has switched off is still listed, but tapping it only
                        // explains why it will not open.
                        color = if (app.disabled || app.unavailable) contentColor.copy(alpha = 0.5f) else contentColor,
                        fontSize = labelSizeSp.sp,
                        textAlign = alignment.textAlign(),
                    )
                    NotificationLines(
                        preview, alignment, contentColor,
                        interactive = !editMode, onFallback = onLaunch, onReply = { replyingTo = it },
                    )
                }
            }
        }

        // Outside the row's own layout so it sits against the screen edge rather than
        // wherever the alignment happens to leave the text, and so it never shifts the
        // icon and label it belongs to.
        if (dragHandle != null) {
            DragHandle(
                contentColor,
                Modifier.align(Alignment.CenterEnd).padding(end = EDIT_CONTROL_END_INSET).then(dragHandle),
            )
        }

        AppShortcutMenu(app, shortcutMenu, labelSizeSp) { shortcutMenu = false }

        TouchAnchoredMenu(expanded = menuExpanded, offset = menuOffset, onDismissRequest = onDismissMenu) {
            if (popupConfig.popupShowMoveFolder) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_to_folder)) },
                    leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                    onClick = onMoveToFolder,
                )
            }
            FavoriteSwipeMenuItem(app, shortcutSwipe, onDismissMenu)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit_layout)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = onEditLayout,
            )
            // Only an installed app has a settings screen to open; a row that stands for
            // something else — a shortcut, the private space — would send the system looking
            // for a package that is not there.
            if (app.kind == EntryKind.APP && popupConfig.popupShowAppInfo) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_app_info)) },
                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    onClick = onAppInfo,
                )
            }
            // Distinct from Remove below, which only takes it off the home screen: this hands
            // it back to the app that pinned it, and it leaves the launcher entirely.
            if (app.kind == EntryKind.SHORTCUT) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_remove_shortcut)) },
                    leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                    onClick = onUnpin,
                )
            }
            onKeep?.takeIf { popupConfig.popupShowFavorite }?.let { keep ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_keep_on_home)) },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    onClick = keep,
                )
            }
            onShowOnlyWhen?.let { show ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_show_only_when)) },
                    leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
                    onClick = show,
                )
            }
            onRemove?.takeIf { popupConfig.popupShowFavorite }?.let { remove ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_remove)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = remove,
                )
            }
            HorizontalDivider()
            if (popupConfig.popupShowEdit) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_icon_and_name)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = onEditIconName,
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_open_settings)) },
                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                onClick = onOpenSettings,
            )
        }
    }
}

/**
 * One widget inside an open folder, with its own menu. The widget itself is the same hosted
 * view the home screen's widget area draws, so a widget that fails is contained the same way.
 */
@Composable
private fun FolderWidgetBlock(
    folderId: String,
    widget: FolderWidget,
    actions: WidgetSlotActions,
    controlsInset: Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var resizing by remember { mutableStateOf(false) }
    // Followed while the stepper is held, and stored once the change is done.
    var liveHeight by remember(widget.heightDp) { mutableIntStateOf(widget.heightDp) }
    val density = LocalDensity.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().height(liveHeight.dp)) {
            WidgetPage(widget.id, onPressAndHold = { x, y ->
                menuOffset = with(density) { DpOffset(x.toDp(), y.toDp()) }
                menuExpanded = true
            })
            TouchAnchoredMenu(expanded = menuExpanded, offset = menuOffset, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.handle_widget_height)) },
                    leadingIcon = { Icon(Icons.Filled.Height, contentDescription = null) },
                    onClick = { menuExpanded = false; resizing = true },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_change_settings)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onWidgetSettings(widget.id) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_app_info)) },
                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onAppInfo(widget.id) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_remove_this)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onRemoveFolderWidget(folderId, widget.id) },
                )
            }
        }
        if (resizing) {
            Row(modifier = controlsInset, verticalAlignment = Alignment.CenterVertically) {
                StepperRow(
                    label = stringResource(R.string.handle_widget_height),
                    value = liveHeight,
                    range = 80..900,
                    step = HEIGHT_STEP_DP,
                    onChange = { liveHeight = it },
                    contentColor = LocalContentColor.current,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    resizing = false
                    if (liveHeight != widget.heightDp) actions.onResizeFolderWidget(folderId, widget.id, liveHeight)
                }) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}

/** A folder row, which expands in place to show its apps. */
@Composable
private fun FolderRow(
    /** Whether only the icon and name answer a tap, rather than the whole line. */
    compactTapArea: Boolean,
    shortcutSwipe: ShortcutSwipe,
    folder: Folder,
    members: List<AppInfo>,
    expanded: Boolean,
    editMode: Boolean,
    /** Non-null in edit mode: the gesture that reorders, attached to this row's grab handle. */
    dragHandle: Modifier?,
    iconSizeDp: Int,
    labelSizeSp: Int,
    sidePaddingDp: Int,
    /** The home screen's spacing between apps; the apps inside follow it, scaled to their size. */
    itemSpacingDp: Int,
    controlsInset: Modifier,
    contentColor: Color,
    showLabels: Boolean,
    alignment: HomeAlignment,
    iconSide: IconSide,
    menuExpanded: Boolean,
    menuOffset: DpOffset,
    touchPosition: MutableState<Offset>,
    displayName: (AppInfo) -> String,
    onToggleExpanded: () -> Unit,
    onOpenMenu: (DpOffset) -> Unit,
    onDismissMenu: () -> Unit,
    onManage: () -> Unit,
    onEdit: () -> Unit,
    onEditLayout: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFromHome: (() -> Unit)?,
    widgetActions: WidgetSlotActions,
    onOpenApp: (AppInfo) -> Unit,
    /** Null where the folder's tag decides what is in it. */
    onRemoveApp: ((AppInfo) -> Unit)?,
    onMemberAppInfo: (AppInfo) -> Unit,
    onMemberUnpin: (AppInfo) -> Unit,
    onMemberEditIconName: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit,
    /** Draws the folder kept inside this one by that id (#188), where it is in [order]. */
    subfolder: @Composable (String) -> Unit = {},
    /** Apps and folders' tokens in the folder's own order, so the two can be mixed. */
    order: List<String> = emptyList(),
    hasSubfolders: Boolean = false,
    /** Every app in it and in the folders inside it, for what it shows while closed (#181). */
    notifyMembers: List<AppInfo> = members,
    onMoveToFolder: (() -> Unit)? = null,
    onMoveMember: ((AppInfo) -> Unit)? = null,
    /** Set for a folder inside another, to take it back out onto the home screen. */
    onMoveToHome: (() -> Unit)? = null,
    onShowOnlyWhen: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val density = LocalDensity.current
    // Which member is showing its menu, and where the press that opened it landed.
    var memberMenuFor by remember { mutableStateOf<String?>(null) }
    var memberMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val memberTouch = remember { mutableStateOf(Offset.Zero) }
    var memberShortcutFor by remember { mutableStateOf<String?>(null) }
    var folderSwipeMenu by remember { mutableStateOf(false) }

    Column {
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .then(if (compactTapArea) Modifier.align(alignment.boxAlignment()) else Modifier.fillMaxWidth())
                    .padding(horizontal = (sidePaddingDp - 8).coerceAtLeast(0).dp)
                    .background(
                        color = if (pressed) contentColor.copy(alpha = 0.15f) else Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                    )
                    .then(
                        if (editMode) {
                            Modifier
                        } else {
                            Modifier
                                .recordTouchPosition(touchPosition)
                                .swipeForShortcuts(shortcutSwipe, members.isNotEmpty() && LocalIconConfig.current.folderSwipeMenu) {
                                    folderSwipeMenu = true
                                }
                                .combinedClickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = onToggleExpanded,
                                    onLongClick = {
                                        onOpenMenu(
                                            with(density) {
                                                DpOffset(touchPosition.value.x.toDp(), touchPosition.value.y.toDp())
                                            }
                                        )
                                    },
                                )
                        }
                    )
                    .padding(start = 8.dp, end = handleReserve(dragHandle, sidePaddingDp), top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = alignment.arrangement(),
            ) {
                // Held by the row, as for an app's row.
                var replyingTo by remember { mutableStateOf<NotificationLine?>(null) }
                replyingTo?.let { NotificationReplyDialog(it, onDismiss = { replyingTo = null }) }
                val folderPreview = if (expanded && !editMode) emptyList() else notificationPreview(notifyMembers)
                AlignedIconLabel(
                    alignment = alignment,
                    showLabel = showLabels || folderPreview.isNotEmpty(),
                    iconSide = iconSide,
                    iconWidth = iconSizeDp.dp,
                    icon = {
                        FolderIcon(
                            members, iconSizeDp, contentColor, folder.icon,
                            badge = if (expanded && !editMode) 0 else notificationBadgeCount(notifyMembers),
                        )
                    },
                ) { labelModifier ->
                    Column(labelModifier, horizontalAlignment = alignment.columnAlignment()) {
                        if (showLabels) Text(
                            folder.name,
                            color = contentColor,
                            fontSize = labelSizeSp.sp,
                            textAlign = alignment.textAlign(),
                        )
                        NotificationLines(
                            folderPreview, alignment, contentColor,
                            interactive = !editMode, onFallback = onToggleExpanded, onReply = { replyingTo = it },
                        )
                    }
                }
            }

            // Outside the row's own layout so it sits against the screen edge rather than
            // wherever the alignment happens to leave the text.
            if (dragHandle != null) {
                DragHandle(
                contentColor,
                Modifier.align(Alignment.CenterEnd).padding(end = EDIT_CONTROL_END_INSET).then(dragHandle),
            )
            }

            FolderSwipeMenu(
                members = members,
                expanded = folderSwipeMenu,
                labelSizeSp = labelSizeSp,
                labelOf = { displayName(it) },
                onOpen = { member ->
                    folderSwipeMenu = false
                    onOpenApp(member)
                },
                onDismiss = { folderSwipeMenu = false },
            )

            val menuContext = LocalContext.current
            val onlyLive = LocalIconConfig.current.nowPlayingOnlyLive
            TouchAnchoredMenu(expanded = menuExpanded, offset = menuOffset, onDismissRequest = onDismissMenu) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_folder_choose_apps)) },
                    leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                    onClick = onManage,
                )
                val canAdd = canAddWidget(folder.widgets.size, LocalIconConfig.current.limitWidgets)
                DropdownMenuItem(
                    text = { Text(addWidgetLabel(canAdd, R.string.widget_add)) },
                    enabled = canAdd,
                    leadingIcon = { Icon(Icons.Filled.Widgets, contentDescription = null) },
                    onClick = { onDismissMenu(); widgetActions.onAddWidgetToFolder(folder.id) },
                )
                DropdownMenuItem(
                    text = {
                        Text(stringResource(if (folder.nowPlaying) R.string.folder_remove_now_playing else R.string.folder_add_now_playing))
                    },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = {
                        onDismissMenu()
                        widgetActions.onSetFolderNowPlaying(folder.id, !folder.nowPlaying)
                        // Without access there is never anything to show, so go where it is granted.
                        if (onlyLive && !folder.nowPlaying && !isListenerEnabled(menuContext)) openListenerSettings(menuContext)
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_icon_and_name)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = onEdit,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_layout)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = onEditLayout,
                )
                onMoveToFolder?.let { move ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_folder_move_to_folder)) },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = { onDismissMenu(); move() },
                    )
                }
                onMoveToHome?.let { move ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_folder_move_to_home)) },
                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        onClick = { onDismissMenu(); move() },
                    )
                }
                onShowOnlyWhen?.let { show ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_show_only_when)) },
                        leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
                        onClick = show,
                    )
                }
                HorizontalDivider()
                onRemoveFromHome?.let { remove ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.folder_remove_from_home)) },
                        leadingIcon = { Icon(Icons.Filled.StarBorder, contentDescription = null) },
                        onClick = remove,
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_folder_delete)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = onDelete,
                )
            }
        }

        // Members expand in place rather than opening a separate screen.
        AnimatedVisibility(visible = expanded && !editMode) {
            Column {
                // Above the apps, so a folder's widget is what it opens onto.
                folder.widgets.forEach { widget ->
                    key(widget.id) { FolderWidgetBlock(folder.id, widget, widgetActions, controlsInset) }
                }
                if (folder.nowPlaying) {
                    // Shown even when silent: it was put here on purpose, and an Audio folder
                    // that opens without it looks like it lost it.
                    val context = LocalContext.current
                    NowPlayingWidget(
                        contentColor = contentColor,
                        alignment = alignment,
                        showPlaceholder = !LocalIconConfig.current.nowPlayingOnlyLive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(controlsInset)
                            .padding(horizontal = sidePaddingDp.dp)
                            .clickable {
                                if (!openNowPlayingApp(context)) {
                                    Toast.makeText(context, context.getString(R.string.now_playing_open_failed), Toast.LENGTH_SHORT).show()
                                }
                            },
                    )
                }
                val memberByKey = members.associateBy { it.key }
                order.forEach { entry ->
                    folderIdFromToken(entry)?.let { id ->
                        subfolder(id)
                        return@forEach
                    }
                    val member = memberByKey[entry] ?: return@forEach
                    key(member.key) {
                    Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Members sit one indent inside their folder, on whichever side
                            // the folder's own name is on.
                            .padding(
                                start = if (alignment == HomeAlignment.RIGHT) sidePaddingDp.dp else (sidePaddingDp + 24).dp,
                                end = if (alignment == HomeAlignment.RIGHT) (sidePaddingDp + 24).dp else sidePaddingDp.dp,
                            )
                            .recordTouchPosition(memberTouch)
                            .swipeForShortcuts(shortcutSwipe, member.kind == EntryKind.APP) {
                                memberShortcutFor = member.key
                            }
                            // A long press used to throw the app straight out of the folder,
                            // with no warning and no undo, while everywhere else on this
                            // screen it opens a menu. It opens one here too now, and removing
                            // is an item in it.
                            .combinedClickable(
                                onClick = { onOpenApp(member) },
                                onLongClick = {
                                    memberMenuOffset = with(density) {
                                        DpOffset(memberTouch.value.x.toDp(), memberTouch.value.y.toDp())
                                    }
                                    memberMenuFor = member.key
                                },
                            )
                            // 4dp at the default spacing of 10, as it always was (#174).
                            .padding(vertical = (itemSpacingDp * 0.4f).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = alignment.arrangement(),
                    ) {
                        // Held by the row, as for an app's row.
                        var replyingTo by remember { mutableStateOf<NotificationLine?>(null) }
                        replyingTo?.let { NotificationReplyDialog(it, onDismiss = { replyingTo = null }) }
                        val memberPreview = notificationPreview(member)
                        AlignedIconLabel(
                            alignment = alignment,
                            iconSide = iconSide,
                            showLabel = showLabels || memberPreview.isNotEmpty(),
                            iconWidth = (iconSizeDp * 0.8f).dp,
                            icon = { AppIcon(app = member, sizeDp = (iconSizeDp * 0.8f).toInt()) },
                        ) { labelModifier ->
                            Column(labelModifier, horizontalAlignment = alignment.columnAlignment()) {
                                if (showLabels) Text(
                                    displayName(member),
                                    color = if (member.disabled || member.unavailable) contentColor.copy(alpha = 0.5f) else contentColor,
                                    fontSize = labelSizeSp.sp,
                                    textAlign = alignment.textAlign(),
                                )
                                NotificationLines(
                                    memberPreview, alignment, contentColor,
                                    interactive = true, onFallback = { onOpenApp(member) },
                                    onReply = { replyingTo = it },
                                )
                            }
                        }
                    }

                    AppShortcutMenu(
                        member,
                        memberShortcutFor == member.key,
                        labelSizeSp,
                    ) { memberShortcutFor = null }

                    TouchAnchoredMenu(
                        expanded = memberMenuFor == member.key,
                        offset = memberMenuOffset,
                        onDismissRequest = { memberMenuFor = null },
                    ) {
                        // A folder member is an app like any other row, so it offers what the
                        // app publishes the same way the rows outside a folder do.
                        val popupConfig = LocalIconConfig.current
                        if (member.kind == EntryKind.APP && popupConfig.popupShowAppInfo) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_app_info)) },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { memberMenuFor = null; onMemberAppInfo(member) },
                            )
                        }
                        if (member.kind == EntryKind.SHORTCUT) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_remove_shortcut)) },
                                leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                                onClick = { memberMenuFor = null; onMemberUnpin(member) },
                            )
                        }
                        if (popupConfig.popupShowEdit) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_edit_icon_and_name)) },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                onClick = { memberMenuFor = null; onMemberEditIconName(member) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_folder_choose_apps)) },
                            leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                            onClick = { memberMenuFor = null; onManage() },
                        )
                        onMoveMember?.takeIf { popupConfig.popupShowMoveFolder }?.let { move ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_move_to_folder)) },
                                leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                onClick = { memberMenuFor = null; move(member) },
                            )
                        }
                        onRemoveApp?.let { remove ->
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.home_folder_remove_app)) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = { memberMenuFor = null; remove(member) },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_open_settings)) },
                            leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            onClick = { memberMenuFor = null; onOpenSettings() },
                        )
                    }
                    }
                    }
                }
                if (members.isEmpty() && !hasSubfolders) {
                    Text(
                        stringResource(folder.emptyText),
                        color = contentColor.copy(alpha = 0.6f),
                        fontSize = (labelSizeSp - 3).coerceAtLeast(10).sp,
                        modifier = Modifier.padding(start = (sidePaddingDp + 24).dp, top = 4.dp, bottom = 4.dp),
                    )
                }
            }
        }
    }
}

/** Now Playing with its own space above and below. */
@Composable
private fun NowPlayingBlock(
    showPlaceholder: Boolean,
    heightDp: Int,
    contentColor: Color,
    alignment: HomeAlignment,
    iconSide: IconSide,
    sidePaddingDp: Int,
    /** The space around the card, which edit layout puts its handles on. */
    gapAbove: @Composable () -> Unit,
    gapBelow: @Composable () -> Unit,
    touchPosition: MutableState<Offset>,
    menuExpanded: Boolean,
    menuOffset: DpOffset,
    onOpenMenu: (DpOffset) -> Unit,
    onDismissMenu: () -> Unit,
    onEditLayout: () -> Unit,
    onOpenSettings: () -> Unit,
    /** The card's own, without the space around it; edit layout selects with it. */
    modifier: Modifier = Modifier,
    dragHandle: Modifier? = null,
) {
    val density = LocalDensity.current
    val context = LocalContext.current

    gapAbove()
    Box(modifier) {
        NowPlayingWidget(
            heightDp = heightDp,
            contentColor = contentColor,
            alignment = alignment,
            showPlaceholder = showPlaceholder,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePaddingDp.dp)
                .recordTouchPosition(touchPosition)
                .combinedClickable(
                    // The transport buttons consume their own taps, so this is only ever the
                    // card itself — which should get you to what is playing. Say so when it
                    // can't, rather than leaving a tap that looks ignored.
                    onClick = {
                        if (!openNowPlayingApp(context)) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.now_playing_open_failed),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    onLongClick = {
                        onOpenMenu(
                            with(density) {
                                DpOffset(touchPosition.value.x.toDp(), touchPosition.value.y.toDp())
                            }
                        )
                    },
                ),
        )
        if (dragHandle != null) {
            DragHandle(
                contentColor = contentColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = EDIT_CONTROL_END_INSET)
                    .then(dragHandle),
            )
        }
        TouchAnchoredMenu(expanded = menuExpanded, offset = menuOffset, onDismissRequest = onDismissMenu) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit_layout)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = onEditLayout,
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_open_settings)) },
                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                onClick = onOpenSettings,
            )
        }
    }
    gapBelow()
}
@Composable
internal fun FolderIcon(
    members: List<AppInfo>,
    sizeDp: Int,
    contentColor: Color,
    iconOverride: String?,
    /** Its members' notifications, shown while it is closed (#181). */
    badge: Int = 0,
) {
    if (!LocalIconConfig.current.showIcons) {
        // The same dot an app gets in a list with no icons.
        if (badge > 0) Box(Modifier.padding(horizontal = 6.dp).size(8.dp).background(badgeFill(), CircleShape))
        return
    }
    Box(Modifier.size(sizeDp.dp)) {
        FolderIconBody(members, sizeDp, contentColor, iconOverride)
        if (badge > 0) NotificationBadge(badge, sizeDp, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun FolderIconBody(
    members: List<AppInfo>,
    sizeDp: Int,
    contentColor: Color,
    iconOverride: String?,
) {
    var drewOverride = false
    if (iconOverride != null) {
        drewOverride = FolderIconImage(iconOverride, sizeDp)
    }
    if (drewOverride) return

    val preview = members.take(4)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            // Enough of a container to read as one thing. At 12% it was barely there over a
            // busy wallpaper, so the row looked like loose icons rather than a folder.
            .background(contentColor.copy(alpha = 0.22f), RoundedCornerShape(sizeDp.dp / 4)),
        contentAlignment = Alignment.Center,
    ) {
        if (preview.isEmpty()) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.size((sizeDp * 0.55f).dp),
            )
        } else {
            // Sized to fill the container rather than to sit politely inside it. At a third of
            // the icon the preview read as a small smudge beside the solid icons it shares a
            // column with, which is what a folder looked misaligned against.
            val cell = (sizeDp * 0.44f).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                preview.chunked(2).forEach { rowApps ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        rowApps.forEach { AppIcon(app = it, sizeDp = cell) }
                    }
                }
            }
        }
    }
}

/**
 * End padding a row needs so its label cannot run under the grab handle.
 *
 * The handle is placed against the screen edge while this padding sits inside the row's own
 * side padding, so the side padding has to come back out of it.
 */
private fun handleReserve(dragHandle: Modifier?, sidePaddingDp: Int): Dp {
    if (dragHandle == null) return 8.dp
    val outerInset = (sidePaddingDp - 8).coerceAtLeast(0).dp
    return (EDIT_CONTROL_END_INSET + EDIT_CONTROL_SIZE - outerInset).coerceAtLeast(8.dp)
}

/**
 * Widest the home stack is allowed to get.
 *
 * Roughly a large phone held upright, so a phone in portrait never reaches it and a tablet or
 * a phone on its side keeps rows that are readable rather than a name at one edge and its icon
 * at the other.
 */
/** How much of an edge an always-on A-Z strip takes, matching what the app list holds clear. */
private val STRIP_INSET = 56.dp

private val MAX_CONTENT_WIDTH = 600.dp

/** Which side a capped stack sits against, so it stays where the rows are aligned. */
private fun HomeAlignment.wideScreenAlignment(): Alignment = when (this) {
    HomeAlignment.LEFT -> Alignment.TopStart
    HomeAlignment.CENTER -> Alignment.TopCenter
    HomeAlignment.RIGHT -> Alignment.TopEnd
}

/** What a section's panel is headed, and what selecting it is called. */
@Composable
private fun sectionTitle(section: EditSection): String = when (section) {
    EditSection.Widgets -> stringResource(R.string.edit_widgets)
    is EditSection.LoneWidget -> widgetLabel(LocalContext.current, section.id)
    EditSection.NowPlaying -> stringResource(R.string.edit_now_playing)
    EditSection.Favorites -> stringResource(R.string.edit_favorites)
    EditSection.Look -> stringResource(R.string.edit_look)
}

/** The grab handle that reorders a row in edit mode. */
@Composable
private fun DragHandle(contentColor: Color, modifier: Modifier = Modifier) {
    Icon(
        Icons.Filled.Menu,
        // Named by the modifier, which knows which row it moves.
        contentDescription = null,
        tint = contentColor.copy(alpha = 0.6f),
        modifier = modifier.size(EDIT_CONTROL_SIZE).padding(12.dp),
    )
}

/**
 * Lays an icon and its label against whichever edge the user picked.
 *
 * Left and right hang the label off a weight so it fills the row and pushes the icon to the
 * far side. Centering cannot: a weighted label would still span the row and leave the pair
 * pinned apart, so nothing is weighted and the Row's own Center arrangement packs them
 * together in the middle.
 */
@Composable
private fun RowScope.AlignedIconLabel(
    alignment: HomeAlignment,
    iconSide: IconSide,
    showLabel: Boolean,
    /** Width of [icon], so a centered label can be balanced against it. */
    iconWidth: Dp,
    icon: @Composable () -> Unit,
    label: @Composable RowScope.(Modifier) -> Unit,
) {
    val showIcons = LocalIconConfig.current.showIcons
    // No icon drawn means no gap to leave for one.
    val gap = if (showIcons) 16.dp else 0.dp
    val centered = alignment == HomeAlignment.CENTER
    // fill = false is what keeps the icon beside its label. A plain weight makes the label
    // span the whole row, which pins the icon to the opposite edge — so a right-aligned row
    // with its icon on the left put the two at opposite ends of the screen. This way the
    // label takes only the width it needs, still yielding when a long name would overflow,
    // and the Row's arrangement moves icon and label together as one.
    val labelModifier = Modifier.weight(1f, fill = false)
    // Centering measures the pair, so the text would sit off the middle by half an icon;
    // balancing the icon on the label's far side puts the text itself on the center line.
    val balance: @Composable () -> Unit = {
        if (centered && showLabel && showIcons) Spacer(Modifier.width(iconWidth + gap))
    }

    if (iconSide == IconSide.RIGHT) {
        balance()
        if (showLabel) {
            label(labelModifier)
            Spacer(Modifier.width(gap))
        }
        icon()
    } else {
        icon()
        if (showLabel) {
            Spacer(Modifier.width(gap))
            label(labelModifier)
        }
        balance()
    }
}

private fun HomeAlignment.boxAlignment() = when (this) {
    HomeAlignment.LEFT -> Alignment.CenterStart
    HomeAlignment.CENTER -> Alignment.Center
    HomeAlignment.RIGHT -> Alignment.CenterEnd
}

private fun HomeAlignment.columnAlignment() = when (this) {
    HomeAlignment.LEFT -> Alignment.Start
    HomeAlignment.CENTER -> Alignment.CenterHorizontally
    HomeAlignment.RIGHT -> Alignment.End
}

/**
 * An app's notifications, a line each. A tap opens that one and a sideways swipe clears it,
 * as in the shade; only clearable notifications ever reach this list.
 */
@Composable
private fun NotificationLines(
    lines: List<NotificationLine>,
    alignment: HomeAlignment,
    contentColor: Color,
    interactive: Boolean,
    onFallback: () -> Unit,
    onReply: (NotificationLine) -> Unit,
) {
    val context = LocalContext.current
    val config = LocalIconConfig.current
    val sizeSp = config.notificationTextSp
    // The count is of everything there; only the newest few are listed.
    val listed = lines.take(MAX_NOTIFICATION_LINES)
    if (config.notificationDigest && lines.size > 1) {
        Text(
            pluralStringResource(R.plurals.notification_digest_count, lines.size, lines.size),
            color = contentColor.copy(alpha = 0.75f),
            fontSize = sizeSp.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = alignment.textAlign(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    listed.forEach { line ->
        key(line.key) {
            val offset = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            var width by remember { mutableStateOf(1) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    line.text,
                    color = contentColor.copy(alpha = 0.6f * (1f - (abs(offset.value) / width).coerceIn(0f, 1f))),
                    fontSize = sizeSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = alignment.textAlign(),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .onSizeChanged { width = it.width.coerceAtLeast(1) }
                        .graphicsLayer { translationX = offset.value }
                        .then(
                            if (!interactive) Modifier else Modifier
                                .clickable { if (!NotificationCountBus.open(context, line)) onFallback() }
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        scope.launch { offset.snapTo(offset.value + delta) }
                                    },
                                    onDragStopped = {
                                        if (abs(offset.value) > width / 3f) {
                                            offset.animateTo(if (offset.value > 0) width.toFloat() else -width.toFloat())
                                            NotificationCountBus.dismiss(line.key)
                                        } else {
                                            offset.animateTo(0f)
                                        }
                                    },
                                )
                        ),
                )
                if (interactive && config.notificationLineReply && line.replyLabel != null) {
                    IconButton(onClick = { onReply(line) }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Filled.Send,
                            contentDescription = stringResource(R.string.notification_reply),
                            tint = contentColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * This app's newest notifications, or none when the setting is off. A pinned chat shows its
 * own, and the app leaves those out (#181).
 */
@Composable
private fun notificationPreview(app: AppInfo): List<NotificationLine> = notificationPreview(listOf(app))

/** The same for several apps, newest first: what a closed folder shows of its members (#181). */
@Composable
private fun notificationPreview(apps: List<AppInfo>): List<NotificationLine> {
    if (!LocalIconConfig.current.notificationPreviews) return emptyList()
    val previews by NotificationCountBus.previews.collectAsState()
    val pinned by NotificationCountBus.pinnedConversations.collectAsState()
    val lines = apps.flatMap { app ->
        val all = previews[app.componentName.packageName].orEmpty()
        when (app.kind) {
            EntryKind.APP -> appLines(all, app.userSerial, pinned)
            EntryKind.SHORTCUT -> {
                val key = conversationKey(app.packageName, app.shortcutId ?: return@flatMap emptyList())
                profileLines(all, app.userSerial).filter { it.conversation == key }
            }
            else -> emptyList()
        }
    }
    return if (apps.size > 1) lines.distinctBy { it.key }.sortedByDescending { it.postTime } else lines
}

private fun HomeAlignment.textAlign() = when (this) {
    HomeAlignment.LEFT -> TextAlign.Start
    HomeAlignment.CENTER -> TextAlign.Center
    HomeAlignment.RIGHT -> TextAlign.End
}

private fun HomeAlignment.arrangement() = when (this) {
    HomeAlignment.LEFT -> Arrangement.Start
    HomeAlignment.CENTER -> Arrangement.Center
    HomeAlignment.RIGHT -> Arrangement.End
}

/** How much of the bottom of the home screen always answers the quick-launch swipes. */
private const val QUICK_LAUNCH_BOTTOM_FRACTION = 0.2f

/** The empty widget slot edit layout shows: room for its Add widget button and no more. */
private const val EMPTY_SLOT_HEIGHT_DP = 72

/** Folders get the same treatment as apps: their own name and their own icon. */
@Composable
internal fun FolderEditDialog(
    currentName: String,
    hasCustomIcon: Boolean,
    onConfirm: (String) -> Unit,
    /** Receives whatever is typed, because picking an icon navigates away from this dialog. */
    onChangeIcon: (String) -> Unit,
    onResetIcon: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_edit_icon_and_name)) },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.home_folder_name_label)) })
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onChangeIcon(text) }) { Text(stringResource(R.string.action_change_icon)) }
                if (hasCustomIcon) {
                    TextButton(onClick = onResetIcon) { Text(stringResource(R.string.home_folder_use_previews)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}