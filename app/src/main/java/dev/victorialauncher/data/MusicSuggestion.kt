// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Whether audio is currently going to headphones or a Bluetooth audio device (#music suggestion).
 *
 * Read from the live output devices, which is what the system itself routes to, and re-read
 * whenever a device comes or goes. Not from broadcasts: the Bluetooth ones never reach an
 * unexported receiver and need a permission this app does not ask for, and "becoming noisy"
 * arrives while the old device is still listed. Wired and Bluetooth both count, since either is
 * a cue that music is about to play. Not the calls-only Bluetooth profile (SCO): a watch or a car
 * kit stays connected on it all day, and real headsets appear as A2DP too.
 */
object MusicSuggestion {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> get() = _active

    private val headsetTypes = buildSet {
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(AudioDeviceInfo.TYPE_HEARING_AID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    /** Set up once from the Application; the system is only listened to while [active] is collected. */
    fun watch(context: Context) {
        val manager = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh(manager)
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh(manager)
        }
        MainScope().launch {
            _active.subscriptionCount.map { it > 0 }.distinctUntilChanged().collect { collected ->
                // Registering reports the devices already there, so the first value needs no read of its own.
                if (collected) {
                    manager.registerAudioDeviceCallback(callback, null)
                } else {
                    manager.unregisterAudioDeviceCallback(callback)
                }
            }
        }
    }

    private fun refresh(manager: AudioManager) {
        val devices = runCatching { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .getOrNull()
            .orEmpty()
        _active.value = devices.any { it.type in headsetTypes }
    }
}
