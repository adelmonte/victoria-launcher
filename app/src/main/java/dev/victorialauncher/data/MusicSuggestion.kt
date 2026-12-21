// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether audio is currently going to headphones or a Bluetooth audio device (#music suggestion).
 *
 * Read from the live output devices rather than from the last broadcast alone: a broadcast can
 * be missed while the launcher is not running, and the devices list is what the system itself
 * routes to. Wired and Bluetooth both count, since either is a cue that music is about to play.
 */
object MusicSuggestion {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> get() = _active

    private val headsetTypes = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
    )

    /** Registers once from the Application, so the signal is live even before the home screen. */
    fun watch(context: Context) {
        val app = context.applicationContext
        refresh(app)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) = refresh(app)
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    private fun refresh(context: Context) {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        val devices = runCatching { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .getOrNull()
            .orEmpty()
        _active.value = devices.any { it.type in headsetTypes }
    }
}
