// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lets an app like Tasker turn a named switch on or off (#233), for favorites set to show
 * only while it is on. Exported, so anything can send to it; what keeps that harmless is that
 * nothing happens unless the user turned switches on and the broadcast carries their key.
 * Android doesn't say reliably which app sent a broadcast, so the key is the check.
 */
class SwitchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_SWITCH) return
        val name = intent.getStringExtra(EXTRA_NAME)?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val state = intent.getStringExtra(EXTRA_STATE)
        val key = intent.getStringExtra(EXTRA_KEY)
        val app = context.applicationContext as? VictoriaApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.prefs.applyExternalSwitch(name, state, key)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SET_SWITCH = "dev.victorialauncher.SET_SWITCH"
        const val EXTRA_NAME = "name"
        const val EXTRA_STATE = "state"
        const val EXTRA_KEY = "key"
    }
}
