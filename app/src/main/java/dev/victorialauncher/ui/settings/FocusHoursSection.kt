// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.settings

import android.Manifest
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.ContextMonitor
import dev.victorialauncher.data.ContextRule
import dev.victorialauncher.data.FeatureDefaults
import dev.victorialauncher.data.FocusWindow
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** Focus hours: the switch, the shared distracting apps, and the times and networks it is on. */
@Composable
internal fun FocusHoursSection() {
    val context = LocalContext.current
    val prefs = (context.applicationContext as VictoriaApp).prefs
    val enabled by prefs.focusHours.collectAsState(initial = FeatureDefaults.FOCUS_HOURS)
    val windows by prefs.focusWindows.collectAsState(initial = emptyList())
    val networks by prefs.focusWifi.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    // The window being edited, by place in the list; one past the end is a new one.
    var editing by remember { mutableStateOf<Int?>(null) }
    var editingWifi by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val clock = remember(locale) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", locale)
    }
    fun time(minute: Int) = LocalTime.of(minute / 60, minute % 60).format(clock)

    Column {
        SwitchRowWithDetail(
            stringResource(R.string.settings_focus_hours),
            stringResource(R.string.settings_focus_hours_detail),
            enabled,
            { on -> scope.launch { prefs.setFocusHours(on) } },
        )
        if (enabled) {
            DistractingAppsRow()
            windows.forEachIndexed { index, window ->
                FocusRow(
                    time(window.startMinute) + " – " + time(window.endMinute) + "\n" +
                        window.days.sorted().joinToString(" ") { dayName(it, locale) },
                    stringResource(R.string.settings_focus_edit),
                ) { editing = index }
            }
            FocusRow(stringResource(R.string.settings_focus_add_time), "+") { editing = windows.size }
            FocusRow(
                stringResource(R.string.context_rule_wifi) +
                    networks.joinToString { it.ssid }.let { if (it.isEmpty()) "" else "\n$it" },
                stringResource(R.string.settings_focus_edit),
            ) { editingWifi = true }
        }
    }

    editing?.let { index ->
        val current = windows.getOrNull(index)
        fun save(changed: List<FocusWindow>) {
            editing = null
            scope.launch { prefs.setFocusWindows(changed) }
        }
        FocusWindowDialog(
            current = current,
            locale = locale,
            onConfirm = { window ->
                save(if (current == null) windows + window else windows.toMutableList().apply { set(index, window) })
            },
            onRemove = if (current == null) null else ({ save(windows.filterIndexed { i, _ -> i != index }) }),
            onDismiss = { editing = null },
        )
    }
    if (editingWifi) {
        FocusWifiDialog(
            current = networks,
            onConfirm = { rules ->
                editingWifi = false
                scope.launch { prefs.setFocusWifi(rules) }
            },
            onDismiss = { editingWifi = false },
        )
    }
}

private fun dayName(day: DayOfWeek, locale: Locale) = day.getDisplayName(TextStyle.SHORT, locale)

@Composable
private fun FocusRow(label: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(action, color = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FocusWindowDialog(
    current: FocusWindow?,
    locale: Locale,
    onConfirm: (FocusWindow) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val startMinute = current?.startMinute ?: (9 * 60)
    val endMinute = current?.endMinute ?: (17 * 60)
    val start = rememberTimePickerState(startMinute / 60, startMinute % 60, is24Hour)
    val end = rememberTimePickerState(endMinute / 60, endMinute % 60, is24Hour)
    var days by remember { mutableStateOf(current?.days ?: DayOfWeek.entries.take(5).toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_focus_from), Modifier.padding(bottom = 8.dp))
                TimeInput(start)
                Text(stringResource(R.string.settings_focus_to), Modifier.padding(bottom = 8.dp))
                TimeInput(end)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilledChip(dayName(day, locale), day in days) {
                            days = if (day in days) days - day else days + day
                        }
                    }
                }
                if (onRemove != null) {
                    TextButton(onClick = onRemove) { Text(stringResource(R.string.settings_focus_remove_time)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(FocusWindow(days, start.hour * 60 + start.minute, end.hour * 60 + end.minute))
                },
                enabled = days.isNotEmpty(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** The Wi-Fi half of "Show only when", on its own: names, and the location access reading them needs. */
@Composable
private fun FocusWifiDialog(
    current: List<ContextRule.Wifi>,
    onConfirm: (List<ContextRule.Wifi>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var names by remember { mutableStateOf(current.joinToString("\n") { it.ssid }) }
    // Bumped when the prompt comes back, so the permission is asked about again.
    var permissionTick by remember { mutableIntStateOf(0) }
    val hasLocation = remember(permissionTick) { ContextMonitor.hasWifiNamePermission(context) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionTick++
        if (names.isBlank()) names = ContextMonitor.currentSsid(context).orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.context_rule_wifi)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.context_rule_wifi_why), style = MaterialTheme.typography.bodySmall)
                if (!hasLocation) {
                    TextButton(onClick = {
                        askLocation.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                        )
                    }) { Text(stringResource(R.string.context_rule_allow_location)) }
                }
                OutlinedTextField(
                    value = names,
                    onValueChange = { names = it },
                    minLines = 2,
                    label = { Text(stringResource(R.string.context_rule_wifi_name)) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(names.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct().map(ContextRule::Wifi))
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
