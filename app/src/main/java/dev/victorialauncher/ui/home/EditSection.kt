// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import dev.victorialauncher.ui.common.MOTION_MS

/** A part of the home screen edit layout has settings for, and the Look panel, which is all of it. */
sealed interface EditSection {
    data object Widgets : EditSection
    data class LoneWidget(val id: Int) : EditSection
    data object Favorites : EditSection
    data object NowPlaying : EditSection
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
    val primary = MaterialTheme.colorScheme.primary
    val resting = if (hinted) contentColor.copy(alpha = 0.25f) else primary.copy(alpha = 0f)
    // Read while drawing, so fading in and out recomposes none of the rows.
    val chosen = animateFloatAsState(if (selected) 1f else 0f, tween(MOTION_MS), label = "editSection")
    val outline = Modifier.drawWithContent {
        val amount = chosen.value
        val corner = CornerRadius(16.dp.toPx())
        if (amount > 0f) drawRoundRect(primary.copy(alpha = 0.18f * amount), cornerRadius = corner)
        drawContent()
        val width = lerp(1.dp, 2.dp, amount).toPx()
        drawRoundRect(
            color = lerp(resting, primary, amount),
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius(corner.x - width / 2),
            style = Stroke(width),
        )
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
