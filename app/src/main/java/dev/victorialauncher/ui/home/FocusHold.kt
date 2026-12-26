// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.ContextMonitor
import dev.victorialauncher.data.ContextState
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.focusHeldPackages
import dev.victorialauncher.data.nextFocusBoundary
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.delay

/** The longest wait between looks at the clock, so a changed time or zone is soon noticed. */
private const val FOCUS_RECHECK_MS = 60_000L

/** The packages focus hours hold back right now, looked at again while the launcher is in front. */
@Composable
internal fun rememberFocusHeld(app: VictoriaApp): State<Set<String>> {
    val context = LocalContext.current
    val enabled by app.prefs.focusHours.collectAsState(initial = FeatureDefaults.FOCUS_HOURS)
    val distracting by app.prefs.usageBreakerApps.collectAsState(initial = emptySet())
    val windows by app.prefs.focusWindows.collectAsState(initial = emptyList())
    val networks by app.prefs.focusWifi.collectAsState(initial = emptyList())
    val rules = if (enabled) networks else emptyList()
    var inWindow by remember { mutableStateOf(false) }
    var resumes by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(enabled, windows, lifecycleOwner) {
        if (!enabled) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            resumes++
            while (true) {
                val now = LocalDateTime.now()
                inWindow = windows.any { it.holds(now) }
                val zone = ZoneId.systemDefault()
                val untilNext = nextFocusBoundary(windows, now)
                    ?.let { Duration.between(now.atZone(zone), it.atZone(zone)).toMillis() }
                delay((untilNext ?: FOCUS_RECHECK_MS).coerceIn(1_000L, FOCUS_RECHECK_MS))
            }
        }
    }
    // Registered afresh on each return: the name is withheld from an app in the background, and
    // the permission to read it can have changed in system settings.
    val connection by remember(rules, resumes) { ContextMonitor.watch(context, rules) }
        .collectAsState(initial = ContextState())
    val active = inWindow || rules.any { it.holds(connection) }
    return rememberUpdatedState(focusHeldPackages(enabled, active, distracting))
}

/** Asked before opening an app that focus hours hold back. */
@Composable
internal fun FocusAskDialog(onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.focus_ask)) },
        confirmButton = { TextButton(onClick = onOpen) { Text(stringResource(R.string.focus_open)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
