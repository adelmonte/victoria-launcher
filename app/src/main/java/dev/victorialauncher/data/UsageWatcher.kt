// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.util.Calendar

/**
 * Today's foreground time for the apps the usage breaker watches (#usage breaker).
 *
 * Usage access is a special permission the user grants by hand, so every read is guarded: with
 * it off the manager returns nothing and the breaker simply stays quiet rather than guessing.
 */
object UsageWatcher {

    /** Whether this app has been granted usage access. */
    fun hasPermission(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Sends the user to the system's own screen for granting usage access. */
    fun openAccessSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /** Foreground minutes today for [packages]; packages with no usage are left out. */
    fun todayMinutes(context: Context, packages: Set<String>): Map<String, Int> {
        if (packages.isEmpty() || !hasPermission(context)) return emptyMap()
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val now = System.currentTimeMillis()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val stats = runCatching {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now)
        }.getOrNull().orEmpty()
        val millis = mutableMapOf<String, Long>()
        for (s in stats) {
            if (s.packageName !in packages) continue
            millis[s.packageName] = (millis[s.packageName] ?: 0L) + s.totalTimeInForeground
        }
        return millis.mapValues { (it.value / 60_000L).toInt() }
    }

    /** Watched packages whose usage today has reached [limitMinutes]. */
    fun overLimit(context: Context, packages: Set<String>, limitMinutes: Int): Map<String, Int> {
        if (limitMinutes <= 0) return emptyMap()
        return todayMinutes(context, packages).filterValues { it >= limitMinutes }
    }

    /** An app's label from its package name, falling back to the package for anything gone. */
    fun appLabel(context: Context, packageName: String): String = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)
}
