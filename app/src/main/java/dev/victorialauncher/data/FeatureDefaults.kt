// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import dev.victorialauncher.ui.theme.ThemePreset

/**
 * What a setting is until the user chooses. Only these defaults are read from here; a choice
 * already made in Settings is stored and wins.
 *
 * The first group are the features added on top of upstream, all off so the app behaves as
 * upstream until they are turned on. The second are upstream settings at upstream's defaults.
 * A fork can change either here.
 */
object FeatureDefaults {
    // Features added on top of upstream.

    /** "Tags" */
    const val TAGS_ENABLED = false

    /** "Tag rows in the A-Z list" */
    const val TAG_ROWS_ENABLED = false

    /** "Tag suggestions" */
    const val TAG_SUGGESTIONS_ENABLED = false

    /** "Search without the list" */
    const val SEARCH_BOX_ONLY = false

    /** "Voice and song search buttons" */
    const val VOICE_SONG_BUTTONS = false

    /** "Recent apps in search" */
    const val RECENTS_IN_SEARCH = false

    /** "Opened anywhere" or "Opened from the launcher", under "Recent apps in search" */
    val RECENTS_IN_SEARCH_SOURCE = RecentAppsSource.ANYWHERE

    /** "Theme preset" */
    val THEME_PRESET = ThemePreset.SYSTEM

    /** "Dots instead of icons" */
    const val DOTS_MODE = false

    /** "Notifications", in the long-press app menu */
    const val POPUP_SHOW_NOTIFICATIONS = false

    /** "Reply and notification actions", in the long-press app menu */
    const val POPUP_SHOW_ACTIONS = false

    /** "Notification digest" */
    const val NOTIFICATION_DIGEST = false

    /** "Reply from notification text" */
    const val NOTIFICATION_LINE_REPLY = false

    /** "Now Playing only while playing" */
    const val NOW_PLAYING_ONLY_LIVE = false

    /** "Swipe a folder for its apps" */
    const val FOLDER_SWIPE_MENU = false

    /** "Swipe actions for favorites" */
    const val FAVORITE_SWIPE_ACTIONS = false

    /** "Limit widgets to 4" */
    const val LIMIT_WIDGETS = false

    /** "Suggested apps" */
    const val SUGGESTED_APPS = false

    /** "Music suggestions" */
    const val MUSIC_SUGGEST_ENABLED = false

    /** "Usage breaker" */
    const val USAGE_BREAKER_ENABLED = false

    /** "Daily limit", in minutes, under "Usage breaker" */
    const val USAGE_BREAKER_LIMIT_MIN = 30

    /** "At a glance", in the clock widget's own settings */
    const val CLOCK_GLANCE_LINE = false

    /** "Focus hours" */
    const val FOCUS_HOURS = false

    // Upstream settings, at upstream's defaults.

    /** "Release to open" */
    const val RELEASE_TO_LAUNCH = false

    /** "Show Now Playing widget" */
    const val NOW_PLAYING_ENABLED = false

    /** "Swipe up" set to the app list, while no other swipe up has been chosen */
    const val SWIPE_UP_OPENS_LIST = false

    /** "Swipe up opens the search" */
    const val SWIPE_UP_OPENS_SEARCH = false

    /** "Search bar" */
    const val APPLIST_SEARCH_ENABLED = false
}
