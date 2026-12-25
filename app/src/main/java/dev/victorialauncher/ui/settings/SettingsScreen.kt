// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.settings

import kotlinx.coroutines.flow.Flow
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.Prefs
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.victorialauncher.data.RecentAppsSource
import dev.victorialauncher.ui.applist.scrubEdgeInsetDp
import dev.victorialauncher.ui.applist.scrubBellDp
import dev.victorialauncher.ui.applist.scrubBubbleInsetDp
import dev.victorialauncher.ui.applist.stripSidesToKeepClear
import dev.victorialauncher.data.SCRUB_REACH_RANGE
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.offset
import dev.victorialauncher.ui.common.topBarInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import dev.victorialauncher.ui.theme.fontFamilyOf
import dev.victorialauncher.ui.theme.rememberWallpaperPalette
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import dev.victorialauncher.data.CrashLog
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import dev.victorialauncher.BuildConfig
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppFont
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.UsageWatcher
import dev.victorialauncher.data.AzStripVisibility
import dev.victorialauncher.data.IconShape
import dev.victorialauncher.data.EdgeSide
import dev.victorialauncher.data.RippleParams
import dev.victorialauncher.data.ScrubStyle
import dev.victorialauncher.data.ScrubBubbleShape
import dev.victorialauncher.data.EDGE_ZONE_INSET_RANGE
import dev.victorialauncher.data.HOLD_SCROLL_RANGE
import dev.victorialauncher.data.RECENT_SECTION_RANGE
import dev.victorialauncher.data.SECTION_TOP_RANGE
import dev.victorialauncher.data.FREQUENT_RANGE
import dev.victorialauncher.data.FavoritesSource
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.data.IconSide
import dev.victorialauncher.data.QuickLaunchSlot
import dev.victorialauncher.data.IconPackRepository
import dev.victorialauncher.data.TextColorMode
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.ui.common.IconPickerScreen
import dev.victorialauncher.ui.common.encodePackOverride
import dev.victorialauncher.ui.theme.toFontFamily
import dev.victorialauncher.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.victorialauncher.ui.theme.SHADOW_STRENGTH_RANGE
import dev.victorialauncher.ui.theme.ThemePreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    hiddenCount: Int,
    iconPacks: List<IconPackRepository.IconPackInfo>,
    iconPackPackage: String?,
    previewApp: AppInfo?,
    iconSizeDp: Int,
    labelSizeSp: Int,
    itemSpacingDp: Int,
    font: AppFont,
    hideStatusBar: Boolean,
    widgetsStacked: Boolean,
    hideStatusBarAppList: Boolean,
    dimWallpaperAlpha: Float,
    hapticsEnabled: Boolean,
    hapticsIgnoreSystem: Boolean,
    onSetHapticsIgnoreSystem: (Boolean) -> Unit,
    dimHomeAlpha: Float,
    showFavoriteLabels: Boolean,
    textColorMode: TextColorMode,
    textColorCustom: Int,
    dimColor: Int,
    allowRotation: Boolean,
    shortcutSwipe: ShortcutSwipe,
    fontFile: String?,
    iconShape: IconShape,
    themedIcons: Boolean,
    doubleTapToLock: Boolean,
    edgeSide: EdgeSide,
    scrubStyle: ScrubStyle,
    scrubBubbleShape: ScrubBubbleShape,
    scrubReachPercent: Int,
    rippleParams: RippleParams,
    azStripVisibility: AzStripVisibility,
    showAlphabet: Boolean,
    sortByUsage: Boolean,
    sortByIconColor: Boolean,
    appListSearch: Boolean,
    appListSearchBottom: Boolean,
    appListSearchHidden: Boolean,
    swipeUpOpensList: Boolean,
    swipeUpLabel: String? = null,
    onOpenSwipeUpPicker: () -> Unit = {},
    swipeDownLabel: String? = null,
    swipeDownIsShade: Boolean = true,
    onOpenSwipeDownPicker: () -> Unit = {},
    alignment: HomeAlignment,
    appListAlignment: HomeAlignment,
    iconSide: IconSide,
    nowPlayingEnabled: Boolean,
    nowPlayingListenerEnabled: Boolean,
    showAppIcons: Boolean,
    showFavoriteIcons: Boolean,
    onSetShowFavoriteIcons: (Boolean) -> Unit,
    showListHeaders: Boolean,
    onSetShowListHeaders: (Boolean) -> Unit,
    showSettingsRow: Boolean,
    onSetShowSettingsRow: (Boolean) -> Unit,
    edgeZoneBandOnly: Boolean,
    onSetEdgeZoneBandOnly: (Boolean) -> Unit,
    holdScroll: Boolean,
    onSetHoldScroll: (Boolean) -> Unit,
    stripFollowsPastEnds: Boolean,
    onSetStripFollowsPastEnds: (Boolean) -> Unit,
    releaseToLaunch: Boolean,
    onSetReleaseToLaunch: (Boolean) -> Unit,
    dimOthersScrubbing: Boolean,
    onSetDimOthersScrubbing: (Boolean) -> Unit,
    markWorkApps: Boolean,
    onSetMarkWorkApps: (Boolean) -> Unit,
    textShadow: Boolean,
    onSetTextShadow: (Boolean) -> Unit,
    textShadowStrength: Int,
    onSetTextShadowStrength: (Int) -> Unit,
    compactTapArea: Boolean,
    onSetCompactTapArea: (Boolean) -> Unit,
    stayAfterPrivateUnlock: Boolean,
    onSetStayAfterPrivateUnlock: (Boolean) -> Unit,
    privateSpaceSection: Boolean,
    onSetPrivateSpaceSection: (Boolean) -> Unit,
    foldersInAppList: Boolean,
    onSetFoldersInAppList: (Boolean) -> Unit,
    foldersAtTop: Boolean,
    onSetFoldersAtTop: (Boolean) -> Unit,
    hideFolderApps: Boolean,
    onSetHideFolderApps: (Boolean) -> Unit,
    closeListFolders: Boolean,
    onSetCloseListFolders: (Boolean) -> Unit,
    recentSection: Boolean,
    onSetRecentSection: (Boolean) -> Unit,
    recentSectionCount: Int,
    onSetRecentSectionCount: (Int) -> Unit,
    edgeZoneInsetDp: Int,
    onSetEdgeZoneInsetDp: (Int) -> Unit,
    edgeZoneInsetAuto: Boolean,
    onSetEdgeZoneInsetAuto: (Boolean) -> Unit,
    webSearchFallback: Boolean,
    onSetWebSearchFallback: (Boolean) -> Unit,
    swipeUpOpensSearch: Boolean,
    onSetSwipeUpOpensSearch: (Boolean) -> Unit,
    holdScrollSpeed: Int,
    onSetHoldScrollSpeed: (Int) -> Unit,
    notificationBadges: Boolean,
    onSetNotificationBadges: (Boolean) -> Unit,
    notificationPreviews: Boolean,
    onSetNotificationPreviews: (Boolean) -> Unit,
    notificationTextSp: Int,
    onSetNotificationTextSp: (Int) -> Unit,
    notificationBadgeColor: Int?,
    onSetNotificationBadgeColor: (Int?) -> Unit,
    sectionTopPercent: Int,
    onSetSectionTopPercent: (Int) -> Unit,
    closeFolderOnLaunch: Boolean,
    azClearOfWidgets: Boolean,
    oneFolderOpen: Boolean,
    hideNavBar: Boolean,
    onSetCloseFolderOnLaunch: (Boolean) -> Unit,
    onSetAzClearOfWidgets: (Boolean) -> Unit,
    onSetOneFolderOpen: (Boolean) -> Unit,
    onSetHideNavBar: (Boolean) -> Unit,
    favoritesSource: FavoritesSource,
    onSetFavoritesSource: (FavoritesSource) -> Unit,
    frequentCount: Int,
    onSetFrequentCount: (Int) -> Unit,
    onSetIconPack: (String?) -> Unit,
    onSetShowAppIcons: (Boolean) -> Unit,
    onSetIconSize: (Int) -> Unit,
    onSetLabelSize: (Int) -> Unit,
    onSetItemSpacing: (Int) -> Unit,
    onSetFont: (AppFont) -> Unit,
    statusBarPeekSeconds: Int,
    onSetHideStatusBar: (Boolean) -> Unit,
    onSetWidgetsStacked: (Boolean) -> Unit,
    onSetHideStatusBarAppList: (Boolean) -> Unit,
    onSetStatusBarPeekSeconds: (Int) -> Unit,
    onSetDimWallpaper: (Float) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetDimHome: (Float) -> Unit,
    onSetShowFavoriteLabels: (Boolean) -> Unit,
    onSetTextColorMode: (TextColorMode) -> Unit,
    onSetTextColorCustom: (Int) -> Unit,
    onSetDimColor: (Int) -> Unit,
    onSetAllowRotation: (Boolean) -> Unit,
    onSetShortcutSwipe: (ShortcutSwipe) -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onPickFontFile: (Uri) -> Unit,
    onSetIconShape: (IconShape) -> Unit,
    onSetThemedIcons: (Boolean) -> Unit,
    onSetDoubleTapToLock: (Boolean) -> Unit,
    edgeZoneWidthDp: Int,
    onSetEdgeSide: (EdgeSide) -> Unit,
    onSetScrubStyle: (ScrubStyle) -> Unit,
    onSetScrubBubbleShape: (ScrubBubbleShape) -> Unit,
    onSetScrubReachPercent: (Int) -> Unit,
    onSetRippleParams: (RippleParams) -> Unit,
    onSetEdgeZoneWidth: (Int) -> Unit,
    onSetAzStripVisibility: (AzStripVisibility) -> Unit,
    onSetShowAlphabet: (Boolean) -> Unit,
    onSetSortByUsage: (Boolean) -> Unit,
    onSetSortByIconColor: (Boolean) -> Unit,
    onSetSwipeUpOpensList: (Boolean) -> Unit,
    onSetAppListSearch: (Boolean) -> Unit,
    onSetAppListSearchBottom: (Boolean) -> Unit,
    onSetAppListSearchHidden: (Boolean) -> Unit,
    quickLaunchLeftLabel: String?,
    quickLaunchRightLabel: String?,
    onOpenQuickLaunchPicker: (QuickLaunchSlot) -> Unit,
    cornerButtonLabel: String?,
    onOpenCornerPicker: () -> Unit,
    autoKeyboard: Boolean,
    onSetAutoKeyboard: (Boolean) -> Unit,
    lastLetterToLine: Boolean,
    onSetLastLetterToLine: (Boolean) -> Unit,
    onSetAlignment: (HomeAlignment) -> Unit,
    onSetAppListAlignment: (HomeAlignment) -> Unit,
    onSetIconSide: (IconSide) -> Unit,
    onSetNowPlayingEnabled: (Boolean) -> Unit,
    shadeGestureReady: Boolean,
    lockGestureReady: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPage: (String) -> Unit,
    /** Whether this launcher is the one the system opens on HOME. */
    isDefaultLauncher: Boolean,
    onOpenHomeSettings: () -> Unit,
    frequentExcludedCount: Int,
    /** Only meaningful while the favorites are the computed ones. */
    frequentExcludedVisible: Boolean,
    onOpenFrequentExcluded: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val context = LocalContext.current
    // The strip mirror preference is read and written here instead of being passed in as a
    // value and a setter: that would push the settings route over the JVM's 64 KB method-size
    // limit.
    val app = context.applicationContext as VictoriaApp
    val scope = rememberCoroutineScope()
    val stripMirror by app.prefs.stripMirror.collectAsState(initial = false)
    val searchBoxOnly by app.prefs.searchBoxOnly.collectAsState(initial = FeatureDefaults.SEARCH_BOX_ONLY)
    val voiceSongButtons by app.prefs.voiceSongButtons.collectAsState(initial = FeatureDefaults.VOICE_SONG_BUTTONS)
    val tagsEnabled by app.prefs.tagsEnabled.collectAsState(initial = FeatureDefaults.TAGS_ENABLED)
    val tagRowsEnabled by app.prefs.tagRowsEnabled.collectAsState(initial = FeatureDefaults.TAG_ROWS_ENABLED)
    val tagSuggestionsEnabled by app.prefs.tagSuggestionsEnabled.collectAsState(initial = FeatureDefaults.TAG_SUGGESTIONS_ENABLED)
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }

    // A width in dp means nothing until you see it against the screen it is measured on, so
    // adjusting it paints the zone down the edges it would actually occupy. It fades out on
    // its own rather than needing dismissing.
    var edgePreviewShown by remember { mutableStateOf(false) }
    // Driven by the act of adjusting, not by the value. Keyed on the value it also fired on
    // first composition, and again when the stored setting arrived and replaced the initial
    // one — so opening settings flashed a preview nobody asked for.
    var edgePreviewTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(edgePreviewTick) {
        if (edgePreviewTick == 0) return@LaunchedEffect
        edgePreviewShown = true
        delay(1400)
        edgePreviewShown = false
    }
    val edgePreviewAlpha by animateFloatAsState(
        if (edgePreviewShown) 1f else 0f,
        label = "edgePreviewAlpha",
    )

    // A dim percentage means nothing against a settings screen that is painted over the
    // wallpaper it is dimming. Adjusting one fades this screen out for a moment and paints the
    // scrim it would actually paint, over the real wallpaper — the window has always shown it,
    // so there is nothing to fetch or fake.
    var dimPreviewShown by remember { mutableStateOf(false) }
    var dimPreviewTick by remember { mutableIntStateOf(0) }
    // Which of the two dims is being adjusted, since they are set separately and each is the
    // honest answer only for its own screen.
    var dimPreviewValue by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dimPreviewTick) {
        if (dimPreviewTick == 0) return@LaunchedEffect
        dimPreviewShown = true
        delay(1400)
        dimPreviewShown = false
    }
    val dimPreviewReveal by animateFloatAsState(
        if (dimPreviewShown) 1f else 0f,
        label = "dimPreviewReveal",
    )

    // The same idea for the scrub line: a percentage means nothing until you see where on this
    // screen it falls, so setting it draws the line it describes.
    var sectionPreviewShown by remember { mutableStateOf(false) }
    var sectionPreviewTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(sectionPreviewTick) {
        if (sectionPreviewTick == 0) return@LaunchedEffect
        sectionPreviewShown = true
        delay(1400)
        sectionPreviewShown = false
    }
    val sectionPreviewAlpha by animateFloatAsState(
        if (sectionPreviewShown) 1f else 0f,
        label = "sectionPreviewAlpha",
    )

    // One screen, shown a section at a time. Separate destinations would mean threading every
    // one of these settings through a route of its own, for a list that is only ever reached
    // from here — so the sections stay where they are and the screen shows one of them.
    // Saveable, not merely remembered. Settings that change the window — the rotation lock is
    // the plain one — rebuild the Activity, and a plain remember goes with it, dropping whoever
    // was three rows into a section back at the top menu.
    var openSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    // Typed across every section at once, since the whole trouble with a settings screen is
    // knowing which section the thing you want was filed under.
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = openSection != null || query.isNotBlank()) {
        if (query.isNotBlank()) query = "" else openSection = null
    }


    // Every row of settings as one list: what it is called, what else it answers to, the
    // section it belongs in, and the control itself. One list rather than a block per section
    // because the rows have to serve two readers — someone walking a section, and someone
    // typing at the search box — and a row written twice is a row that drifts.
    val entries = listOf(
        // ---- Appearance ----
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_preview)) {
            RowPreview(previewApp, iconSizeDp, labelSizeSp, font, fontFile, itemSpacingDp)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icon_pack), "icons themed pack") {
            IconPackRow(
                iconPacks, iconPackPackage, showAppIcons, showFavoriteIcons, themedIcons,
                onSetIconPack, onSetShowAppIcons, onSetShowFavoriteIcons, onSetThemedIcons,
            )
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icons_favorites), "icons") {
            SwitchRow(stringResource(R.string.settings_icons_favorites), showFavoriteIcons, onSetShowFavoriteIcons)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icons_app_list), "icons") {
            SwitchRow(stringResource(R.string.settings_icons_app_list), showAppIcons, onSetShowAppIcons)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_dots_mode), "dots icons colour color") {
            DotsModeRow()
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icon_assistant), "icon pack missing fallback assistant") {
            IconAssistantRow()
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_theme_preset), "theme colour color material preset amoled") {
            ThemePresetRow()
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_app_popup), "popup swipe shortcuts notifications actions") {
            AppPopupRow()
        },
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_usage_breaker), "usage limit screen time distracting breaker") {
            UsageBreakerSection()
        },
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_focus_hours), "focus hours distracting block schedule time wifi wi-fi") {
            FocusHoursSection()
        },
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_music_suggest), "music headphones bluetooth wired audio suggest") {
            MusicSuggestSection()
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icon_size), "size") {
            SliderRow(
                label = stringResource(R.string.settings_icon_size),
                // Down to where an icon is still a recognisable shape. A list of names wants
                // the icon as a marker, not a picture, and how small is the reader's call.
                value = iconSizeDp.toFloat(), range = 12f..96f,
                valueLabel = "${iconSizeDp}dp",
                onValueChange = { onSetIconSize(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_text_size), "font label size") {
            SliderRow(
                label = stringResource(R.string.settings_text_size),
                value = labelSizeSp.toFloat(), range = 10f..28f,
                valueLabel = "${labelSizeSp}sp",
                onValueChange = { onSetLabelSize(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_favorite_spacing), "gap spacing") {
            SliderRow(
                label = stringResource(R.string.settings_favorite_spacing),
                value = itemSpacingDp.toFloat(), range = 0f..40f,
                valueLabel = "${itemSpacingDp}dp",
                onValueChange = { onSetItemSpacing(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_font), "typeface") {
            FontRow(font, fontFile, onSetFont, onPickFontFile)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_text_color), "colour") {
            TextColorRow(textColorMode, textColorCustom, onSetTextColorMode, onSetTextColorCustom)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.icon_shape), "shape") {
            IconShapeRow(iconShape, onSetIconShape)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_alignment_favorites), "align left right center") {
            AlignmentRow(stringResource(R.string.settings_alignment_favorites), alignment, onSetAlignment)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_alignment_applist), "align left right center") {
            AlignmentRow(stringResource(R.string.settings_alignment_applist), appListAlignment, onSetAppListAlignment)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_icon_side), "left right") {
            IconSideRow(iconSide, onSetIconSide)
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_show_names), "labels") {
            SwitchRow(stringResource(R.string.settings_show_names), showFavoriteLabels, onSetShowFavoriteLabels)
        },
        SettingsEntry(
            SettingsSection.APPEARANCE, stringResource(R.string.settings_dim_color), "colour wallpaper",
            // Only worth offering once something is actually dimmed.
            visible = dimHomeAlpha > 0f || dimWallpaperAlpha > 0f,
        ) { DimColorRow(dimColor, onSetDimColor) },

        // Android keeps the per-app language itself from 13 on (#215); there is nothing to
        // offer before that.
        SettingsEntry(
            SettingsSection.APPEARANCE, stringResource(R.string.settings_language), "language locale translation",
            visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        ) {
            BackupRow(
                label = stringResource(R.string.settings_language),
                detail = stringResource(R.string.settings_language_detail),
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:" + context.packageName)),
                        )
                    }
                },
            )
        },
        // ---- Home screen ----
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_favorites_source), "frequent most used manual") {
            FavoritesSourceRow(favoritesSource, frequentCount, onSetFavoritesSource, onSetFrequentCount)
        },
        SettingsEntry(
            SettingsSection.HOME, stringResource(R.string.settings_suggested_apps),
            "suggest suggestions predict time of day usual usage access",
        ) {
            SuggestedAppsRow()
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_close_folder), "folder") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_close_folder),
                detail = stringResource(R.string.settings_close_folder_detail),
                checked = closeFolderOnLaunch, onCheckedChange = onSetCloseFolderOnLaunch,
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_one_folder_open), "folder close others") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_one_folder_open),
                detail = stringResource(R.string.settings_one_folder_open_detail),
                checked = oneFolderOpen, onCheckedChange = onSetOneFolderOpen,
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_widgets_stacked), "widgets stack below carousel") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_widgets_stacked),
                detail = stringResource(R.string.settings_widgets_stacked_detail),
                checked = widgetsStacked, onCheckedChange = onSetWidgetsStacked,
            )
        },
        SettingsEntry(
            SettingsSection.HOME, stringResource(R.string.settings_limit_widgets), "widgets maximum cap four",
        ) {
            PrefSwitchRow(R.string.settings_limit_widgets, R.string.settings_limit_widgets_detail, FeatureDefaults.LIMIT_WIDGETS, { limitWidgets }, { setLimitWidgets(it) })
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_hide_status_bar), "status bar") {
            SwitchRow(stringResource(R.string.settings_hide_status_bar), hideStatusBar, onSetHideStatusBar)
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_hide_nav_bar), "navigation gesture bar handle bottom") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_hide_nav_bar),
                detail = stringResource(R.string.settings_hide_nav_bar_detail),
                checked = hideNavBar, onCheckedChange = onSetHideNavBar,
            )
        },
        SettingsEntry(
            SettingsSection.HOME, stringResource(R.string.settings_status_bar_timeout), "status bar peek",
            visible = hideStatusBar,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_status_bar_timeout),
                value = statusBarPeekSeconds.toFloat(), range = 0f..30f,
                valueLabel = "${statusBarPeekSeconds}s",
                onValueChange = { onSetStatusBarPeekSeconds(it.roundToInt()) },
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_dim_home), "dim wallpaper") {
            SliderRow(
                label = stringResource(R.string.settings_dim_home),
                value = dimHomeAlpha, range = 0f..0.85f,
                valueLabel = "${(dimHomeAlpha * 100).roundToInt()}%",
                // Rounded to whole percent, so dragging lands where the buttons do.
                onValueChange = {
                    val next = (it * 100).roundToInt() / 100f
                    dimPreviewValue = next
                    dimPreviewTick++
                    onSetDimHome(next)
                },
                step = 0.01f,
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_allow_rotation), "landscape rotate") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_allow_rotation),
                detail = stringResource(R.string.settings_allow_rotation_detail),
                checked = allowRotation, onCheckedChange = onSetAllowRotation,
            )
        },

        // ---- App list ----
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.applist_tags), "tags labels group apps") {
            SwitchRowWithDetail(
                label = stringResource(R.string.applist_tags),
                detail = stringResource(R.string.settings_tags_enabled_detail),
                checked = tagsEnabled,
                onCheckedChange = { scope.launch { app.prefs.setTagsEnabled(it) } },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_manage_tags), "tags labels group apps",
            visible = tagsEnabled,
        ) {
            BackupRow(
                label = stringResource(R.string.settings_manage_tags),
                detail = stringResource(R.string.settings_tags_detail),
                onClick = { onOpenPage("tags") },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_tag_rows), "tags a-z list rows filter",
            visible = tagsEnabled,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_tag_rows),
                detail = stringResource(R.string.settings_tag_rows_detail),
                checked = tagRowsEnabled,
                onCheckedChange = { scope.launch { app.prefs.setTagRowsEnabled(it) } },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_tag_suggestions), "tags search suggest",
            visible = tagsEnabled && appListSearch,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_tag_suggestions),
                detail = stringResource(R.string.settings_tag_suggestions_detail),
                checked = tagSuggestionsEnabled,
                onCheckedChange = { scope.launch { app.prefs.setTagSuggestionsEnabled(it) } },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_search_bar), "search") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_search_bar),
                detail = stringResource(R.string.settings_search_bar_detail),
                checked = appListSearch, onCheckedChange = onSetAppListSearch,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_auto_keyboard), "keyboard search",
            visible = appListSearch,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_auto_keyboard),
                detail = stringResource(R.string.settings_auto_keyboard_detail),
                checked = autoKeyboard, onCheckedChange = onSetAutoKeyboard,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_search_bar_bottom), "search position",
            visible = appListSearch,
        ) {
            SwitchRow(stringResource(R.string.settings_search_bar_bottom), appListSearchBottom, onSetAppListSearchBottom)
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_voice_song), "search microphone google music speech",
            visible = appListSearch,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_voice_song),
                detail = stringResource(R.string.settings_voice_song_detail),
                checked = voiceSongButtons,
                onCheckedChange = { scope.launch { app.prefs.setVoiceSongButtons(it) } },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_search_hidden), "search hidden",
            visible = appListSearch,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_search_hidden),
                detail = stringResource(R.string.settings_search_hidden_detail),
                checked = appListSearchHidden, onCheckedChange = onSetAppListSearchHidden,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_list_headers), "letters headings") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_list_headers),
                detail = stringResource(R.string.settings_list_headers_detail),
                checked = showListHeaders, onCheckedChange = onSetShowListHeaders,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_settings_row), "settings shortcut row") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_settings_row),
                detail = stringResource(R.string.settings_settings_row_detail),
                checked = showSettingsRow, onCheckedChange = onSetShowSettingsRow,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_sort_by_usage), "frequent order") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_sort_by_usage),
                detail = stringResource(R.string.settings_sort_by_usage_detail),
                checked = sortByUsage, onCheckedChange = onSetSortByUsage,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_sort_by_color), "colour color icon rainbow gradient order") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_sort_by_color),
                detail = stringResource(R.string.settings_sort_by_color_detail),
                checked = sortByIconColor, onCheckedChange = onSetSortByIconColor,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_az_clear_widgets), "alphabet strip a-z widget overlap range") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_az_clear_widgets),
                detail = stringResource(R.string.settings_az_clear_widgets_detail),
                checked = azClearOfWidgets, onCheckedChange = onSetAzClearOfWidgets,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_az_visibility), "alphabet strip a-z") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.settings_az_visibility), style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AzStripVisibility.entries.forEach { option ->
                        FilledChip(stringResource(option.labelRes()), azStripVisibility == option) {
                            onSetAzStripVisibility(option)
                        }
                    }
                }
            }
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_show_alphabet), "letters a-z strip") {
            SwitchRow(stringResource(R.string.settings_show_alphabet), showAlphabet, onSetShowAlphabet)
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_edge_side), "a-z strip left right") {
            EdgeSideRow(edgeSide) { edgePreviewTick++; onSetEdgeSide(it) }
        },
        // A separate question from the one above: the edge a finger reaches in from and the
        // edge the letters sit on can be opposite each other.
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_strip_side), "a-z strip mirror far edge opposite side") {
            StripSideRow(stripMirror) { edgePreviewTick++; scope.launch { app.prefs.setStripMirror(it) } }
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_scrub_style), "a-z strip animation ripple wave bell") {
            ScrubStyleRow(scrubStyle, onSetScrubStyle)
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_scrub_bubble), "a-z strip letter bubble shape circle square hide") {
            ScrubBubbleShapeRow(scrubBubbleShape, onSetScrubBubbleShape)
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_scrub_reach), "a-z strip wave width reach bubble position narrow") {
            ScrubReachRow(scrubReachPercent, scrubBubbleShape, stripSidesToKeepClear(edgeSide, stripMirror), onSetScrubReachPercent)
        },
        // The simulation's tunables only mean anything for the ripple style.
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_ripple_speed), "a-z strip ripple wave speed",
            visible = scrubStyle == ScrubStyle.RIPPLE,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_ripple_speed),
                value = rippleParams.speed, range = RippleParams.SPEED_RANGE,
                valueLabel = stringResource(R.string.settings_ripple_speed_value, rippleParams.speed),
                onValueChange = { onSetRippleParams(rippleParams.copy(speed = it)) },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_ripple_damping), "a-z strip ripple wave damping decay",
            visible = scrubStyle == ScrubStyle.RIPPLE,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_ripple_damping),
                value = rippleParams.damping, range = RippleParams.DAMPING_RANGE,
                valueLabel = "%.1f".format(rippleParams.damping),
                onValueChange = { onSetRippleParams(rippleParams.copy(damping = it)) },
                step = 0.5f,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_ripple_stiffness), "a-z strip ripple wave stiffness follow spring",
            visible = scrubStyle == ScrubStyle.RIPPLE,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_ripple_stiffness),
                value = rippleParams.stiffness, range = RippleParams.STIFFNESS_RANGE,
                valueLabel = "%.0f".format(rippleParams.stiffness),
                onValueChange = { onSetRippleParams(rippleParams.copy(stiffness = it)) },
                step = 10f,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_ripple_reset), "a-z strip ripple defaults",
            visible = scrubStyle == ScrubStyle.RIPPLE && rippleParams != RippleParams(),
        ) {
            TextButton(
                onClick = { onSetRippleParams(RippleParams()) },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { Text(stringResource(R.string.settings_ripple_reset)) }
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_web_search), "search web browser") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_web_search),
                detail = stringResource(R.string.settings_web_search_detail),
                checked = webSearchFallback, onCheckedChange = onSetWebSearchFallback,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_swipe_up_search), "swipe up search keyboard",
            visible = swipeUpOpensList,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_swipe_up_search),
                detail = stringResource(R.string.settings_swipe_up_search_detail),
                checked = swipeUpOpensSearch, onCheckedChange = onSetSwipeUpOpensSearch,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_search_box_only), "swipe up search button direct",
            visible = appListSearch,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_search_box_only),
                detail = stringResource(R.string.settings_search_box_only_detail),
                checked = searchBoxOnly,
                onCheckedChange = { scope.launch { app.prefs.setSearchBoxOnly(it) } },
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_recents_in_search),
            "recent apps swipe up search history usage access",
            // Recents fill the box-only view; the full list has its letters to keep in place.
            visible = appListSearch && searchBoxOnly,
        ) {
            RecentsInSearchRow()
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_stay_private_unlock), "private space unlock stay list") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_stay_private_unlock),
                detail = stringResource(R.string.settings_stay_private_unlock_detail),
                checked = stayAfterPrivateUnlock, onCheckedChange = onSetStayAfterPrivateUnlock,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_private_space_section), "private space profile section") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_private_space_section),
                detail = stringResource(R.string.settings_private_space_section_detail),
                checked = privateSpaceSection, onCheckedChange = onSetPrivateSpaceSection,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_folders_in_list), "folders groups") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_folders_in_list),
                detail = stringResource(R.string.settings_folders_in_list_detail),
                checked = foldersInAppList, onCheckedChange = onSetFoldersInAppList,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_folders_at_top),
            "folders groups top section", visible = foldersInAppList,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_folders_at_top),
                detail = stringResource(R.string.settings_folders_at_top_detail),
                checked = foldersAtTop, onCheckedChange = onSetFoldersAtTop,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_hide_folder_apps),
            "folders groups hide duplicates", visible = foldersInAppList,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_hide_folder_apps),
                detail = stringResource(R.string.settings_hide_folder_apps_detail),
                checked = hideFolderApps, onCheckedChange = onSetHideFolderApps,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_close_list_folders),
            "folders close collapse automatically", visible = foldersInAppList,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_close_list_folders),
                detail = stringResource(R.string.settings_close_list_folders_detail),
                checked = closeListFolders, onCheckedChange = onSetCloseListFolders,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_recent_section), "recently installed new apps") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_recent_section),
                detail = stringResource(R.string.settings_recent_section_detail),
                checked = recentSection, onCheckedChange = onSetRecentSection,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_recent_section_count),
            "recently installed new apps", visible = recentSection,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_recent_section_count),
                value = recentSectionCount.toFloat(),
                range = RECENT_SECTION_RANGE.first.toFloat()..RECENT_SECTION_RANGE.last.toFloat(),
                valueLabel = recentSectionCount.toString(),
                onValueChange = { onSetRecentSectionCount(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_mark_work_apps), "work profile duplicate apps") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_mark_work_apps),
                detail = stringResource(R.string.settings_mark_work_apps_detail),
                checked = markWorkApps, onCheckedChange = onSetMarkWorkApps,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_dim_others), "dim fade a-z scrub") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_dim_others),
                detail = stringResource(R.string.settings_dim_others_detail),
                checked = dimOthersScrubbing, onCheckedChange = onSetDimOthersScrubbing,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_strip_follows), "a-z strip drag past end follow close") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_strip_follows),
                detail = stringResource(R.string.settings_strip_follows_detail),
                checked = stripFollowsPastEnds, onCheckedChange = onSetStripFollowsPastEnds,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_release_to_launch), "a-z strip drag release lift finger open launch app close") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_release_to_launch),
                detail = stringResource(R.string.settings_release_to_launch_detail),
                checked = releaseToLaunch, onCheckedChange = onSetReleaseToLaunch,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_hold_scroll), "a-z hold scroll") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_hold_scroll),
                detail = stringResource(R.string.settings_hold_scroll_detail),
                checked = holdScroll, onCheckedChange = onSetHoldScroll,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_hold_scroll_speed), "a-z hold scroll",
            visible = holdScroll,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_hold_scroll_speed),
                value = holdScrollSpeed.toFloat(),
                range = HOLD_SCROLL_RANGE.first.toFloat()..HOLD_SCROLL_RANGE.last.toFloat(),
                valueLabel = holdScrollSpeed.toString(),
                onValueChange = { onSetHoldScrollSpeed(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_edge_band_only), "a-z strip height touch") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_edge_band_only),
                detail = stringResource(R.string.settings_edge_band_only_detail),
                checked = edgeZoneBandOnly, onCheckedChange = onSetEdgeZoneBandOnly,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_edge_inset_auto), "back gesture edge conflict automatic") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_edge_inset_auto),
                detail = stringResource(R.string.settings_edge_inset_auto_detail),
                checked = edgeZoneInsetAuto, onCheckedChange = onSetEdgeZoneInsetAuto,
            )
        },
        SettingsEntry(
            SettingsSection.APP_LIST, stringResource(R.string.settings_edge_inset), "back gesture edge conflict",
            visible = !edgeZoneInsetAuto,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_edge_inset),
                value = edgeZoneInsetDp.toFloat(),
                range = EDGE_ZONE_INSET_RANGE.first.toFloat()..EDGE_ZONE_INSET_RANGE.last.toFloat(),
                valueLabel = edgeZoneInsetDp.toString(),
                onValueChange = { onSetEdgeZoneInsetDp(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_edge_zone_width), "a-z strip width") {
            SliderRow(
                label = stringResource(R.string.settings_edge_zone_width),
                value = edgeZoneWidthDp.toFloat(), range = 32f..96f,
                valueLabel = "${edgeZoneWidthDp}dp",
                onValueChange = { edgePreviewTick++; onSetEdgeZoneWidth(it.roundToInt()) },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_last_letter), "letter lands end z") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_last_letter),
                detail = stringResource(R.string.settings_last_letter_detail),
                checked = lastLetterToLine, onCheckedChange = onSetLastLetterToLine,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_section_top), "letter lands scroll position") {
            SliderRow(
                label = stringResource(R.string.settings_section_top),
                value = sectionTopPercent.toFloat(),
                range = SECTION_TOP_RANGE.first.toFloat()..SECTION_TOP_RANGE.last.toFloat(),
                valueLabel = "$sectionTopPercent%",
                onValueChange = { sectionPreviewTick++; onSetSectionTopPercent(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_hide_status_bar_applist), "status bar") {
            SwitchRow(
                stringResource(R.string.settings_hide_status_bar_applist),
                hideStatusBarAppList, onSetHideStatusBarAppList,
            )
        },
        SettingsEntry(SettingsSection.APP_LIST, stringResource(R.string.settings_dim_applist), "dim wallpaper") {
            SliderRow(
                label = stringResource(R.string.settings_dim_applist),
                value = dimWallpaperAlpha, range = 0f..0.85f,
                valueLabel = "${(dimWallpaperAlpha * 100).roundToInt()}%",
                onValueChange = {
                    val next = (it * 100).roundToInt() / 100f
                    dimPreviewValue = next
                    dimPreviewTick++
                    onSetDimWallpaper(next)
                },
                step = 0.01f,
            )
        },

        // ---- Gestures ----
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_haptics), "vibrate") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_haptics),
                detail = stringResource(R.string.settings_haptics_detail),
                checked = hapticsEnabled, onCheckedChange = onSetHaptics,
            )
        },
        SettingsEntry(
            SettingsSection.GESTURES, stringResource(R.string.settings_haptics_ignore_system),
            "vibrate haptic touch feedback system", visible = hapticsEnabled,
        ) {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_haptics_ignore_system),
                detail = stringResource(R.string.settings_haptics_ignore_system_detail),
                checked = hapticsIgnoreSystem, onCheckedChange = onSetHapticsIgnoreSystem,
            )
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_swipe_up), "swipe up app list recents recent apps") {
            QuickLaunchRow(
                label = stringResource(R.string.settings_swipe_up),
                value = swipeUpLabel,
                onClick = onOpenSwipeUpPicker,
            )
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_swipe_shortcuts), "swipe shortcuts") {
            ShortcutSwipeRow(shortcutSwipe, onSetShortcutSwipe)
        },
        SettingsEntry(
            SettingsSection.GESTURES, stringResource(R.string.settings_favorite_swipe), "swipe favorite action shortcut app",
        ) {
            PrefSwitchRow(R.string.settings_favorite_swipe, R.string.settings_favorite_swipe_detail, FeatureDefaults.FAVORITE_SWIPE_ACTIONS, { favoriteSwipeActions }, { setFavoriteSwipeActions(it) })
        },
        SettingsEntry(
            SettingsSection.GESTURES, stringResource(R.string.settings_folder_swipe_menu), "swipe folder popup",
        ) {
            PrefSwitchRow(R.string.settings_folder_swipe_menu, R.string.settings_folder_swipe_menu_detail, FeatureDefaults.FOLDER_SWIPE_MENU, { folderSwipeMenu }, { setFolderSwipeMenu(it) })
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_quick_launch_left), "swipe launch") {
            QuickLaunchRow(
                label = stringResource(R.string.settings_quick_launch_left),
                value = quickLaunchLeftLabel,
                onClick = { onOpenQuickLaunchPicker(QuickLaunchSlot.LEFT) },
            )
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_quick_launch_right), "swipe launch") {
            QuickLaunchRow(
                label = stringResource(R.string.settings_quick_launch_right),
                value = quickLaunchRightLabel,
                onClick = { onOpenQuickLaunchPicker(QuickLaunchSlot.RIGHT) },
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_corner_button), "button shortcut corner") {
            QuickLaunchRow(
                label = stringResource(R.string.settings_corner_button),
                value = cornerButtonLabel,
                onClick = onOpenCornerPicker,
            )
        },
        SettingsEntry(SettingsSection.GESTURES, stringResource(R.string.settings_double_tap_lock), "lock screen") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_double_tap_lock),
                detail = stringResource(R.string.settings_double_tap_lock_detail),
                checked = doubleTapToLock, onCheckedChange = onSetDoubleTapToLock,
            )
        },
        SettingsEntry(
            SettingsSection.GESTURES, stringResource(R.string.settings_lock_needs_accessibility), "lock accessibility",
            // Switching it on does nothing at all without the permission, so the way to grant
            // it belongs right here rather than buried in a toast later.
            visible = doubleTapToLock && !lockGestureReady,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.settings_lock_needs_accessibility),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
                AccessibilityActions(onOpenAccessibilitySettings, onOpenAppInfo)
            }
        },
        SettingsEntry(
            SettingsSection.GESTURES, stringResource(R.string.settings_swipe_down),
            "swipe down notification shade pull recents recent apps",
        ) {
            Column {
                QuickLaunchRow(
                    label = stringResource(R.string.settings_swipe_down),
                    value = swipeDownLabel,
                    onClick = onOpenSwipeDownPicker,
                )
                // The notifications need the accessibility service to open; nothing else here
                // has anything to say about it.
                if (swipeDownIsShade && !shadeGestureReady) {
                    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                        Text(
                            stringResource(R.string.settings_shade_not_ready),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.height(8.dp))
                        AccessibilityActions(onOpenAccessibilitySettings, onOpenAppInfo)
                    }
                }
            }
        },

        // ---- Notifications ----
        SettingsEntry(SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_badges), "count badge icons") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_notification_badges),
                detail = stringResource(R.string.settings_notification_badges_detail),
                checked = notificationBadges, onCheckedChange = onSetNotificationBadges,
            )
        },
        SettingsEntry(
            SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_badge_color), "count badge dot colour",
            visible = notificationBadges,
        ) { BadgeColorRow(notificationBadgeColor, onSetNotificationBadgeColor) },
        SettingsEntry(SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_previews), "text message preview home") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_notification_previews),
                detail = stringResource(R.string.settings_notification_previews_detail),
                checked = notificationPreviews, onCheckedChange = onSetNotificationPreviews,
            )
        },
        SettingsEntry(
            SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_line_reply), "reply send message",
            visible = notificationPreviews,
        ) {
            PrefSwitchRow(R.string.settings_notification_line_reply, R.string.settings_notification_line_reply_detail, FeatureDefaults.NOTIFICATION_LINE_REPLY, { notificationLineReply }, { setNotificationLineReply(it) })
        },
        SettingsEntry(SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_digest), "summary count digest") {
            NotificationDigestRow()
        },
        SettingsEntry(
            SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_text_size), "font notification size",
            visible = notificationPreviews,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_notification_text_size),
                value = notificationTextSp.toFloat(), range = 8f..24f,
                valueLabel = "${notificationTextSp}sp",
                onValueChange = { onSetNotificationTextSp(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_now_playing_show), "media music") {
            SwitchRow(stringResource(R.string.settings_now_playing_show), nowPlayingEnabled, onSetNowPlayingEnabled)
        },
        SettingsEntry(
            SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_now_playing_only_live), "media music hide empty prompt",
        ) {
            PrefSwitchRow(R.string.settings_now_playing_only_live, R.string.settings_now_playing_only_live_detail, FeatureDefaults.NOW_PLAYING_ONLY_LIVE, { nowPlayingOnlyLive }, { setNowPlayingOnlyLive(it) })
        },
        SettingsEntry(
            SettingsSection.NOTIFICATIONS, stringResource(R.string.settings_notification_access_detail), "permission access",
            visible = nowPlayingEnabled || notificationBadges || notificationPreviews,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            if (nowPlayingListenerEnabled) R.string.settings_notification_access_granted
                            else R.string.settings_notification_access_missing
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.settings_notification_access_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
                FilledChip(
                    stringResource(R.string.settings_open_settings),
                    selected = false,
                    onClick = onOpenNotificationSettings,
                )
            }
        },

        // ---- Apps ----
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_favorites), "manage") {
            BackupRow(
                label = stringResource(R.string.settings_favorites),
                detail = stringResource(R.string.settings_favorites_detail),
                onClick = { onOpenPage("favorites") },
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_compact_tap), "tap area accidental launch empty") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_compact_tap),
                detail = stringResource(R.string.settings_compact_tap_detail),
                checked = compactTapArea, onCheckedChange = onSetCompactTapArea,
            )
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_scroll_top_on_lock), "unlock lock screen off reset top scroll") {
            ScrollTopOnLockRow()
        },
        SettingsEntry(SettingsSection.HOME, stringResource(R.string.settings_external_switches), "tasker automation intent broadcast show only when") {
            ExternalSwitchesRow(onCopy = { key ->
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("key", key))
            })
        },
        SettingsEntry(SettingsSection.APPEARANCE, stringResource(R.string.settings_text_shadow), "contrast readability wallpaper") {
            SwitchRowWithDetail(
                label = stringResource(R.string.settings_text_shadow),
                detail = stringResource(R.string.settings_text_shadow_detail),
                checked = textShadow, onCheckedChange = onSetTextShadow,
            )
        },
        SettingsEntry(
            SettingsSection.APPEARANCE, stringResource(R.string.settings_text_shadow_strength),
            "contrast readability wallpaper", visible = textShadow,
        ) {
            SliderRow(
                label = stringResource(R.string.settings_text_shadow_strength),
                value = textShadowStrength.toFloat(),
                range = SHADOW_STRENGTH_RANGE.first.toFloat()..SHADOW_STRENGTH_RANGE.last.toFloat(),
                valueLabel = textShadowStrength.toString(),
                onValueChange = { onSetTextShadowStrength(it.toInt()) },
            )
        },
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_default_launcher), "home default launcher set") {
            BackupRow(
                label = stringResource(R.string.settings_default_launcher),
                detail = if (isDefaultLauncher) {
                    stringResource(R.string.settings_default_launcher_yes)
                } else {
                    stringResource(R.string.settings_default_launcher_no)
                },
                onClick = onOpenHomeSettings,
            )
        },
        SettingsEntry(
            SettingsSection.APPS, stringResource(R.string.settings_frequent_excluded),
            "most used favorites exclude block",
            visible = frequentExcludedVisible,
        ) {
            BackupRow(
                label = stringResource(R.string.settings_frequent_excluded),
                detail = if (frequentExcludedCount == 0) {
                    stringResource(R.string.settings_frequent_excluded_none)
                } else {
                    pluralStringResource(
                        R.plurals.settings_frequent_excluded_count,
                        frequentExcludedCount,
                        frequentExcludedCount,
                    )
                },
                onClick = onOpenFrequentExcluded,
            )
        },
        SettingsEntry(SettingsSection.APPS, stringResource(R.string.settings_hidden_apps), "hide") {
            BackupRow(
                label = stringResource(R.string.settings_hidden_apps),
                detail = if (hiddenCount == 0) stringResource(R.string.settings_hidden_none)
                    else stringResource(R.string.settings_hidden_count, hiddenCount),
                onClick = { onOpenPage("settings/hidden") },
            )
        },
    ).filter { it.visible }

    // What the list below actually draws: the matches while something is typed, the open
    // section otherwise, and nothing at all on the top menu.
    val entriesToShow = remember(entries, query, openSection) {
        val matching = when {
            query.isNotBlank() -> entries.filter { it.matches(query) }
            openSection != null -> entries.filter { it.section == openSection }
            else -> emptyList()
        }
        matching.groupBy { it.section }.toList()
    }

    Box(Modifier.fillMaxSize()) {
    if (dimPreviewReveal > 0f) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(dimColor).copy(alpha = dimPreviewValue * dimPreviewReveal)),
        )
    }
    Scaffold(
        containerColor = surface.copy(alpha = 1f - dimPreviewReveal),
        topBar = {
            TopAppBar(
                windowInsets = topBarInsets,
                title = {
                    Text(stringResource(openSection?.labelRes ?: R.string.settings_title))
                },
                navigationIcon = {
                    IconButton(onClick = { if (openSection != null) openSection = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = surface.copy(alpha = 1f - dimPreviewReveal),
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .padding(padding)
                .background(surface)
                .fillMaxWidth(),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.settings_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.icon_picker_clear_search),
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (openSection == null && query.isBlank()) {
                items(SettingsSection.entries) { section ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openSection = section }
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(section.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                modifier = Modifier.padding(4.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }

            entriesToShow.forEach { (section, rows) ->
                item {
                    Section(stringResource(section.labelRes)) {
                        rows.forEachIndexed { index, entry ->
                            if (index > 0) RowDivider()
                            entry.content()
                        }
                    }
                }
            }

            if (query.isNotBlank() && entriesToShow.isEmpty()) item {
                Text(
                    stringResource(R.string.settings_search_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            }

            if (openSection == SettingsSection.BACKUP) item {
                Section(stringResource(R.string.settings_section_backup)) {
                    BackupRow(
                        label = stringResource(R.string.settings_export),
                        detail = stringResource(R.string.settings_export_detail),
                        onClick = onExportSettings,
                    )
                    RowDivider()
                    BackupRow(
                        label = stringResource(R.string.settings_import),
                        detail = stringResource(R.string.settings_import_detail),
                        onClick = onImportSettings,
                    )
                }
            }

            if (openSection == SettingsSection.ABOUT) item {
                Section(stringResource(R.string.settings_section_about)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                    // Only after a crash, so there is nothing here to explain the rest of the
                    // time. A launcher draws other apps' widgets with their own code, so the
                    // trace is often the only thing that says whose crash it was.
                    val crash = remember { CrashLog.read(context) }
                    var crashCleared by remember { mutableStateOf(false) }
                    if (crash != null && !crashCleared) {
                        RowDivider()
                        BackupRow(
                            label = stringResource(R.string.settings_crash_copy),
                            detail = stringResource(R.string.settings_crash_detail),
                            onClick = {
                                clipboard.setPrimaryClip(ClipData.newPlainText("Victoria crash", crash))
                                Toast.makeText(context, R.string.settings_crash_copied, Toast.LENGTH_SHORT).show()
                                CrashLog.clear(context)
                                crashCleared = true
                            },
                        )
                    }
                }
            }
        }
    }
        if (sectionPreviewAlpha > 0f) {
            // Where the top of a scrubbed letter's section comes to rest, drawn across the
            // screen it is measured against.
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .fillMaxHeight(sectionTopPercent / 100f),
                contentAlignment = Alignment.BottomStart,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.9f * sectionPreviewAlpha)
                        ),
                )
            }
        }
        if (edgePreviewAlpha > 0f) {
            val stripe = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f * edgePreviewAlpha)
            if (edgeSide != EdgeSide.RIGHT) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(edgeZoneWidthDp.dp)
                        .fillMaxHeight()
                        .background(stripe),
                )
            }
            if (edgeSide != EdgeSide.LEFT) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(edgeZoneWidthDp.dp)
                        .fillMaxHeight()
                        .background(stripe),
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionLabel(title)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp))
}

/**
 * Usage-breaker settings: a toggle, a shared daily limit and a picker for the apps it watches.
 * Self-contained for the same reason as [DotsModeRow]: the settings call is already at the
 * JVM method-size limit, so this reads and writes its prefs directly.
 */
@Composable
private fun UsageBreakerSection() {
    val context = LocalContext.current
    val app = context.applicationContext as VictoriaApp
    val enabled by app.prefs.usageBreakerEnabled.collectAsState(initial = FeatureDefaults.USAGE_BREAKER_ENABLED)
    val limit by app.prefs.usageBreakerLimit.collectAsState(initial = FeatureDefaults.USAGE_BREAKER_LIMIT_MIN)
    val scope = rememberCoroutineScope()
    Column {
        SwitchRowWithDetail(
            stringResource(R.string.settings_usage_breaker),
            stringResource(R.string.settings_usage_breaker_detail),
            enabled,
            { on ->
                scope.launch { app.prefs.setUsageBreakerEnabled(on) }
                if (on && !UsageWatcher.hasPermission(context)) UsageWatcher.openAccessSettings(context)
            },
        )
        if (enabled) {
            SliderRow(
                label = stringResource(R.string.settings_usage_limit),
                value = limit.toFloat(),
                range = 5f..180f,
                step = 5f,
                valueLabel = "$limit min",
                onValueChange = { scope.launch { app.prefs.setUsageBreakerLimit(it.toInt()) } },
            )
            DistractingAppsRow()
        }
    }
}

/** The apps the usage breaker watches and focus hours hold back, one list chosen once. */
@Composable
internal fun DistractingAppsRow() {
    val app = LocalContext.current.applicationContext as VictoriaApp
    val watched by app.prefs.usageBreakerApps.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { picking = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.settings_usage_apps) + " (${watched.size})",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(R.string.settings_usage_choose),
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (picking) {
        CheckableAppPicker(
            title = stringResource(R.string.settings_usage_apps),
            isChecked = { it.packageName in watched },
            // Stored as bare package names, which an export cannot tell apart, so a private
            // app must never get into the set.
            include = { !it.privateProfile },
            markWork = false,
            onAppClick = { item ->
                scope.launch { app.prefs.toggleUsageBreakerApp(item.packageName) }
            },
            onDismiss = { picking = false },
        )
    }
}

/** Whether usage access is granted. */
@Composable
private fun rememberUsageAccess(): Boolean {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(UsageWatcher.hasPermission(context)) }
    // Granted on a system screen, so asked again on the way back from it.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAccess = UsageWatcher.hasPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return hasAccess
}

/** The apps usually opened at this time, above the favorites. Self-contained like [DotsModeRow]. */
@Composable
private fun SuggestedAppsRow() {
    val context = LocalContext.current
    val prefs = (context.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val enabled by prefs.suggestedApps.collectAsState(initial = FeatureDefaults.SUGGESTED_APPS)
    val hasAccess = rememberUsageAccess()
    Column {
        SwitchRowWithDetail(
            stringResource(R.string.settings_suggested_apps),
            stringResource(R.string.settings_suggested_apps_detail),
            enabled,
            { on ->
                scope.launch { prefs.setSuggestedApps(on) }
                if (on && !hasAccess) UsageWatcher.openAccessSettings(context)
            },
        )
        if (enabled && !hasAccess) {
            Text(
                stringResource(R.string.settings_suggested_apps_needs_access),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { UsageWatcher.openAccessSettings(context) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/** Recent apps in an empty search, and where they come from. Self-contained like [DotsModeRow]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentsInSearchRow() {
    val context = LocalContext.current
    val prefs = (context.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val enabled by prefs.recentsInSearch.collectAsState(initial = FeatureDefaults.RECENTS_IN_SEARCH)
    val source by prefs.recentsInSearchSource.collectAsState(initial = FeatureDefaults.RECENTS_IN_SEARCH_SOURCE)
    val hasAccess = rememberUsageAccess()
    fun askForAccess(wanted: RecentAppsSource) {
        if (wanted == RecentAppsSource.ANYWHERE && !hasAccess) UsageWatcher.openAccessSettings(context)
    }
    Column {
        SwitchRowWithDetail(
            stringResource(R.string.settings_recents_in_search),
            stringResource(R.string.settings_recents_in_search_detail),
            enabled,
            { on ->
                scope.launch { prefs.setRecentsInSearch(on) }
                if (on) askForAccess(source)
            },
        )
        if (enabled) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecentAppsSource.entries.forEach { option ->
                    val label = when (option) {
                        RecentAppsSource.ANYWHERE -> R.string.settings_recents_anywhere
                        RecentAppsSource.LAUNCHER -> R.string.settings_recents_launcher
                    }
                    FilledChip(stringResource(label), source == option) {
                        scope.launch { prefs.setRecentsInSearchSource(option) }
                        askForAccess(option)
                    }
                }
            }
            if (source == RecentAppsSource.ANYWHERE && !hasAccess) {
                Text(
                    stringResource(R.string.settings_recents_needs_access),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { UsageWatcher.openAccessSettings(context) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

/**
 * Apps checked off against a caller's own set: shared by the usage and music pickers. One row
 * per [distinctBy], which is the package unless the caller stores app keys.
 */
@Composable
private fun CheckableAppPicker(
    title: String,
    isChecked: (AppInfo) -> Boolean,
    onAppClick: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    include: (AppInfo) -> Boolean = { true },
    distinctBy: (AppInfo) -> String = { it.packageName },
    /** Off where a row stands for both profiles' copies of a package. */
    markWork: Boolean = true,
) {
    val context = LocalContext.current
    val app = context.applicationContext as VictoriaApp
    val markWorkApps by app.prefs.markWorkApps.collectAsState(initial = true)
    val workSuffix = stringResource(R.string.app_work_suffix)
    var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            app.appRepository.queryAllApps()
                .filter { it.kind == EntryKind.APP && include(it) }
                .distinctBy(distinctBy)
                .sortedBy { it.label.lowercase() }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_usage_done)) }
        },
        title = { Text(title) },
        text = {
            val list = apps
            if (list == null) {
                Text(stringResource(R.string.settings_usage_loading))
            } else {
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(list, key = { it.key }) { item ->
                        val checked = isChecked(item)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAppClick(item) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onAppClick(item) })
                            Text(
                                if (markWork && markWorkApps && item.work) item.label + workSuffix else item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}

/** The music apps surfaced at the top of the favorites while headphones are connected. */
@Composable
private fun MusicSuggestSection() {
    val context = LocalContext.current
    val app = context.applicationContext as VictoriaApp
    val enabled by app.prefs.musicSuggestEnabled.collectAsState(initial = FeatureDefaults.MUSIC_SUGGEST_ENABLED)
    val chosen by app.prefs.musicApps.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    Column {
        SwitchRowWithDetail(
            stringResource(R.string.settings_music_suggest),
            stringResource(R.string.settings_music_suggest_detail),
            enabled,
            { on -> scope.launch { app.prefs.setMusicSuggestEnabled(on) } },
        )
        if (enabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { picking = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_music_apps) + " (${chosen.size})",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.settings_usage_choose),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    if (picking) {
        CheckableAppPicker(
            title = stringResource(R.string.settings_music_apps),
            isChecked = { it.key in chosen },
            onAppClick = { item -> scope.launch { app.prefs.toggleMusicApp(item.key) } },
            // Stored by app key, so a work copy is a choice of its own.
            distinctBy = { it.key },
            onDismiss = { picking = false },
        )
    }
}

/**
 * Dots-mode toggle. Kept self-contained rather than threaded through the settings call: that
 * call already carries every other setting and sits at the JVM's method-size limit.
 */
@Composable
private fun DotsModeRow() {
    val app = LocalContext.current.applicationContext as VictoriaApp
    val dots by app.prefs.dotsMode.collectAsState(initial = FeatureDefaults.DOTS_MODE)
    val scope = rememberCoroutineScope()
    SwitchRowWithDetail(
        stringResource(R.string.settings_dots_mode),
        stringResource(R.string.settings_dots_mode_detail),
        dots,
        { scope.launch { app.prefs.setDotsMode(it) } },
    )
}

@Composable
private fun ThemePresetRow() {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val preset by prefs.themePreset.collectAsState(initial = FeatureDefaults.THEME_PRESET)
    var open by remember { mutableStateOf(false) }
    fun labelOf(p: ThemePreset) = when (p) {
        ThemePreset.SYSTEM -> R.string.theme_preset_system
        ThemePreset.OCEAN -> R.string.theme_preset_ocean
        ThemePreset.FOREST -> R.string.theme_preset_forest
        ThemePreset.SUNSET -> R.string.theme_preset_sunset
        ThemePreset.LAVENDER -> R.string.theme_preset_lavender
        ThemePreset.MONOCHROME -> R.string.theme_preset_monochrome
        ThemePreset.AMOLED -> R.string.theme_preset_amoled
    }
    BackupRow(
        label = stringResource(R.string.settings_theme_preset),
        detail = stringResource(labelOf(preset)),
        onClick = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.settings_theme_preset)) },
            text = {
                Column {
                    ThemePreset.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    open = false
                                    scope.launch { prefs.setThemePreset(option) }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = preset == option, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(labelOf(option)), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** Finds apps an icon pack does not cover and lets each be fixed without leaving settings. */
@Composable
private fun IconAssistantRow() {
    val context = LocalContext.current
    val app = context.applicationContext as VictoriaApp
    val prefs = app.prefs
    val scope = rememberCoroutineScope()
    val pack by prefs.iconPackPackage.collectAsState(initial = null)
    val overrides by prefs.iconOverrides.collectAsState(initial = emptyMap())
    val nameOverrides by prefs.nameOverrides.collectAsState(initial = emptyMap())
    var checking by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf<List<AppInfo>?>(null) }
    var selected by remember { mutableStateOf<AppInfo?>(null) }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = selected
        if (uri != null && target != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch { prefs.setIconOverride(target.key, uri.toString()) }
        }
        selected = null
    }
    fun scan() {
        val chosen = pack
        if (chosen == null) {
            Toast.makeText(context, R.string.settings_icon_assistant_no_pack, Toast.LENGTH_SHORT).show()
            return
        }
        checking = true
        scope.launch {
            // Otherwise every app would be reported as one the pack does not cover.
            if (!withContext(Dispatchers.IO) { app.iconPackRepository.isInstalled(chosen) }) {
                checking = false
                Toast.makeText(context, R.string.settings_icon_assistant_pack_missing, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val list = withContext(Dispatchers.IO) {
                app.appRepository.queryAllApps().filter { info ->
                    info.kind == EntryKind.APP &&
                        info.key !in overrides &&
                        !app.iconPackRepository.hasIcon(chosen, info.componentName)
                }
            }
            missing = list
            checking = false
        }
    }
    BackupRow(
        label = stringResource(R.string.settings_icon_assistant),
        detail = when {
            checking -> stringResource(R.string.settings_icon_assistant_checking)
            pack == null -> stringResource(R.string.settings_icon_assistant_no_pack)
            else -> stringResource(R.string.settings_icon_assistant_detail)
        },
        onClick = { scan() },
    )
    // Kept while the picker is open and shown again after it, so fixing many apps takes one
    // scan. An app drops off as soon as it has an icon of its own.
    missing?.takeIf { selected == null }?.let { scanned ->
        val list = scanned.filterNot { it.key in overrides }
        AlertDialog(
            onDismissRequest = { missing = null },
            title = {
                Text(
                    if (list.isEmpty()) stringResource(R.string.settings_icon_assistant)
                    else pluralStringResource(R.plurals.settings_icon_assistant_missing, list.size, list.size)
                )
            },
            text = {
                if (list.isEmpty()) {
                    Text(stringResource(R.string.settings_icon_assistant_all_covered))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(list, key = { it.key }) { info ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = info }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(app = info, sizeDp = 36)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    nameOverrides[info.key] ?: info.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { missing = null }) { Text(stringResource(R.string.action_done)) }
            },
        )
    }
    selected?.let { target ->
        Dialog(
            onDismissRequest = { selected = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            IconPickerScreen(
                appLabel = nameOverrides[target.key] ?: target.label,
                onPickPackIcon = { packPkg, drawableName ->
                    scope.launch { prefs.setIconOverride(target.key, encodePackOverride(packPkg, drawableName)) }
                    selected = null
                },
                onPickFromGallery = { galleryPicker.launch(arrayOf("image/*")) },
                onResetIcon = {
                    scope.launch { prefs.setIconOverride(target.key, null) }
                    selected = null
                },
                onBack = { selected = null },
            )
        }
    }
}

/** Choose what the swipe-up popup on an app offers. Self-contained to keep SettingsScreen small. */
@Composable
private fun AppPopupRow() {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val notifications by prefs.popupShowNotifications.collectAsState(initial = FeatureDefaults.POPUP_SHOW_NOTIFICATIONS)
    val shortcuts by prefs.popupShowShortcuts.collectAsState(initial = true)
    val actions by prefs.popupShowActions.collectAsState(initial = FeatureDefaults.POPUP_SHOW_ACTIONS)
    val favorite by prefs.popupShowFavorite.collectAsState(initial = true)
    val edit by prefs.popupShowEdit.collectAsState(initial = true)
    val appInfo by prefs.popupShowAppInfo.collectAsState(initial = true)
    val moveFolder by prefs.popupShowMoveFolder.collectAsState(initial = true)
    val hide by prefs.popupShowHide.collectAsState(initial = true)
    Column {
        Text(
            stringResource(R.string.settings_app_popup_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        SwitchRow(
            stringResource(R.string.settings_popup_notifications),
            notifications,
            { v -> scope.launch { prefs.setPopupShowNotifications(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_shortcuts),
            shortcuts,
            { v -> scope.launch { prefs.setPopupShowShortcuts(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_actions),
            actions,
            { v -> scope.launch { prefs.setPopupShowActions(v) } },
            // They sit under the notifications, so without those there is nothing to set.
            enabled = notifications,
        )
        Text(
            stringResource(R.string.settings_popup_long_press),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        SwitchRow(
            stringResource(R.string.settings_popup_favorite),
            favorite,
            { v -> scope.launch { prefs.setPopupShowFavorite(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_edit),
            edit,
            { v -> scope.launch { prefs.setPopupShowEdit(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_app_info),
            appInfo,
            { v -> scope.launch { prefs.setPopupShowAppInfo(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_move_folder),
            moveFolder,
            { v -> scope.launch { prefs.setPopupShowMoveFolder(v) } },
        )
        SwitchRow(
            stringResource(R.string.settings_popup_hide),
            hide,
            { v -> scope.launch { prefs.setPopupShowHide(v) } },
        )
    }
}

/** A switch that reads and writes its own setting, so it need not be threaded through the screen. */
@Composable
private fun PrefSwitchRow(
    @StringRes label: Int,
    @StringRes detail: Int,
    initial: Boolean,
    value: Prefs.() -> Flow<Boolean>,
    set: suspend Prefs.(Boolean) -> Unit,
) {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val on by prefs.value().collectAsState(initial = initial)
    SwitchRowWithDetail(
        label = stringResource(label),
        detail = stringResource(detail),
        checked = on,
        onCheckedChange = { v -> scope.launch { prefs.set(v) } },
    )
}

@Composable
private fun NotificationDigestRow() {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val on by prefs.notificationDigest.collectAsState(initial = FeatureDefaults.NOTIFICATION_DIGEST)
    SwitchRowWithDetail(
        label = stringResource(R.string.settings_notification_digest),
        detail = stringResource(R.string.settings_notification_digest_detail),
        checked = on,
        onCheckedChange = { v -> scope.launch { prefs.setNotificationDigest(v) } },
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.weight(1f),
        )
        // The row is the target, so the switch itself is not one. With both taking a tap, a
        // press on the switch toggled it and then the row toggled it back, which read as a
        // switch that would not stay where it was put.
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun ScrollTopOnLockRow() {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val on by prefs.scrollTopOnLock.collectAsState(initial = true)
    SwitchRowWithDetail(
        label = stringResource(R.string.settings_scroll_top_on_lock),
        detail = stringResource(R.string.settings_scroll_top_on_lock_detail),
        checked = on,
        onCheckedChange = { v -> scope.launch { prefs.setScrollTopOnLock(v) } },
    )
}

/** Lets apps like Tasker flip favorites' switches (#233), with the key they need to do it. */
@Composable
private fun ExternalSwitchesRow(onCopy: (String) -> Unit) {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    val enabled by prefs.externalSwitchesEnabled.collectAsState(initial = false)
    val key by prefs.externalSwitchKey.collectAsState(initial = null)
    Column {
        SwitchRowWithDetail(
            label = stringResource(R.string.settings_external_switches),
            detail = stringResource(R.string.settings_external_switches_detail),
            checked = enabled,
            onCheckedChange = { on -> scope.launch { prefs.setExternalSwitchesEnabled(on) } },
        )
        val current = key
        if (enabled && current != null) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    stringResource(R.string.settings_external_switches_key, current),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row {
                    TextButton(onClick = { onCopy(current) }) { Text(stringResource(R.string.settings_external_switches_copy)) }
                    TextButton(onClick = { scope.launch { prefs.renewExternalSwitchKey() } }) {
                        Text(stringResource(R.string.settings_external_switches_new_key))
                    }
                }
                Text(
                    stringResource(R.string.settings_external_switches_how),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun SwitchRowWithDetail(
    label: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        // See SwitchRow: the row owns the tap, so the switch does not take one of its own.
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
        )
    }
}

/** Slider plus a pair of steppers, since dragging to an exact value is fiddly. */
/** Shared with the clock widget's own settings, so a size is set the same way everywhere. */
@Composable
internal fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    step: Float = 1f,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(
                onClick = { onValueChange((value - step).coerceIn(range)) },
                enabled = value > range.start,
            ) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.edit_decrease, label))
            }
            Text(
                valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            IconButton(
                onClick = { onValueChange((value + step).coerceIn(range)) },
                enabled = value < range.endInclusive,
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.edit_increase, label))
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPackRow(
    packs: List<IconPackRepository.IconPackInfo>,
    selected: String?,
    showIcons: Boolean,
    showFavoriteIcons: Boolean,
    themed: Boolean,
    onSelect: (String?) -> Unit,
    onSetShowIcons: (Boolean) -> Unit,
    onSetShowFavoriteIcons: (Boolean) -> Unit,
    onSetThemed: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_icon_pack), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledChip(
                stringResource(R.string.settings_icon_pack_default),
                showIcons && !themed && selected == null,
            ) {
                onSetShowIcons(true)
                onSetShowFavoriteIcons(true)
                onSetThemed(false)
                onSelect(null)
            }
            // A chip rather than a switch: themed icons and an icon pack are two answers to
            // the same question, and a switch beside the packs would let you pick both and
            // then wonder which won.
            FilledChip(stringResource(R.string.settings_icon_pack_themed), showIcons && themed) {
                onSetShowIcons(true)
                onSelect(null)
                onSetThemed(true)
            }
            packs.forEach { pack ->
                FilledChip(pack.label, showIcons && !themed && selected == pack.packageName) {
                    onSetShowIcons(true)
                    onSetThemed(false)
                    onSelect(pack.packageName)
                }
            }
            // Not a pack but a choice about packs: no icons anywhere, in one tap. The two
            // switches below can say the same thing and more — either surface on its own —
            // but turning both off is the common answer and should not take two.
            FilledChip(
                stringResource(R.string.settings_icon_pack_no_icons),
                !showIcons && !showFavoriteIcons,
            ) {
                onSetShowIcons(false)
                onSetShowFavoriteIcons(false)
            }
        }
        if (packs.isEmpty()) {
            Text(
                stringResource(R.string.settings_icon_pack_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontRow(
    selected: AppFont,
    fontFile: String?,
    onSelect: (AppFont) -> Unit,
    onPickFile: (Uri) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickFile(uri)
    }
    // Font files are served under a pile of inconsistent mime types — font/ttf, x-font-ttf,
    // application/octet-stream, sometimes nothing at all — so the filter would hide the file
    // as often as it helped.
    fun open() = picker.launch(arrayOf("*/*"))

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_font), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppFont.entries.forEach { f ->
                // Each chip is rendered in the font it selects, so the choice previews itself.
                FilledChip(
                    label = stringResource(f.labelRes()),
                    selected = selected == f,
                    fontFamily = fontFamilyOf(f, fontFile),
                    onClick = {
                        // Nothing to select until there is a file, so the first tap asks for one.
                        if (f == AppFont.CUSTOM && fontFile == null) open() else onSelect(f)
                    },
                )
            }
        }
        if (selected == AppFont.CUSTOM) {
            Text(
                stringResource(R.string.font_custom_detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = { open() }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.font_custom_pick))
            }
        }
    }
}

@Composable
private fun RowPreview(
    app: AppInfo?,
    iconSizeDp: Int,
    labelSizeSp: Int,
    font: AppFont,
    fontFile: String?,
    itemSpacingDp: Int,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            stringResource(R.string.settings_preview),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        // Two rows, because one cannot show the gap between them: spacing was the only
        // thing on this screen with no way to see what the number meant.
        Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            repeat(2) { index ->
                if (index > 0) Spacer(Modifier.height(itemSpacingDp.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (app != null) {
                        AppIcon(app = app, sizeDp = iconSizeDp)
                        Spacer(Modifier.width(16.dp))
                        Text(app.label, fontSize = labelSizeSp.sp, fontFamily = fontFamilyOf(font, fontFile))
                    } else {
                        Text(
                            stringResource(R.string.settings_preview_sample),
                            fontSize = labelSizeSp.sp,
                            fontFamily = fontFamilyOf(font, fontFile),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconShapeRow(selected: IconShape, onSelect: (IconShape) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.icon_shape), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.icon_shape_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconShape.entries.forEach { shape ->
                FilledChip(stringResource(shape.labelRes()), selected == shape) { onSelect(shape) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextColorRow(
    selected: TextColorMode,
    customArgb: Int,
    onSelect: (TextColorMode) -> Unit,
    onSetCustom: (Int) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_text_color), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.settings_text_color_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        // Wraps: five chips no longer fit on one line where three did, and a plain Row
        // answered that by breaking the last label down the screen a letter at a time.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextColorMode.entries.forEach { mode ->
                FilledChip(stringResource(mode.labelRes()), selected == mode) {
                    onSelect(mode)
                    if (mode == TextColorMode.CUSTOM) picking = true
                }
            }
        }
        if (selected == TextColorMode.CUSTOM) {
            TextButton(onClick = { picking = true }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.text_color_pick))
            }
        }
    }

    if (picking) {
        ColorPickerDialog(
            initial = customArgb,
            onConfirm = { onSetCustom(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

/**
 * The settings screen shows one of these at a time; the first screen is the list of them.
 *
 * Grouped by the surface each option acts on rather than by what kind of option it is. A-Z
 * settings used to be spread through Behavior while the search options sat nowhere near the
 * list they search, which meant knowing the implementation to find anything.
 */
private enum class SettingsSection(@StringRes val labelRes: Int) {
    APPEARANCE(R.string.settings_section_appearance),
    HOME(R.string.settings_section_home),
    APP_LIST(R.string.settings_section_app_list),
    GESTURES(R.string.settings_section_gestures),
    NOTIFICATIONS(R.string.settings_section_notifications),
    APPS(R.string.settings_section_apps),
    BACKUP(R.string.settings_section_backup),
    ABOUT(R.string.settings_section_about),
}

/**
 * One row of settings, as data rather than as a call in a section body.
 *
 * [keywords] is what else the row answers to, for the search box: the words someone would
 * reach for who does not already know what this screen calls the thing.
 */
private class SettingsEntry(
    val section: SettingsSection,
    val title: String,
    val keywords: String = "",
    val visible: Boolean = true,
    val content: @Composable () -> Unit,
) {
    fun matches(query: String): Boolean {
        val q = query.trim()
        return title.contains(q, ignoreCase = true) || keywords.contains(q, ignoreCase = true)
    }
}

@Composable
private fun BackupRow(label: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            modifier = Modifier.padding(4.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun DimColorRow(dimColor: Int, onSetDimColor: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { picking = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_dim_color), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.settings_dim_color_detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(Color(dimColor), CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), CircleShape)
        )
    }
    if (picking) {
        ColorPickerDialog(
            initial = dimColor,
            onConfirm = { onSetDimColor(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun BadgeColorRow(badgeColor: Int?, onSetBadgeColor: (Int?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val shown = badgeColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { picking = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.settings_notification_badge_color),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (badgeColor != null) {
            TextButton(onClick = { onSetBadgeColor(null) }) { Text(stringResource(R.string.action_reset)) }
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(shown, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), CircleShape)
        )
    }
    if (picking) {
        ColorPickerDialog(
            initial = shown.toArgb(),
            onConfirm = { onSetBadgeColor(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

/** A swatch to tap or a hex value to type; enough for picking a text color, and no library. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorPickerDialog(initial: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var hex by remember { mutableStateOf(String.format("%06X", initial and 0xFFFFFF)) }
    val parsed = remember(hex) { hex.toIntOrNull(16)?.let { 0xFF000000.toInt() or it } }

    // The palette Android derived from the wallpaper, offered first: picking a color that
    // already belongs to the wallpaper is most of what anyone wants here, and typing its hex
    // is not something anyone knows off-hand.
    // The same palette the Material text color comes from, so the swatch you pick here and
    // the color that option gives you are drawn from one scheme. MaterialTheme's own follows
    // the system dark mode instead, which disagrees the moment a light wallpaper meets a dark
    // system theme.
    val scheme = rememberWallpaperPalette() ?: MaterialTheme.colorScheme
    val fromWallpaper = listOf(
        scheme.primary, scheme.secondary, scheme.tertiary,
        scheme.primaryContainer, scheme.surfaceVariant, scheme.surface,
    ).map { it.toArgb() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.text_color_pick)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.color_from_wallpaper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fromWallpaper.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(argb), CircleShape)
                                .border(
                                    width = if (parsed == argb) 3.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                )
                                .clickable { hex = String.format("%06X", argb and 0xFFFFFF) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SWATCHES.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(argb), CircleShape)
                                .border(
                                    width = if (parsed == argb) 3.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                )
                                .clickable { hex = String.format("%06X", argb and 0xFFFFFF) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it.filter { c -> c.isDigit() || c in 'a'..'f' || c in 'A'..'F' }.take(6) },
                    singleLine = true,
                    label = { Text("#RRGGBB") },
                    isError = parsed == null,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) {
                Text(stringResource(R.string.action_done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val SWATCHES = listOf(
    0xFFFFFFFF.toInt(), 0xFFE3E8EC.toInt(), 0xFF9AA5B1.toInt(), 0xFF10161C.toInt(),
    0xFFEF5350.toInt(), 0xFFFFA726.toInt(), 0xFFFFEE58.toInt(), 0xFF66BB6A.toInt(),
    0xFF26C6DA.toInt(), 0xFF42A5F5.toInt(), 0xFF7E57C2.toInt(), 0xFFEC407A.toInt(),
)

/**
 * Getting to the accessibility toggle, and to the screen that unblocks it.
 *
 * Android 13 and later refuse to let an app installed outside an app store be switched on
 * under Accessibility at all — the toggle is there but greyed, with no explanation offered at
 * the point of failure. It has to be unblocked first from the app's own info screen, under the
 * overflow menu, so that screen is one tap away here rather than something to go hunting for.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessibilityActions(onOpenAccessibilitySettings: () -> Unit, onOpenAppInfo: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledChip(stringResource(R.string.settings_app_info), selected = false, onClick = onOpenAppInfo)
        FilledChip(stringResource(R.string.settings_enable), selected = false, onClick = onOpenAccessibilitySettings)
    }
}

@Composable
private fun QuickLaunchRow(label: String, value: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                value ?: stringResource(R.string.settings_quick_launch_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlignmentRow(label: String, selected: HomeAlignment, onSelect: (HomeAlignment) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HomeAlignment.entries.forEach { option ->
                FilledChip(
                    label = stringResource(option.labelRes()),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconSideRow(selected: IconSide, onSelect: (IconSide) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_icon_side), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconSide.entries.forEach { option ->
                FilledChip(
                    label = stringResource(option.labelRes()),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

/**
 * Where the favorites come from: the list you keep, or the apps you actually open.
 *
 * The count only appears for the computed one, since the manual list is as long as you made it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesSourceRow(
    selected: FavoritesSource,
    count: Int,
    onSelect: (FavoritesSource) -> Unit,
    onSetCount: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_favorites_source), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FavoritesSource.entries.forEach { source ->
                FilledChip(stringResource(source.labelRes()), selected == source) { onSelect(source) }
            }
        }
    }
    if (selected == FavoritesSource.FREQUENT) {
        SliderRow(
            label = stringResource(R.string.settings_frequent_count),
            value = count.toFloat(),
            range = FREQUENT_RANGE.first.toFloat()..FREQUENT_RANGE.last.toFloat(),
            valueLabel = count.toString(),
            onValueChange = { onSetCount(it.toInt()) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutSwipeRow(selected: ShortcutSwipe, onSelect: (ShortcutSwipe) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_swipe_shortcuts), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.settings_swipe_shortcuts_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShortcutSwipe.entries.forEach { mode ->
                FilledChip(stringResource(mode.labelRes()), selected == mode) { onSelect(mode) }
            }
        }
    }
}

/**
 * How far the A-Z wave reaches toward the middle, and the letter bubble with it (#163).
 *
 * Drawn at the size it really is: the strip, the bulge and the bubble keep their true distances
 * from the screen edge, so what the slider shows is where the bubble will land over the list.
 */
@Composable
private fun ScrubReachRow(
    percent: Int,
    bubbleShape: ScrubBubbleShape,
    side: EdgeSide,
    onChange: (Int) -> Unit,
) {
    val reach = percent / 100f
    val fromLeft = side == EdgeSide.LEFT
    val anchor = if (fromLeft) Alignment.TopStart else Alignment.TopEnd
    val letters = "HIJKLMNOP"
    val spacing = 18.dp
    val middle = letters.length / 2
    val bubble = 72.dp
    val previewHeight = spacing * letters.length
    val onSurface = MaterialTheme.colorScheme.onSurface
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        SliderRow(
            label = stringResource(R.string.settings_scrub_reach),
            value = percent.toFloat(),
            range = SCRUB_REACH_RANGE.first.toFloat()..SCRUB_REACH_RANGE.last.toFloat(),
            valueLabel = "$percent%",
            onValueChange = { onChange(it.roundToInt()) },
            step = 5f,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .background(onSurface.copy(alpha = 0.05f)),
        ) {
            // Stand-ins for app names, so it shows what the bubble covers.
            Column(
                modifier = Modifier
                    .align(if (fromLeft) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                listOf(0.55f, 0.4f, 0.6f, 0.45f, 0.5f).forEach { share ->
                    Box(
                        Modifier
                            .fillMaxWidth(share)
                            .height(10.dp)
                            .background(onSurface.copy(alpha = 0.15f), RoundedCornerShape(5.dp)),
                    )
                }
            }
            letters.forEachIndexed { index, c ->
                val d = (index - middle).toFloat()
                // The same bell the strip draws, its finger held on the middle letter.
                val outward = scrubBellDp(reach) * kotlin.math.exp(-(d * d) / (2f * 2.6f * 2.6f))
                Box(
                    modifier = Modifier
                        .align(anchor)
                        .offset(
                            x = (scrubEdgeInsetDp() + outward).dp.let { if (fromLeft) it else -it },
                            y = spacing * index,
                        )
                        .size(20.dp, spacing),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(c.toString(), fontSize = 13.sp, color = onSurface.copy(alpha = if (index == middle) 1f else 0.6f))
                }
            }
            if (bubbleShape != ScrubBubbleShape.HIDDEN) {
                val inset = scrubBubbleInsetDp(reach).dp
                Box(
                    modifier = Modifier
                        .align(anchor)
                        .offset(
                            x = if (fromLeft) inset else -inset,
                            y = spacing * middle + spacing / 2 - bubble / 2,
                        )
                        .size(bubble)
                        .background(
                            Color.Black.copy(alpha = 0.6f),
                            when (bubbleShape) {
                                ScrubBubbleShape.CIRCLE -> CircleShape
                                ScrubBubbleShape.SQUARE -> RectangleShape
                                else -> RoundedCornerShape(22.dp)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(letters[middle].toString(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrubBubbleShapeRow(selected: ScrubBubbleShape, onSelect: (ScrubBubbleShape) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_scrub_bubble), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScrubBubbleShape.entries.forEach { shape ->
                FilledChip(stringResource(shape.labelRes()), selected == shape) { onSelect(shape) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrubStyleRow(selected: ScrubStyle, onSelect: (ScrubStyle) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_scrub_style), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScrubStyle.entries.forEach { style ->
                FilledChip(stringResource(style.labelRes()), selected == style) { onSelect(style) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EdgeSideRow(selected: EdgeSide, onSelect: (EdgeSide) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_edge_side), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EdgeSide.entries.forEach { side ->
                FilledChip(stringResource(side.labelRes()), selected == side) { onSelect(side) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StripSideRow(mirror: Boolean, onSelect: (Boolean) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.settings_strip_side), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(false to R.string.strip_side_same, true to R.string.strip_side_mirror).forEach { (option, label) ->
                FilledChip(stringResource(label), mirror == option) { onSelect(option) }
            }
        }
        Text(
            stringResource(R.string.settings_strip_side_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Shared with the clock widget's own settings, which offers the same kind of choices. */
@Composable
internal fun FilledChip(
    label: String,
    selected: Boolean,
    fontFamily: FontFamily? = null,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = fontFamily,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}