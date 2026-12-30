// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Something edit layout has a panel of settings for. */
sealed interface EditSection {
    data object Widgets : EditSection
    data class LoneWidget(val id: Int) : EditSection
    data object Favorites : EditSection
    data object NowPlaying : EditSection
    /** Not a block of the screen: opened from the edit bar. */
    data object Look : EditSection
}

/**
 * Makes a block of the home screen selectable in edit layout, and draws that it is.
 *
 * Watched from the Initial pass rather than clicked: what is underneath is a widget's own view
 * or a row with taps of its own, and a tap is taken from them here while drags still reach
 * them, so widgets can be swiped between and the column scrolled.
 */
@Composable
fun Modifier.editSection(
    selected: Boolean,
    /** Whether an unselected block shows a faint edge, saying it can be tapped. */
    hinted: Boolean,
    contentColor: Color,
    label: String,
    onSelect: () -> Unit,
): Modifier {
    val select by rememberUpdatedState(onSelect)
    val shape = RoundedCornerShape(16.dp)
    val outline = when {
        selected -> Modifier
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), shape)
            .border(2.dp, MaterialTheme.colorScheme.primary, shape)
        hinted -> Modifier.border(1.dp, contentColor.copy(alpha = 0.25f), shape)
        else -> Modifier
    }
    return then(outline)
        .semantics {
            this.selected = selected
            onClick(label) { select(); true }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id } ?: break
                    // A press held is a long press, which belongs to whatever is underneath.
                    if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    if (!change.pressed) {
                        change.consume()
                        select()
                        break
                    }
                    // Someone else took the gesture, a scroll above all.
                    if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) break
                }
            }
        }
}
