// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * A stored value that has to be parsed. Screens collect on the main thread, and the store
 * emits everything on every write of anything, so the parsing is done off that thread and
 * only when [stored] itself has changed.
 */
internal fun <S, R, T> Flow<S>.parsed(
    stored: (S) -> R,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    parse: (R) -> T,
): Flow<T> = map(stored).distinctUntilChanged().map(parse).distinctUntilChanged().flowOn(dispatcher)
