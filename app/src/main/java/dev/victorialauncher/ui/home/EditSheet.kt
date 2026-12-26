// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.widget.WidgetSlotActions
import dev.victorialauncher.widget.addWidgetLabel
import dev.victorialauncher.widget.isVictoriaClock

/** How much of the screen a panel may take, leaving the rest to show what it is changing. */
private const val PANEL_HEIGHT_FRACTION = 0.4f

private val SIDE_PADDING_RANGE = 0..96
private val OFFSET_RANGE = -200..200
internal val WIDGET_HEIGHT_RANGE = 80..900
private val NOW_PLAYING_HEIGHT_RANGE = 48..220

/** The panel above the edit bar. Not a modal sheet, which would dim and block the live preview. */
@Composable
fun EditPanel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * PANEL_HEIGHT_FRACTION).dp
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.edit_close))
                }
            }
            CompositionLocalProvider(LocalSettingSection provides title) {
                Column(
                    modifier = Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    content = content,
                )
            }
        }
    }
}

/** A stepper as the panels use it. */
@Composable
private fun Setting(
    label: Int,
    value: Int,
    range: IntRange,
    enabled: Boolean = true,
    onChange: (Int) -> Unit,
) {
    StepperRow(
        label = stringResource(label),
        value = value,
        range = range,
        step = PADDING_STEP_DP,
        onChange = onChange,
        contentColor = MaterialTheme.colorScheme.onSurface,
        enabled = enabled,
    )
}

/** The page-wide inset of the favorites and Now Playing. */
@Composable
fun SideMarginSetting(value: Int, onChange: (Int) -> Unit) {
    Setting(R.string.edit_side_margin_page, value, SIDE_PADDING_RANGE, onChange = onChange)
}

/** Space above and below a block. */
@Composable
fun SpacingSettings(above: Int, below: Int, onAbove: (Int) -> Unit, onBelow: (Int) -> Unit) {
    Setting(R.string.edit_space_above, above, PADDING_RANGE, onChange = onAbove)
    Setting(R.string.edit_space_below, below, PADDING_RANGE, onChange = onBelow)
}

@Composable
fun NowPlayingHeightSetting(value: Int, onChange: (Int) -> Unit) {
    Setting(R.string.edit_height, value, NOW_PLAYING_HEIGHT_RANGE, onChange = onChange)
}

/** Height, Auto height, side margin and sideways shift of a widget block holding [ids]. */
@Composable
fun WidgetSizeSettings(
    ids: List<Int>,
    heightDp: Int,
    onHeight: (Int) -> Unit,
    autoHeight: Boolean,
    onSetAutoHeight: (Boolean) -> Unit,
    sidePaddingDp: Int,
    onSidePadding: (Int) -> Unit,
    offsetXDp: Int,
    onOffsetX: (Int) -> Unit,
) {
    val context = LocalContext.current
    val clocks = ids.count { isVictoriaClock(context, it) }
    // With every widget here sizing itself, the height would change nothing.
    val applies = heightFollowers(ids.size, clocks, autoHeight, stacked = false) > 0
    Setting(R.string.edit_height, heightDp, WIDGET_HEIGHT_RANGE, applies, onHeight)
    // Only where it can do something: no other widget says how tall its content is.
    if (clocks > 0) {
        CheckRow(
            label = stringResource(R.string.handle_widget_height_auto),
            checked = autoHeight,
            onCheckedChange = onSetAutoHeight,
        )
    }
    Setting(R.string.edit_side_margin, sidePaddingDp, SIDE_PADDING_RANGE, onChange = onSidePadding)
    Setting(R.string.edit_shift, offsetXDp, OFFSET_RANGE, onChange = onOffsetX)
}

/** The widget's name as its app gives it. */
fun widgetLabel(context: Context, widgetId: Int): String = runCatching {
    AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.loadLabel(context.packageManager)
}.getOrNull() ?: context.getString(R.string.widget_unavailable)

/** What the long-press menu offers for one widget, for the panel. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetPanelActions(
    widgetId: Int,
    /** The widgets sharing its slot, itself included, for moving it past them. */
    slotIds: List<Int>,
    stacked: Boolean,
    actions: WidgetSlotActions,
    placeLabel: Int?,
    onPlace: () -> Unit,
) {
    val context = LocalContext.current
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    Text(
        widgetLabel(context, widgetId),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
    FlowRow(modifier = Modifier.padding(horizontal = 12.dp)) {
        val index = slotIds.indexOf(widgetId)
        PanelButton(R.string.widget_change_settings) { actions.onWidgetSettings(widgetId) }
        if (placeLabel != null) PanelButton(placeLabel, onClick = onPlace)
        if (index > 0) {
            PanelButton(if (stacked) R.string.widget_move_up else R.string.widget_move_left) {
                actions.onSwapWidgets(widgetId, slotIds[index - 1])
            }
        }
        if (index >= 0 && index < slotIds.lastIndex) {
            PanelButton(if (stacked) R.string.widget_move_down else R.string.widget_move_right) {
                actions.onSwapWidgets(widgetId, slotIds[index + 1])
            }
        }
        PanelButton(R.string.widget_remove_this) { actions.onRemoveWidget(widgetId) }
    }
}

@Composable
fun AddWidgetButton(canAdd: Boolean, onAdd: () -> Unit) {
    Spacer(Modifier.height(4.dp))
    TextButton(onClick = onAdd, enabled = canAdd, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(addWidgetLabel(canAdd, R.string.widget_add_another))
    }
}

@Composable
private fun PanelButton(label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}
