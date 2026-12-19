// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.R
import dev.victorialauncher.data.EdgeSide
import kotlin.math.roundToInt

/**
 * How far the wallpaper is knocked back behind the overlay.
 *
 * Light, because there is nothing left to hide: the home screen is taken away while this is
 * open, so the scrim only has to keep the hint and the buttons legible on a busy wallpaper.
 */
private const val SCRIM_ALPHA = 0.3f

/** Small enough to be useless below this, so the two handles can never cross. */
private val MIN_BAND_HEIGHT = 120.dp

/** The band and its handles share a width, so the three read as one control. */
private val BAND_WIDTH = 96.dp

/** Generous to the finger; the bar it holds is not. */
private val HANDLE_TOUCH_HEIGHT = 44.dp
private val HANDLE_BAR_WIDTH = 56.dp
private val HANDLE_BAR_HEIGHT = 20.dp

/**
 * Sets how much of the screen the A-Z strip spans.
 *
 * The strip normally matches the favorites list, which reads well until somebody keeps three
 * favorites and the alphabet is squeezed into a couple of centimetres. Dragging either handle
 * here pins the range by hand; Reset hands it back to following the favorites.
 */
@Composable
fun BandEditOverlay(
    band: ScrubBand,
    side: EdgeSide,
    viewportHeightPx: Int,
    /** The alphabet as the list would draw it, so the band shows what it is sizing. */
    letters: List<Char>,
    onBandChange: (ScrubBand) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /** How far from the top and bottom the system's gestures reach; the edges stay out of them (#240). */
    safeTopPx: Float = 0f,
    safeBottomPx: Float = 0f,
) {
    val density = LocalDensity.current
    val minHeightPx = with(density) { MIN_BAND_HEIGHT.toPx() }
    // Half a line, so a letter's middle lands on the position the strip would give it.
    val lineHalfPx = with(density) { 8.dp.toPx() }
    val alignment = if (side == EdgeSide.LEFT) Alignment.TopStart else Alignment.TopEnd

    val viewportPx = viewportHeightPx.toFloat()
    val lowestTop = safeTopPx.coerceIn(0f, viewportPx)
    val highestBottom = (viewportPx - safeBottomPx).coerceAtLeast(lowestTop)

    // Every bound is coerced against a range that cannot invert. Written the obvious way,
    // a band taller than the viewport gives coerceIn a minimum above its maximum, which
    // throws rather than clamping — and the strip ends up somewhere unreachable.
    fun moveTop(delta: Float) {
        val top = (band.topPx + delta).coerceIn(lowestTop, (band.bottomPx - minHeightPx).coerceAtLeast(lowestTop))
        onBandChange(ScrubBand(topPx = top, heightPx = band.bottomPx - top))
    }

    fun moveBottom(delta: Float) {
        val lowest = band.topPx + minHeightPx
        val bottom = (band.bottomPx + delta).coerceIn(lowest, highestBottom.coerceAtLeast(lowest))
        onBandChange(ScrubBand(topPx = band.topPx, heightPx = bottom - band.topPx))
    }

    /** Slides the whole range without resizing it; the handles only ever moved one edge. */
    fun moveWhole(delta: Float) {
        val highest = (highestBottom - band.heightPx).coerceAtLeast(lowestTop)
        val top = (band.topPx + delta).coerceIn(lowestTop, highest)
        onBandChange(ScrubBand(topPx = top, heightPx = band.heightPx))
    }

    Box(modifier = modifier.fillMaxSize()) {
        // A sibling drawn first, not a wrapper: as a wrapper it intercepted on the way down
        // and ate its own buttons. Behind everything else it only ever catches what the
        // handles and buttons did not, which is the whole job — without it the scrim is just
        // paint and taps launch whatever app is underneath.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                },
        )

        Box(
            modifier = Modifier
                .align(alignment)
                .offset { IntOffset(0, band.topPx.roundToInt()) }
                .width(BAND_WIDTH)
                .height(with(density) { band.heightPx.toDp() })
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    RoundedCornerShape(12.dp),
                )
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { moveWhole(it) },
                ),
        ) {
            // The letters themselves, spread the way the strip will spread them. A plain block
            // says how tall the band is and nothing about what that height buys; laid out like
            // this, a range too short to read is obvious while it is being set rather than
            // afterwards.
            letters.forEachIndexed { index, letter ->
                val centerY = ScrubberGeometry.letterCenterY(
                    index,
                    0f,
                    band.heightPx,
                    letters.size,
                )
                val swatch = scrubSwatch(letter)
                if (swatch != null) {
                    // Color sorting: a bar of the same colors, one cell per slice.
                    val cell = band.heightPx / letters.size
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, (centerY - cell / 2f).roundToInt()) }
                            .size(width = 8.dp, height = with(LocalDensity.current) { cell.toDp() })
                            .background(swatch),
                    )
                } else {
                    Text(
                        text = letter.toString(),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, (centerY - lineHalfPx).roundToInt()) },
                    )
                }
            }
        }

        // Outside the band, not across it. Centred on the boundary they covered a thumb's
        // width either side of it — which is exactly where the first and last letters are, so
        // each handle sat on the letter whose position it was setting.
        BandHandle(alignment, band.topPx, above = true, R.string.applist_band_top) { moveTop(it) }
        BandHandle(alignment, band.bottomPx, above = false, R.string.applist_band_bottom) { moveBottom(it) }

        // Pinned to the bottom rather than the middle, where a handle can sit on top of them.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.applist_band_hint),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.action_reset)) }
                TextButton(onClick = onDone) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}

@Composable
private fun BoxScope.BandHandle(
    alignment: Alignment,
    y: Float,
    /** Whether this caps the band's top, and so sits above the line rather than below it. */
    above: Boolean,
    descriptionRes: Int,
    onDrag: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val touchHeight = with(density) { HANDLE_TOUCH_HEIGHT.toPx() }
    Box(
        modifier = Modifier
            .align(alignment)
            // The whole touch target is clear of the band: above the top line, below the bottom
            // one. The painted bar inside is smaller — a handle has to be easy to catch without
            // being the biggest thing on the screen.
            .offset { IntOffset(0, (if (above) y - touchHeight else y).roundToInt()) }
            .size(BAND_WIDTH, HANDLE_TOUCH_HEIGHT)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { onDrag(it) },
            ),
        contentAlignment = if (above) Alignment.BottomCenter else Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .size(HANDLE_BAR_WIDTH, HANDLE_BAR_HEIGHT)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    RoundedCornerShape(HANDLE_BAR_HEIGHT / 2),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.DragHandle,
                contentDescription = stringResource(descriptionRes),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
