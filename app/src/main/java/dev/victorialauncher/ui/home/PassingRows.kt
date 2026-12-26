// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import dev.victorialauncher.ui.common.MOTION_MS
import kotlin.math.roundToInt

/**
 * [current], with the rows of [previous] that have just left it and are in [passing] still where
 * they were, so that they can be folded away rather than blink out.
 */
internal fun <T> keepLeaving(previous: List<T>, current: List<T>, key: (T) -> String, passing: Set<String>): List<T> {
    val present = current.mapTo(HashSet(), key)
    val merged = current.toMutableList()
    var after = 0
    for (row in previous) {
        val name = key(row)
        if (name in present) {
            after = merged.indexOfFirst { key(it) == name } + 1
        } else if (name in passing) {
            merged.add(after++, row)
        }
    }
    return merged
}

/** What is remembered of the list between one change and the next. */
private class RowMemory<T> {
    var rows: List<T> = emptyList()
    var passing: Set<String> = emptySet()
    var leaving: Set<String> = emptySet()
    /** How much of its height each row on its way in or out has, from none to all. */
    val heights = HashMap<String, Animatable<Float, AnimationVector1D>>()
}

/** The list as it is drawn: [rows] still holds the ones folding away, named in [leaving]. */
internal class PassingRows<T>(
    val rows: List<T>,
    val leaving: Set<String>,
    private val heights: Map<String, Animatable<Float, AnimationVector1D>>,
    private val onGone: (String) -> Unit,
) {
    /** The modifier that folds the row called [name] in or out, if it is doing either. */
    @Composable
    fun Modifier.presence(name: String): Modifier {
        val height = heights[name] ?: return this
        val going = name in leaving
        LaunchedEffect(height, going) {
            height.animateTo(if (going) 0f else 1f, tween(MOTION_MS))
            if (going) onGone(name)
        }
        // Clipped only while part of its height, so it cannot draw over the row below.
        return drawWithContent {
            if (height.value < 1f) clipRect { this@drawWithContent.drawContent() } else drawContent()
        }.layout { measurable, constraints ->
            val row = measurable.measure(constraints)
            layout(row.width, (row.height * height.value).roundToInt()) {
                row.placeWithLayer(0, 0) { alpha = height.value }
            }
        }
    }
}

/**
 * Follows [current] so that a row named in [passing], now or a moment ago, folds in as it
 * arrives and out as it leaves. Every other change, and all of them while not [animate], shows
 * at once.
 */
@Composable
internal fun <T> rememberPassingRows(
    current: List<T>,
    key: (T) -> String,
    passing: Set<String>,
    animate: Boolean,
): PassingRows<T> {
    val memory = remember { RowMemory<T>() }
    var gone by remember { mutableIntStateOf(0) }
    val rows = remember(current, passing, animate, gone) {
        if (!animate) {
            memory.heights.clear()
            current
        } else {
            val may = passing + memory.passing + memory.leaving
            val merged = keepLeaving(memory.rows, current, key, may)
            val before = memory.rows.mapTo(HashSet(), key)
            val present = current.mapTo(HashSet(), key)
            // Nothing folds in on the first look: there was no screen without it.
            if (memory.rows.isNotEmpty()) {
                present.filter { it !in before && it in may }.forEach { memory.heights[it] = Animatable(0f) }
            }
            merged
        }
    }
    val present = remember(current) { current.mapTo(HashSet(), key) }
    val leaving = remember(rows, present) { rows.mapNotNullTo(HashSet()) { row -> key(row).takeIf { it !in present } } }
    leaving.forEach { memory.heights.getOrPut(it) { Animatable(1f) } }
    memory.rows = rows
    memory.passing = passing
    memory.leaving = leaving
    return PassingRows(rows, leaving, memory.heights) { name ->
        memory.rows = memory.rows.filterNot { key(it) == name }
        memory.leaving = memory.leaving - name
        memory.heights.remove(name)
        gone++
    }
}
