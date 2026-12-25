// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.UsageWatcher
import dev.victorialauncher.data.isDismissed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * A gentle nudge when a watched app has passed its daily limit (#usage breaker).
 *
 * Kept as an overlay on the launcher rather than an interception of the app's launch: the
 * nudge should not stand between someone and the app they chose to open, and a launcher that
 * blocks a press feels broken. Checked while the launcher is in front, quiet when usage access
 * has not been granted, and dismissable for the rest of the day.
 */
@Composable
fun UsageNudge(app: VictoriaApp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val enabled by app.prefs.usageBreakerEnabled.collectAsState(initial = FeatureDefaults.USAGE_BREAKER_ENABLED)
    val limit by app.prefs.usageBreakerLimit.collectAsState(initial = FeatureDefaults.USAGE_BREAKER_LIMIT_MIN)
    val tracked by app.prefs.usageBreakerApps.collectAsState(initial = emptySet())
    var over by remember { mutableStateOf<Map<String, Pair<String, Int>>>(emptyMap()) }
    // Stored, as the activity is recreated and the process dies well within a day. Null until read.
    val dismissed by app.prefs.usageNudgeDismissed.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(enabled, limit, tracked, lifecycleOwner) {
        if (!enabled || tracked.isEmpty()) {
            over = emptyMap()
            return@LaunchedEffect
        }
        // Stops while another app is in front or the screen is off, and checks again at once on return.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = LocalDate.now()
                over = withContext(Dispatchers.IO) {
                    runCatching {
                        UsageWatcher.overLimit(context, tracked, limit)
                            .mapValues { (pkg, mins) -> UsageWatcher.appLabel(context, pkg) to mins }
                    }.getOrDefault(emptyMap())
                }
                delay(15_000)
            }
        }
    }
    val shown = dismissed?.let { putAway -> over.filterKeys { !isDismissed(putAway, it, today) } }.orEmpty()
    // The last lines stay on the card while it goes.
    var onCard by remember { mutableStateOf(shown) }
    if (shown.isNotEmpty()) onCard = shown
    AnimatedVisibility(shown.isNotEmpty(), modifier, enter = motionExpand, exit = motionShrink) {
        Card(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                onCard.forEach { (pkg, pair) ->
                    val (label, minutes) = pair
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.usage_breaker_nudge, label, minutes, limit),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { scope.launch { app.prefs.dismissUsageNudge(pkg, today) } }) {
                            Text(stringResource(R.string.usage_breaker_dismiss))
                        }
                    }
                }
            }
        }
    }
}
