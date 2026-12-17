// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/**
 * Watches only what the rules in use ask about (#233): with no rules, nothing is registered at
 * all. Each part reports "not connected" when its permission is missing, so a rule whose
 * permission was taken away simply keeps its favorite hidden.
 */
object ContextMonitor {

    fun hasBluetoothPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWifiNamePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun watch(context: Context, rules: Collection<ContextRule>): Flow<ContextState> {
        val app = context.applicationContext
        val vpn = if (rules.any { it is ContextRule.Vpn }) vpnFlow(app) else flowOf(false)
        val bluetooth = if (rules.any { it is ContextRule.Bluetooth || it == ContextRule.AnyBluetooth }) {
            bluetoothFlow(app)
        } else {
            flowOf(emptySet())
        }
        val wifi = if (rules.any { it is ContextRule.Wifi }) wifiFlow(app) else flowOf(null)
        return combine(vpn, bluetooth, wifi) { v, b, w -> ContextState(v, b, w) }.distinctUntilChanged()
    }

    /** Paired devices, by name, for the picker. Empty without the permission or Bluetooth. */
    @SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<ContextRule.Bluetooth> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return runCatching { adapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
            .map { ContextRule.Bluetooth(it.address, runCatching { it.name }.getOrNull() ?: it.address) }
            .sortedBy { it.name.lowercase() }
    }

    /** The Wi-Fi network the phone is on now, to start the picker from. */
    fun currentSsid(context: Context): String? {
        if (!hasWifiNamePermission(context)) return null
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        return cleanSsid(runCatching { wifi.connectionInfo?.ssid }.getOrNull())
    }

    private fun vpnFlow(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val up = mutableSetOf<Network>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(synchronized(up) { up += network; up.isNotEmpty() })
            }

            override fun onLost(network: Network) {
                trySend(synchronized(up) { up -= network; up.isNotEmpty() })
            }
        }
        // Started from what is up right now, so a favorite already meant to show doesn't blink.
        @Suppress("DEPRECATION")
        trySend(
            cm != null && runCatching {
                cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
            }.getOrDefault(false)
        )
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val registered = cm != null && runCatching { cm.registerNetworkCallback(request, callback) }.isSuccess
        awaitClose { if (registered) runCatching { cm?.unregisterNetworkCallback(callback) } }
    }

    private fun wifiFlow(context: Context): Flow<String?> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        if (cm == null || !hasWifiNamePermission(context)) {
            trySend(null)
            awaitClose()
            return@callbackFlow
        }
        val wifiManager = context.getSystemService(WifiManager::class.java)
        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Without this flag Android blanks the network's name even with location granted.
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    trySend(cleanSsid((caps.transportInfo as? WifiInfo)?.ssid))
                }

                override fun onLost(network: Network) {
                    trySend(null)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    @Suppress("DEPRECATION")
                    trySend(cleanSsid(runCatching { wifiManager?.connectionInfo?.ssid }.getOrNull()))
                }

                override fun onLost(network: Network) {
                    trySend(null)
                }
            }
        }
        trySend(currentSsid(context))
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        val registered = runCatching { cm.registerNetworkCallback(request, callback) }.isSuccess
        awaitClose { if (registered) runCatching { cm.unregisterNetworkCallback(callback) } }
    }

    @SuppressLint("MissingPermission")
    private fun bluetoothFlow(context: Context): Flow<Set<String>> = callbackFlow {
        val manager = context.getSystemService(BluetoothManager::class.java)
        val adapter = manager?.adapter
        if (adapter == null || !hasBluetoothPermission(context)) {
            trySend(emptySet())
            awaitClose()
            return@callbackFlow
        }
        // What the connect and disconnect broadcasts said, and what the profiles say is up.
        // The connect broadcast alone proved unreliable (#233): a device that connects can
        // show up there late or under another address, while the profiles always know.
        val acl = mutableSetOf<String>()
        var closed = false
        val proxies = mutableListOf<Pair<Int, BluetoothProfile>>()
        fun refresh(change: MutableSet<String>.() -> Unit = {}) {
            val open = synchronized(proxies) { proxies.toList() }
            val fromProfiles = open.flatMap { (_, proxy) -> runCatching { proxy.connectedDevices }.getOrNull().orEmpty() }
                .map { it.address } +
                runCatching { manager.getConnectedDevices(BluetoothProfile.GATT) }.getOrNull().orEmpty().map { it.address }
            trySend(synchronized(acl) { acl.change(); acl + fromProfiles })
        }
        // Profiles finish connecting a moment after the link does, so look again shortly after.
        fun refreshSoon() {
            launch {
                delay(1_500)
                refresh()
                delay(4_000)
                refresh()
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                when (intent.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> refresh { device?.let { add(it.address) } }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> refresh { device?.let { remove(it.address) } }
                    BluetoothAdapter.ACTION_STATE_CHANGED ->
                        if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) != BluetoothAdapter.STATE_ON) {
                            refresh { clear() }
                        } else {
                            refresh()
                        }
                    else -> refresh()
                }
                refreshSoon()
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        refresh()
        val profiles = buildList {
            add(BluetoothProfile.A2DP)
            add(BluetoothProfile.HEADSET)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(BluetoothProfile.LE_AUDIO)
        }
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val keep = synchronized(proxies) { if (!closed) proxies += profile to proxy; !closed }
                if (!keep) {
                    runCatching { adapter.closeProfileProxy(profile, proxy) }
                    return
                }
                refresh()
            }

            override fun onServiceDisconnected(profile: Int) {
                synchronized(proxies) { proxies.removeAll { it.first == profile } }
            }
        }
        profiles.forEach { runCatching { adapter.getProfileProxy(context, listener, it) } }

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
            val open = synchronized(proxies) { closed = true; proxies.toList() }
            open.forEach { (profile, proxy) -> runCatching { adapter.closeProfileProxy(profile, proxy) } }
        }
    }
}
