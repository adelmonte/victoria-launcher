// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import java.io.ByteArrayInputStream
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.media.NotificationCountBus
import dev.victorialauncher.media.conversationKey
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.IconShape
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Per-app icon overrides are stored either as a gallery `content://` URI or as `pack:<pkg>:<drawable>`. */
const val ICON_PACK_OVERRIDE_PREFIX = "pack:"

fun encodePackOverride(packPackage: String, drawableName: String) =
    "$ICON_PACK_OVERRIDE_PREFIX$packPackage:$drawableName"

/**
 * Icons are rasterised once and cached. They used to be drawn by handing a Drawable to an
 * ImageView through AndroidView, which meant inflating a real Android View per row — far too
 * expensive for a list that rebuilds while scrubbing.
 *
 * The cache is bounded by *bytes*, not entry count. A fixed count is the wrong unit here: the
 * cache key includes the rasterised pixel size, so moving the icon-size slider adds a whole
 * new generation of bitmaps rather than replacing the old one, and at 96dp on a dense screen
 * a single icon is ~450 KB. Sizing by bytes against the heap keeps that bounded no matter how
 * many apps are installed or how large the icons are set.
 */
private object IconCache {
    private val cache = object : LruCache<String, ImageBitmap>(maxSizeKb()) {
        // Reported in KB so the running total cannot overflow an Int.
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    private fun maxSizeKb(): Int {
        val heapKb = Runtime.getRuntime().maxMemory() / 1024L
        return (heapKb / 8L).toInt().coerceIn(4 * 1024, 96 * 1024)
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, value: ImageBitmap) = cache.put(key, value)

    /**
     * Dropped wholesale when a package is added, removed or changed: an app that ships a new
     * icon in an update keeps none of the key's components, so nothing else would invalidate
     * the stale bitmap.
     */
    fun clear() {
        cache.evictAll()
        // An update that changes the icon changes its color too.
        clearIconColors()
        generation.value++
    }

    /**
     * Bumped on every clear, so the warm pass can run again. It used to run only when the
     * list of apps changed, and most clears leave the list as it was — an app publishing new
     * shortcuts clears it — so the next open drew every icon mid-scroll (#119).
     */
    val generation = MutableStateFlow(0)
}

fun clearIconCache() = IconCache.clear()

/** Changes whenever the icon cache has been emptied. */
val iconCacheGeneration: StateFlow<Int> get() = IconCache.generation

// The class name is in here for the rows whose key alone cannot tell two pictures apart: the
// private-space row keeps one key across locking and unlocking, and the padlock it draws is
// not the same picture either side of that. For an app it is what the key already says.
private fun iconCacheKey(
    app: AppInfo,
    iconPack: String?,
    override: String?,
    px: Int,
    style: IconStyle,
) = "${app.key}|${app.componentName.className}|$iconPack|$override|$px|${style.shape}|${style.themed}|${style.background}"

/** Everything about how an icon is drawn that is not the icon itself. */
@Immutable
data class IconStyle(
    val shape: IconShape,
    val themed: Boolean,
    val background: Int,
    val foreground: Int,
)

/**
 * Decode every app's icon ahead of time, off the main thread. Without this the first open of
 * the A-Z list rasterises a screenful of icons synchronously during composition, which is
 * what made it take a beat to appear.
 *
 * Work is fanned out across the dispatcher rather than run one icon at a time, and
 * [priorityKeys] (favorites and folder members) go first so the home screen is covered before
 * the long tail of everything else installed.
 */
suspend fun warmIconCache(
    context: Context,
    apps: List<AppInfo>,
    iconPack: String?,
    overrides: Map<String, String>,
    px: Int,
    style: IconStyle,
    priorityKeys: Set<String> = emptySet(),
) {
    if (px <= 0 || apps.isEmpty()) return
    val victoriaApp = context.applicationContext as VictoriaApp

    fun warm(app: AppInfo) {
        val override = overrides[app.key]
        val styled = override == null && iconPack == null
        val own = if (styled) style else style.copy(shape = IconShape.SYSTEM, themed = false)
        val key = iconCacheKey(app, iconPack, override, px, own)
        if (IconCache.get(key) != null) return
        runCatching {
            val drawable = resolveDrawable(context, victoriaApp, app, iconPack, override)
            val bitmap = renderIcon(drawable, px, own.shape, own.themed, own.background, own.foreground)
            IconCache.put(key, bitmap.asImageBitmap())
        }
    }

    val (first, rest) = apps.partition { it.key in priorityKeys }
    // Explicitly off the caller's dispatcher: this is invoked from a LaunchedEffect, which
    // runs on Main, and coroutineScope/async would inherit it.
    withContext(Dispatchers.Default) {
        for (group in listOf(first, rest)) {
            if (group.isEmpty()) continue
            group.chunked(CHUNK_SIZE)
                .map { chunk -> async { chunk.forEach(::warm) } }
                .awaitAll()
        }
    }
}

/** Big enough that per-task overhead stays negligible against a drawable decode. */
private const val CHUNK_SIZE = 16

/**
 * Icon pack and per-app overrides, provided once for the whole tree. Collecting these flows
 * inside AppIcon meant every visible row started two DataStore collections of its own — with
 * a screenful of rows that is dozens of disk-backed collectors spun up the moment the list
 * appears, each resolving its icon twice (once for the initial value, once for the real one).
 */
@Immutable
data class IconConfig(
    val pack: String?,
    val overrides: Map<String, String>,
    /** False draws no icons at all, for people who want the list to be nothing but names. */
    val showIcons: Boolean,
    /** Draw each app as a dot in its icon's dominant colour rather than the icon itself. */
    val dots: Boolean,
    /** Draw the monochrome layer, tinted, instead of the app's own colors. */
    val themed: Boolean,
    /** Whether an app showing notifications is badged with how many. */
    val notificationBadges: Boolean,
    /** Whether a home screen app lists its newest notifications under its name. */
    val notificationPreviews: Boolean,
    val notificationTextSp: Int,
    /** What the count is drawn in; null for the theme's accent. */
    val badgeColor: Int?,
    val shape: IconShape,
    val popupShowNotifications: Boolean = FeatureDefaults.POPUP_SHOW_NOTIFICATIONS,
    val popupShowShortcuts: Boolean = true,
    val popupShowActions: Boolean = FeatureDefaults.POPUP_SHOW_ACTIONS,
    val popupShowFavorite: Boolean = true,
    val popupShowEdit: Boolean = true,
    val popupShowAppInfo: Boolean = true,
    val popupShowMoveFolder: Boolean = true,
    val popupShowHide: Boolean = true,
    val notificationDigest: Boolean = FeatureDefaults.NOTIFICATION_DIGEST,
    /** Draw Now Playing only while something is playing. */
    val nowPlayingOnlyLive: Boolean = FeatureDefaults.NOW_PLAYING_ONLY_LIVE,
    /** A reply button beside notification text that accepts one. */
    val notificationLineReply: Boolean = FeatureDefaults.NOTIFICATION_LINE_REPLY,
    /** Swiping a folder lists its apps. */
    val folderSwipeMenu: Boolean = FeatureDefaults.FOLDER_SWIPE_MENU,
    /** No more than [dev.victorialauncher.data.MAX_STACKED_WIDGETS] widgets a stack. */
    val limitWidgets: Boolean = FeatureDefaults.LIMIT_WIDGETS,
)

val LocalIconConfig = staticCompositionLocalOf {
    IconConfig(
        pack = null,
        overrides = emptyMap(),
        showIcons = true,
        dots = FeatureDefaults.DOTS_MODE,
        themed = false,
        notificationBadges = false,
        notificationPreviews = false,
        notificationTextSp = 12,
        badgeColor = null,
        shape = IconShape.SYSTEM,
        popupShowNotifications = FeatureDefaults.POPUP_SHOW_NOTIFICATIONS,
        popupShowShortcuts = true,
        popupShowActions = FeatureDefaults.POPUP_SHOW_ACTIONS,
        popupShowFavorite = true,
        popupShowEdit = true,
        popupShowAppInfo = true,
        popupShowMoveFolder = true,
        popupShowHide = true,
        notificationDigest = FeatureDefaults.NOTIFICATION_DIGEST,
        nowPlayingOnlyLive = FeatureDefaults.NOW_PLAYING_ONLY_LIVE,
        notificationLineReply = FeatureDefaults.NOTIFICATION_LINE_REPLY,
        folderSwipeMenu = FeatureDefaults.FOLDER_SWIPE_MENU,
        limitWidgets = FeatureDefaults.LIMIT_WIDGETS,
    )
}

@Composable
fun AppIcon(app: AppInfo, sizeDp: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val victoriaApp = context.applicationContext as VictoriaApp
    val config = LocalIconConfig.current
    // Nothing drawn and no space taken, so rows close up rather than leaving a hole. Except
    // for a dot beside the name while the app has notifications, or a list with no icons
    // could never show the count at all (#121).
    if (!config.showIcons) {
        if (notificationBadgeCount(app) > 0) {
            Box(
                modifier
                    .padding(horizontal = 6.dp)
                    .size(8.dp)
                    .background(badgeFill(), CircleShape)
            )
        }
        return
    }
    if (config.dots) {
        DotIcon(app, sizeDp, modifier)
        return
    }
    val iconPackPackage = config.pack
    val overrideValue = config.overrides[app.key]
    val px = with(LocalDensity.current) { sizeDp.dp.roundToPx() }.coerceAtLeast(1)

    // An override or an icon pack is a picture the user chose; neither is an adaptive icon
    // with layers to tint or a safe zone to cut into, so styling only applies to what the app
    // itself supplies.
    val styled = overrideValue == null && iconPackPackage == null
    val scheme = MaterialTheme.colorScheme
    val style = IconStyle(
        shape = if (styled) config.shape else IconShape.SYSTEM,
        themed = styled && config.themed,
        background = scheme.primaryContainer.toArgb(),
        foreground = scheme.onPrimaryContainer.toArgb(),
    )

    val cacheKey = iconCacheKey(app, iconPackPackage, overrideValue, px, style)
    val bitmap: ImageBitmap? = remember(cacheKey) {
        IconCache.get(cacheKey) ?: runCatching {
            val drawable = resolveDrawable(context, victoriaApp, app, iconPackPackage, overrideValue)
            renderIcon(drawable, px, style.shape, style.themed, style.background, style.foreground)
                .asImageBitmap()
                .also { IconCache.put(cacheKey, it) }
        }.getOrNull()
    }

    // Badged rather than drawn into the bitmap: the count changes while the icon does not, and
    // baking it in would throw away the cached icon every time a notification arrived.
    val badge = notificationBadgeCount(app)
    Box(modifier = modifier.size(sizeDp.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = app.label,
                modifier = Modifier.size(sizeDp.dp),
                // Greyed at draw time rather than in the bitmap, so the cached icon is the same
                // one before and after the app comes back.
                colorFilter = if (app.unavailable) GreyedOut else null,
                alpha = if (app.unavailable) 0.6f else 1f,
            )
        }
        if (badge > 0) NotificationBadge(badge, sizeDp, Modifier.align(Alignment.TopEnd))
    }
}

/**
 * The app as one dot in its icon's dominant colour, in place of the icon (#dots mode).
 *
 * The colour is read from the icon off the main thread and cached with it, so a screenful of
 * dots is one pass over icons that the color key already read, not a second. The dot is drawn
 * inside the icon's own box, so labels and alignment do not move when the mode is switched on.
 */
@Composable
private fun DotIcon(app: AppInfo, sizeDp: Int, modifier: Modifier) {
    val context = LocalContext.current
    val config = LocalIconConfig.current
    val override = config.overrides[app.key]
    val generation by iconCacheGeneration.collectAsState()
    // Read straight away when it is already known, or a row scrolling into view flashes grey.
    val cached = remember(app.key, app.componentName.className, config.pack, override, generation) {
        cachedDotColorArgb(app, config.pack, override)
    }
    val argb by produceState(
        initialValue = cached ?: UNKNOWN_DOT_ARG,
        app.key,
        app.componentName.className,
        config.pack,
        override,
        generation,
    ) {
        value = cached ?: withContext(Dispatchers.Default) {
            runCatching { dotColorArgb(context, app, config.pack, override) }
                .getOrDefault(UNKNOWN_DOT_ARG)
        }
    }
    val badge = notificationBadgeCount(app)
    Box(modifier = modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size((sizeDp * 0.52f).dp)
                // Named as the icon it stands in for, or with labels off it is announced as nothing.
                .semantics { contentDescription = app.label }
                .background(Color(if (app.unavailable) unavailableDotArgb(argb) else argb), CircleShape)
        )
        if (badge > 0) NotificationBadge(badge, sizeDp, Modifier.align(Alignment.TopEnd))
    }
}

/** A neutral grey until the icon's own colour has been read. */
private val UNKNOWN_DOT_ARG = 0xFF9E9E9E.toInt()

private val GreyedOut = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
/**
 * How many notifications to show on this app, or zero for none.
 *
 * Zero whenever the setting is off or the listener is not connected, so nothing is drawn from
 * a count that is only as current as the last time the service was alive.
 */
@Composable
private fun notificationBadgeCount(app: AppInfo): Int = notificationBadgeCount(listOf(app))

/** The same, summed over [apps]: a closed folder's count is its members' (#181). */
@Composable
internal fun notificationBadgeCount(apps: List<AppInfo>): Int {
    if (!LocalIconConfig.current.notificationBadges) return 0
    val counts by NotificationCountBus.counts.collectAsState()
    val byConversation by NotificationCountBus.conversationCounts.collectAsState()
    val pinned by NotificationCountBus.pinnedConversations.collectAsState()
    return apps.sumOf { app ->
        // A pinned chat counts its own messages, and the app's badge leaves them out (#181).
        if (app.kind == EntryKind.SHORTCUT) {
            val id = app.shortcutId ?: return@sumOf 0
            return@sumOf byConversation[conversationKey(app.packageName, id)] ?: 0
        }
        val total = counts[app.componentName.packageName] ?: 0
        val prefix = app.packageName + "/"
        val elsewhere = pinned.sumOf { if (it.startsWith(prefix)) byConversation[it] ?: 0 else 0 }
        (total - elsewhere).coerceAtLeast(0)
    }
}

/**
 * The count, in a filled circle at the icon's top corner.
 *
 * Sized from the icon rather than fixed, so it stays in proportion at every icon size the
 * launcher offers. Anything past nine is drawn as 9+: the circle is the signal, and a
 * three-digit number in it is unreadable at any size an icon is drawn at.
 */
@Composable
internal fun NotificationBadge(count: Int, iconSizeDp: Int, modifier: Modifier = Modifier) {
    val diameter = (iconSizeDp * 0.42f).dp.coerceIn(14.dp, 22.dp)
    val fill = badgeFill()
    val custom = LocalIconConfig.current.badgeColor != null
    Box(
        modifier = modifier
            .size(diameter)
            .background(fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 9) "9+" else count.toString(),
            // A chosen color can be anything, so the number goes dark or light against it.
            color = when {
                !custom -> MaterialTheme.colorScheme.onPrimary
                fill.luminance() > 0.5f -> Color.Black
                else -> Color.White
            },
            fontSize = (diameter.value * 0.55f).sp,
            lineHeight = (diameter.value * 0.55f).sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun badgeFill(): Color =
    LocalIconConfig.current.badgeColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

/**
 * Resolves an icon override — an icon-pack drawable or a picture from the gallery — for
 * either an app or a folder. Both use the same encoding on purpose, so a folder can take any
 * icon an app can.
 */
internal fun decodeIconOverride(
    context: Context,
    victoriaApp: VictoriaApp,
    override: String?,
): Drawable? = when {
    override == null -> null

    override.startsWith(ICON_PACK_OVERRIDE_PREFIX) -> {
        val body = override.removePrefix(ICON_PACK_OVERRIDE_PREFIX)
        val split = body.lastIndexOf(':')
        if (split <= 0) {
            null
        } else {
            victoriaApp.iconPackRepository.loadPackDrawable(
                body.substring(0, split),
                body.substring(split + 1),
            )
        }
    }

    else -> runCatching {
        val uri = Uri.parse(override)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
        if (context.contentResolver.getType(uri) == "image/svg+xml" || looksLikeSvg(bytes)) {
            renderSvg(context, bytes)
        } else {
            Drawable.createFromStream(ByteArrayInputStream(bytes), uri.toString())
        }
    }.getOrNull()
}

/** Android draws no SVG of its own, and an icon downloaded from the web is usually one (#211). */
private fun looksLikeSvg(bytes: ByteArray): Boolean =
    String(bytes, 0, minOf(bytes.size, 1024), Charsets.UTF_8).contains("<svg", ignoreCase = true)

private fun renderSvg(context: Context, bytes: ByteArray): Drawable? {
    val svg = SVG.getFromInputStream(ByteArrayInputStream(bytes))
    // Without a viewBox it would be drawn at its own stated size, not scaled to the bitmap.
    if (svg.documentViewBox == null && svg.documentWidth > 0 && svg.documentHeight > 0) {
        svg.setDocumentViewBox(0f, 0f, svg.documentWidth, svg.documentHeight)
    }
    val bitmap = Bitmap.createBitmap(SVG_ICON_PX, SVG_ICON_PX, Bitmap.Config.ARGB_8888)
    svg.renderToCanvas(
        Canvas(bitmap),
        RenderOptions().viewPort(0f, 0f, SVG_ICON_PX.toFloat(), SVG_ICON_PX.toFloat()),
    )
    return BitmapDrawable(context.resources, bitmap)
}

/** Big enough for the largest icon size on a dense screen. */
private const val SVG_ICON_PX = 288

internal fun resolveDrawable(
    context: Context,
    victoriaApp: VictoriaApp,
    app: AppInfo,
    iconPackPackage: String?,
    overrideValue: String?,
): Drawable =
    decodeIconOverride(context, victoriaApp, overrideValue)
        ?: if (app.kind != EntryKind.APP) {
            // An icon pack is matched by component, and a shortcut carries its publisher's:
            // every bookmark would come back wearing the browser's icon instead of its own,
            // which is the one thing that tells two of them apart.
            victoriaApp.appRepository.loadIcon(app)
        } else {
            victoriaApp.iconPackRepository.getIcon(iconPackPackage, app.componentName) {
                victoriaApp.appRepository.loadIcon(app)
            }
        }