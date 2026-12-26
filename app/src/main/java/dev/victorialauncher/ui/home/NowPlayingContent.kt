// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

/**
 * Whether the home screen's Now Playing block has anything to draw. Without notification access
 * that is the prompt to grant it, unless the block is kept to live sessions only.
 */
internal fun nowPlayingHasContent(enabled: Boolean, live: Boolean, listenerGranted: Boolean, onlyLive: Boolean): Boolean =
    enabled && (live || (!onlyLive && !listenerGranted))
