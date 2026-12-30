// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutSnapshotTest {
    private val padding = intPreferencesKey("widget_pad_top")
    private val order = stringPreferencesKey("favorites")
    private val other = stringPreferencesKey("font")
    private val keys = listOf(padding, order)

    @Test
    fun `restoring puts the layout back and leaves the rest alone`() {
        val prefs = mutablePreferencesOf(order to "a\nb", other to "serif")
        val before = prefs.layoutSnapshot(keys)

        prefs[order] = "b\na"
        prefs[padding] = 40
        prefs[other] = "mono"
        prefs.restoreLayout(keys, before)

        assertEquals("a\nb", prefs[order])
        // Unset before, so unset again rather than left at the edited value.
        assertNull(prefs[padding])
        assertEquals("mono", prefs[other])
    }

    @Test
    fun `covers everything edit layout writes`() {
        assertEquals(
            setOf(
                "favorites_order", "home_layout", "widget_position", "widget_ids", "widget_id",
                "now_playing_pad_top", "now_playing_pad_bottom", "widget_pad_top", "widget_pad_bottom",
                "favorites_pad_top", "favorites_pad_bottom",
                "side_padding_dp", "widget_side_padding_dp", "widget_offset_x_dp", "lone_widget_sides",
                "lone_widget_heights", "widget_height_dp", "widget_height_auto", "now_playing_height_dp",
                "az_band_top_fraction", "az_band_height_fraction",
                "icon_size_dp", "label_size_sp", "item_spacing_dp", "alignment", "align_right",
                "widgets_stacked",
            ),
            Prefs.LAYOUT_KEYS.map { it.name }.toSet(),
        )
    }

    @Test
    fun `entries added to a list are carried into a snapshot once`() {
        // Pair, not to: a key's own to makes a Preferences.Pair.
        val snapshot: LayoutSnapshot = mapOf(Pair(order, "a\nb"))
        assertEquals(listOf("a", "b", "c"), snapshot.withLines(order, listOf("b", "c")).lines(order))
        assertEquals(listOf("c"), emptyMap<Preferences.Key<*>, Any>().withLines(order, listOf("c")).lines(order))
    }
}
