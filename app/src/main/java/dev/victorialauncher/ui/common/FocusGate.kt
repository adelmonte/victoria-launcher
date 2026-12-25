// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

/**
 * Where the menus and swipes that open an app themselves ask first, for an app focus hours hold
 * back. Set by the home destination, which owns the question; straight through without it.
 */
internal object FocusGate {
    private val straightThrough: (String, () -> Unit) -> Unit = { _, open -> open() }
    var ask = straightThrough

    fun reset() {
        ask = straightThrough
    }
}
