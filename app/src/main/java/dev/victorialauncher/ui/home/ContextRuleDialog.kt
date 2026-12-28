// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.ContextMonitor
import dev.victorialauncher.data.ContextRule

/**
 * Picks when a favorite shows on the home screen (#233): while any of the ticked conditions
 * holds. Asks for a permission only when a condition that needs one is ticked.
 */
@Composable
internal fun ContextRuleDialog(
    label: String,
    current: List<ContextRule>,
    onConfirm: (List<ContextRule>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var vpn by remember { mutableStateOf(ContextRule.Vpn in current) }
    val savedDevices = remember { current.filterIsInstance<ContextRule.Bluetooth>() }
    var bluetoothOn by remember { mutableStateOf(savedDevices.isNotEmpty() || ContextRule.AnyBluetooth in current) }
    var anyDevice by remember { mutableStateOf(ContextRule.AnyBluetooth in current) }
    var chosen by remember { mutableStateOf(savedDevices.map { it.address.uppercase() }.toSet()) }
    var wifiOn by remember { mutableStateOf(current.any { it is ContextRule.Wifi }) }
    var ssids by remember {
        mutableStateOf(current.filterIsInstance<ContextRule.Wifi>().joinToString("\n") { it.ssid })
    }
    var switchOn by remember { mutableStateOf(current.any { it is ContextRule.Switch }) }
    var switchName by remember {
        mutableStateOf(current.filterIsInstance<ContextRule.Switch>().joinToString(", ") { it.name })
    }
    // Bumped when a prompt comes back, so the permission checks below are asked again.
    var permissionTick by remember { mutableIntStateOf(0) }
    val hasBluetooth = remember(permissionTick) { ContextMonitor.hasBluetoothPermission(context) }
    val hasLocation = remember(permissionTick) { ContextMonitor.hasWifiNamePermission(context) }
    // A saved device that is no longer paired still shows, so it can be unticked.
    val devices = remember(permissionTick) {
        val paired = ContextMonitor.pairedDevices(context)
        paired + savedDevices.filter { saved -> paired.none { it.address.equals(saved.address, ignoreCase = true) } }
    }

    fun fillCurrentNetwork() {
        if (ssids.isBlank()) ssids = ContextMonitor.currentSsid(context).orEmpty()
    }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionTick++
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionTick++
        fillCurrentNetwork()
    }
    fun requestBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) askBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
    fun requestLocation() {
        askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    val bluetoothRules = when {
        !bluetoothOn || !hasBluetooth -> emptyList()
        anyDevice -> listOf(ContextRule.AnyBluetooth)
        else -> devices.filter { it.address.uppercase() in chosen }
    }
    val wifiRules = if (wifiOn && hasLocation) {
        ssids.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct().map(ContextRule::Wifi)
    } else {
        emptyList()
    }
    // Several names, comma separated, each its own rule, so any one of them shows the app.
    val switchRules = if (!switchOn) emptyList() else {
        switchName.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().map(ContextRule::Switch)
    }
    val result = listOfNotNull(ContextRule.Vpn.takeIf { vpn }) + bluetoothRules + wifiRules + switchRules
    // A ticked condition with nothing chosen under it would quietly save as "always".
    val ready = (!bluetoothOn || bluetoothRules.isNotEmpty()) && (!wifiOn || wifiRules.isNotEmpty()) &&
        (!switchOn || switchRules.isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_show_only_when)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.context_rule_hint), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                RuleCheckRow(stringResource(R.string.context_rule_vpn), vpn) { vpn = it }
                RuleCheckRow(stringResource(R.string.context_rule_bluetooth), bluetoothOn) { on ->
                    bluetoothOn = on
                    if (on && !hasBluetooth) requestBluetooth()
                }
                if (bluetoothOn) {
                    Column(Modifier.padding(start = 24.dp).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                        if (!hasBluetooth) {
                            TextButton(onClick = ::requestBluetooth) { Text(stringResource(R.string.context_rule_allow_bluetooth)) }
                        } else {
                            RuleCheckRow(stringResource(R.string.context_rule_any_device), anyDevice) { anyDevice = it }
                            if (!anyDevice) {
                                if (devices.isEmpty()) {
                                    Text(
                                        stringResource(R.string.context_rule_no_devices),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                }
                                devices.forEach { d ->
                                    val key = d.address.uppercase()
                                    RuleCheckRow(d.name, key in chosen) { on -> chosen = if (on) chosen + key else chosen - key }
                                }
                            }
                        }
                    }
                }
                RuleCheckRow(stringResource(R.string.context_rule_wifi), wifiOn) { on ->
                    wifiOn = on
                    if (on) { if (!hasLocation) requestLocation() else fillCurrentNetwork() }
                }
                if (wifiOn) {
                    Column(Modifier.padding(start = 24.dp)) {
                        Text(stringResource(R.string.context_rule_wifi_why), style = MaterialTheme.typography.bodySmall)
                        if (!hasLocation) {
                            TextButton(onClick = ::requestLocation) { Text(stringResource(R.string.context_rule_allow_location)) }
                        } else {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ssids,
                                onValueChange = { ssids = it },
                                minLines = 2,
                                label = { Text(stringResource(R.string.context_rule_wifi_name)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                RuleCheckRow(stringResource(R.string.context_rule_switch), switchOn) { switchOn = it }
                if (switchOn) {
                    Column(Modifier.padding(start = 24.dp)) {
                        Text(stringResource(R.string.context_rule_switch_why), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = switchName,
                            onValueChange = { switchName = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.context_rule_switch_name)) },
                            supportingText = { Text(stringResource(R.string.context_rule_switch_names_hint)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(result) }, enabled = ready) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RuleCheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Checkbox)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text)
    }
}
