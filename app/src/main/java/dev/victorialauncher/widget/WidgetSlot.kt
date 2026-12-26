// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.widget

import android.content.Context
import androidx.annotation.StringRes
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.MAX_STACKED_WIDGETS
import dev.victorialauncher.ui.common.TouchAnchoredMenu
import kotlinx.coroutines.delay
import dev.victorialauncher.R
import androidx.compose.ui.res.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/** How long the page dots stay up after a swipe settles. */
private const val DOTS_LINGER_MS = 1200L

data class WidgetSlotActions(
    val onAddWidget: () -> Unit,
    val onRemoveWidget: (widgetId: Int) -> Unit,
    val onWidgetSettings: (widgetId: Int) -> Unit,
    val onAppInfo: (widgetId: Int) -> Unit,
    val onResize: (heightDp: Int) -> Unit,
    val onOpenSettings: () -> Unit,
    /** The same picker, with whatever it binds kept in a folder instead (#115). */
    val onAddWidgetToFolder: (folderId: String) -> Unit = {},
    val onRemoveFolderWidget: (folderId: String, widgetId: Int) -> Unit = { _, _ -> },
    val onResizeFolderWidget: (folderId: String, widgetId: Int, heightDp: Int) -> Unit = { _, _, _ -> },
    val onSetFolderNowPlaying: (folderId: String, on: Boolean) -> Unit = { _, _ -> },
    val onSetAutoHeight: (on: Boolean) -> Unit = {},
    /** Trades two widgets' places in the order they were added in (#216). */
    val onSwapWidgets: (a: Int, b: Int) -> Unit = { _, _ -> },
)

/** An add item's label, or why it is switched off. */
@Composable
internal fun addWidgetLabel(canAdd: Boolean, @StringRes label: Int): String =
    if (canAdd) stringResource(label) else stringResource(R.string.widget_limit_reached, MAX_STACKED_WIDGETS)

/** Whether [widgetId] is Victoria's own clock, the one widget that can size itself to fit. */
fun isVictoriaClock(context: Context, widgetId: Int): Boolean =
    widgetId > 0 && runCatching {
        AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider ==
            ClockWidgetProvider.componentName(context)
    }.getOrDefault(false)

/**
 * The home screen's widget area: one widget on screen at a time, swiped between, or with
 * [stacked] all of them one under another.
 *
 * Every page shares [heightDp] rather than carrying its own, so swiping never moves the
 * favorites underneath — a widget that changed the layout of the rest of the screen as it
 * scrolled past would be far more distracting than the widget itself.
 */
@Composable
fun WidgetSlot(
    widgetIds: List<Int>,
    heightDp: Int,
    stacked: Boolean,
    /**
     * Victoria's clock takes the height of what it shows rather than [heightDp] (#146), so an
     * empty agenda is not a gap. Every other widget keeps [heightDp]: none of them says how tall
     * its content is.
     */
    autoHeight: Boolean,
    onEditLayout: () -> Unit,
    actions: WidgetSlotActions,
    /** Bumped when HOME is pressed on a home screen already showing, so the stack goes back. */
    homeIntentTick: Int,
    modifier: Modifier = Modifier,
    /** Set to offer taking a widget out to a place of its own on the home screen (#208). */
    onPlaceAlone: ((Int) -> Unit)? = null,
    /** Set on a widget in a place of its own, to put it back with the others. */
    onPlaceWithOthers: ((Int) -> Unit)? = null,
    /** Offers moving a widget past its neighbors (#216). */
    reorderable: Boolean = false,
    /** False at the widget limit, where a widget picked and set up would only be thrown away. */
    canAdd: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var menuForId by remember { mutableStateOf(-1) }
    val density = LocalDensity.current
    // Read by the empty box's tap, which outlives the value it was first composed with.
    val latestCanAdd by rememberUpdatedState(canAdd)

    fun openMenu(widgetId: Int, x: Float, y: Float) {
        menuForId = widgetId
        menuOffset = with(density) { DpOffset(x.toDp(), y.toDp()) }
        menuExpanded = true
    }

    // Each clock's own content height, as it last measured. The set height is left alone rather
    // than used as a floor: a floor kept the very gap this is here to close, and the value is
    // still there for whenever auto is turned off.
    val fitted = remember { mutableStateMapOf<Int, Int>() }
    fun pageHeight(id: Int): Int = if (autoHeight) fitted[id] ?: heightDp else heightDp
    fun fitTo(id: Int): ((Int) -> Unit)? = if (autoHeight) ({ h -> fitted[id] = h }) else null
    // Swiped pages still share one height, the tallest, so a swipe never moves the favorites.
    val slotHeight = when {
        widgetIds.isEmpty() -> heightDp
        stacked -> widgetIds.sumOf { pageHeight(it) }
        else -> widgetIds.maxOf { pageHeight(it) }
    }
    Box(modifier = modifier.height(slotHeight.dp)) {
        if (stacked && widgetIds.isNotEmpty()) {
            Column(Modifier.fillMaxSize()) {
                widgetIds.forEach { id ->
                    key(id) {
                        Box(Modifier.fillMaxWidth().height(pageHeight(id).dp)) {
                            WidgetPage(
                                widgetId = id,
                                onPressAndHold = { x, y -> openMenu(id, x, y) },
                                onContentHeight = fitTo(id),
                            )
                        }
                    }
                }
            }
        } else if (widgetIds.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { if (latestCanAdd) actions.onAddWidget() },
                            onLongPress = { offset -> openMenu(-1, offset.x, offset.y) },
                        )
                    },
                color = Color.Black.copy(alpha = 0.25f),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White)
                    Text(addWidgetLabel(canAdd, R.string.widget_add), color = Color.White.copy(alpha = 0.8f))
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { widgetIds.size })
            // HOME means the home screen as you left it set up, not as you last flicked
            // through it. Animated rather than snapped: the screen is in front of you when it
            // happens, and a stack that jumps has nothing to say about where it went.
            LaunchedEffect(homeIntentTick) {
                if (homeIntentTick > 0 && pagerState.currentPage != 0) {
                    pagerState.animateScrollToPage(0)
                }
            }
            HorizontalPager(
                state = pagerState,
                // Keyed by widget id so adding or removing one doesn't rebuild every host
                // view; neighbors stay alive so a swipe doesn't land on a blank page.
                key = { widgetIds[it] },
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val id = widgetIds[page]
                WidgetPage(
                    widgetId = id,
                    onPressAndHold = { x, y -> openMenu(id, x, y) },
                    onContentHeight = fitTo(id),
                )
            }

            if (widgetIds.size > 1) {
                // Only worth showing while there is something to say; they fade out rather
                // than sitting permanently on top of somebody's clock.
                var dotsVisible by remember { mutableStateOf(false) }
                LaunchedEffect(pagerState.isScrollInProgress) {
                    if (pagerState.isScrollInProgress) {
                        dotsVisible = true
                    } else {
                        delay(DOTS_LINGER_MS)
                        dotsVisible = false
                    }
                }
                val dotsAlpha by animateFloatAsState(
                    targetValue = if (dotsVisible) 1f else 0f,
                    label = "widgetDots",
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .graphicsLayer { alpha = dotsAlpha },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(widgetIds.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    color = Color.White.copy(alpha = if (index == pagerState.currentPage) 0.9f else 0.35f),
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
        }

        TouchAnchoredMenu(expanded = menuExpanded, offset = menuOffset, onDismissRequest = { menuExpanded = false }) {
            val id = menuForId
            if (id > 0) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_app_info)) },
                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onAppInfo(id) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_layout)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menuExpanded = false; onEditLayout() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_change_settings)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onWidgetSettings(id) },
                )
                onPlaceAlone?.let { place ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.widget_place_alone)) },
                        leadingIcon = { Icon(Icons.Filled.OpenWith, contentDescription = null) },
                        onClick = { menuExpanded = false; place(id) },
                    )
                }
                onPlaceWithOthers?.let { place ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.widget_place_with_others)) },
                        leadingIcon = { Icon(Icons.Filled.OpenWith, contentDescription = null) },
                        onClick = { menuExpanded = false; place(id) },
                    )
                }
                val index = widgetIds.indexOf(id)
                if (reorderable && index > 0) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (stacked) R.string.widget_move_up else R.string.widget_move_left)) },
                        leadingIcon = {
                            Icon(
                                if (stacked) Icons.Filled.ArrowUpward else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                            )
                        },
                        onClick = { menuExpanded = false; actions.onSwapWidgets(id, widgetIds[index - 1]) },
                    )
                }
                if (reorderable && index >= 0 && index < widgetIds.lastIndex) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (stacked) R.string.widget_move_down else R.string.widget_move_right)) },
                        leadingIcon = {
                            Icon(
                                if (stacked) Icons.Filled.ArrowDownward else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                            )
                        },
                        onClick = { menuExpanded = false; actions.onSwapWidgets(id, widgetIds[index + 1]) },
                    )
                }
                DropdownMenuItem(
                    text = { Text(addWidgetLabel(canAdd, R.string.widget_add_another)) },
                    enabled = canAdd,
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onAddWidget() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_remove_this)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onRemoveWidget(id) },
                )
            } else {
                DropdownMenuItem(
                    text = { Text(addWidgetLabel(canAdd, R.string.widget_add)) },
                    enabled = canAdd,
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = { menuExpanded = false; actions.onAddWidget() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_layout)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menuExpanded = false; onEditLayout() },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_open_settings)) },
                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                onClick = { menuExpanded = false; actions.onOpenSettings() },
            )
        }
    }
}

/** One hosted widget. [onLongPress] carries the press position in this page's local pixels. */
@Composable
internal fun WidgetPage(
    widgetId: Int,
    onPressAndHold: (x: Float, y: Float) -> Unit,
    /** Given, the page measures its content's own height and reports it here, in dp. */
    onContentHeight: ((Int) -> Unit)? = null,
) {
    val context = LocalContext.current
    val app = context.applicationContext as VictoriaApp
    val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
    val providerInfo: AppWidgetProviderInfo? = remember(widgetId) {
        if (widgetId > 0) appWidgetManager.getAppWidgetInfo(widgetId) else null
    }
    val density = LocalDensity.current
    var slotSizeDp by remember { mutableStateOf(0 to 0) }
    var reportedSizeDp by remember(widgetId) { mutableStateOf(0 to 0) }

    if (providerInfo == null) {
        // The provider is gone — its app was uninstalled or disabled. Draw something that
        // still takes a long press, or this page is a blank gap with no way to remove it.
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .pointerInput(widgetId) {
                    detectTapGestures(onLongPress = { offset -> onPressAndHold(offset.x, offset.y) })
                },
            color = Color.Black.copy(alpha = 0.25f),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(stringResource(R.string.widget_unavailable), color = Color.White.copy(alpha = 0.8f))
            }
        }
        return
    }

    // A real long-press (finger held still) opens the edit menu; an ordinary tap or drag
    // still reaches the widget's own view untouched — see LongPressFrameLayout.
    val fits = onContentHeight != null && providerInfo.provider == ClockWidgetProvider.componentName(context)
    // The container reports how tall the clock's content is, and the slot takes that height.
    val latestOnContentHeight by rememberUpdatedState(onContentHeight)
    val containerRef = remember { arrayOfNulls<LongPressFrameLayout>(1) }
    // Where this widget is, for the edge strip to pass on a tap that lands on both (#185).
    val placedKey = remember { Any() }
    DisposableEffect(placedKey) { onDispose { app.hostedWidgets.remove(placedKey) } }
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { app.hostedWidgets.place(placedKey, it) { containerRef[0] } }
            .onSizeChanged { size ->
                slotSizeDp = with(density) { size.width.toDp().value.toInt() to size.height.toDp().value.toInt() }
            }
            .claimsVerticalScroll { containerRef[0] },
        factory = { ctx ->
            // A widget draws with code from the app that provides it, and one that throws on
            // the way up would otherwise take the launcher down with it — leaving a home
            // screen that crashes on sight and no obvious way back. An empty slot is a poor
            // widget but it is still a home screen.
            // createView already binds the id to the view; calling setAppWidget after it is
            // not a second helping of the same thing — see the update block.
            val hostView = runCatching {
                app.widgetHost.createView(ctx, widgetId, providerInfo)
            }.getOrNull()
            LongPressFrameLayout(ctx).apply {
                hostView?.let { addView(it) }
                onLongPress = { x, y -> onPressAndHold(x, y) }
                containerRef[0] = this
            }
        },
        update = { container ->
            val hostView = container.getChildAt(0) as? AppWidgetHostView
            // Deliberately not calling setAppWidget here any more, and this is the whole of
            // issue #80. It does not merely restate which widget this is: it resets the view
            // to the provider's initial layout, throwing away whatever the widget has since
            // drawn. A widget whose content arrives on its own schedule — a calendar agenda
            // and anything else backed by a collection — was being wiped back to its loading
            // state on every recomposition, and settled on "Can't show content" because it
            // never got to finish. A widget that draws once from a plain RemoteViews survived
            // it, which is why some worked and some did not.
            //
            // Widgets lay themselves out for the size they were *told*, not the size of the
            // view; without this they render for some other size and get clipped.
            //
            // Pass the widget's existing options rather than an empty Bundle — a blank one
            // replaces them outright, dropping the size hints (and on Android 12+ the size
            // list) that responsive widgets pick their layout from, which is how a widget
            // ends up drawing half its text. Only report real changes, since this ran on
            // every recomposition.
            val (wDp, hDp) = slotSizeDp
            if (hostView != null && wDp > 0 && hDp > 0 && slotSizeDp != reportedSizeDp) {
                reportedSizeDp = slotSizeDp
                val options = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }
                    .getOrNull() ?: Bundle()
                hostView.updateAppWidgetSize(options, wDp, hDp, wDp, hDp)
            }
            container.onLongPress = { x, y -> onPressAndHold(x, y) }
            container.onNaturalHeight = if (fits) {
                { px -> latestOnContentHeight?.invoke(with(density) { px.toDp().value.roundToInt() }) }
            } else {
                null
            }
        },
    )
}

/**
 * Gives a widget that scrolls its up-and-down drags, before the home screen can take them for
 * opening the app list or pulling down the shade.
 *
 * Watched in the Initial pass, which reaches this before the home screen's own drag sees the
 * move. The widget's view only hears of a move after that, and a fast swipe covers the home
 * screen's whole touch slop in its first move — by the time the view could claim it, the
 * home screen already had.
 *
 * Claimed at half a slop and only for up and down. Sideways is never claimed, so the pager
 * keeps it, and a widget with nothing to scroll is never claimed for either. Until a claim is
 * made every move is another chance to read the direction: twelve pixels in, a thumb that
 * has just come down to carry on scrolling is mostly noise. And read with a margin rather
 * than by a hair, or the same wobble claims a sideways swipe before the pager can have it.
 */
private fun Modifier.claimsVerticalScroll(container: () -> LongPressFrameLayout?): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val view = container() ?: return@awaitEachGesture
            if (!view.hasScrollableContent()) return@awaitEachGesture
            val decisionSlop = viewConfiguration.touchSlop / 2f
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                    .firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = abs(change.position.x - down.position.x)
                val dy = abs(change.position.y - down.position.y)
                if (dy > decisionSlop && dy > dx * DIRECTION_MARGIN) {
                    view.claimScroll()
                    break
                }
            }
        }
    }
