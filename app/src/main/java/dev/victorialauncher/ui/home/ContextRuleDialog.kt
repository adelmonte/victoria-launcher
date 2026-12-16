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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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

private enum class RuleKind { ALWAYS, VPN, BLUETOOTH, WIFI }

/** Picks when a favorite shows on the home screen (#233); asks for a permission only when its rule needs one. */
@Composable
internal fun ContextRuleDialog(
    label: String,
    current: ContextRule?,
    onConfirm: (ContextRule?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var kind by remember {
        mutableStateOf(
            when (current) {
                null -> RuleKind.ALWAYS
                ContextRule.Vpn -> RuleKind.VPN
                is ContextRule.Bluetooth -> RuleKind.BLUETOOTH
                is ContextRule.Wifi -> RuleKind.WIFI
            }
        )
    }
    var device by remember { mutableStateOf(current as? ContextRule.Bluetooth) }
    var ssid by remember { mutableStateOf((current as? ContextRule.Wifi)?.ssid.orEmpty()) }
    // Bumped when a prompt comes back, so the permission checks below are asked again.
    var permissionTick by remember { mutableIntStateOf(0) }
    val hasBluetooth = remember(permissionTick) { ContextMonitor.hasBluetoothPermission(context) }
    val hasLocation = remember(permissionTick) { ContextMonitor.hasWifiNamePermission(context) }
    val devices = remember(permissionTick) { ContextMonitor.pairedDevices(context) }

    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionTick++
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionTick++
        if (ssid.isBlank()) ssid = ContextMonitor.currentSsid(context).orEmpty()
    }
    fun requestBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) askBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
    fun requestLocation() {
        askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    fun choose(next: RuleKind) {
        kind = next
        if (next == RuleKind.BLUETOOTH && !hasBluetooth) requestBluetooth()
        if (next == RuleKind.WIFI) {
            if (!hasLocation) requestLocation() else if (ssid.isBlank()) ssid = ContextMonitor.currentSsid(context).orEmpty()
        }
    }

    val result: ContextRule? = when (kind) {
        RuleKind.ALWAYS -> null
        RuleKind.VPN -> ContextRule.Vpn
        RuleKind.BLUETOOTH -> device?.takeIf { hasBluetooth }
        RuleKind.WIFI -> ssid.trim().takeIf { it.isNotEmpty() && hasLocation }?.let(ContextRule::Wifi)
    }
    val ready = kind == RuleKind.ALWAYS || result != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_show_only_when)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.context_rule_hint), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                ChoiceRow(stringResource(R.string.context_rule_always), kind == RuleKind.ALWAYS) { choose(RuleKind.ALWAYS) }
                ChoiceRow(stringResource(R.string.context_rule_vpn), kind == RuleKind.VPN) { choose(RuleKind.VPN) }
                ChoiceRow(stringResource(R.string.context_rule_bluetooth), kind == RuleKind.BLUETOOTH) { choose(RuleKind.BLUETOOTH) }
                if (kind == RuleKind.BLUETOOTH) {
                    Column(Modifier.padding(start = 24.dp).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                        when {
                            !hasBluetooth -> TextButton(onClick = ::requestBluetooth) {
                                Text(stringResource(R.string.context_rule_allow_bluetooth))
                            }
                            devices.isEmpty() -> Text(
                                stringResource(R.string.context_rule_no_devices),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                            else -> devices.forEach { d ->
                                ChoiceRow(d.name, device?.address.equals(d.address, ignoreCase = true)) { device = d }
                            }
                        }
                    }
                }
                ChoiceRow(stringResource(R.string.context_rule_wifi), kind == RuleKind.WIFI) { choose(RuleKind.WIFI) }
                if (kind == RuleKind.WIFI) {
                    Column(Modifier.padding(start = 24.dp)) {
                        Text(stringResource(R.string.context_rule_wifi_why), style = MaterialTheme.typography.bodySmall)
                        if (!hasLocation) {
                            TextButton(onClick = ::requestLocation) { Text(stringResource(R.string.context_rule_allow_location)) }
                        } else {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ssid,
                                onValueChange = { ssid = it },
                                singleLine = true,
                                label = { Text(stringResource(R.string.context_rule_wifi_name)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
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
private fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text)
    }
}
