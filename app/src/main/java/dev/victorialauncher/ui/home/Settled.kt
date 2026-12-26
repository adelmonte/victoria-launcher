// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Hands on the first value at once, and after that only one that nothing has replaced for
 * [settleMillis]; with 0, every value. For measurements that change on every frame of a
 * movement and only matter once it is over.
 */
internal suspend fun <T> Flow<T>.collectSettled(settleMillis: Long, action: (T) -> Unit) {
    var first = true
    collectLatest {
        if (!first) delay(settleMillis)
        first = false
        action(it)
    }
}
