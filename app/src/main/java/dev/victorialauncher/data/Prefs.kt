// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.victorialauncher.ui.home.HomeLayout
import dev.victorialauncher.ui.theme.DEFAULT_SHADOW_STRENGTH
import dev.victorialauncher.ui.theme.ThemePreset
import dev.victorialauncher.ui.theme.SHADOW_STRENGTH_RANGE
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class EdgeSide { LEFT, RIGHT, BOTH }

/** How the A-Z strip moves under a fingertip. */
enum class ScrubStyle { BELL, RIPPLE }

/** The bubble that shows the letter under a finger on the A-Z strip, or none at all. */
enum class ScrubBubbleShape { ROUNDED, CIRCLE, SQUARE, HIDDEN }

/**
 * Tunables for the ripple strip's wave simulation.
 *
 * @property speed how fast ripples travel along the strip, in letters per second
 * @property damping how quickly they die out (1/s); low values ring for longer
 * @property stiffness how hard the strip is pulled toward the bell under the finger; low
 *   values lag and wobble, high values track tightly
 */
data class RippleParams(
    val speed: Float = 30f,
    val damping: Float = 20f,
    val stiffness: Float = 600f,
) {
    companion object {
        val SPEED_RANGE = 4f..60f
        val DAMPING_RANGE = 0.5f..40f
        val STIFFNESS_RANGE = 5f..1200f
    }
}

/**
 * Which way an app row is swiped to reach the shortcuts it publishes.
 *
 * A direction and not a switch because only one of the two does anything, and which one should
 * be the useful one is a question about the hand holding the phone.
 */
enum class ShortcutSwipe { OFF, RIGHT, LEFT }

/** Which edge favorites and app rows line up against. */
enum class HomeAlignment { LEFT, CENTER, RIGHT }

/** Which side of an app's name its icon sits on. */
enum class IconSide { LEFT, RIGHT }

/** The two swipe directions under the favorites that can launch an app. */
enum class QuickLaunchSlot { LEFT, RIGHT }

/** Which edge an app is carried in from when it is opened by a sideways swipe. */

/**
 * Where the favorites section gets its apps.
 *
 * FREQUENT is the same section drawn from what has actually been opened, so everything that
 * renders a favorite renders one of these too — it is the list that is computed, not the row.
 */
enum class FavoritesSource { MANUAL, FREQUENT }

/** Enough to be a shortlist, not so many that the section becomes the app list again. */
val FREQUENT_RANGE = 3..12

/**
 * How far down the viewport a scrubbed letter may be parked.
 *
 * Nearly the whole screen. The top is the top, and the only reason to stop short of the
 * bottom is that past this the letter's own row is half off the screen and there is nothing
 * under it to read — which is a broken state rather than a taste anyone holds.
 */
val SECTION_TOP_RANGE = 0..90

/** Rows a second a held letter walks the list at. */
val HOLD_SCROLL_RANGE = 1..12

/** Past about this the strip is being pushed off the edge it belongs to. */
val EDGE_ZONE_INSET_RANGE = 0..32

/** Enough to be a list of what is new, short of being a second app list. */
val RECENT_SECTION_RANGE = 3..15

/** How far the A-Z wave reaches toward the middle, as a percent of its full reach. */
val SCRUB_REACH_RANGE = 30..100
enum class AppFont { SYSTEM, SANS_SERIF, SERIF, MONOSPACE, CUSTOM }

/** AUTO picks light or dark text from the wallpaper's own colors. */
enum class TextColorMode { AUTO, LIGHT, DARK, MATERIAL, CUSTOM }

/**
 * The mask an icon is drawn through.
 *
 * SYSTEM leaves the drawable alone, which means whatever shape the device already applies.
 * The rest re-mask an adaptive icon's own layers; an icon that is not adaptive has no safe
 * zone to cut into, so it is left as it is whatever this says.
 */
enum class IconShape { SYSTEM, CIRCLE, ROUNDED, SQUARE }

/** When the A-Z strip shows on the home screen itself. */
enum class AzStripVisibility { NEVER, LANDSCAPE, ALWAYS }

private const val PREFS_NAME = "victoria_prefs"

@Volatile
private var store: DataStore<Preferences>? = null
private val storeLock = Any()

/**
 * The one store for the whole process: two open on the same file is an error.
 *
 * Built by hand rather than through the property delegate because recovering from a damaged
 * file needs to know where the file is, and the delegate's corruption handler is never told.
 * Without one, a file that does not parse throws on every read, which for a home app is a
 * crash at every start and a phone stuck restarting it.
 */
private val Context.dataStore: DataStore<Preferences>
    get() = store ?: synchronized(storeLock) {
        store ?: applicationContext.let { app ->
            val file = app.preferencesDataStoreFile(PREFS_NAME)
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { salvagePreferences(file) },
                produceFile = { file },
            )
        }.also { store = it }
    }

/** Bumped only if the shape of an exported file changes, so an old one can be refused. */
private const val EXPORT_FORMAT = 1

/** Most widgets one stack (the home slot or a folder) may hold while the limit is switched on. */
const val MAX_STACKED_WIDGETS = 4

/** Whether a stack already holding [count] widgets takes another. */
fun canAddWidget(count: Int, limited: Boolean): Boolean = !limited || count < MAX_STACKED_WIDGETS

/** [json] to write out, and whether anything belonging to the private space was left out of it. */
data class ExportResult(val json: String, val omittedPrivateSpace: Boolean)

class Prefs(private val context: Context) {

    // The settings whose values are app keys take their names from PrivateSpaceExport, which is
    // what has to recognise every one of them by name to keep a locked space out of a backup. A
    // name spelled out in both places is a name that can be changed in one of them.
    private object Keys {
        val HIDDEN_APPS = stringSetPreferencesKey(PREF_HIDDEN_APPS)
        val FREQUENT_EXCLUDED = stringSetPreferencesKey(PREF_FREQUENT_EXCLUDED)
        val FREQUENT_PINNED = stringSetPreferencesKey(PREF_FREQUENT_PINNED)
        val FAVORITES = stringPreferencesKey(PREF_FAVORITES)
        val FOLDERS = stringPreferencesKey(PREF_FOLDERS)
        val NAME_OVERRIDES = stringPreferencesKey(PREF_NAME_OVERRIDES)
        val SEARCH_NICKNAMES = stringPreferencesKey(PREF_SEARCH_NICKNAMES)
        val SEARCH_TAGS = stringPreferencesKey(PREF_SEARCH_TAGS)
        val TAG_FOLDERS = stringPreferencesKey(PREF_TAG_FOLDERS)
        val TAG_ALIASES = stringPreferencesKey(PREF_TAG_ALIASES)
        val TAGS_ENABLED = booleanPreferencesKey("tags_enabled")
        val TAG_ROWS_ENABLED = booleanPreferencesKey("tag_rows_enabled")
        val TAG_SUGGESTIONS_ENABLED = booleanPreferencesKey("tag_suggestions_enabled")
        val CONTEXT_RULES = stringPreferencesKey(PREF_CONTEXT_RULES)
        val EXTERNAL_SWITCHES_ENABLED = booleanPreferencesKey("external_switches_enabled")
        val EXTERNAL_SWITCH_KEY = stringPreferencesKey("external_switch_key")
        val EXTERNAL_SWITCHES_ON = stringSetPreferencesKey("external_switches_on")
        val ICON_OVERRIDES = stringPreferencesKey(PREF_ICON_OVERRIDES)
        val HOME_ICON_OVERRIDES = stringPreferencesKey(PREF_HOME_ICON_OVERRIDES)
        val ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        val LABEL_SIZE_SP = intPreferencesKey("label_size_sp")
        val ITEM_SPACING_DP = intPreferencesKey("item_spacing_dp")
        val SIDE_PADDING_DP = intPreferencesKey("side_padding_dp")
        val NOW_PLAYING_HEIGHT_DP = intPreferencesKey("now_playing_height_dp")
        val NOW_PLAYING_PAD_TOP = intPreferencesKey("now_playing_pad_top")
        val NOW_PLAYING_PAD_BOTTOM = intPreferencesKey("now_playing_pad_bottom")
        val WIDGET_PAD_TOP = intPreferencesKey("widget_pad_top")
        val WIDGET_PAD_BOTTOM = intPreferencesKey("widget_pad_bottom")
        val FAVORITES_PAD_TOP = intPreferencesKey("favorites_pad_top")
        val FAVORITES_PAD_BOTTOM = intPreferencesKey("favorites_pad_bottom")
        val FONT = stringPreferencesKey("font")
        val FONT_FILE = stringPreferencesKey("font_file")
        val TEXT_COLOR_CUSTOM = intPreferencesKey("text_color_custom")
        val DIM_COLOR = intPreferencesKey("dim_color")
        val ALLOW_ROTATION = booleanPreferencesKey("allow_rotation")
        val SWIPE_FOR_SHORTCUTS = booleanPreferencesKey("swipe_for_shortcuts")
        val SHORTCUT_SWIPE = stringPreferencesKey("shortcut_swipe")
        val THEMED_ICONS = booleanPreferencesKey("themed_icons")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val POPUP_SHOW_NOTIFICATIONS = booleanPreferencesKey("popup_show_notifications")
        val POPUP_SHOW_SHORTCUTS = booleanPreferencesKey("popup_show_shortcuts")
        val POPUP_SHOW_ACTIONS = booleanPreferencesKey("popup_show_notification_actions")
        val POPUP_SHOW_FAVORITE = booleanPreferencesKey("popup_show_favorite")
        val POPUP_SHOW_EDIT = booleanPreferencesKey("popup_show_edit")
        val POPUP_SHOW_APP_INFO = booleanPreferencesKey("popup_show_app_info")
        val POPUP_SHOW_MOVE_FOLDER = booleanPreferencesKey("popup_show_move_folder")
        val POPUP_SHOW_HIDE = booleanPreferencesKey("popup_show_hide")
        val NOTIFICATION_DIGEST = booleanPreferencesKey("notification_digest")
        val DOTS_MODE = booleanPreferencesKey("dots_mode")
        val USAGE_BREAKER_ENABLED = booleanPreferencesKey("usage_breaker_enabled")
        val USAGE_BREAKER_LIMIT = intPreferencesKey("usage_breaker_limit_min")
        val USAGE_BREAKER_APPS = stringSetPreferencesKey("usage_breaker_apps")
        val USAGE_NUDGE_DISMISSED = stringSetPreferencesKey("usage_nudge_dismissed")
        val MUSIC_SUGGEST_ENABLED = booleanPreferencesKey("music_suggest_enabled")
        val MUSIC_APPS = stringSetPreferencesKey(PREF_MUSIC_APPS)
        val FOCUS_HOURS = booleanPreferencesKey("focus_hours_enabled")
        val FOCUS_WINDOWS = stringPreferencesKey("focus_hours_windows")
        val FOCUS_WIFI = stringPreferencesKey("focus_hours_wifi")
        val SUGGESTED_APPS = booleanPreferencesKey("suggested_apps")
        val LIMIT_WIDGETS = booleanPreferencesKey("limit_widgets")
        val FOLDER_SWIPE_MENU = booleanPreferencesKey("folder_swipe_menu")
        val NOTIFICATION_LINE_REPLY = booleanPreferencesKey("notification_line_reply")
        val NOW_PLAYING_ONLY_LIVE = booleanPreferencesKey("now_playing_only_live")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val HIDE_NAV_BAR = booleanPreferencesKey("hide_nav_bar")
        val HIDE_STATUS_BAR_APPLIST = booleanPreferencesKey("hide_status_bar_applist")
        val DIM_WALLPAPER_ALPHA = floatPreferencesKey("dim_wallpaper_alpha")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTICS_IGNORE_SYSTEM = booleanPreferencesKey("haptics_ignore_system")
        val DIM_HOME_ALPHA = floatPreferencesKey("dim_home_alpha")
        val SHOW_FAVORITE_LABELS = booleanPreferencesKey("show_favorite_labels")
        val TEXT_COLOR_MODE = stringPreferencesKey("text_color_mode")
        val DOUBLE_TAP_TO_LOCK = booleanPreferencesKey("double_tap_to_lock")
        val EDGE_SIDE = stringPreferencesKey("edge_side")
        val STRIP_MIRROR = booleanPreferencesKey("strip_mirror")
        val SCRUB_STYLE = stringPreferencesKey("scrub_style")
        val SCRUB_BUBBLE_SHAPE = stringPreferencesKey("scrub_bubble_shape")
        val SCRUB_REACH_PERCENT = intPreferencesKey("scrub_reach_percent")
        val RIPPLE_SPEED = floatPreferencesKey("ripple_speed")
        val RIPPLE_DAMPING = floatPreferencesKey("ripple_damping")
        val RIPPLE_STIFFNESS = floatPreferencesKey("ripple_stiffness")
        val ALWAYS_SHOW_AZ = booleanPreferencesKey("always_show_az")
        val AZ_STRIP_VISIBILITY = stringPreferencesKey("az_strip_visibility")
        val SHOW_ALPHABET = booleanPreferencesKey("show_alphabet")
        val ALIGN_RIGHT = booleanPreferencesKey("align_right")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val NOW_PLAYING_ENABLED = booleanPreferencesKey("now_playing_enabled")
        val WIDGET_ID = intPreferencesKey("widget_id")
        val WIDGET_POSITION = intPreferencesKey("widget_position")
        val HOME_LAYOUT = stringPreferencesKey("home_layout")
        val LONE_WIDGET_HEIGHTS = stringPreferencesKey("lone_widget_heights")
        val LONE_WIDGET_SIDES = stringPreferencesKey("lone_widget_sides")
        val SCROLL_TOP_ON_LOCK = booleanPreferencesKey("scroll_top_on_lock")
        val AZ_CLEAR_OF_WIDGETS = booleanPreferencesKey("az_clear_of_widgets")
        val WIDGET_HEIGHT_DP = intPreferencesKey("widget_height_dp")
        val WIDGET_IDS = stringPreferencesKey("widget_ids")
        val WIDGETS_STACKED = booleanPreferencesKey("widgets_stacked")
        val WIDGET_HEIGHT_AUTO = booleanPreferencesKey("widget_height_auto")
        val WIDGET_SIDE_PADDING_DP = intPreferencesKey("widget_side_padding_dp")
        val WIDGET_OFFSET_X_DP = intPreferencesKey("widget_offset_x_dp")
        val SWIPE_UP_OPENS_LIST = booleanPreferencesKey("swipe_up_opens_list")
        val APPLIST_SEARCH_ENABLED = booleanPreferencesKey("applist_search_enabled")
        val APPLIST_SEARCH_BOTTOM = booleanPreferencesKey("applist_search_bottom")
        val APPLIST_SEARCH_HIDDEN = booleanPreferencesKey("applist_search_hidden")
        val SORT_BY_USAGE = booleanPreferencesKey("sort_by_usage")
        val SORT_BY_ICON_COLOR = booleanPreferencesKey("sort_by_icon_color")
        val LAUNCH_COUNTS = stringPreferencesKey(PREF_LAUNCH_COUNTS)
        val FAVORITE_SWIPE_ACTIONS = booleanPreferencesKey("favorite_swipe_actions")
        val FAVORITE_SWIPES = stringPreferencesKey(PREF_FAVORITE_SWIPES)
        val EDGE_ZONE_WIDTH_DP = intPreferencesKey("edge_zone_width_dp")
        val EDGE_ZONE_INSET_DP = intPreferencesKey("edge_zone_inset_dp")
        val EDGE_ZONE_INSET_AUTO = booleanPreferencesKey("edge_zone_inset_auto")
        val QUICK_LAUNCH_LEFT = stringPreferencesKey(PREF_QUICK_LAUNCH_LEFT)
        val QUICK_LAUNCH_RIGHT = stringPreferencesKey(PREF_QUICK_LAUNCH_RIGHT)
        val SWIPE_UP_ACTION = stringPreferencesKey(PREF_SWIPE_UP_ACTION)
        val SWIPE_DOWN_ACTION = stringPreferencesKey(PREF_SWIPE_DOWN_ACTION)
        val LAYOUT_DEFAULTS_VERSION = intPreferencesKey("layout_defaults_version")
        val WELCOME_SEEN = booleanPreferencesKey("welcome_seen")
        val DIM_OTHERS_SCRUBBING = booleanPreferencesKey("dim_others_scrubbing")
        val MARK_WORK_APPS = booleanPreferencesKey("mark_work_apps")
        val TEXT_SHADOW = booleanPreferencesKey("text_shadow")
        val TEXT_SHADOW_STRENGTH = intPreferencesKey("text_shadow_strength")
        val COMPACT_TAP_AREA = booleanPreferencesKey("compact_tap_area")
        val STAY_AFTER_PRIVATE_UNLOCK = booleanPreferencesKey("stay_after_private_unlock")
        val PRIVATE_SPACE_SECTION = booleanPreferencesKey("private_space_section")
        val FOLDERS_IN_APP_LIST = booleanPreferencesKey("folders_in_app_list")
        val FOLDERS_AT_TOP = booleanPreferencesKey("folders_at_top")
        val HIDE_FOLDER_APPS = booleanPreferencesKey("hide_folder_apps")
        val CLOSE_LIST_FOLDERS = booleanPreferencesKey("close_list_folders")
        val RECENT_SECTION = booleanPreferencesKey("recent_section")
        val RECENT_SECTION_COUNT = intPreferencesKey("recent_section_count")
        val SHOW_APP_ICONS = booleanPreferencesKey("show_app_icons")
        val SHOW_FAVORITE_ICONS = booleanPreferencesKey("show_favorite_icons")
        val FAVORITES_SOURCE = stringPreferencesKey("favorites_source")
        val FREQUENT_COUNT = intPreferencesKey("frequent_count")
        val SHOW_LIST_HEADERS = booleanPreferencesKey("show_list_headers")
        val NOTIFICATION_BADGES = booleanPreferencesKey("notification_badges")
        val NOTIFICATION_PREVIEWS = booleanPreferencesKey("notification_previews")
        val NOTIFICATION_TEXT_SP = intPreferencesKey("notification_text_sp")
        val NOTIFICATION_BADGE_COLOR = intPreferencesKey("notification_badge_color")
        val SECTION_TOP_PERCENT = intPreferencesKey("section_top_percent")
        val CLOSE_FOLDER_ON_LAUNCH = booleanPreferencesKey("close_folder_on_launch")
        val ONE_FOLDER_OPEN = booleanPreferencesKey("one_folder_open")
        val SHOW_SETTINGS_ROW = booleanPreferencesKey("show_settings_row")
        val CORNER_BUTTON_KEY = stringPreferencesKey("corner_button_key")
        val AUTO_KEYBOARD = booleanPreferencesKey("auto_keyboard")
        val LAST_LETTER_TO_LINE = booleanPreferencesKey("last_letter_to_line")
        val FAVORITES_EVER_SET = booleanPreferencesKey("favorites_ever_set")
        val EDGE_ZONE_BAND_ONLY = booleanPreferencesKey("edge_zone_band_only")
        val HOLD_SCROLL = booleanPreferencesKey("hold_scroll")
        val STRIP_FOLLOWS_PAST_ENDS = booleanPreferencesKey("strip_follows_past_ends")
        val RELEASE_TO_LAUNCH = booleanPreferencesKey("release_to_launch")
        val WEB_SEARCH_FALLBACK = booleanPreferencesKey("web_search_fallback")
        val SWIPE_UP_OPENS_SEARCH = booleanPreferencesKey("swipe_up_opens_search")
        val SEARCH_BOX_ONLY = booleanPreferencesKey("search_box_only")
        val VOICE_SONG_BUTTONS = booleanPreferencesKey("voice_song_buttons")
        val RECENTS_IN_SEARCH = booleanPreferencesKey("recents_in_search")
        val RECENTS_IN_SEARCH_SOURCE = stringPreferencesKey("recents_in_search_source")
        val RECENT_LAUNCHES = stringPreferencesKey(PREF_RECENT_LAUNCHES)
        val HOLD_SCROLL_SPEED = intPreferencesKey("hold_scroll_speed")
        val ALIGNMENT = stringPreferencesKey("alignment")
        val APPLIST_ALIGNMENT = stringPreferencesKey("applist_alignment")
        val ICON_SIDE = stringPreferencesKey("icon_side")
        val STATUS_BAR_PEEK_SECONDS = intPreferencesKey("status_bar_peek_seconds")
        val AZ_BAND_TOP_FRACTION = floatPreferencesKey("az_band_top_fraction")
        val AZ_BAND_HEIGHT_FRACTION = floatPreferencesKey("az_band_height_fraction")
    }

    /** Every padding a user can set by hand; their presence is what retires the first-run layout. */
    private val padKeys = listOf(
        Keys.NOW_PLAYING_PAD_TOP,
        Keys.NOW_PLAYING_PAD_BOTTOM,
        Keys.WIDGET_PAD_TOP,
        Keys.WIDGET_PAD_BOTTOM,
        Keys.FAVORITES_PAD_TOP,
        Keys.FAVORITES_PAD_BOTTOM,
    )

    private val data get() = context.dataStore.data

    companion object {
        /** Every key edit layout writes to, for its undo and cancel. A new one belongs here. */
        internal val LAYOUT_KEYS: List<Preferences.Key<*>>
            get() = listOf(
                // Order and placement, and which widgets there are.
                Keys.FAVORITES, Keys.HOME_LAYOUT, Keys.WIDGET_POSITION, Keys.WIDGET_IDS, Keys.WIDGET_ID,
                // Spacing.
                Keys.NOW_PLAYING_PAD_TOP, Keys.NOW_PLAYING_PAD_BOTTOM, Keys.WIDGET_PAD_TOP,
                Keys.WIDGET_PAD_BOTTOM, Keys.FAVORITES_PAD_TOP, Keys.FAVORITES_PAD_BOTTOM,
                // Sizes and sideways placement.
                Keys.SIDE_PADDING_DP, Keys.WIDGET_SIDE_PADDING_DP, Keys.WIDGET_OFFSET_X_DP,
                Keys.LONE_WIDGET_SIDES, Keys.LONE_WIDGET_HEIGHTS, Keys.WIDGET_HEIGHT_DP,
                Keys.WIDGET_HEIGHT_AUTO, Keys.NOW_PLAYING_HEIGHT_DP,
                // The A-Z strip range.
                Keys.AZ_BAND_TOP_FRACTION, Keys.AZ_BAND_HEIGHT_FRACTION,
                // The look panel.
                Keys.ICON_SIZE_DP, Keys.LABEL_SIZE_SP, Keys.ITEM_SPACING_DP, Keys.ALIGNMENT,
                Keys.ALIGN_RIGHT, Keys.WIDGETS_STACKED,
            )
    }

    val layoutSnapshot: Flow<LayoutSnapshot>
        get() = data.map { it.layoutSnapshot(LAYOUT_KEYS) }.distinctUntilChanged()

    /** One write, so the home screen never shows a half restored layout. */
    suspend fun restoreLayout(snapshot: LayoutSnapshot) {
        context.dataStore.edit { it.restoreLayout(LAYOUT_KEYS, snapshot) }
    }

    /**
     * Every stored setting as JSON, for moving a set-up to another phone or keeping it.
     *
     * Written from the store itself rather than a list of keys kept alongside it, because a
     * list like that is only right until the next setting is added and nobody remembers it.
     * The type travels with each value, since JSON cannot tell 1 from 1L from 1.0f and the
     * store very much can.
     *
     * A custom font is a path into this app's own storage, so it points at nothing on another
     * phone; the font falls back to the default there until one is picked again.
     *
     * [privateSerial] is the private space's profile serial, when there is one, so its apps —
     * and how often they were opened — never leave the device in a file the user can save
     * anywhere. Passed in rather than looked up here because resolving it needs Android types
     * this class otherwise avoids; the caller already has it from the same read that decided
     * what to show on screen.
     */
    suspend fun exportJson(stripOtherProfiles: Boolean): ExportResult {
        val stored = data.first()
        val values = JSONObject()
        var omittedPrivateSpace = false
        stored.asMap().forEach { (key, rawValue) ->
            val value = stripPrivateSpaceFromExport(
                key.name, rawValue, stripOtherProfiles, stored[Keys.SEARCH_TAGS],
            )
            if (value == null) {
                omittedPrivateSpace = true
                return@forEach
            }
            if (value != rawValue) omittedPrivateSpace = true
            val entry = JSONObject()
            when (value) {
                is Boolean -> entry.put("type", "boolean").put("value", value)
                is Int -> entry.put("type", "int").put("value", value)
                is Long -> entry.put("type", "long").put("value", value)
                is Float -> entry.put("type", "float").put("value", value.toDouble())
                is String -> entry.put("type", "string").put("value", value)
                is Set<*> -> entry.put("type", "stringSet")
                    .put("value", JSONArray().apply { value.forEach { put(it.toString()) } })
                else -> return@forEach
            }
            values.put(key.name, entry)
        }
        val json = JSONObject()
            .put("format", EXPORT_FORMAT)
            .put("app", "Victoria Launcher")
            .put("values", values)
            .toString(2)
        return ExportResult(json, omittedPrivateSpace)
    }

    /**
     * Replaces every setting with the ones in [text]. Returns false if it is not ours.
     *
     * Parsed fully before anything is written: a half-read file that had already cleared the
     * store would leave someone with neither their old set-up nor the one they were restoring.
     */
    suspend fun importJson(text: String): Boolean {
        val parsed = runCatching {
            val root = JSONObject(text)
            if (root.optInt("format") != EXPORT_FORMAT) return false
            val values = root.getJSONObject("values")
            buildList {
                values.keys().forEach { name ->
                    val entry = values.getJSONObject(name)
                    // Pair(...) rather than `to`: DataStore has an infix `to` of its own on
                    // Key, which builds a Preferences.Pair and not the one wanted here.
                    val pair: Pair<Preferences.Key<*>, Any> = when (entry.getString("type")) {
                        "boolean" -> Pair(booleanPreferencesKey(name), entry.getBoolean("value"))
                        "int" -> Pair(intPreferencesKey(name), entry.getInt("value"))
                        "long" -> Pair(longPreferencesKey(name), entry.getLong("value"))
                        "float" -> Pair(floatPreferencesKey(name), entry.getDouble("value").toFloat())
                        "string" -> Pair(stringPreferencesKey(name), entry.getString("value"))
                        "stringSet" -> {
                            val array = entry.getJSONArray("value")
                            Pair(
                                stringSetPreferencesKey(name),
                                (0 until array.length()).map { array.getString(it) }.toSet(),
                            )
                        }
                        else -> return@forEach
                    }
                    add(pair)
                }
            }
        }.getOrNull() ?: return false

        context.dataStore.edit { store ->
            store.clear()
            parsed.forEach { (key, value) ->
                @Suppress("UNCHECKED_CAST")
                store[key as Preferences.Key<Any>] = value
            }
        }
        return true
    }

    /** Favorites are stored as one newline-joined string; these are the only two readers. */
    private fun readFavorites(pref: Preferences): List<String> =
        pref[Keys.FAVORITES]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

    private fun MutablePreferences.writeFavorites(list: List<String>) {
        this[Keys.FAVORITES] = list.joinToString("\n")
    }

    /**
     * Absent means this install predates multiple widgets, so the lone [Keys.WIDGET_ID] is
     * promoted. An empty string is different: it means every widget was removed, and must not
     * resurrect that old key.
     */
    private fun readWidgetIds(pref: Preferences): List<Int> {
        val raw = pref[Keys.WIDGET_IDS]
            ?: return listOfNotNull(pref[Keys.WIDGET_ID]?.takeIf { it > 0 })
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
    }

    private fun MutablePreferences.writeWidgetIds(ids: List<Int>) {
        this[Keys.WIDGET_IDS] = ids.joinToString(",")
        // Mirrored so a downgrade to a single-widget build still finds one.
        this[Keys.WIDGET_ID] = ids.firstOrNull() ?: -1
    }

    val hiddenApps: Flow<Set<String>> =
        data.map { it[Keys.HIDDEN_APPS] ?: emptySet() }.distinctUntilChanged()

    val favorites: Flow<List<String>> =
        data.map { pref -> readFavorites(pref) }.distinctUntilChanged()

    val folders: Flow<List<Folder>> =
        data.map { pref -> foldersFromJson(pref[Keys.FOLDERS]) }.distinctUntilChanged()

    val nameOverrides: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.NAME_OVERRIDES]) }.distinctUntilChanged()

    /** Favorites that show on the home screen only while something is connected (#233), by token. */
    val contextRules: Flow<Map<String, List<ContextRule>>> =
        data.map { pref ->
            jsonToMap(pref[Keys.CONTEXT_RULES]).mapValues { (_, v) -> ContextRule.parseAll(v) }.filterValues { it.isNotEmpty() }
        }.distinctUntilChanged()

    suspend fun setContextRules(token: String, rules: List<ContextRule>) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.CONTEXT_RULES]).toMutableMap()
            if (rules.isEmpty()) map.remove(token) else map[token] = ContextRule.encodeAll(rules)
            pref[Keys.CONTEXT_RULES] = mapToJson(map)
        }
    }

    /** Whether other apps may flip the switches favorites can wait on (#233); off unless turned on. */
    val externalSwitchesEnabled: Flow<Boolean> =
        data.map { it[Keys.EXTERNAL_SWITCHES_ENABLED] ?: false }.distinctUntilChanged()

    /** What a broadcast has to carry before it is listened to. */
    val externalSwitchKey: Flow<String?> = data.map { it[Keys.EXTERNAL_SWITCH_KEY] }.distinctUntilChanged()

    val externalSwitchesOn: Flow<Set<String>> =
        data.map { it[Keys.EXTERNAL_SWITCHES_ON] ?: emptySet() }.distinctUntilChanged()

    suspend fun setExternalSwitchesEnabled(enabled: Boolean) {
        context.dataStore.edit { pref ->
            pref[Keys.EXTERNAL_SWITCHES_ENABLED] = enabled
            if (enabled && pref[Keys.EXTERNAL_SWITCH_KEY].isNullOrBlank()) pref[Keys.EXTERNAL_SWITCH_KEY] = newSwitchKey()
        }
    }

    /** A new key, so anything that had the old one stops working. */
    suspend fun renewExternalSwitchKey() {
        context.dataStore.edit { pref -> pref[Keys.EXTERNAL_SWITCH_KEY] = newSwitchKey() }
    }

    /**
     * Applies a switch from another app: "on", "off", or anything else to toggle. Ignored, and
     * false returned, unless switches are turned on and [key] matches.
     */
    suspend fun applyExternalSwitch(name: String, state: String?, key: String?): Boolean {
        var applied = false
        context.dataStore.edit { pref ->
            val stored = pref[Keys.EXTERNAL_SWITCH_KEY]
            if (pref[Keys.EXTERNAL_SWITCHES_ENABLED] != true || stored.isNullOrBlank() || key != stored) return@edit
            val on = pref[Keys.EXTERNAL_SWITCHES_ON] ?: emptySet()
            val turnOn = when (state?.lowercase()) {
                "on", "true", "1" -> true
                "off", "false", "0" -> false
                else -> name !in on
            }
            pref[Keys.EXTERNAL_SWITCHES_ON] = if (turnOn) on + name else on - name
            applied = true
        }
        return applied
    }

    private fun newSwitchKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        val random = java.security.SecureRandom()
        return (1..20).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    /** Other names search finds an app by, never shown (#206). */
    val searchNicknames: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.SEARCH_NICKNAMES]) }.distinctUntilChanged()

    /** Off hides every tag control and keeps tags out of search; what is stored stays. */
    val tagsEnabled: Flow<Boolean> =
        data.map { it[Keys.TAGS_ENABLED] ?: FeatureDefaults.TAGS_ENABLED }.distinctUntilChanged()

    /** Rows of tags under their letters in the A-Z list. */
    val tagRowsEnabled: Flow<Boolean> =
        data.map { it[Keys.TAG_ROWS_ENABLED] ?: FeatureDefaults.TAG_ROWS_ENABLED }.distinctUntilChanged()

    /** Tags offered while searching, and applied once typed in full. */
    val tagSuggestionsEnabled: Flow<Boolean> =
        data.map { it[Keys.TAG_SUGGESTIONS_ENABLED] ?: FeatureDefaults.TAG_SUGGESTIONS_ENABLED }.distinctUntilChanged()

    suspend fun setTagsEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.TAGS_ENABLED] = v }
    }

    suspend fun setTagRowsEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.TAG_ROWS_ENABLED] = v }
    }

    suspend fun setTagSuggestionsEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.TAG_SUGGESTIONS_ENABLED] = v }
    }

    /** Words search finds an app by, comma-separated per app, never shown. */
    val searchTags: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.SEARCH_TAGS]) }.distinctUntilChanged()

    val tagFolders: Flow<List<TagFolder>> =
        data.map { pref -> tagFoldersFromJson(pref[Keys.TAG_FOLDERS]) }.distinctUntilChanged()

    /** Other names that select each canonical tag, keyed by [tagKey]. */
    val tagAliases: Flow<Map<String, List<String>>> =
        data.map { pref -> tagAliasesFromPref(pref) }.distinctUntilChanged()

    val iconOverrides: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.ICON_OVERRIDES]) }.distinctUntilChanged()

    /** Icons that apply on the home screen only, over [iconOverrides] there (#234). */
    val homeIconOverrides: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.HOME_ICON_OVERRIDES]) }.distinctUntilChanged()

    suspend fun setHomeIconOverride(componentKey: String, uri: String?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.HOME_ICON_OVERRIDES]).toMutableMap()
            if (uri.isNullOrBlank()) map.remove(componentKey) else map[componentKey] = uri
            pref[Keys.HOME_ICON_OVERRIDES] = mapToJson(map)
        }
    }

    val iconSizeDp: Flow<Int> = data.map { it[Keys.ICON_SIZE_DP] ?: 56 }.distinctUntilChanged()

    val labelSizeSp: Flow<Int> = data.map { it[Keys.LABEL_SIZE_SP] ?: 16 }.distinctUntilChanged()

    /** Vertical gap between favorite rows. */
    val itemSpacingDp: Flow<Int> = data.map { it[Keys.ITEM_SPACING_DP] ?: 10 }.distinctUntilChanged()

    /** Left/right inset applied to every element on the home screen, so they stay in line. */
    val sidePaddingDp: Flow<Int> = data.map { it[Keys.SIDE_PADDING_DP] ?: 20 }.distinctUntilChanged()

    val nowPlayingHeightDp: Flow<Int> = data.map { it[Keys.NOW_PLAYING_HEIGHT_DP] ?: 64 }.distinctUntilChanged()

    /** Draggable top/bottom padding for each home block, set in edit mode. */
    val homePaddings: Flow<HomePaddings> = data.map {
        HomePaddings(
            nowPlayingTop = it[Keys.NOW_PLAYING_PAD_TOP] ?: 8,
            nowPlayingBottom = it[Keys.NOW_PLAYING_PAD_BOTTOM] ?: 8,
            widgetTop = it[Keys.WIDGET_PAD_TOP] ?: 8,
            widgetBottom = it[Keys.WIDGET_PAD_BOTTOM] ?: 8,
            favoritesTop = it[Keys.FAVORITES_PAD_TOP] ?: 8,
            favoritesBottom = it[Keys.FAVORITES_PAD_BOTTOM] ?: 24,
        )
    }.distinctUntilChanged()

    /** Absolute path of the typeface the user supplied, once it has been copied in. */
    val fontFile: Flow<String?> = data.map { it[Keys.FONT_FILE] }.distinctUntilChanged()

    /**
     * Whether swiping a row sideways offers the shortcuts its app publishes.
     *
     * On by default, since it is the quick way to reach them and the only one — they are not
     * in the long-press menu, which is for setting a row up rather than using it. Off is for
     * anyone who would rather their rows answered only to a tap.
     */
    /**
     * Falls back to the switch this replaced, so anyone who had turned it off stays off and
     * everyone else keeps the direction it always had.
     */
    val shortcutSwipe: Flow<ShortcutSwipe> =
        data.map { prefs ->
            prefs[Keys.SHORTCUT_SWIPE]
                ?.let { name -> runCatching { ShortcutSwipe.valueOf(name) }.getOrNull() }
                ?: if (prefs[Keys.SWIPE_FOR_SHORTCUTS] == false) ShortcutSwipe.OFF else ShortcutSwipe.RIGHT
        }.distinctUntilChanged()

    /**
     * Whether the launcher turns with the device.
     *
     * Null until it is set, which leaves the decision to the screen: a tablet has the height
     * for this sideways and a phone does not. Someone who wants it anyway — a phone in a car
     * mount is the case that came up — can say so.
     */
    val allowRotation: Flow<Boolean?> = data.map { it[Keys.ALLOW_ROTATION] }.distinctUntilChanged()

    /**
     * What the wallpaper is dimmed with, as an opaque RGB; the dim sliders set how much of it
     * lands. Black until the user picks otherwise, which is what it always was.
     */
    val dimColor: Flow<Int> =
        data.map { it[Keys.DIM_COLOR] ?: 0xFF000000.toInt() }.distinctUntilChanged()

    /** Used when the text color mode is CUSTOM. Opaque white until the user picks something. */
    val textColorCustom: Flow<Int> =
        data.map { it[Keys.TEXT_COLOR_CUSTOM] ?: 0xFFFFFFFF.toInt() }.distinctUntilChanged()

    /**
     * Draws the monochrome layer Android 13 added to adaptive icons, tinted to the system
     * palette, instead of the app's own colors. Apps that ship no such layer keep their
     * ordinary icon — there is nothing to derive one from.
     */
    val themedIcons: Flow<Boolean> = data.map { it[Keys.THEMED_ICONS] ?: false }.distinctUntilChanged()

    val themePreset: Flow<ThemePreset> = data.map { prefs ->
        prefs[Keys.THEME_PRESET]?.let { name -> runCatching { ThemePreset.valueOf(name) }.getOrNull() }
            ?: FeatureDefaults.THEME_PRESET
    }.distinctUntilChanged()

    val popupShowNotifications: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_NOTIFICATIONS] ?: FeatureDefaults.POPUP_SHOW_NOTIFICATIONS }.distinctUntilChanged()

    val popupShowShortcuts: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_SHORTCUTS] ?: true }.distinctUntilChanged()

    val popupShowActions: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_ACTIONS] ?: FeatureDefaults.POPUP_SHOW_ACTIONS }.distinctUntilChanged()

    val popupShowFavorite: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_FAVORITE] ?: true }.distinctUntilChanged()

    val popupShowEdit: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_EDIT] ?: true }.distinctUntilChanged()

    val popupShowAppInfo: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_APP_INFO] ?: true }.distinctUntilChanged()

    val popupShowMoveFolder: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_MOVE_FOLDER] ?: true }.distinctUntilChanged()

    val popupShowHide: Flow<Boolean> =
        data.map { it[Keys.POPUP_SHOW_HIDE] ?: true }.distinctUntilChanged()

    val notificationDigest: Flow<Boolean> =
        data.map { it[Keys.NOTIFICATION_DIGEST] ?: FeatureDefaults.NOTIFICATION_DIGEST }.distinctUntilChanged()

    /** Draw each app as a dot in its icon's dominant colour instead of the icon itself. */
    val dotsMode: Flow<Boolean> = data.map { it[Keys.DOTS_MODE] ?: FeatureDefaults.DOTS_MODE }.distinctUntilChanged()

    /** Gentle daily-limit reminder for chosen distracting apps. */
    val usageBreakerEnabled: Flow<Boolean> =
        data.map { it[Keys.USAGE_BREAKER_ENABLED] ?: FeatureDefaults.USAGE_BREAKER_ENABLED }.distinctUntilChanged()

    /** Daily limit in minutes, shared by every tracked app. */
    val usageBreakerLimit: Flow<Int> =
        data.map { it[Keys.USAGE_BREAKER_LIMIT] ?: FeatureDefaults.USAGE_BREAKER_LIMIT_MIN }.distinctUntilChanged()

    /** Package names of the apps the usage breaker watches. */
    val usageBreakerApps: Flow<Set<String>> =
        data.map { it[Keys.USAGE_BREAKER_APPS] ?: emptySet() }.distinctUntilChanged()

    /** The nudges put away, each with the day it was, so they stay away until the next. */
    val usageNudgeDismissed: Flow<Set<String>> =
        data.map { it[Keys.USAGE_NUDGE_DISMISSED] ?: emptySet() }.distinctUntilChanged()

    /** Hold the distracting apps back at chosen times or on chosen Wi-Fi networks. */
    val focusHours: Flow<Boolean> =
        data.map { it[Keys.FOCUS_HOURS] ?: FeatureDefaults.FOCUS_HOURS }.distinctUntilChanged()

    val focusWindows: Flow<List<FocusWindow>> =
        data.map { FocusWindow.parseAll(it[Keys.FOCUS_WINDOWS]) }.distinctUntilChanged()

    val focusWifi: Flow<List<ContextRule.Wifi>> =
        data.map { ContextRule.parseAll(it[Keys.FOCUS_WIFI]).filterIsInstance<ContextRule.Wifi>() }.distinctUntilChanged()
    /** Offer the apps usually opened around this time above the favorites. */
    val suggestedApps: Flow<Boolean> =
        data.map { it[Keys.SUGGESTED_APPS] ?: FeatureDefaults.SUGGESTED_APPS }.distinctUntilChanged()

    /** Surface chosen music apps at the top of the favorites while headphones are connected. */
    val musicSuggestEnabled: Flow<Boolean> =
        data.map { it[Keys.MUSIC_SUGGEST_ENABLED] ?: FeatureDefaults.MUSIC_SUGGEST_ENABLED }.distinctUntilChanged()

    /** App keys of the music apps to surface when audio connects. */
    val musicApps: Flow<Set<String>> =
        data.map { it[Keys.MUSIC_APPS] ?: emptySet() }.distinctUntilChanged()

    /** Drop the Now Playing card, access prompt included, whenever nothing is playing. */
    val nowPlayingOnlyLive: Flow<Boolean> =
        data.map { it[Keys.NOW_PLAYING_ONLY_LIVE] ?: FeatureDefaults.NOW_PLAYING_ONLY_LIVE }.distinctUntilChanged()

    /** A reply button beside the notification text on the home screen. */
    val notificationLineReply: Flow<Boolean> =
        data.map { it[Keys.NOTIFICATION_LINE_REPLY] ?: FeatureDefaults.NOTIFICATION_LINE_REPLY }.distinctUntilChanged()

    /** Swiping a folder row lists its apps, in the app shortcuts' direction. */
    val folderSwipeMenu: Flow<Boolean> =
        data.map { it[Keys.FOLDER_SWIPE_MENU] ?: FeatureDefaults.FOLDER_SWIPE_MENU }.distinctUntilChanged()

    /** Whether a favorite can be given a swipe action of its own. */
    val favoriteSwipeActions: Flow<Boolean> =
        data.map { it[Keys.FAVORITE_SWIPE_ACTIONS] ?: FeatureDefaults.FAVORITE_SWIPE_ACTIONS }.distinctUntilChanged()

    /** Favorites whose swipe does something of its own, app key to [SwipeAction.encode]. */
    val favoriteSwipes: Flow<Map<String, String>> =
        data.map { pref -> jsonToMap(pref[Keys.FAVORITE_SWIPES]) }.distinctUntilChanged()

    suspend fun setFavoriteSwipeActions(v: Boolean) {
        context.dataStore.edit { it[Keys.FAVORITE_SWIPE_ACTIONS] = v }
    }

    /** A null [action] puts the popup back. */
    suspend fun setFavoriteSwipe(componentKey: String, action: SwipeAction?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.FAVORITE_SWIPES]).toMutableMap()
            if (action == null) map.remove(componentKey) else map[componentKey] = action.encode()
            pref[Keys.FAVORITE_SWIPES] = mapToJson(map)
        }
    }

    /** Cap the home screen, and each folder, at [MAX_STACKED_WIDGETS] widgets. */
    val limitWidgets: Flow<Boolean> =
        data.map { it[Keys.LIMIT_WIDGETS] ?: FeatureDefaults.LIMIT_WIDGETS }.distinctUntilChanged()

    val iconShape: Flow<IconShape> = data.map { pref ->
        pref[Keys.ICON_SHAPE]?.let { runCatching { IconShape.valueOf(it) }.getOrNull() } ?: IconShape.SYSTEM
    }.distinctUntilChanged()

    val font: Flow<AppFont> = data.map {
        runCatching { AppFont.valueOf(it[Keys.FONT] ?: AppFont.SYSTEM.name) }.getOrDefault(AppFont.SYSTEM)
    }.distinctUntilChanged()

    val hideStatusBar: Flow<Boolean> = data.map { it[Keys.HIDE_STATUS_BAR] ?: false }.distinctUntilChanged()

    /** The navigation bar or gesture handle, hidden until swiped back in (#195). */
    val hideNavBar: Flow<Boolean> = data.map { it[Keys.HIDE_NAV_BAR] ?: false }.distinctUntilChanged()

    /**
     * The same choice for the app list, which used to follow the home screen's.
     *
     * Falls back to it until set, so nobody's status bar appears where it did not before.
     */
    val hideStatusBarAppList: Flow<Boolean> =
        data.map { it[Keys.HIDE_STATUS_BAR_APPLIST] ?: it[Keys.HIDE_STATUS_BAR] ?: false }
            .distinctUntilChanged()

    val dimWallpaperAlpha: Flow<Float> = data.map { it[Keys.DIM_WALLPAPER_ALPHA] ?: 0.35f }.distinctUntilChanged()

    val hapticsEnabled: Flow<Boolean> = data.map { it[Keys.HAPTICS_ENABLED] ?: true }.distinctUntilChanged()

    /** Whether the ticks vibrate even with the system's touch feedback off (#187). */
    val hapticsIgnoreSystem: Flow<Boolean> =
        data.map { it[Keys.HAPTICS_IGNORE_SYSTEM] ?: false }.distinctUntilChanged()

    val dimHomeAlpha: Flow<Float> = data.map { it[Keys.DIM_HOME_ALPHA] ?: 0f }.distinctUntilChanged()

    val showFavoriteLabels: Flow<Boolean> =
        data.map { it[Keys.SHOW_FAVORITE_LABELS] ?: true }.distinctUntilChanged()

    val textColorMode: Flow<TextColorMode> = data.map {
        runCatching { TextColorMode.valueOf(it[Keys.TEXT_COLOR_MODE] ?: TextColorMode.AUTO.name) }
            .getOrDefault(TextColorMode.AUTO)
    }.distinctUntilChanged()

    val doubleTapToLock: Flow<Boolean> =
        data.map { it[Keys.DOUBLE_TAP_TO_LOCK] ?: false }.distinctUntilChanged()

    val edgeSide: Flow<EdgeSide> = data.map {
        runCatching { EdgeSide.valueOf(it[Keys.EDGE_SIDE] ?: EdgeSide.RIGHT.name) }.getOrDefault(EdgeSide.RIGHT)
    }.distinctUntilChanged()

    /**
     * Where the A-Z strip shows: off under the hand that opens the list, on the far edge of
     * it. A separate setting from [edgeSide] because the two are separate choices — the edge
     * you reach in from need not be the edge you read the letters on.
     */
    val stripMirror: Flow<Boolean> =
        data.map { it[Keys.STRIP_MIRROR] ?: false }.distinctUntilChanged()

    val scrubStyle: Flow<ScrubStyle> = data.map {
        runCatching { ScrubStyle.valueOf(it[Keys.SCRUB_STYLE] ?: ScrubStyle.BELL.name) }.getOrDefault(ScrubStyle.BELL)
    }.distinctUntilChanged()

    val scrubBubbleShape: Flow<ScrubBubbleShape> = data.map {
        runCatching { ScrubBubbleShape.valueOf(it[Keys.SCRUB_BUBBLE_SHAPE] ?: ScrubBubbleShape.ROUNDED.name) }
            .getOrDefault(ScrubBubbleShape.ROUNDED)
    }.distinctUntilChanged()

    val scrubReachPercent: Flow<Int> =
        data.map { (it[Keys.SCRUB_REACH_PERCENT] ?: 100).coerceIn(SCRUB_REACH_RANGE) }
            .distinctUntilChanged()

    val rippleParams: Flow<RippleParams> = data.map {
        val d = RippleParams()
        RippleParams(
            speed = (it[Keys.RIPPLE_SPEED] ?: d.speed).coerceIn(RippleParams.SPEED_RANGE),
            damping = (it[Keys.RIPPLE_DAMPING] ?: d.damping).coerceIn(RippleParams.DAMPING_RANGE),
            stiffness = (it[Keys.RIPPLE_STIFFNESS] ?: d.stiffness).coerceIn(RippleParams.STIFFNESS_RANGE),
        )
    }.distinctUntilChanged()

    /** Keep the A-Z strip on screen even when the app list is closed. */
    /**
     * When the strip sits on the home screen with no app list open.
     *
     * Reads the old on/off answer when this has not been set, so nobody's strip appears or
     * disappears on update. LANDSCAPE is for a phone in a car mount, where the strip earns
     * the room it takes and upright it does not.
     */
    val azStripVisibility: Flow<AzStripVisibility> = data.map { pref ->
        pref[Keys.AZ_STRIP_VISIBILITY]?.let { runCatching { AzStripVisibility.valueOf(it) }.getOrNull() }
            ?: if (pref[Keys.ALWAYS_SHOW_AZ] == true) AzStripVisibility.ALWAYS else AzStripVisibility.NEVER
    }.distinctUntilChanged()

    /** The A-Z strip inside the app list; the edge gesture still works without it. */
    val showAlphabet: Flow<Boolean> = data.map { it[Keys.SHOW_ALPHABET] ?: true }.distinctUntilChanged()

    /** Lay icons and labels out from the right edge instead of the left. */
    val alignRight: Flow<Boolean> = data.map { it[Keys.ALIGN_RIGHT] ?: false }.distinctUntilChanged()

    val iconPackPackage: Flow<String?> = data.map { it[Keys.ICON_PACK_PACKAGE] }.distinctUntilChanged()

    val nowPlayingEnabled: Flow<Boolean> = data.map { it[Keys.NOW_PLAYING_ENABLED] ?: FeatureDefaults.NOW_PLAYING_ENABLED }.distinctUntilChanged()

    val widgetId: Flow<Int> = data.map { it[Keys.WIDGET_ID] ?: -1 }.distinctUntilChanged()
    /** Index into the merged (favorites + widget) home list where the widget sits. 0 = top. */
    val widgetPosition: Flow<Int> = data.map { it[Keys.WIDGET_POSITION] ?: 0 }.distinctUntilChanged()

    /** Where the widget slot, Now Playing and lone widgets sit; see HomeLayout (#208). */
    val homeLayout: Flow<String?> = data.map { it[Keys.HOME_LAYOUT] }.distinctUntilChanged()

    /** Heights of the widgets given a place of their own, by widget id. */
    val loneWidgetHeights: Flow<Map<Int, Int>> = data.map { pref ->
        jsonToMap(pref[Keys.LONE_WIDGET_HEIGHTS]).mapNotNull { (k, v) ->
            val id = k.toIntOrNull() ?: return@mapNotNull null
            val h = v.toIntOrNull() ?: return@mapNotNull null
            id to h
        }.toMap()
    }.distinctUntilChanged()

    /**
     * Side padding and sideways shift of the widgets given a place of their own, by widget id
     * (#235). A widget with none here follows the shared widget padding and shift.
     */
    val loneWidgetSides: Flow<Map<Int, Pair<Int, Int>>> = data.map { pref ->
        jsonToMap(pref[Keys.LONE_WIDGET_SIDES]).mapNotNull { (k, v) ->
            val id = k.toIntOrNull() ?: return@mapNotNull null
            val parts = v.split(',')
            val pad = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val offset = parts.getOrNull(1)?.toIntOrNull() ?: 0
            id to (pad.coerceIn(0, 96) to offset.coerceIn(-200, 200))
        }.toMap()
    }.distinctUntilChanged()

    suspend fun setLoneWidgetSides(id: Int, paddingDp: Int, offsetXDp: Int) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.LONE_WIDGET_SIDES]).toMutableMap()
            map[id.toString()] = "${paddingDp.coerceIn(0, 96)},${offsetXDp.coerceIn(-200, 200)}"
            pref[Keys.LONE_WIDGET_SIDES] = mapToJson(map)
        }
    }

    /** The home screen scrolls back to the top when the screen goes off (#239). */
    val scrollTopOnLock: Flow<Boolean> = data.map { it[Keys.SCROLL_TOP_ON_LOCK] ?: true }.distinctUntilChanged()

    suspend fun setScrollTopOnLock(v: Boolean) {
        context.dataStore.edit { it[Keys.SCROLL_TOP_ON_LOCK] = v }
    }

    /** The automatic A-Z range stays clear of the widgets around the favorites (#209). */
    val azClearOfWidgets: Flow<Boolean> = data.map { it[Keys.AZ_CLEAR_OF_WIDGETS] ?: true }.distinctUntilChanged()
    val widgetHeightDp: Flow<Int> = data.map { it[Keys.WIDGET_HEIGHT_DP] ?: 180 }.distinctUntilChanged()

    /** Home widgets one under another instead of swiped between (#128). */
    val widgetsStacked: Flow<Boolean> = data.map { it[Keys.WIDGETS_STACKED] ?: false }.distinctUntilChanged()

    suspend fun setWidgetsStacked(v: Boolean) {
        context.dataStore.edit { it[Keys.WIDGETS_STACKED] = v }
    }

    /** Victoria's own clock takes the height of what it is showing (#146). */
    val widgetHeightAuto: Flow<Boolean> = data.map { it[Keys.WIDGET_HEIGHT_AUTO] ?: false }.distinctUntilChanged()

    suspend fun setWidgetHeightAuto(v: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_HEIGHT_AUTO] = v }
    }

    val widgetIds: Flow<List<Int>> = data.map { readWidgetIds(it) }.distinctUntilChanged()

    /**
     * The widget's own left/right inset. Absent means it has never been set apart, so it
     * follows the favorites and nothing moves the first time this key appears.
     */
    val widgetSidePaddingDp: Flow<Int> =
        data.map { it[Keys.WIDGET_SIDE_PADDING_DP] ?: it[Keys.SIDE_PADDING_DP] ?: 20 }.distinctUntilChanged()

    /**
     * How far the widget is shifted sideways, negative left and positive right.
     *
     * A third-party widget lays out its own contents and most clocks center theirs, which
     * nothing out here can reach inside. Moving the whole widget is what moves them. Side
     * padding already sets how wide it is; this is only where that width sits.
     */
    val widgetOffsetXDp: Flow<Int> =
        data.map { (it[Keys.WIDGET_OFFSET_X_DP] ?: 0).coerceIn(-200, 200) }.distinctUntilChanged()

    /** Opening the app list by swiping up from the home screen. */
    val swipeUpOpensList: Flow<Boolean> =
        data.map { it[Keys.SWIPE_UP_OPENS_LIST] ?: FeatureDefaults.SWIPE_UP_OPENS_LIST }.distinctUntilChanged()

    val appListSearchEnabled: Flow<Boolean> =
        data.map { it[Keys.APPLIST_SEARCH_ENABLED] ?: FeatureDefaults.APPLIST_SEARCH_ENABLED }.distinctUntilChanged()

    /** Within thumb reach on a tall phone, rather than up by the status bar. */
    val appListSearchBottom: Flow<Boolean> =
        data.map { it[Keys.APPLIST_SEARCH_BOTTOM] ?: false }.distinctUntilChanged()

    /**
     * Lets a search reach apps hidden from the list.
     *
     * Off by default: hidden means hidden, and someone who hid an app did not ask for it back.
     */
    val appListSearchHidden: Flow<Boolean> =
        data.map { it[Keys.APPLIST_SEARCH_HIDDEN] ?: false }.distinctUntilChanged()

    /** Orders each letter's apps by how often they were opened from here, rather than by name. */
    val sortByUsage: Flow<Boolean> = data.map { it[Keys.SORT_BY_USAGE] ?: false }.distinctUntilChanged()

    /** List the apps by the color of their icons, with a color strip in place of A-Z. */
    val sortByIconColor: Flow<Boolean> =
        data.map { it[Keys.SORT_BY_ICON_COLOR] ?: false }.distinctUntilChanged()

    val launchCounts: Flow<Map<String, Int>> = data.map { pref ->
        jsonToMap(pref[Keys.LAUNCH_COUNTS]).mapValues { (_, v) -> v.toIntOrNull() ?: 0 }
    }.distinctUntilChanged()

    /** Width of the invisible strip at each screen edge that opens the app list. */
    val edgeZoneWidthDp: Flow<Int> = data.map { it[Keys.EDGE_ZONE_WIDTH_DP] ?: 56 }.distinctUntilChanged()

    /**
     * How much of the very edge is left to the system rather than taken by the strip.
     *
     * Android's back gesture starts at the screen edge and so does this strip, so on a phone
     * with gesture navigation the two are reaching for the same pixels. Giving the outermost
     * few back means a swipe that starts right at the edge goes back and one that starts just
     * inside it scrubs.
     *
     * Zero by default: on a phone with buttons there is nothing to share with, and anyone the
     * conflict bothers can say so.
     */
    /**
     * Whether the room left for the back gesture follows the system's own gesture area.
     *
     * Android says exactly how far in from each edge its back gesture reaches, and says zero
     * when navigation is by buttons — so following it gives a phone with gesture navigation
     * the room it needs and changes nothing for one without. On unless someone has already
     * set the gap by hand, in which case their number stands.
     */
    val edgeZoneInsetAuto: Flow<Boolean> =
        data.map { it[Keys.EDGE_ZONE_INSET_AUTO] ?: (it[Keys.EDGE_ZONE_INSET_DP] == null) }
            .distinctUntilChanged()

    val edgeZoneInsetDp: Flow<Int> =
        data.map { (it[Keys.EDGE_ZONE_INSET_DP] ?: 0).coerceIn(EDGE_ZONE_INSET_RANGE) }
            .distinctUntilChanged()

    val quickLaunchLeft: Flow<String?> = data.map { it[Keys.QUICK_LAUNCH_LEFT] }.distinctUntilChanged()

    val quickLaunchRight: Flow<String?> = data.map { it[Keys.QUICK_LAUNCH_RIGHT] }.distinctUntilChanged()

    /** Drawing icons at all; off leaves text-only rows everywhere. */
    val showAppIcons: Flow<Boolean> = data.map { it[Keys.SHOW_APP_ICONS] ?: true }.distinctUntilChanged()

    /**
     * Falls back to the one switch these two were split out of, so anyone who had turned icons
     * off keeps them off in both places rather than having half of them come back.
     */
    val showFavoriteIcons: Flow<Boolean> =
        data.map { it[Keys.SHOW_FAVORITE_ICONS] ?: it[Keys.SHOW_APP_ICONS] ?: true }
            .distinctUntilChanged()

    /**
     * Apps kept out of the computed favorites, while still in the A-Z list.
     *
     * Hiding an app takes it out of everywhere, which is the wrong tool for an app you open
     * often and would rather not have a tap away. Only consulted while the favorites are the
     * computed ones; a manual list already says what is on it.
     */
    val frequentExcluded: Flow<Set<String>> =
        data.map { it[Keys.FREQUENT_EXCLUDED] ?: emptySet() }.distinctUntilChanged()

    /**
     * Apps kept on the home screen while the favorites are the computed ones, however little
     * they are opened (#214). A set of its own rather than the manual list, which still holds
     * whatever was there before Most used was chosen.
     */
    val frequentPinned: Flow<Set<String>> =
        data.map { it[Keys.FREQUENT_PINNED] ?: emptySet() }.distinctUntilChanged()

    val favoritesSource: Flow<FavoritesSource> =
        data.map { prefs ->
            prefs[Keys.FAVORITES_SOURCE]
                ?.let { name -> runCatching { FavoritesSource.valueOf(name) }.getOrNull() }
                ?: FavoritesSource.MANUAL
        }.distinctUntilChanged()

    /** How many of the most-opened apps the favorites section shows when it is computed. */
    val frequentCount: Flow<Int> =
        data.map { (it[Keys.FREQUENT_COUNT] ?: 6).coerceIn(FREQUENT_RANGE) }.distinctUntilChanged()

    val showListHeaders: Flow<Boolean> =
        data.map { it[Keys.SHOW_LIST_HEADERS] ?: true }.distinctUntilChanged()

    val notificationBadges: Flow<Boolean> =
        data.map { it[Keys.NOTIFICATION_BADGES] ?: false }.distinctUntilChanged()

    val notificationPreviews: Flow<Boolean> =
        data.map { it[Keys.NOTIFICATION_PREVIEWS] ?: false }.distinctUntilChanged()

    val notificationTextSp: Flow<Int> =
        data.map { it[Keys.NOTIFICATION_TEXT_SP] ?: 12 }.distinctUntilChanged()

    /** Null follows the theme's accent, which is what the count was drawn in before it could be chosen. */
    val notificationBadgeColor: Flow<Int?> =
        data.map { it[Keys.NOTIFICATION_BADGE_COLOR] }.distinctUntilChanged()

    /** How far down the screen a scrubbed letter is parked, as a percentage of the viewport. */
    val sectionTopPercent: Flow<Int> =
        data.map { (it[Keys.SECTION_TOP_PERCENT] ?: 26).coerceIn(SECTION_TOP_RANGE) }
            .distinctUntilChanged()

    /**
     * The app a button in the bottom corner opens, or null for no button at all.
     *
     * Null rather than a flag beside a key: there is nothing to draw without an app to draw it
     * for, so the two cannot disagree.
     */
    val cornerButtonKey: Flow<String?> = data.map { it[Keys.CORNER_BUTTON_KEY] }.distinctUntilChanged()

    /**
     * Whether opening the app list puts the cursor in the search box and the keyboard up.
     *
     * Off by default: the keyboard covers half of what was just opened, and most openings are
     * to look rather than to type.
     */
    val autoKeyboard: Flow<Boolean> =
        data.map { it[Keys.AUTO_KEYBOARD] ?: false }.distinctUntilChanged()

    /**
     * Whether the letters at the end of the list reach the same line as the rest.
     *
     * Off by default because the room they need is real: a screen's worth of empty space under
     * the last app, which is there whenever the list is open rather than only when it is used.
     */
    val lastLetterToLine: Flow<Boolean> =
        data.map { it[Keys.LAST_LETTER_TO_LINE] ?: true }.distinctUntilChanged()

    /**
     * Whether there has ever been a favorite on the home screen.
     *
     * The empty-favorites prompt is for someone who does not yet know how, and it had no way of
     * telling them from someone who knows exactly how and wants none — so a bare home screen by
     * choice carried the hint for good.
     */
    val favoritesEverSet: Flow<Boolean> =
        data.map { it[Keys.FAVORITES_EVER_SET] ?: false }.distinctUntilChanged()

    /**
     * Whether the edge that opens the app list is only as tall as the letters it shows.
     *
     * Off by default. The whole edge has always been live, and quietly taking that away is a
     * louder complaint than the one it answers — but on a home screen with a widget in reach of
     * the edge, a strip down the whole side is in the way of the widget.
     */
    val edgeZoneBandOnly: Flow<Boolean> =
        data.map { it[Keys.EDGE_ZONE_BAND_ONLY] ?: false }.distinctUntilChanged()

    /**
     * Whether a search that matches no app offers to hand the words to the browser.
     *
     * Off by default, and it is a row to tap rather than something that happens: typing in the
     * launcher does not reach a search engine because you stopped typing.
     */
    val webSearchFallback: Flow<Boolean> =
        data.map { it[Keys.WEB_SEARCH_FALLBACK] ?: false }.distinctUntilChanged()

    /** Whether swiping up puts the cursor in the search box rather than only opening the list. */
    val swipeUpOpensSearch: Flow<Boolean> =
        data.map { it[Keys.SWIPE_UP_OPENS_SEARCH] ?: FeatureDefaults.SWIPE_UP_OPENS_SEARCH }.distinctUntilChanged()

    /** Whether a search opened with nothing typed lists the apps used last. */
    val recentsInSearch: Flow<Boolean> =
        data.map { it[Keys.RECENTS_IN_SEARCH] ?: FeatureDefaults.RECENTS_IN_SEARCH }.distinctUntilChanged()

    /** Where those come from. */
    val recentsInSearchSource: Flow<RecentAppsSource> = data.map { pref ->
        RecentAppsSource.entries.firstOrNull { it.name == pref[Keys.RECENTS_IN_SEARCH_SOURCE] }
            ?: FeatureDefaults.RECENTS_IN_SEARCH_SOURCE
    }.distinctUntilChanged()

    /** Keys of what this launcher started last, newest first. */
    val recentLaunches: Flow<List<String>> =
        data.map { readRecentLaunches(it) }.distinctUntilChanged()

    suspend fun setRecentsInSearch(v: Boolean) {
        context.dataStore.edit { it[Keys.RECENTS_IN_SEARCH] = v }
    }

    suspend fun setRecentsInSearchSource(v: RecentAppsSource) {
        context.dataStore.edit { it[Keys.RECENTS_IN_SEARCH_SOURCE] = v.name }
    }

    private fun readRecentLaunches(pref: Preferences): List<String> =
        pref[Keys.RECENT_LAUNCHES]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

    /**
     * Whether the private space's apps get a section of their own below the alphabet.
     *
     * Off by default. An app installed in both profiles has the same name in both, and only
     * someone who keeps a private space has any idea which of the two they are looking at.
     */
    val privateSpaceSection: Flow<Boolean> =
        data.map { it[Keys.PRIVATE_SPACE_SECTION] ?: false }.distinctUntilChanged()

    /** Whether folders also appear in the app list, filed under their own names (#126). */
    val foldersInAppList: Flow<Boolean> =
        data.map { it[Keys.FOLDERS_IN_APP_LIST] ?: false }.distinctUntilChanged()

    /** Whether those folders get a section of their own above the letters (#178). */
    val foldersAtTop: Flow<Boolean> =
        data.map { it[Keys.FOLDERS_AT_TOP] ?: false }.distinctUntilChanged()

    /** Whether an app in a listed folder is left out from under its own letter (#176). */
    val hideFolderApps: Flow<Boolean> =
        data.map { it[Keys.HIDE_FOLDER_APPS] ?: false }.distinctUntilChanged()

    /** Whether the list's folders are all closed again each time the list closes (#210). */
    val closeListFolders: Flow<Boolean> =
        data.map { it[Keys.CLOSE_LIST_FOLDERS] ?: false }.distinctUntilChanged()

    /** Whether the list ends with what was installed most recently. */
    val recentSection: Flow<Boolean> =
        data.map { it[Keys.RECENT_SECTION] ?: false }.distinctUntilChanged()

    /** How many of them. */
    val recentSectionCount: Flow<Int> =
        data.map { (it[Keys.RECENT_SECTION_COUNT] ?: 5).coerceIn(RECENT_SECTION_RANGE) }
            .distinctUntilChanged()

    /**
     * Whether unlocking the private space leaves the app list open.
     *
     * Off by default, as it always behaved: the list closes and the home screen comes back.
     * On, the list stays where the space's apps are about to appear.
     */
    val stayAfterPrivateUnlock: Flow<Boolean> =
        data.map { it[Keys.STAY_AFTER_PRIVATE_UNLOCK] ?: false }.distinctUntilChanged()

    /**
     * Whether a favorite answers a tap only on its icon and name.
     *
     * Off by default, which is how it always behaved: the whole line is the button. On, the
     * rest of the line is home screen again, for anyone opening apps they never meant to by
     * tapping beside a name.
     */
    val compactTapArea: Flow<Boolean> =
        data.map { it[Keys.COMPACT_TAP_AREA] ?: false }.distinctUntilChanged()

    /**
     * Whether launcher text carries a shadow, for reading it over a busy wallpaper.
     *
     * Only ever behind light text. A shadow under dark text on a light wallpaper muddies it
     * rather than separating it, so the setting asks for contrast and this decides where
     * contrast is actually gained.
     */
    val textShadow: Flow<Boolean> =
        data.map { it[Keys.TEXT_SHADOW] ?: false }.distinctUntilChanged()

    /** How strong that shadow is; the default is the look it shipped with. */
    val textShadowStrength: Flow<Int> =
        data.map { (it[Keys.TEXT_SHADOW_STRENGTH] ?: DEFAULT_SHADOW_STRENGTH).coerceIn(SHADOW_STRENGTH_RANGE) }
            .distinctUntilChanged()

    /**
     * Whether a work profile's apps say so after their name.
     *
     * On, since anyone with a work profile has two of several apps and no way to tell them
     * apart in a list of names. Nothing to see for anyone who has no second profile.
     */
    val markWorkApps: Flow<Boolean> =
        data.map { it[Keys.MARK_WORK_APPS] ?: true }.distinctUntilChanged()

    /**
     * Whether the rest of the list fades while a finger travels the alphabet.
     *
     * On, as it has always been — the fade is what makes the letter you are on findable. Off
     * for anyone who would rather keep sight of what is around it.
     */
    val dimOthersScrubbing: Flow<Boolean> =
        data.map { it[Keys.DIM_OTHERS_SCRUBBING] ?: true }.distinctUntilChanged()

    /** Whether dragging off either end of the A-Z strip slides it along instead of closing the list. */
    val stripFollowsPastEnds: Flow<Boolean> =
        data.map { it[Keys.STRIP_FOLLOWS_PAST_ENDS] ?: false }.distinctUntilChanged()

    /**
     * Whether a scrub can carry on from the A-Z strip onto the apps: letting go on one opens it,
     * letting go anywhere else closes the list.
     */
    val releaseToLaunch: Flow<Boolean> =
        data.map { it[Keys.RELEASE_TO_LAUNCH] ?: FeatureDefaults.RELEASE_TO_LAUNCH }.distinctUntilChanged()

    /** Whether resting a finger on a letter walks the list on through that letter's apps. */
    val holdScroll: Flow<Boolean> =
        data.map { it[Keys.HOLD_SCROLL] ?: false }.distinctUntilChanged()

    /** Rows a second while it does. */
    val holdScrollSpeed: Flow<Int> =
        data.map { (it[Keys.HOLD_SCROLL_SPEED] ?: 4).coerceIn(HOLD_SCROLL_RANGE) }
            .distinctUntilChanged()

    val showSettingsRow: Flow<Boolean> =
        data.map { it[Keys.SHOW_SETTINGS_ROW] ?: true }.distinctUntilChanged()

    val closeFolderOnLaunch: Flow<Boolean> =
        data.map { it[Keys.CLOSE_FOLDER_ON_LAUNCH] ?: false }.distinctUntilChanged()

    /** Opening a folder on the home screen closes the others there (#196). */
    val oneFolderOpen: Flow<Boolean> = data.map { it[Keys.ONE_FOLDER_OPEN] ?: false }.distinctUntilChanged()

    /**
     * Reads [key], falling back to the shared alignment and then to the old right-handed
     * boolean, so an upgrade keeps whichever side the user had chosen and splitting the two
     * lists apart starts them both where they already were.
     */
    private fun readAlignment(pref: Preferences, key: Preferences.Key<String>): HomeAlignment {
        val stored = pref[key] ?: pref[Keys.ALIGNMENT]
        return when {
            stored != null -> runCatching { HomeAlignment.valueOf(stored) }.getOrDefault(HomeAlignment.LEFT)
            pref[Keys.ALIGN_RIGHT] == true -> HomeAlignment.RIGHT
            else -> HomeAlignment.LEFT
        }
    }

    /** How the favorites on the home screen line up. */
    val alignment: Flow<HomeAlignment> =
        data.map { readAlignment(it, Keys.ALIGNMENT) }.distinctUntilChanged()

    /** How the A-Z list lines up, which people want to differ from the home screen. */
    val appListAlignment: Flow<HomeAlignment> =
        data.map { readAlignment(it, Keys.APPLIST_ALIGNMENT) }.distinctUntilChanged()

    val iconSide: Flow<IconSide> = data.map {
        runCatching { IconSide.valueOf(it[Keys.ICON_SIDE] ?: IconSide.LEFT.name) }
            .getOrDefault(IconSide.LEFT)
    }.distinctUntilChanged()

    /** How long a pull-down keeps the status bar on screen before it fades away again. */
    val statusBarPeekSeconds: Flow<Int> =
        data.map { it[Keys.STATUS_BAR_PEEK_SECONDS] ?: 5 }.distinctUntilChanged()

    /** Null while the A-Z strip follows the favorites; a set range is a fraction of the viewport. */
    val scrubBand: Flow<Pair<Float, Float>?> = data.map { pref ->
        val top = pref[Keys.AZ_BAND_TOP_FRACTION]
        val height = pref[Keys.AZ_BAND_HEIGHT_FRACTION]
        if (top != null && height != null) top to height else null
    }.distinctUntilChanged()

    /** 0 = installed before this scheme, 1 = a genuine first run. Absent until [ensureInstallMarker]. */
    val layoutDefaultsVersion: Flow<Int?> =
        data.map { it[Keys.LAYOUT_DEFAULTS_VERSION] }.distinctUntilChanged()

    val welcomeSeen: Flow<Boolean> = data.map { it[Keys.WELCOME_SEEN] ?: false }.distinctUntilChanged()

    /** True once any padding has been set by hand, which retires the computed first-run layout. */
    val hasCustomLayout: Flow<Boolean> =
        data.map { pref -> padKeys.any { pref.contains(it) } }.distinctUntilChanged()

    /**
     * Whether the favorites' own top gap has been set by hand.
     *
     * What retires the computed centerd placement, rather than any layout padding at all.
     * Adjusting the gap *below* the favorites used to retire it too, which meant the centerd
     * top had to be written out first to keep them where they were — and getting that wrong
     * sent them to the top of the screen with no obvious way back.
     */
    val hasCustomFavoritesTop: Flow<Boolean> =
        data.map { pref -> pref.contains(Keys.FAVORITES_PAD_TOP) }.distinctUntilChanged()

    suspend fun setHidden(componentKey: String, hidden: Boolean) {
        context.dataStore.edit { pref ->
            val current = pref[Keys.HIDDEN_APPS] ?: emptySet()
            pref[Keys.HIDDEN_APPS] = if (hidden) current + componentKey else current - componentKey
        }
    }

    suspend fun setFavorites(list: List<String>) {
        context.dataStore.edit { it.writeFavorites(list) }
    }

    suspend fun addFavorite(componentKey: String) {
        context.dataStore.edit { pref ->
            val current = readFavorites(pref)
            if (componentKey !in current) pref.writeFavorites(current + componentKey)
        }
    }

    suspend fun removeFavorite(componentKey: String) {
        context.dataStore.edit { pref ->
            pref.writeFavorites(readFavorites(pref) - componentKey)
        }
    }

    /**
     * Everything stored about one row, dropped in a single write. Only for a row that is gone
     * for good — a shortcut its publisher withdrew, which [AppRepository.unpin] calls once the
     * system itself has unpinned it. Never for a row that might merely be unreachable right
     * now: an app in a locked private space or a paused work profile also drops out of the
     * list, but its name, icon and place are still waiting when the profile comes back, so
     * unticking it in Manage Favorites only removes the favorite ([removeFavorite]), not this.
     *
     * A shortcut that has been unpinned does not come back, so what is kept under its key is
     * only clutter nothing can reach, and it would be restored onto a new phone by the settings
     * backup as well.
     *
     * One transaction rather than seven, so a row cannot end up half forgotten.
     */
    suspend fun forgetEntry(componentKey: String) {
        context.dataStore.edit { pref ->
            val favorites = readFavorites(pref)
            if (componentKey in favorites) pref.writeFavorites(favorites - componentKey)

            val folders = foldersFromJson(pref[Keys.FOLDERS])
            if (folders.any { componentKey in it.apps }) {
                pref[Keys.FOLDERS] = foldersToJson(folders.map { it.copy(apps = it.apps - componentKey) })
            }

            val names = jsonToMap(pref[Keys.NAME_OVERRIDES])
            if (componentKey in names) pref[Keys.NAME_OVERRIDES] = mapToJson(names - componentKey)

            val nicknames = jsonToMap(pref[Keys.SEARCH_NICKNAMES])
            if (componentKey in nicknames) pref[Keys.SEARCH_NICKNAMES] = mapToJson(nicknames - componentKey)

            val tags = jsonToMap(pref[Keys.SEARCH_TAGS])
            if (componentKey in tags) {
                val remaining = tags - componentKey
                pref[Keys.SEARCH_TAGS] = mapToJson(remaining)
                // Or the aliases of a tag that went with it would come back with a new one.
                writeTagAliases(pref, tagAliasesFromPref(pref), remaining.values)
            }

            val rules = jsonToMap(pref[Keys.CONTEXT_RULES])
            if (componentKey in rules) pref[Keys.CONTEXT_RULES] = mapToJson(rules - componentKey)

            val icons = jsonToMap(pref[Keys.ICON_OVERRIDES])
            if (componentKey in icons) pref[Keys.ICON_OVERRIDES] = mapToJson(icons - componentKey)

            val homeIcons = jsonToMap(pref[Keys.HOME_ICON_OVERRIDES])
            if (componentKey in homeIcons) pref[Keys.HOME_ICON_OVERRIDES] = mapToJson(homeIcons - componentKey)

            val hidden = pref[Keys.HIDDEN_APPS] ?: emptySet()
            if (componentKey in hidden) pref[Keys.HIDDEN_APPS] = hidden - componentKey

            val counts = jsonToMap(pref[Keys.LAUNCH_COUNTS])
            if (componentKey in counts) pref[Keys.LAUNCH_COUNTS] = mapToJson(counts - componentKey)

            val swipes = jsonToMap(pref[Keys.FAVORITE_SWIPES])
            val keptSwipes = forgetSwipeActions(swipes, componentKey)
            if (keptSwipes.size != swipes.size) pref[Keys.FAVORITE_SWIPES] = mapToJson(keptSwipes)

            val recent = readRecentLaunches(pref)
            if (componentKey in recent) pref[Keys.RECENT_LAUNCHES] = (recent - componentKey).joinToString("\n")

            // A quick-launch slot that still points at this key would otherwise swipe to
            // nothing once the row is gone for good.
            if (pref[Keys.CORNER_BUTTON_KEY] == componentKey) pref.remove(Keys.CORNER_BUTTON_KEY)
            if (pref[Keys.QUICK_LAUNCH_LEFT] == componentKey) pref.remove(Keys.QUICK_LAUNCH_LEFT)
            if (pref[Keys.QUICK_LAUNCH_RIGHT] == componentKey) pref.remove(Keys.QUICK_LAUNCH_RIGHT)
            if (pref[Keys.SWIPE_UP_ACTION] == componentKey) pref.remove(Keys.SWIPE_UP_ACTION)
            if (pref[Keys.SWIPE_DOWN_ACTION] == componentKey) pref.remove(Keys.SWIPE_DOWN_ACTION)
        }
    }

    /**
     * Moves what is stored under an app's old activity onto the one an update replaced it with
     * (#198), so the favorite, its place in a folder, its name and its icon follow the app.
     * [current] is every app key the launcher can see right now. Where the new key already has
     * a name or icon of its own, that one is kept.
     */
    suspend fun followMovedActivities(current: Collection<String>) {
        context.dataStore.edit { pref ->
            val favorites = readFavorites(pref)
            val folders = foldersFromJson(pref[Keys.FOLDERS])
            val names = jsonToMap(pref[Keys.NAME_OVERRIDES])
            val nicknames = jsonToMap(pref[Keys.SEARCH_NICKNAMES])
            val tags = jsonToMap(pref[Keys.SEARCH_TAGS])
            val rules = jsonToMap(pref[Keys.CONTEXT_RULES])
            val icons = jsonToMap(pref[Keys.ICON_OVERRIDES])
            val homeIcons = jsonToMap(pref[Keys.HOME_ICON_OVERRIDES])
            val hidden = pref[Keys.HIDDEN_APPS] ?: emptySet()
            val counts = jsonToMap(pref[Keys.LAUNCH_COUNTS])
            val music = pref[Keys.MUSIC_APPS] ?: emptySet()
            val swipes = jsonToMap(pref[Keys.FAVORITE_SWIPES])
            val recent = readRecentLaunches(pref)
            val slots = listOf(Keys.CORNER_BUTTON_KEY, Keys.QUICK_LAUNCH_LEFT, Keys.QUICK_LAUNCH_RIGHT, Keys.SWIPE_UP_ACTION, Keys.SWIPE_DOWN_ACTION)
            val stored = favorites + folders.flatMap { it.apps } + names.keys + nicknames.keys + tags.keys + rules.keys + icons.keys + homeIcons.keys + hidden +
                counts.keys + music + swipeActionKeys(swipes) + recent + slots.mapNotNull { pref[it] }
            val moves = EntryKeys.movedActivities(stored.toSet(), current)
            if (moves.isEmpty()) return@edit
            fun moved(key: String) = moves[key] ?: key

            pref.writeFavorites(favorites.map(::moved).distinct())
            pref[Keys.FOLDERS] = foldersToJson(folders.map { it.copy(apps = it.apps.map(::moved).distinct()) })
            fun <V> MutableMap<String, V>.follow() = moves.forEach { (old, new) ->
                remove(old)?.let { if (new !in this) this[new] = it }
            }
            pref[Keys.NAME_OVERRIDES] = mapToJson(names.toMutableMap().apply { follow() })
            pref[Keys.SEARCH_NICKNAMES] = mapToJson(nicknames.toMutableMap().apply { follow() })
            pref[Keys.SEARCH_TAGS] = mapToJson(tags.toMutableMap().apply { follow() })
            pref[Keys.CONTEXT_RULES] = mapToJson(rules.toMutableMap().apply { follow() })
            pref[Keys.ICON_OVERRIDES] = mapToJson(icons.toMutableMap().apply { follow() })
            pref[Keys.HOME_ICON_OVERRIDES] = mapToJson(homeIcons.toMutableMap().apply { follow() })
            pref[Keys.HIDDEN_APPS] = hidden.map(::moved).toSet()
            pref[Keys.LAUNCH_COUNTS] = mapToJson(counts.toMutableMap().apply { follow() })
            pref[Keys.MUSIC_APPS] = music.map(::moved).toSet()
            pref[Keys.FAVORITE_SWIPES] = mapToJson(followSwipeActions(swipes, moves))
            pref[Keys.RECENT_LAUNCHES] = recent.map(::moved).distinct().joinToString("\n")
            slots.forEach { slot -> pref[slot]?.let { pref[slot] = moved(it) } }
        }
    }

    /** Creates the folder if [id] is new, otherwise replaces it. */
    suspend fun upsertFolder(folder: Folder) {
        context.dataStore.edit { pref ->
            val existing = foldersFromJson(pref[Keys.FOLDERS])
            val updated = if (existing.any { it.id == folder.id }) {
                existing.map { if (it.id == folder.id) folder else it }
            } else {
                existing + folder
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    /** Not [upsertFolder]: what a screen holds for a linked folder has its members filled in. */
    suspend fun renameFolder(folderId: String, name: String) = updateFolder(folderId) { it.copy(name = name) }

    /** Makes the folder's apps those carrying [tag]; the ones ticked into it by hand are dropped. */
    suspend fun linkFolderTag(folderId: String, tag: String) = updateFolder(folderId) {
        it.copy(tag = normalizeTagPath(tag), apps = it.subfolderIds.map(::folderToken))
    }

    /** Back to a normal folder with the apps it was showing, in [orderedKeys]'s order. */
    suspend fun unlinkFolderTag(folderId: String, orderedKeys: List<String>) {
        context.dataStore.edit { pref ->
            val tags = jsonToMap(pref[Keys.SEARCH_TAGS])
            val hidden = pref[Keys.HIDDEN_APPS] ?: emptySet()
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map {
                if (it.id == folderId) unlinkFolder(it, tags, orderedKeys, hidden) else it
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    /**
     * Removes the folder and its row; the apps themselves are untouched. Folders that were
     * inside it go to the home screen rather than out of reach.
     */
    suspend fun deleteFolder(id: String) {
        context.dataStore.edit { pref ->
            val folders = foldersFromJson(pref[Keys.FOLDERS])
            val orphans = folders.firstOrNull { it.id == id }?.subfolderIds.orEmpty().map(::folderToken)
            val token = folderToken(id)
            pref[Keys.FOLDERS] = foldersToJson(
                folders.filterNot { it.id == id }.map { it.copy(apps = it.apps - token) }
            )
            val favorites = readFavorites(pref).filterNot { it == token }
            pref.writeFavorites(favorites + orphans.filterNot { it in favorites })
        }
    }

    /**
     * Puts the folder inside [parentId], or back on the home screen when that is null (#188),
     * taking it out of wherever it was. Refused when [parentId] is the folder or one inside it,
     * which would leave it nowhere anything can reach.
     */
    suspend fun moveFolder(id: String, parentId: String?) {
        context.dataStore.edit { pref ->
            val folders = foldersFromJson(pref[Keys.FOLDERS])
            if (parentId != null) {
                if (folders.none { it.id == parentId }) return@edit
                if (parentId in folderAndDescendants(id, folders.associateBy { it.id })) return@edit
            }
            val token = folderToken(id)
            pref[Keys.FOLDERS] = foldersToJson(
                folders.map { folder ->
                    val without = folder.apps - token
                    folder.copy(apps = if (folder.id == parentId) without + token else without)
                }
            )
            val favorites = readFavorites(pref).filterNot { it == token }
            pref.writeFavorites(if (parentId == null) favorites + token else favorites)
        }
    }

    suspend fun setFolderIcon(id: String, icon: String?) {
        context.dataStore.edit { pref ->
            val updated = foldersFromJson(pref[Keys.FOLDERS])
                .map { if (it.id == id) it.copy(icon = icon) else it }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    suspend fun setFolderApps(id: String, apps: List<String>) {
        context.dataStore.edit { pref ->
            // A folder inside that the list leaves out is kept, first, rather than dropped.
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map { folder ->
                if (folder.id != id) return@map folder
                val subfolders = folder.apps.filter { folderIdFromToken(it) != null && it !in apps }
                folder.copy(apps = subfolders + apps)
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    /**
     * Puts [componentKey] in the folder. An app that was a top-level favorite moves into it
     * rather than being duplicated in both places.
     */
    suspend fun addAppToFolder(folderId: String, componentKey: String) {
        context.dataStore.edit { pref ->
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map { folder ->
                if (folder.id == folderId && componentKey !in folder.apps) {
                    folder.copy(apps = folder.apps + componentKey)
                } else {
                    folder
                }
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
            pref.writeFavorites(readFavorites(pref).filterNot { it == componentKey })
        }
    }

    /** Changes one folder in place, leaving the rest of the list as it was. */
    private suspend fun updateFolder(folderId: String, change: (Folder) -> Folder) {
        context.dataStore.edit { pref ->
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map { if (it.id == folderId) change(it) else it }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    suspend fun setFolderNowPlaying(folderId: String, on: Boolean) = updateFolder(folderId) {
        it.copy(nowPlaying = on)
    }

    suspend fun addFolderWidget(folderId: String, widgetId: Int): Boolean {
        var added = false
        context.dataStore.edit { pref ->
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map { folder ->
                if (folder.id != folderId) return@map folder
                if (!canAddWidget(folder.widgets.size, pref[Keys.LIMIT_WIDGETS] ?: FeatureDefaults.LIMIT_WIDGETS) || folder.widgets.any { it.id == widgetId }) {
                    folder
                } else {
                    added = true
                    folder.copy(widgets = folder.widgets + FolderWidget(widgetId, FOLDER_WIDGET_DEFAULT_HEIGHT_DP))
                }
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
        return added
    }

    suspend fun removeFolderWidget(folderId: String, widgetId: Int) = updateFolder(folderId) {
        it.copy(widgets = it.widgets.filterNot { w -> w.id == widgetId })
    }

    suspend fun setFolderWidgetHeight(folderId: String, widgetId: Int, heightDp: Int) = updateFolder(folderId) {
        it.copy(widgets = it.widgets.map { w -> if (w.id == widgetId) w.copy(heightDp = heightDp) else w })
    }

    suspend fun removeAppFromFolder(folderId: String, componentKey: String) {
        context.dataStore.edit { pref ->
            val updated = foldersFromJson(pref[Keys.FOLDERS]).map { folder ->
                if (folder.id == folderId) folder.copy(apps = folder.apps - componentKey) else folder
            }
            pref[Keys.FOLDERS] = foldersToJson(updated)
        }
    }

    suspend fun setNameOverride(componentKey: String, name: String?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.NAME_OVERRIDES]).toMutableMap()
            if (name.isNullOrBlank()) map.remove(componentKey) else map[componentKey] = name
            pref[Keys.NAME_OVERRIDES] = mapToJson(map)
        }
    }

    suspend fun setSearchNickname(componentKey: String, nickname: String?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.SEARCH_NICKNAMES]).toMutableMap()
            if (nickname.isNullOrBlank()) map.remove(componentKey) else map[componentKey] = nickname.trim()
            pref[Keys.SEARCH_NICKNAMES] = mapToJson(map)
        }
    }

    suspend fun setSearchTags(componentKey: String, tags: String?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.SEARCH_TAGS]).toMutableMap()
            val cleaned = splitTagList(tags).distinctBy { tagKey(it) }.joinToString(", ")
            if (cleaned.isEmpty()) map.remove(componentKey) else map[componentKey] = cleaned
            pref[Keys.SEARCH_TAGS] = mapToJson(map)
            writeTagAliases(pref, tagAliasesFromPref(pref), map.values)
        }
    }

    /**
     * Creates or edits a tag from either tag editor. When [previousName] is a different
     * tag, the old tag and its descendants are renamed away from every app, saved tag folder,
     * and alias table; when the target name already exists its apps are merged in rather than
     * dropped. [aliases] is null from an editor that does not show them.
     */
    suspend fun saveTag(
        previousName: String,
        name: String,
        appKeys: Set<String>,
        aliases: List<String>?,
    ) {
        val tag = normalizeTagPath(name)
        if (tag.isEmpty()) return
        val previous = normalizeTagPath(previousName)
        val renamedFrom = previous.takeIf { it.isNotEmpty() && tagKey(it) != tagKey(tag) }
        val targetKey = tagKey(tag)
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.SEARCH_TAGS]).toMutableMap()
            val existingWithTarget = map.filterValues { value ->
                splitTagList(value).any { tagKey(it) == targetKey }
            }.keys
            val replaceExisting = previousName.isNotBlank() && renamedFrom == null
            val selected = if (replaceExisting) {
                appKeys.toSet()
            } else {
                appKeys.toSet() + existingWithTarget
            }
            val keys = map.keys + selected + existingWithTarget
            keys.forEach { appKey ->
                val existing = splitTagList(map[appKey])
                val rest = existing.mapNotNull { current ->
                    val renamed = if (renamedFrom != null) {
                        renameTagPath(current, renamedFrom, tag)
                    } else {
                        normalizeTagPath(current)
                    }
                    renamed.takeIf { tagKey(it) != targetKey }
                }.toMutableList()
                if (appKey in selected) rest += tag
                val updated = rest.distinctBy { tagKey(it) }
                if (updated.isEmpty()) {
                    map.remove(appKey)
                } else {
                    map[appKey] = updated.joinToString(", ")
                }
            }
            pref[Keys.SEARCH_TAGS] = mapToJson(map)

            val aliasMap = aliasesAfterSave(tagAliasesFromPref(pref), previousName, tag, aliases)
            writeTagAliases(pref, aliasMap, map.values)

            if (renamedFrom != null) {
                val folders = tagFoldersFromJson(pref[Keys.TAG_FOLDERS]).map { folder ->
                    folder.copy(
                        tags = folder.tags
                            .map { renameTagPath(it, renamedFrom, tag) }
                            .distinctBy { tagKey(it) },
                    )
                }
                pref[Keys.TAG_FOLDERS] = tagFoldersToJson(folders)
                pref[Keys.FOLDERS] = foldersToJson(
                    foldersAfterTagRename(foldersFromJson(pref[Keys.FOLDERS]), renamedFrom, tag),
                )
            }
        }
    }

    /**
     * Removes a tag, its descendants, and its aliases from every app and saved tag folder.
     * Folders linked to it keep their apps, ordered by [orderedKeys].
     */
    suspend fun deleteTag(name: String, orderedKeys: List<String>) {
        val tag = normalizeTagPath(name)
        if (tag.isEmpty()) return
        val key = tagKey(tag)
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.SEARCH_TAGS]).toMutableMap()
            // Before the tags go, while they still say what each linked folder holds.
            pref[Keys.FOLDERS] = foldersToJson(
                foldersAfterTagDelete(
                    foldersFromJson(pref[Keys.FOLDERS]), tag, map,
                    orderedKeys, pref[Keys.HIDDEN_APPS] ?: emptySet(),
                ),
            )
            map.keys.toList().forEach { appKey ->
                val updated = splitTagList(map[appKey]).filterNot { current ->
                    tagMatchesSelection(current, tag)
                }
                if (updated.isEmpty()) {
                    map.remove(appKey)
                } else {
                    map[appKey] = updated.joinToString(", ")
                }
            }
            pref[Keys.SEARCH_TAGS] = mapToJson(map)

            val aliasMap = tagAliasesFromPref(pref)
                .filterKeys { canonical -> canonical != key && !canonical.startsWith("$key/") }
                .mapValues { (canonicalKey, list) ->
                    cleanTagAliases(canonicalKey, list.filterNot { tagMatchesSelection(it, tag) })
                }
                .filterValues { it.isNotEmpty() }
            pref[Keys.TAG_ALIASES] = aliasMapToJson(aliasMap)

            val folders = tagFoldersFromJson(pref[Keys.TAG_FOLDERS])
                .map { folder ->
                    folder.copy(tags = folder.tags.filterNot { tagMatchesSelection(it, tag) })
                }
                .filter { it.tags.isNotEmpty() }
            pref[Keys.TAG_FOLDERS] = tagFoldersToJson(folders)
        }
    }

    suspend fun saveTagFolder(name: String, tags: List<String>) {
        val cleanedName = name.trim()
        val cleanedTags = tags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
        if (cleanedName.isEmpty() || cleanedTags.isEmpty()) return
        context.dataStore.edit { pref ->
            val folders = tagFoldersFromJson(pref[Keys.TAG_FOLDERS]).toMutableList()
            val existing = folders.indexOfFirst { it.name.equals(cleanedName, ignoreCase = true) }
            if (existing >= 0) {
                folders[existing] = folders[existing].copy(name = cleanedName, tags = cleanedTags)
            } else {
                folders += TagFolder(
                    id = System.currentTimeMillis().toString(36),
                    name = cleanedName,
                    tags = cleanedTags,
                )
            }
            pref[Keys.TAG_FOLDERS] = tagFoldersToJson(folders)
        }
    }

    suspend fun deleteTagFolder(id: String) {
        context.dataStore.edit { pref ->
            val folders = tagFoldersFromJson(pref[Keys.TAG_FOLDERS])
            pref[Keys.TAG_FOLDERS] = tagFoldersToJson(folders.filterNot { it.id == id })
        }
    }

    suspend fun setIconOverride(componentKey: String, uri: String?) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.ICON_OVERRIDES]).toMutableMap()
            if (uri.isNullOrBlank()) map.remove(componentKey) else map[componentKey] = uri
            pref[Keys.ICON_OVERRIDES] = mapToJson(map)
        }
    }

    suspend fun setIconSizeDp(v: Int) {
        context.dataStore.edit { it[Keys.ICON_SIZE_DP] = v }
    }

    suspend fun setLabelSizeSp(v: Int) {
        context.dataStore.edit { it[Keys.LABEL_SIZE_SP] = v }
    }

    suspend fun setSidePaddingDp(v: Int) {
        context.dataStore.edit { it[Keys.SIDE_PADDING_DP] = v }
    }

    suspend fun setItemSpacingDp(v: Int) {
        context.dataStore.edit { it[Keys.ITEM_SPACING_DP] = v }
    }

    suspend fun setNowPlayingHeightDp(v: Int) {
        context.dataStore.edit { it[Keys.NOW_PLAYING_HEIGHT_DP] = v }
    }

    suspend fun setHomePadding(slot: PaddingSlot, v: Int) {
        val key = when (slot) {
            PaddingSlot.NOW_PLAYING_TOP -> Keys.NOW_PLAYING_PAD_TOP
            PaddingSlot.NOW_PLAYING_BOTTOM -> Keys.NOW_PLAYING_PAD_BOTTOM
            PaddingSlot.WIDGET_TOP -> Keys.WIDGET_PAD_TOP
            PaddingSlot.WIDGET_BOTTOM -> Keys.WIDGET_PAD_BOTTOM
            PaddingSlot.FAVORITES_TOP -> Keys.FAVORITES_PAD_TOP
            PaddingSlot.FAVORITES_BOTTOM -> Keys.FAVORITES_PAD_BOTTOM
        }
        context.dataStore.edit { it[key] = v }
    }

    suspend fun setFontFile(path: String?) {
        context.dataStore.edit { pref ->
            if (path == null) pref.remove(Keys.FONT_FILE) else pref[Keys.FONT_FILE] = path
        }
    }

    suspend fun setShortcutSwipe(v: ShortcutSwipe) {
        context.dataStore.edit {
            it[Keys.SHORTCUT_SWIPE] = v.name
            // Mirrored, so a downgrade to the version that only had a switch reads it right.
            it[Keys.SWIPE_FOR_SHORTCUTS] = v != ShortcutSwipe.OFF
        }
    }

    suspend fun setAllowRotation(v: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_ROTATION] = v }
    }

    suspend fun setDimColor(argb: Int) {
        context.dataStore.edit { it[Keys.DIM_COLOR] = argb }
    }

    suspend fun setTextColorCustom(argb: Int) {
        context.dataStore.edit { it[Keys.TEXT_COLOR_CUSTOM] = argb }
    }

    suspend fun setThemedIcons(v: Boolean) {
        context.dataStore.edit { it[Keys.THEMED_ICONS] = v }
    }

    suspend fun setThemePreset(v: ThemePreset) {
        context.dataStore.edit { it[Keys.THEME_PRESET] = v.name }
    }

    suspend fun setPopupShowNotifications(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_NOTIFICATIONS] = v }
    }

    suspend fun setPopupShowShortcuts(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_SHORTCUTS] = v }
    }

    suspend fun setPopupShowActions(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_ACTIONS] = v }
    }

    suspend fun setPopupShowFavorite(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_FAVORITE] = v }
    }

    suspend fun setPopupShowEdit(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_EDIT] = v }
    }

    suspend fun setPopupShowAppInfo(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_APP_INFO] = v }
    }

    suspend fun setPopupShowMoveFolder(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_MOVE_FOLDER] = v }
    }

    suspend fun setPopupShowHide(v: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_SHOW_HIDE] = v }
    }

    suspend fun setNotificationDigest(v: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_DIGEST] = v }
    }

    suspend fun setDotsMode(v: Boolean) {
        context.dataStore.edit { it[Keys.DOTS_MODE] = v }
    }

    suspend fun setUsageBreakerEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.USAGE_BREAKER_ENABLED] = v }
    }

    suspend fun setUsageBreakerLimit(minutes: Int) {
        context.dataStore.edit { it[Keys.USAGE_BREAKER_LIMIT] = minutes.coerceIn(1, 1440) }
    }

    suspend fun setFocusHours(v: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_HOURS] = v }
    }

    suspend fun setFocusWindows(windows: List<FocusWindow>) {
        context.dataStore.edit { it[Keys.FOCUS_WINDOWS] = FocusWindow.encodeAll(windows) }
    }

    suspend fun setFocusWifi(networks: List<ContextRule.Wifi>) {
        context.dataStore.edit { it[Keys.FOCUS_WIFI] = ContextRule.encodeAll(networks) }
    }

    suspend fun toggleUsageBreakerApp(packageName: String) {
        toggleInSet(Keys.USAGE_BREAKER_APPS, packageName)
    }

    suspend fun dismissUsageNudge(packageName: String, today: LocalDate) {
        context.dataStore.edit { pref ->
            pref[Keys.USAGE_NUDGE_DISMISSED] =
                withDismissal(pref[Keys.USAGE_NUDGE_DISMISSED] ?: emptySet(), packageName, today)
        }
    }

    suspend fun setMusicSuggestEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_SUGGEST_ENABLED] = v }
    }

    suspend fun setSuggestedApps(v: Boolean) {
        context.dataStore.edit { it[Keys.SUGGESTED_APPS] = v }
    }

    suspend fun toggleMusicApp(appKey: String) {
        toggleInSet(Keys.MUSIC_APPS, appKey)
    }

    // Read and written inside one edit: a set built from what the screen last collected loses
    // the first of two quick ticks.
    private suspend fun toggleInSet(key: Preferences.Key<Set<String>>, value: String) {
        context.dataStore.edit { pref ->
            val current = pref[key] ?: emptySet()
            pref[key] = if (value in current) current - value else current + value
        }
    }

    suspend fun setNowPlayingOnlyLive(v: Boolean) {
        context.dataStore.edit { it[Keys.NOW_PLAYING_ONLY_LIVE] = v }
    }

    suspend fun setNotificationLineReply(v: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_LINE_REPLY] = v }
    }

    suspend fun setFolderSwipeMenu(v: Boolean) {
        context.dataStore.edit { it[Keys.FOLDER_SWIPE_MENU] = v }
    }

    suspend fun setLimitWidgets(v: Boolean) {
        context.dataStore.edit { it[Keys.LIMIT_WIDGETS] = v }
    }

    suspend fun setIconShape(v: IconShape) {
        context.dataStore.edit { it[Keys.ICON_SHAPE] = v.name }
    }

    suspend fun setFont(f: AppFont) {
        context.dataStore.edit { it[Keys.FONT] = f.name }
    }

    suspend fun setHideStatusBarAppList(v: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_STATUS_BAR_APPLIST] = v }
    }

    suspend fun setHideStatusBar(v: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_STATUS_BAR] = v }
    }

    suspend fun setHideNavBar(v: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_NAV_BAR] = v }
    }

    suspend fun setDimWallpaperAlpha(v: Float) {
        context.dataStore.edit { it[Keys.DIM_WALLPAPER_ALPHA] = v }
    }

    suspend fun setDimHomeAlpha(v: Float) {
        context.dataStore.edit { it[Keys.DIM_HOME_ALPHA] = v }
    }

    suspend fun setShowFavoriteLabels(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FAVORITE_LABELS] = v }
    }

    suspend fun setTextColorMode(v: TextColorMode) {
        context.dataStore.edit { it[Keys.TEXT_COLOR_MODE] = v.name }
    }

    suspend fun setDoubleTapToLock(v: Boolean) {
        context.dataStore.edit { it[Keys.DOUBLE_TAP_TO_LOCK] = v }
    }

    suspend fun setHapticsEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = v }
    }

    suspend fun setHapticsIgnoreSystem(v: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_IGNORE_SYSTEM] = v }
    }

    suspend fun setShowAlphabet(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_ALPHABET] = v }
    }

    suspend fun setAlignRight(v: Boolean) {
        context.dataStore.edit { it[Keys.ALIGN_RIGHT] = v }
    }

    suspend fun setAzStripVisibility(v: AzStripVisibility) {
        context.dataStore.edit {
            it[Keys.AZ_STRIP_VISIBILITY] = v.name
            // Kept in step so an older build reads something sensible if one is installed.
            it[Keys.ALWAYS_SHOW_AZ] = v == AzStripVisibility.ALWAYS
        }
    }

    suspend fun setEdgeSide(v: EdgeSide) {
        context.dataStore.edit { it[Keys.EDGE_SIDE] = v.name }
    }

    suspend fun setStripMirror(v: Boolean) {
        context.dataStore.edit { it[Keys.STRIP_MIRROR] = v }
    }

    suspend fun setRippleParams(v: RippleParams) {
        context.dataStore.edit {
            it[Keys.RIPPLE_SPEED] = v.speed
            it[Keys.RIPPLE_DAMPING] = v.damping
            it[Keys.RIPPLE_STIFFNESS] = v.stiffness
        }
    }

    suspend fun setScrubStyle(v: ScrubStyle) {
        context.dataStore.edit { it[Keys.SCRUB_STYLE] = v.name }
    }

    suspend fun setScrubBubbleShape(v: ScrubBubbleShape) {
        context.dataStore.edit { it[Keys.SCRUB_BUBBLE_SHAPE] = v.name }
    }

    suspend fun setScrubReachPercent(v: Int) {
        context.dataStore.edit { it[Keys.SCRUB_REACH_PERCENT] = v.coerceIn(SCRUB_REACH_RANGE) }
    }

    suspend fun setIconPackPackage(pkg: String?) {
        context.dataStore.edit { pref ->
            if (pkg.isNullOrBlank()) pref.remove(Keys.ICON_PACK_PACKAGE) else pref[Keys.ICON_PACK_PACKAGE] = pkg
        }
    }

    suspend fun setWidgetId(id: Int) {
        context.dataStore.edit { it[Keys.WIDGET_ID] = id }
    }

    suspend fun setNowPlayingEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.NOW_PLAYING_ENABLED] = v }
    }

    suspend fun setWidgetPosition(v: Int) {
        context.dataStore.edit { it[Keys.WIDGET_POSITION] = v }
    }

    suspend fun setWidgetHeightDp(v: Int) {
        context.dataStore.edit { it[Keys.WIDGET_HEIGHT_DP] = v }
    }

    suspend fun addWidgetId(id: Int): Boolean {
        var added = false
        context.dataStore.edit { pref ->
            val current = readWidgetIds(pref)
            if (id in current || !canAddWidget(current.size, pref[Keys.LIMIT_WIDGETS] ?: FeatureDefaults.LIMIT_WIDGETS)) return@edit
            pref.writeWidgetIds(current + id)
            added = true
        }
        return added
    }

    suspend fun swapWidgetIds(a: Int, b: Int) {
        context.dataStore.edit { pref ->
            val ids = readWidgetIds(pref).toMutableList()
            val i = ids.indexOf(a)
            val j = ids.indexOf(b)
            if (i < 0 || j < 0) return@edit
            ids[i] = b
            ids[j] = a
            pref.writeWidgetIds(ids)
        }
    }

    suspend fun removeWidgetId(id: Int) {
        context.dataStore.edit { pref ->
            pref.writeWidgetIds(readWidgetIds(pref) - id)
            pref[Keys.HOME_LAYOUT]?.let { raw ->
                val layout = HomeLayout.parse(raw, pref[Keys.WIDGET_POSITION] ?: 0, hasWidget = true)
                pref[Keys.HOME_LAYOUT] = HomeLayout.encode(HomeLayout.attach(layout, id))
            }
        }
    }

    /**
     * A drag's result in one write, so it undoes as one step. [favorites] is null while they are
     * computed: the drag moved something among them, and the stored list is not theirs to change.
     */
    suspend fun reorderHome(favorites: List<String>?, layout: String, widgetPosition: Int) {
        context.dataStore.edit {
            if (favorites != null) it.writeFavorites(favorites)
            it[Keys.HOME_LAYOUT] = layout
            it[Keys.WIDGET_POSITION] = widgetPosition
        }
    }

    /** Gives a widget its own place on the home screen, or with [lone] false puts it back. */
    suspend fun setWidgetLone(id: Int, lone: Boolean) {
        context.dataStore.edit { pref ->
            val layout = HomeLayout.parse(pref[Keys.HOME_LAYOUT], pref[Keys.WIDGET_POSITION] ?: 0, hasWidget = true)
            pref[Keys.HOME_LAYOUT] = HomeLayout.encode(
                if (lone) HomeLayout.detach(layout, id) else HomeLayout.attach(layout, id),
            )
        }
    }

    suspend fun setLoneWidgetHeight(id: Int, heightDp: Int) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.LONE_WIDGET_HEIGHTS]).toMutableMap()
            map[id.toString()] = heightDp.toString()
            pref[Keys.LONE_WIDGET_HEIGHTS] = mapToJson(map)
        }
    }

    suspend fun setAzClearOfWidgets(v: Boolean) {
        context.dataStore.edit { it[Keys.AZ_CLEAR_OF_WIDGETS] = v }
    }

    suspend fun setWidgetSidePaddingDp(v: Int) {
        context.dataStore.edit { it[Keys.WIDGET_SIDE_PADDING_DP] = v }
    }

    suspend fun setWidgetOffsetXDp(v: Int) {
        context.dataStore.edit { it[Keys.WIDGET_OFFSET_X_DP] = v.coerceIn(-200, 200) }
    }

    suspend fun setSwipeUpOpensList(v: Boolean) {
        context.dataStore.edit { it[Keys.SWIPE_UP_OPENS_LIST] = v }
    }

    /**
     * What pushing up past the end of the home screen does (#194): the app list, recent apps,
     * the assistant, or an app by its key. Null for nothing. The app list is kept in the switch
     * it always was, so a stored choice from before this means the same thing it did.
     */
    val swipeUpAction: Flow<String?> = data.map { pref ->
        pref[Keys.SWIPE_UP_ACTION] ?: EntryKeys.APP_LIST.takeIf { pref[Keys.SWIPE_UP_OPENS_LIST] ?: FeatureDefaults.SWIPE_UP_OPENS_LIST }
    }.distinctUntilChanged()

    /** What pulling down on the home screen does (#225): the notifications unless told otherwise, or null for nothing. */
    val swipeDownAction: Flow<String?> = data.map { pref ->
        when (val stored = pref[Keys.SWIPE_DOWN_ACTION]) {
            null -> EntryKeys.NOTIFICATIONS
            EntryKeys.NOTHING -> null
            else -> stored
        }
    }.distinctUntilChanged()

    suspend fun setSwipeDownAction(key: String?) {
        context.dataStore.edit { pref ->
            when (key) {
                EntryKeys.NOTIFICATIONS -> pref.remove(Keys.SWIPE_DOWN_ACTION)
                null -> pref[Keys.SWIPE_DOWN_ACTION] = EntryKeys.NOTHING
                else -> pref[Keys.SWIPE_DOWN_ACTION] = key
            }
        }
    }

    suspend fun setSwipeUpAction(key: String?) {
        context.dataStore.edit { pref ->
            pref[Keys.SWIPE_UP_OPENS_LIST] = key == EntryKeys.APP_LIST
            if (key == null || key == EntryKeys.APP_LIST) pref.remove(Keys.SWIPE_UP_ACTION) else pref[Keys.SWIPE_UP_ACTION] = key
        }
    }

    suspend fun setAppListSearchEnabled(v: Boolean) {
        context.dataStore.edit { it[Keys.APPLIST_SEARCH_ENABLED] = v }
    }

    suspend fun setAppListSearchBottom(v: Boolean) {
        context.dataStore.edit { it[Keys.APPLIST_SEARCH_BOTTOM] = v }
    }

    suspend fun setAppListSearchHidden(v: Boolean) {
        context.dataStore.edit { it[Keys.APPLIST_SEARCH_HIDDEN] = v }
    }

    suspend fun setSortByUsage(v: Boolean) {
        context.dataStore.edit { it[Keys.SORT_BY_USAGE] = v }
    }

    suspend fun setSortByIconColor(v: Boolean) {
        context.dataStore.edit { it[Keys.SORT_BY_ICON_COLOR] = v }
    }

    /**
     * Counted for every launch, not just while the usage sort is on, so turning the sort on
     * later has a history to order by rather than starting from nothing.
     */
    suspend fun incrementLaunchCount(componentKey: String) {
        context.dataStore.edit { pref ->
            val map = jsonToMap(pref[Keys.LAUNCH_COUNTS]).toMutableMap()
            map[componentKey] = ((map[componentKey]?.toIntOrNull() ?: 0) + 1).toString()
            pref[Keys.LAUNCH_COUNTS] = mapToJson(map)
            pref[Keys.RECENT_LAUNCHES] =
                withRecentLaunch(readRecentLaunches(pref), componentKey).joinToString("\n")
        }
    }

    suspend fun setEdgeZoneWidthDp(v: Int) {
        context.dataStore.edit { it[Keys.EDGE_ZONE_WIDTH_DP] = v }
    }

    suspend fun setQuickLaunch(slot: QuickLaunchSlot, componentKey: String?) {
        val key = when (slot) {
            QuickLaunchSlot.LEFT -> Keys.QUICK_LAUNCH_LEFT
            QuickLaunchSlot.RIGHT -> Keys.QUICK_LAUNCH_RIGHT
        }
        context.dataStore.edit { pref ->
            if (componentKey.isNullOrBlank()) pref.remove(key) else pref[key] = componentKey
        }
    }

    suspend fun setShowAppIcons(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_APP_ICONS] = v }
    }

    suspend fun setShowFavoriteIcons(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FAVORITE_ICONS] = v }
    }

    suspend fun setFavoritesSource(v: FavoritesSource) {
        context.dataStore.edit { it[Keys.FAVORITES_SOURCE] = v.name }
    }

    suspend fun setFrequentCount(v: Int) {
        context.dataStore.edit { it[Keys.FREQUENT_COUNT] = v.coerceIn(FREQUENT_RANGE) }
    }

    suspend fun setShowListHeaders(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_LIST_HEADERS] = v }
    }

    suspend fun setNotificationBadges(v: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_BADGES] = v }
    }

    suspend fun setNotificationPreviews(v: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_PREVIEWS] = v }
    }

    suspend fun setNotificationTextSp(v: Int) {
        context.dataStore.edit { it[Keys.NOTIFICATION_TEXT_SP] = v }
    }

    suspend fun setNotificationBadgeColor(argb: Int?) {
        context.dataStore.edit {
            if (argb == null) it.remove(Keys.NOTIFICATION_BADGE_COLOR) else it[Keys.NOTIFICATION_BADGE_COLOR] = argb
        }
    }

    suspend fun setSectionTopPercent(v: Int) {
        context.dataStore.edit { it[Keys.SECTION_TOP_PERCENT] = v.coerceIn(SECTION_TOP_RANGE) }
    }

    suspend fun setCornerButton(componentKey: String?) {
        context.dataStore.edit { pref ->
            if (componentKey.isNullOrBlank()) pref.remove(Keys.CORNER_BUTTON_KEY)
            else pref[Keys.CORNER_BUTTON_KEY] = componentKey
        }
    }

    suspend fun setLastLetterToLine(v: Boolean) {
        context.dataStore.edit { it[Keys.LAST_LETTER_TO_LINE] = v }
    }

    suspend fun setAutoKeyboard(v: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_KEYBOARD] = v }
    }

    suspend fun setWebSearchFallback(v: Boolean) {
        context.dataStore.edit { it[Keys.WEB_SEARCH_FALLBACK] = v }
    }

    /** A swipe up to search, or the search button, shows only the box until something is typed. */
    val searchBoxOnly: Flow<Boolean> =
        data.map { it[Keys.SEARCH_BOX_ONLY] ?: FeatureDefaults.SEARCH_BOX_ONLY }.distinctUntilChanged()

    suspend fun setSearchBoxOnly(v: Boolean) {
        context.dataStore.edit { it[Keys.SEARCH_BOX_ONLY] = v }
    }

    /** Buttons in the search box that hand over to Google's voice or song search. */
    val voiceSongButtons: Flow<Boolean> =
        data.map { it[Keys.VOICE_SONG_BUTTONS] ?: FeatureDefaults.VOICE_SONG_BUTTONS }.distinctUntilChanged()

    suspend fun setVoiceSongButtons(v: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_SONG_BUTTONS] = v }
    }

    suspend fun setSwipeUpOpensSearch(v: Boolean) {
        context.dataStore.edit { it[Keys.SWIPE_UP_OPENS_SEARCH] = v }
    }

    /**
     * Settings a fresh install should start with, which an existing one must not be given.
     *
     * Some defaults are only right for someone who has not used this before. Confining the live
     * edge to the letters is the better first experience; changing it under someone who has
     * been swiping the whole side for months is not an improvement, it is their launcher
     * behaving differently one morning. So it is written once, when the welcome is dismissed —
     * a screen only a new install ever sees — and only where nothing has been chosen already.
     */
    suspend fun applyNewInstallDefaults() {
        context.dataStore.edit {
            if (it[Keys.EDGE_ZONE_BAND_ONLY] == null) it[Keys.EDGE_ZONE_BAND_ONLY] = true
        }
    }

    suspend fun setEdgeZoneInsetAuto(v: Boolean) {
        context.dataStore.edit { it[Keys.EDGE_ZONE_INSET_AUTO] = v }
    }

    suspend fun setEdgeZoneInsetDp(v: Int) {
        context.dataStore.edit { it[Keys.EDGE_ZONE_INSET_DP] = v.coerceIn(EDGE_ZONE_INSET_RANGE) }
    }

    suspend fun setFrequentExcluded(key: String, excluded: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FREQUENT_EXCLUDED] ?: emptySet()
            prefs[Keys.FREQUENT_EXCLUDED] =
                if (excluded) current + key else current - key
        }
    }

    suspend fun setFrequentPinned(key: String, pinned: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FREQUENT_PINNED] ?: emptySet()
            prefs[Keys.FREQUENT_PINNED] = if (pinned) current + key else current - key
            if (pinned) prefs[Keys.FREQUENT_EXCLUDED] = (prefs[Keys.FREQUENT_EXCLUDED] ?: emptySet()) - key
        }
    }

    suspend fun setPrivateSpaceSection(v: Boolean) {
        context.dataStore.edit { it[Keys.PRIVATE_SPACE_SECTION] = v }
    }

    suspend fun setFoldersInAppList(v: Boolean) {
        context.dataStore.edit { it[Keys.FOLDERS_IN_APP_LIST] = v }
    }

    suspend fun setFoldersAtTop(v: Boolean) {
        context.dataStore.edit { it[Keys.FOLDERS_AT_TOP] = v }
    }

    suspend fun setHideFolderApps(v: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_FOLDER_APPS] = v }
    }

    suspend fun setCloseListFolders(v: Boolean) {
        context.dataStore.edit { it[Keys.CLOSE_LIST_FOLDERS] = v }
    }

    suspend fun setRecentSection(v: Boolean) {
        context.dataStore.edit { it[Keys.RECENT_SECTION] = v }
    }

    suspend fun setRecentSectionCount(v: Int) {
        context.dataStore.edit { it[Keys.RECENT_SECTION_COUNT] = v.coerceIn(RECENT_SECTION_RANGE) }
    }

    suspend fun setStayAfterPrivateUnlock(v: Boolean) {
        context.dataStore.edit { it[Keys.STAY_AFTER_PRIVATE_UNLOCK] = v }
    }

    suspend fun setCompactTapArea(v: Boolean) {
        context.dataStore.edit { it[Keys.COMPACT_TAP_AREA] = v }
    }

    suspend fun setTextShadowStrength(v: Int) {
        context.dataStore.edit { it[Keys.TEXT_SHADOW_STRENGTH] = v.coerceIn(SHADOW_STRENGTH_RANGE) }
    }

    suspend fun setTextShadow(v: Boolean) {
        context.dataStore.edit { it[Keys.TEXT_SHADOW] = v }
    }

    suspend fun setMarkWorkApps(v: Boolean) {
        context.dataStore.edit { it[Keys.MARK_WORK_APPS] = v }
    }

    suspend fun setDimOthersScrubbing(v: Boolean) {
        context.dataStore.edit { it[Keys.DIM_OTHERS_SCRUBBING] = v }
    }

    suspend fun setStripFollowsPastEnds(v: Boolean) {
        context.dataStore.edit { it[Keys.STRIP_FOLLOWS_PAST_ENDS] = v }
    }

    suspend fun setReleaseToLaunch(v: Boolean) {
        context.dataStore.edit { it[Keys.RELEASE_TO_LAUNCH] = v }
    }

    suspend fun setHoldScroll(v: Boolean) {
        context.dataStore.edit { it[Keys.HOLD_SCROLL] = v }
    }

    suspend fun setHoldScrollSpeed(v: Int) {
        context.dataStore.edit { it[Keys.HOLD_SCROLL_SPEED] = v.coerceIn(HOLD_SCROLL_RANGE) }
    }

    suspend fun setEdgeZoneBandOnly(v: Boolean) {
        context.dataStore.edit { it[Keys.EDGE_ZONE_BAND_ONLY] = v }
    }

    suspend fun markFavoritesEverSet() {
        context.dataStore.edit {
            if (it[Keys.FAVORITES_EVER_SET] != true) it[Keys.FAVORITES_EVER_SET] = true
        }
    }

    suspend fun setShowSettingsRow(v: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SETTINGS_ROW] = v }
    }

    suspend fun setCloseFolderOnLaunch(v: Boolean) {
        context.dataStore.edit { it[Keys.CLOSE_FOLDER_ON_LAUNCH] = v }
    }

    suspend fun setOneFolderOpen(v: Boolean) {
        context.dataStore.edit { it[Keys.ONE_FOLDER_OPEN] = v }
    }

    suspend fun setAlignment(v: HomeAlignment) {
        context.dataStore.edit {
            it[Keys.ALIGNMENT] = v.name
            // Kept in step so a downgrade still lands on the side the user picked.
            it[Keys.ALIGN_RIGHT] = v == HomeAlignment.RIGHT
        }
    }

    suspend fun setAppListAlignment(v: HomeAlignment) {
        context.dataStore.edit { it[Keys.APPLIST_ALIGNMENT] = v.name }
    }

    suspend fun setIconSide(v: IconSide) {
        context.dataStore.edit { it[Keys.ICON_SIDE] = v.name }
    }

    suspend fun setStatusBarPeekSeconds(v: Int) {
        context.dataStore.edit { it[Keys.STATUS_BAR_PEEK_SECONDS] = v }
    }

    suspend fun setScrubBand(topFraction: Float, heightFraction: Float) {
        context.dataStore.edit {
            it[Keys.AZ_BAND_TOP_FRACTION] = topFraction
            it[Keys.AZ_BAND_HEIGHT_FRACTION] = heightFraction
        }
    }

    /** Hands the strip back to following the favorites list. */
    suspend fun clearScrubBand() {
        context.dataStore.edit {
            it.remove(Keys.AZ_BAND_TOP_FRACTION)
            it.remove(Keys.AZ_BAND_HEIGHT_FRACTION)
        }
    }

    suspend fun setWelcomeSeen(v: Boolean) {
        context.dataStore.edit { it[Keys.WELCOME_SEEN] = v }
    }

    /**
     * Stamps whether this install is new, once. Nothing writes to the store before the user
     * changes something, so an empty store is the one reliable signal of a first run — which
     * is why this has to run before any other setter can muddy it.
     */
    suspend fun ensureInstallMarker() {
        context.dataStore.edit { pref ->
            if (pref[Keys.LAYOUT_DEFAULTS_VERSION] == null) {
                pref[Keys.LAYOUT_DEFAULTS_VERSION] = if (pref.asMap().isEmpty()) 1 else 0
            }
        }
    }

    private fun tagAliasesFromPref(pref: Preferences): Map<String, List<String>> =
        jsonToMap(pref[Keys.TAG_ALIASES]).mapValues { (canonicalKey, raw) ->
            cleanTagAliases(canonicalKey, raw.split('\n'))
        }.filterValues { it.isNotEmpty() }

    /** Every write that adds tags to apps goes through this, with the tags as they now are. */
    private fun writeTagAliases(
        pref: MutablePreferences,
        aliases: Map<String, List<String>>,
        tagValues: Collection<String>,
    ) {
        pref[Keys.TAG_ALIASES] = aliasMapToJson(pruneTagAliases(aliases, realTagKeys(tagValues)))
    }

    private fun aliasMapToJson(map: Map<String, List<String>>): String =
        mapToJson(map.mapValues { (_, list) -> list.joinToString("\n") })

    private fun jsonToMap(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k -> map[k] = obj.getString(k) }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun mapToJson(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }
}
