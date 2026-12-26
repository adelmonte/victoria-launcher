// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import dev.victorialauncher.ui.theme.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Pins every default to how upstream behaves, so a build can't ship a feature on by accident. */
class FeatureDefaultsTest {
    @Test
    fun `added features start off`() {
        assertFalse(FeatureDefaults.TAGS_ENABLED)
        assertFalse(FeatureDefaults.TAG_ROWS_ENABLED)
        assertFalse(FeatureDefaults.TAG_SUGGESTIONS_ENABLED)
        assertFalse(FeatureDefaults.SEARCH_BOX_ONLY)
        assertFalse(FeatureDefaults.VOICE_SONG_BUTTONS)
        assertFalse(FeatureDefaults.RECENTS_IN_SEARCH)
        assertFalse(FeatureDefaults.DOTS_MODE)
        assertFalse(FeatureDefaults.POPUP_SHOW_NOTIFICATIONS)
        assertFalse(FeatureDefaults.POPUP_SHOW_ACTIONS)
        assertFalse(FeatureDefaults.NOTIFICATION_DIGEST)
        assertFalse(FeatureDefaults.NOTIFICATION_LINE_REPLY)
        assertFalse(FeatureDefaults.NOW_PLAYING_ONLY_LIVE)
        assertFalse(FeatureDefaults.FOLDER_SWIPE_MENU)
        assertFalse(FeatureDefaults.FAVORITE_SWIPE_ACTIONS)
        assertFalse(FeatureDefaults.LIMIT_WIDGETS)
        assertFalse(FeatureDefaults.MUSIC_SUGGEST_ENABLED)
        assertFalse(FeatureDefaults.SUGGESTED_APPS)
        assertFalse(FeatureDefaults.USAGE_BREAKER_ENABLED)
        assertFalse(FeatureDefaults.CLOCK_GLANCE_LINE)
        assertFalse(FeatureDefaults.FOCUS_HOURS)
    }

    @Test
    fun `added choices keep their starting value`() {
        assertEquals(RecentAppsSource.ANYWHERE, FeatureDefaults.RECENTS_IN_SEARCH_SOURCE)
        assertEquals(ThemePreset.SYSTEM, FeatureDefaults.THEME_PRESET)
        assertEquals(30, FeatureDefaults.USAGE_BREAKER_LIMIT_MIN)
    }

    @Test
    fun `upstream settings keep upstream's defaults`() {
        assertFalse(FeatureDefaults.RELEASE_TO_LAUNCH)
        assertFalse(FeatureDefaults.NOW_PLAYING_ENABLED)
        assertFalse(FeatureDefaults.SWIPE_UP_OPENS_LIST)
        assertFalse(FeatureDefaults.SWIPE_UP_OPENS_SEARCH)
        assertFalse(FeatureDefaults.APPLIST_SEARCH_ENABLED)
    }
}
