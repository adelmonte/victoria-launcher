// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.ui.settings.AlignmentRow
import dev.victorialauncher.ui.settings.SliderRow
import dev.victorialauncher.ui.settings.SwitchRowWithDetail
import kotlinx.coroutines.launch

/**
 * The settings that change how the home screen looks, where the screen can be seen changing.
 * The same rows and the same stored values as in Settings, which keeps its own.
 */
@Composable
fun LookSettings(
    iconSizeDp: Int,
    labelSizeSp: Int,
    itemSpacingDp: Int,
    alignment: HomeAlignment,
    widgetsStacked: Boolean,
) {
    val prefs = (LocalContext.current.applicationContext as VictoriaApp).prefs
    val scope = rememberCoroutineScope()
    SliderRow(
        label = stringResource(R.string.settings_icon_size),
        value = iconSizeDp.toFloat(), range = 12f..96f,
        valueLabel = "${iconSizeDp}dp",
        onValueChange = { scope.launch { prefs.setIconSizeDp(it.toInt()) } },
    )
    SliderRow(
        label = stringResource(R.string.settings_text_size),
        value = labelSizeSp.toFloat(), range = 10f..28f,
        valueLabel = "${labelSizeSp}sp",
        onValueChange = { scope.launch { prefs.setLabelSizeSp(it.toInt()) } },
    )
    SliderRow(
        label = stringResource(R.string.settings_favorite_spacing),
        value = itemSpacingDp.toFloat(), range = 0f..40f,
        valueLabel = "${itemSpacingDp}dp",
        onValueChange = { scope.launch { prefs.setItemSpacingDp(it.toInt()) } },
    )
    AlignmentRow(stringResource(R.string.settings_alignment_favorites), alignment) {
        scope.launch { prefs.setAlignment(it) }
    }
    SwitchRowWithDetail(
        label = stringResource(R.string.settings_widgets_stacked),
        detail = stringResource(R.string.settings_widgets_stacked_detail),
        checked = widgetsStacked,
        onCheckedChange = { scope.launch { prefs.setWidgetsStacked(it) } },
    )
}
