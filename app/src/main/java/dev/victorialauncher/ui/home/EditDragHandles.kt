// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.victorialauncher.R
import dev.victorialauncher.service.HapticUtil
import dev.victorialauncher.ui.common.MOTION_MS
import kotlin.math.abs

/** A value edit layout lets be dragged, and where it goes. */
data class DragTarget(
    /** Names the handle around [section], as in "Space above %1$s". */
    val label: Int,
    val section: String,
    val value: Int,
    val range: IntRange,
    /** See [draggedValue]. */
    val followers: Int = 1,
    /** Shows a value on screen without storing it. */
    val onDrag: (Int) -> Unit,
    /** Stores the value let go of, in one write so that it is one step to undo. */
    val onCommit: (Int) -> Unit,
    /** Drops a shown value that is not going to be stored. */
    val onRevert: () -> Unit,
)

private val HANDLE_WIDTH = 72.dp

/**
 * The space between two parts of the home screen, with a handle on it when [target] is given.
 * The handle takes no room: the gap stays the size it is on the home screen.
 */
@Composable
fun EditGap(
    heightDp: Int,
    target: DragTarget?,
    hapticsEnabled: Boolean,
    /** At an end of the column, where anything reaching past it would be cut off. */
    atTop: Boolean = false,
    atBottom: Boolean = false,
    /** Whether a stepper, Undo or Cancel moves the gap over rather than jumping it. */
    animate: Boolean = false,
) {
    // Never while the handle is dragged: the gap has to stay under the finger.
    var dragged by remember { mutableStateOf(false) }
    val height by animateDpAsState(
        targetValue = heightDp.dp,
        animationSpec = if (animate && !dragged) tween(MOTION_MS) else snap(),
        label = "editGap",
    )
    if (target == null) {
        Spacer(Modifier.height(height))
        return
    }
    val overhang = ((EDIT_CONTROL_SIZE - height) / 2).coerceAtLeast(0.dp)
    val inward = when {
        atTop -> overhang
        atBottom -> -overhang
        else -> 0.dp
    }
    // Above the rows either side, which the touch target overlaps.
    Box(Modifier.fillMaxWidth().height(height).zIndex(2f), contentAlignment = Alignment.Center) {
        EditDragHandle(
            target = target.copy(
                onDrag = { dragged = true; target.onDrag(it) },
                onCommit = { dragged = false; target.onCommit(it) },
                onRevert = { dragged = false; target.onRevert() },
            ),
            hapticsEnabled = hapticsEnabled,
            // Beside the finger rather than over it, where the top of the screen cannot cut it off.
            bubbleOffset = DpOffset(HANDLE_WIDTH, 0.dp),
            modifier = Modifier.offset(y = inward),
        )
    }
}

/**
 * A slim bar dragged up and down, centered in a touch target clear of the reorder handles and
 * of the screen edges the back gesture uses.
 */
@Composable
fun EditDragHandle(
    target: DragTarget,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier,
    /** Where the value shown while dragging sits, from the handle's center. */
    bubbleOffset: DpOffset = DpOffset.Zero,
) {
    val latest by rememberUpdatedState(target)
    val haptics by rememberUpdatedState(hapticsEnabled)
    val view = LocalView.current
    var dragging by remember { mutableStateOf(false) }
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(MOTION_MS)) }

    val name = stringResource(target.label, target.section)
    val increase = stringResource(R.string.edit_increase, name)
    val decrease = stringResource(R.string.edit_decrease, name)
    fun step(by: Int): Boolean {
        val next = draggedValue(latest.value, by.toFloat(), latest.range)
        if (next == latest.value) return false
        latest.onCommit(next)
        return true
    }

    Box(
        modifier = modifier
            .requiredSize(HANDLE_WIDTH, EDIT_CONTROL_SIZE)
            .semantics {
                contentDescription = name
                stateDescription = "${target.value}dp"
                customActions = listOf(
                    CustomAccessibilityAction(increase) { step(DRAG_TICK_DP) },
                    CustomAccessibilityAction(decrease) { step(-DRAG_TICK_DP) },
                )
            }
            .onGloballyPositioned { coordinates[0] = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Taken at once, so the column does not scroll from under a handle.
                    val down = awaitFirstDown().also { it.consume() }
                    // Measured on the screen: the handle moves as the value it sets changes.
                    fun screenY(y: Float) =
                        coordinates[0]?.localToWindow(down.position.copy(y = y))?.y ?: y
                    var fromY = screenY(down.position.y)
                    val start = latest.value
                    var value = start
                    var released = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Already consumed means the gesture was taken away, not let go.
                                released = !change.isConsumed
                                change.consume()
                                break
                            }
                            change.consume()
                            val y = screenY(change.position.y)
                            if (!dragging) {
                                if (abs(y - fromY) < viewConfiguration.touchSlop) continue
                                dragging = true
                                fromY = y
                            }
                            val next = draggedValue(start, (y - fromY).toDp().value, latest.range, latest.followers)
                            if (next == value) continue
                            if (dragTicks(value, next, latest.range)) HapticUtil.tick(view, haptics)
                            value = next
                            latest.onDrag(next)
                        }
                    } finally {
                        if (dragging) {
                            dragging = false
                            if (released && value != start) latest.onCommit(value) else latest.onRevert()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .graphicsLayer { alpha = appear.value }
                .size(width = 36.dp, height = 6.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                // An edge of its own, for a wallpaper the color of the bar.
                .border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(3.dp)),
        )
        AnimatedVisibility(
            visible = dragging,
            enter = fadeIn(tween(MOTION_MS)),
            exit = fadeOut(tween(MOTION_MS)),
            modifier = Modifier.offset(bubbleOffset.x, bubbleOffset.y).wrapContentSize(unbounded = true),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "${target.value}dp",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
