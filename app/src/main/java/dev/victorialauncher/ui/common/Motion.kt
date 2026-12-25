// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

/**
 * How long the launcher's panels and rows take to come and go. Compose scales it by the system
 * animator setting, so "Remove animations" still turns it off.
 */
internal const val MOTION_MS = 200

/** Something that takes room of its own opens up to it, and closes again as it goes. */
internal val motionExpand: EnterTransition = fadeIn(tween(MOTION_MS)) + expandVertically(tween(MOTION_MS))
internal val motionShrink: ExitTransition = fadeOut(tween(MOTION_MS)) + shrinkVertically(tween(MOTION_MS))
