// SPDX-License-Identifier: GPL-3.0-or-later
package dev.viagaralauncher.root

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.util.Log
import dev.viagaralauncher.update.RootInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeoutException

enum class PowerImpactLevel {
    MINIMAL,
    LOW,
    MEDIUM,
    HIGH,
    VERY_HIGH,
    UNAVAILABLE,
}

enum class AppProcessStatus {
    FOREGROUND,
    BACKGROUND,
    STOPPED,
}

data class ProcessDetail(
    val pid: Int,
    val name: String,
    val user: String,
    val cpuPercent: Double,
    val memPercent: Double,
)

data class NetworkConnection(
    val protocol: String,
    val localAddress: String,
    val remoteAddress: String,
    val state: String,
)

data class AppPermissionItem(
    val permission: String,
    val label: String,
    val isGranted: Boolean,
    val isDangerous: Boolean,
)

data class NetBreakdown(
    val rxTotal: Long = 0L,
    val txTotal: Long = 0L,
    val rxToday: Long = 0L,
    val txToday: Long = 0L,
    val rx7Days: Long = 0L,
    val tx7Days: Long = 0L,
)

data class AppBatteryInspectionData(
    val totalMah: Double = 0.0,
    val foregroundMah: Double = 0.0,
    val backgroundMah: Double = 0.0,
    val cpuMah: Double = 0.0,
    val wakelockMah: Double = 0.0,
    val mobileRadioMah: Double = 0.0,
    val wifiMah: Double = 0.0,
    val percentTotalDrain: Double = 0.0,
    val wakelockTimeSec: Long = 0L,
    val foregroundTimeSec: Long = 0L,
    val backgroundTimeSec: Long = 0L,
    val wakeupAlarmsCount: Int = 0,
    val powerImpact: PowerImpactLevel = PowerImpactLevel.LOW,
)

data class AppInspectionData(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val uid: Int,
    val status: AppProcessStatus,
    val processes: List<ProcessDetail>,
    val totalCpuPercent: Double,
    val ramTotalMb: Double,
    val ramDalvikMb: Double,
    val ramNativeMb: Double,
    val ramGraphicsMb: Double,
    val rxBytes: Long,
    val txBytes: Long,
    val rxBytesToday: Long = 0L,
    val txBytesToday: Long = 0L,
    val rxBytes7Days: Long = 0L,
    val txBytes7Days: Long = 0L,
    val rxSpeedBps: Long = 0L,
    val txSpeedBps: Long = 0L,
    val activeConnections: List<NetworkConnection>,
    val topActivity: String?,
    val activeServices: List<String>,
    val permissions: List<AppPermissionItem>,
    val batteryData: AppBatteryInspectionData? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isPartialData: Boolean = false,
)

object AppRootInspector {

    /**
     * Checks whether superuser / root privileges are available on the device.
     */
    fun isRootAvailable(): Boolean = RootInstaller.isRootAvailable()

    private data class ExtendedNetSnapshot(
        val timestamp: Long,
        val realtimeRx: Long,
        val realtimeTx: Long,
    )

    private val lastExtendedSnapshots = ConcurrentHashMap<String, ExtendedNetSnapshot>()

    /**
     * Executes an inspection script via root shell and queries PackageManager to build
     * a complete technical diagnosis of the specified application.
     */
    suspend fun inspectApp(context: Context, packageName: String): Result<AppInspectionData> = withContext(Dispatchers.IO) {
        runCatching {
            val basePackageName = packageName.substringBefore(":")
            val pm = context.packageManager
            val packageInfo: PackageInfo? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(basePackageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(basePackageName, PackageManager.GET_PERMISSIONS)
                }
            }.recoverCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(basePackageName, 0)
            }.recoverCatching {
                if (basePackageName != packageName) {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, 0)
                } else null
            }.getOrNull()

            val appInfo = packageInfo?.applicationInfo
            val appName = if (appInfo != null) {
                runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(basePackageName)
            } else {
                basePackageName
            }

            val versionName = packageInfo?.versionName ?: "1.0"
            val versionCode = if (packageInfo != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    packageInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    packageInfo.versionCode.toLong()
                }
            } else 0L

            val resolvedUid: Int? = appInfo?.uid ?: runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    pm.getPackageUid(basePackageName, 0)
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(basePackageName, 0).uid
                }
            }.getOrNull()

            val effectiveUid = if (resolvedUid != null && resolvedUid > 0) resolvedUid else null
            val targetUidForData = effectiveUid ?: -1

            val dlManagerUid: Int? = if (basePackageName == "com.android.vending") {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo("com.android.providers.downloads", PackageManager.PackageInfoFlags.of(0)).applicationInfo?.uid
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo("com.android.providers.downloads", 0).applicationInfo?.uid
                    }
                }.getOrNull()
            } else null

            val extraPackageName: String? = if (basePackageName == "com.android.vending") "com.android.providers.downloads" else null

            val topGrep = if (extraPackageName != null) "grep -e \"$basePackageName\" -e \"$extraPackageName\"" else "grep \"$basePackageName\""
            val psGrep = if (extraPackageName != null) "grep -e \"$basePackageName\" -e \"$extraPackageName\"" else "grep \"$basePackageName\""

            val extraPidsScript = if (extraPackageName != null && dlManagerUid != null) {
                """
                pidof $extraPackageName 2>/dev/null
                for p in ${'$'}(pgrep -u $dlManagerUid 2>/dev/null); do
                    cmd=${'$'}(cat /proc/${'$'}p/cmdline 2>/dev/null | tr '\0' ' ')
                    case "${'$'}cmd" in
                        $extraPackageName|$extraPackageName\ *|$extraPackageName:*|" $extraPackageName"*)
                            echo "${'$'}p"
                            ;;
                    esac
                done
                """.trimIndent()
            } else ""

            val dlmNetStatsScript = if (dlManagerUid != null) {
                """
                echo "===NET_BPF_DLM==="
                dumpsys netstats 2>/dev/null | grep -E '^ *$dlManagerUid '
                echo "===NET_STATS_DLM==="
                dumpsys netstats detail 2>/dev/null | grep -A 2 "uid=$dlManagerUid" || dumpsys netstats 2>/dev/null | grep -A 2 "uid=$dlManagerUid"
                cat /proc/net/xt_qtaguid/stats 2>/dev/null | grep " $dlManagerUid "
                echo "===UID_STAT_DLM==="
                cat /proc/uid_stat/$dlManagerUid/tcp_rcv 2>/dev/null
                echo "---TX---"
                cat /proc/uid_stat/$dlManagerUid/tcp_snd 2>/dev/null
                """.trimIndent()
            } else ""

            val dlmConnFilter = if (dlManagerUid != null) " -e \"$dlManagerUid\"" else ""

            val uidPidsScript = if (effectiveUid != null && effectiveUid >= 10000) {
                """
                for p in ${'$'}(pgrep -u $effectiveUid 2>/dev/null); do
                    cmd=${'$'}(cat /proc/${'$'}p/cmdline 2>/dev/null | tr '\0' ' ')
                    case "${'$'}cmd" in
                        $basePackageName|$basePackageName\ *|$basePackageName:*|" $basePackageName"*)
                            echo "${'$'}p"
                            ;;
                    esac
                done
                """.trimIndent()
            } else {
                """
                for p in ${'$'}(pgrep -f "$basePackageName" 2>/dev/null); do
                    [ -d "/proc/${'$'}p" ] || continue
                    cmd=${'$'}(cat /proc/${'$'}p/cmdline 2>/dev/null | tr '\0' ' ')
                    case "${'$'}cmd" in
                        $basePackageName|$basePackageName\ *|$basePackageName:*|" $basePackageName"*)
                            echo "${'$'}p"
                            ;;
                    esac
                done
                """.trimIndent()
            }

            val uidNetScript = if (effectiveUid != null && effectiveUid > 0) {
                """
                echo "===NET_BPF==="
                dumpsys netstats 2>/dev/null | grep -E '^ *$effectiveUid '
                echo "===NET_STATS==="
                dumpsys netstats detail 2>/dev/null | grep -A 2 "uid=$effectiveUid" || dumpsys netstats 2>/dev/null | grep -A 2 "uid=$effectiveUid"
                cat /proc/net/xt_qtaguid/stats 2>/dev/null | grep " $effectiveUid "
                echo "===UID_STAT==="
                cat /proc/uid_stat/$effectiveUid/tcp_rcv 2>/dev/null
                echo "---TX---"
                cat /proc/uid_stat/$effectiveUid/tcp_snd 2>/dev/null
                """.trimIndent()
            } else ""

            val uidConnFilter = if (effectiveUid != null && effectiveUid > 0) " -e \"$effectiveUid\"" else ""

            val batteryCheckinScript = if (effectiveUid != null && effectiveUid >= 10000) {
                "dumpsys batterystats --checkin 2>/dev/null | grep -E \"^[0-9]+,$effectiveUid,\"; "
            } else ""

            // High-performance unified shell inspection script without toybox-incompatible regexes (\b, \s, \d)
            val shellScript = """
                export PATH=/system/bin:/system/xbin:${'$'}PATH
                echo "===PIDS==="
                pidof $basePackageName 2>/dev/null
                $uidPidsScript
                $extraPidsScript
                echo "===TOP==="
                top -b -n 1 2>/dev/null | $topGrep
                echo "===PS==="
                (ps -A -o pid,user,%cpu,%mem,args 2>/dev/null || ps -A -o PID,USER,%CPU,%MEM,ARGS 2>/dev/null) | $psGrep
                echo "===SMAPS==="
                ALL_TARGET_PIDS=${'$'}(pidof $basePackageName 2>/dev/null; $uidPidsScript; $extraPidsScript)
                for p in ${'$'}(echo "${'$'}ALL_TARGET_PIDS" | tr ' ' '\n' | sort -u); do
                    [ -d "/proc/${'$'}p" ] || continue
                    echo "---PID:${'$'}p---"
                    cat /proc/${'$'}p/smaps_rollup 2>/dev/null
                    cat /proc/${'$'}p/status 2>/dev/null | grep -E "^(VmRSS|RssAnon|RssFile):"
                    echo "---IO---"
                    cat /proc/${'$'}p/io 2>/dev/null
                done
                echo "===MEMINFO==="
                dumpsys meminfo $basePackageName 2>/dev/null | grep -E "TOTAL PSS|TOTAL      PSS|TOTAL:|Dalvik Heap|Native Heap|EGL mtrack|GL mtrack|Graphics|TOTAL RSS|Total PSS by process:|[0-9,]+K: *$basePackageName"
                $uidNetScript
                $dlmNetStatsScript
                echo "===CONNECTIONS==="
                ss -t -u -p -n -e -i 2>/dev/null | grep -e "$basePackageName"$uidConnFilter$dlmConnFilter -A 1 || ss -tupn 2>/dev/null | grep -e "$basePackageName"$uidConnFilter$dlmConnFilter || netstat -tlpn 2>/dev/null | grep -e "$basePackageName"$uidConnFilter$dlmConnFilter
                echo "===ACTIVITIES==="
                dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp"
                dumpsys activity activities 2>/dev/null | grep -E "topResumedActivity|mResumedActivity"
                echo "===SERVICES==="
                dumpsys activity services $basePackageName 2>/dev/null | grep -E "ServiceRecord|app=ProcessRecord"
                echo "===BATTERYSTATS==="
                $batteryCheckinScript
                dumpsys batterystats --charged $basePackageName 2>/dev/null || dumpsys batterystats $basePackageName 2>/dev/null
            """.trimIndent()

            val rawOutput = runSuCommand(shellScript, timeoutMs = 12000L).getOrThrow()

            // Parse sections
            val sections = parseSections(rawOutput)

            // 1. PIDs & Process details
            val pidsText = sections["PIDS"] ?: ""
            val rawPids = pidsText.split(Regex("\\s+"))
                .mapNotNull { it.trim().toIntOrNull() }
                .distinct()

            val coresCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

            val topText = sections["TOP"] ?: ""
            val topProcesses = parseTopOutput(topText, basePackageName, extraPackageName, targetUid = effectiveUid, coresCount = coresCount)

            val psText = sections["PS"] ?: ""
            val psProcesses = parsePsOutput(psText, basePackageName, extraPackageName, targetUid = effectiveUid, coresCount = coresCount)

            val processes = mutableListOf<ProcessDetail>()
            topProcesses.forEach { processes.add(it) }
            psProcesses.forEach { psProc ->
                if (processes.none { it.pid == psProc.pid }) {
                    // Process present in ps but not in top: preserve ps CPU metric
                    processes.add(psProc)
                }
            }

            // Fallback for any verified raw PIDs not captured in top or ps
            rawPids.forEach { pid ->
                if (processes.none { it.pid == pid }) {
                    processes.add(
                        ProcessDetail(
                            pid = pid,
                            name = basePackageName,
                            user = if (effectiveUid != null && effectiveUid >= 10000) "u0_a${effectiveUid % 100000}" else if (effectiveUid != null) "app_$effectiveUid" else "unknown",
                            cpuPercent = 0.0,
                            memPercent = 0.0,
                        )
                    )
                }
            }

            val totalCpu = processes.sumOf { it.cpuPercent }.coerceIn(0.0, 100.0)

            // 2. Activities & Execution Status (Strict Focus Validation)
            val activitiesText = sections["ACTIVITIES"] ?: ""
            val isForeground = isAppInForeground(activitiesText, basePackageName)

            val status = when {
                processes.isEmpty() && rawPids.isEmpty() -> AppProcessStatus.STOPPED
                isForeground -> AppProcessStatus.FOREGROUND
                else -> AppProcessStatus.BACKGROUND
            }

            val topActivity = extractTopActivity(activitiesText, basePackageName)

            // 3. Memory breakdown from smaps_rollup & dumpsys meminfo
            val smapsText = sections["SMAPS"] ?: ""
            val (smapsPss, smapsDalvik, smapsNative, _) = parseSmaps(smapsText)

            val meminfoText = sections["MEMINFO"] ?: ""
            val (meminfoPss, meminfoDalvik, meminfoNative, graphicsKb) = parseMeminfo(meminfoText)

            val totalPssKb = if (smapsPss > 0L) smapsPss else meminfoPss
            val dalvikKb = if (smapsDalvik > 0L) smapsDalvik else meminfoDalvik
            val nativeKb = if (smapsNative > 0L) smapsNative else meminfoNative

            // 4. Native Android Network Stats (Today & Last 7 Days) + Real-Time Telemetry
            val now = System.currentTimeMillis()
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayStartMs = calendar.timeInMillis
            val todayStartSec = todayStartMs / 1000
            val sevenDaysAgoMs = now - (7L * 24 * 60 * 60 * 1000)
            val sevenDaysAgoSec = sevenDaysAgoMs / 1000

            val bpfText = sections["NET_BPF"] ?: ""
            val (bpfRx, bpfTx) = if (effectiveUid != null && effectiveUid > 0) {
                parseBpfUidStats(bpfText, effectiveUid)
            } else Pair(0L, 0L)

            val netStatsText = sections["NET_STATS"] ?: ""
            val nsBreakdown = if (effectiveUid != null && effectiveUid > 0) {
                parseNetstatsOutput(netStatsText, effectiveUid, todayStartSec, sevenDaysAgoSec)
            } else NetBreakdown()
            val (qtagRx, qtagTx) = if (effectiveUid != null && effectiveUid > 0) {
                parseQtaguidStats(netStatsText, effectiveUid)
            } else Pair(0L, 0L)
            val tsRx = if (effectiveUid != null && effectiveUid > 0) {
                runCatching { TrafficStats.getUidRxBytes(effectiveUid) }.getOrDefault(-1L)
            } else -1L
            val tsTx = if (effectiveUid != null && effectiveUid > 0) {
                runCatching { TrafficStats.getUidTxBytes(effectiveUid) }.getOrDefault(-1L)
            } else -1L

            val uidStatText = sections["UID_STAT"] ?: ""
            val (uidStatRx, uidStatTx) = if (effectiveUid != null && effectiveUid > 0) {
                uidStatStatFallback(uidStatText)
            } else Pair(0L, 0L)

            val appRealtimeRx = when {
                bpfRx > 0L -> bpfRx
                tsRx >= 0L -> tsRx
                qtagRx > 0L -> qtagRx
                uidStatRx > 0L -> uidStatRx
                else -> 0L
            }
            val appRealtimeTx = when {
                bpfTx > 0L -> bpfTx
                tsTx >= 0L -> tsTx
                qtagTx > 0L -> qtagTx
                uidStatTx > 0L -> uidStatTx
                else -> 0L
            }

            val appNetRx = maxOf(if (tsRx > 0L) tsRx else 0L, bpfRx, nsBreakdown.rxTotal, qtagRx, uidStatRx)
            val appNetTx = maxOf(if (tsTx > 0L) tsTx else 0L, bpfTx, nsBreakdown.txTotal, qtagTx, uidStatTx)

            // Native Android NetworkStatsManager query for exact system accounting
            val (nsmTodayRx, nsmTodayTx) = if (effectiveUid != null && effectiveUid > 0) {
                getNativeAppUsage(context, effectiveUid, todayStartMs, now)
            } else Pair(0L, 0L)
            val (nsm7DaysRx, nsm7DaysTx) = if (effectiveUid != null && effectiveUid > 0) {
                getNativeAppUsage(context, effectiveUid, sevenDaysAgoMs, now)
            } else Pair(0L, 0L)

            val appRxToday = maxOf(nsBreakdown.rxToday, nsmTodayRx)
            val appTxToday = maxOf(nsBreakdown.txToday, nsmTodayTx)
            val appRx7Days = maxOf(nsBreakdown.rx7Days, nsm7DaysRx)
            val appTx7Days = maxOf(nsBreakdown.tx7Days, nsm7DaysTx)

            // Download Provider fallback for Play Store (dual-UID tracking)
            var dlmNetRx = 0L
            var dlmNetTx = 0L
            var dlmRxToday = 0L
            var dlmTxToday = 0L
            var dlmRx7Days = 0L
            var dlmTx7Days = 0L

            var dlmRealtimeRx = 0L
            var dlmRealtimeTx = 0L

            if (dlManagerUid != null) {
                val dlmBpfText = sections["NET_BPF_DLM"] ?: ""
                val (dlmBpfRx, dlmBpfTx) = parseBpfUidStats(dlmBpfText, dlManagerUid)

                val dlmNetStatsText = sections["NET_STATS_DLM"] ?: ""
                val dlmNsBreakdown = parseNetstatsOutput(dlmNetStatsText, dlManagerUid, todayStartSec, sevenDaysAgoSec)
                val (dlmQtagRx, dlmQtagTx) = parseQtaguidStats(dlmNetStatsText, dlManagerUid)
                val tsDlmRx = runCatching { TrafficStats.getUidRxBytes(dlManagerUid) }.getOrDefault(-1L)
                val tsDlmTx = runCatching { TrafficStats.getUidTxBytes(dlManagerUid) }.getOrDefault(-1L)

                val dlmUidStatText = sections["UID_STAT_DLM"] ?: ""
                val (dlmUidRx, dlmUidTx) = uidStatStatFallback(dlmUidStatText)

                dlmRealtimeRx = when {
                    dlmBpfRx > 0L -> dlmBpfRx
                    tsDlmRx >= 0L -> tsDlmRx
                    dlmQtagRx > 0L -> dlmQtagRx
                    dlmUidRx > 0L -> dlmUidRx
                    else -> 0L
                }
                dlmRealtimeTx = when {
                    dlmBpfTx > 0L -> dlmBpfTx
                    tsDlmTx >= 0L -> tsDlmTx
                    dlmQtagTx > 0L -> dlmQtagTx
                    dlmUidTx > 0L -> dlmUidTx
                    else -> 0L
                }

                dlmNetRx = maxOf(if (tsDlmRx > 0L) tsDlmRx else 0L, dlmBpfRx, dlmNsBreakdown.rxTotal, dlmQtagRx, dlmUidRx)
                dlmNetTx = maxOf(if (tsDlmTx > 0L) tsDlmTx else 0L, dlmBpfTx, dlmNsBreakdown.txTotal, dlmQtagTx, dlmUidTx)

                val (nsmDlmTodayRx, nsmDlmTodayTx) = getNativeAppUsage(context, dlManagerUid, todayStartMs, now)
                val (nsmDlm7DaysRx, nsmDlm7DaysTx) = getNativeAppUsage(context, dlManagerUid, sevenDaysAgoMs, now)

                dlmRxToday = maxOf(dlmNsBreakdown.rxToday, nsmDlmTodayRx)
                dlmTxToday = maxOf(dlmNsBreakdown.txToday, nsmDlmTodayTx)
                dlmRx7Days = maxOf(dlmNsBreakdown.rx7Days, nsmDlm7DaysRx)
                dlmTx7Days = maxOf(dlmNsBreakdown.tx7Days, nsmDlm7DaysTx)
            }

            // Real-time network accounting strictly from kernel network counters (BPF / TrafficStats / qtaguid / uid_stat)
            val currentRealtimeRx = appRealtimeRx + dlmRealtimeRx
            val currentRealtimeTx = appRealtimeTx + dlmRealtimeTx

            // Socket Telemetry (TCP internal stats)
            val connText = sections["CONNECTIONS"] ?: ""
            val (sockRx, sockTx) = parseSocketBytes(connText)

            val combinedNetRx = appNetRx + dlmNetRx
            val combinedNetTx = appNetTx + dlmNetTx
            val combinedRxToday = appRxToday + dlmRxToday
            val combinedTxToday = appTxToday + dlmTxToday
            val combinedRx7Days = appRx7Days + dlmRx7Days
            val combinedTx7Days = appTx7Days + dlmTx7Days

            // Real-time transfer speed calculation strictly from monotonic network counters
            val prevSample = lastExtendedSnapshots[packageName]
            var rxSpeedBps = 0L
            var txSpeedBps = 0L

            if (prevSample != null) {
                val deltaMs = now - prevSample.timestamp
                if (deltaMs in 400..30000) {
                    val dt = deltaMs / 1000.0

                    val dRx = currentRealtimeRx - prevSample.realtimeRx
                    val dTx = currentRealtimeTx - prevSample.realtimeTx

                    if (prevSample.realtimeRx > 0L && dRx > 0) {
                        rxSpeedBps = (dRx / dt).toLong()
                    }
                    if (prevSample.realtimeTx > 0L && dTx > 0) {
                        txSpeedBps = (dTx / dt).toLong()
                    }
                }
            }

            lastExtendedSnapshots[packageName] = ExtendedNetSnapshot(
                timestamp = now,
                realtimeRx = currentRealtimeRx,
                realtimeTx = currentRealtimeTx,
            )

            // Total Bytes to display (strictly network traffic, never disk I/O)
            val rxBytes = when {
                combinedNetRx > 0L -> combinedNetRx
                currentRealtimeRx > 0L -> currentRealtimeRx
                sockRx > 0L -> sockRx
                else -> 0L
            }

            val txBytes = when {
                combinedNetTx > 0L -> combinedNetTx
                currentRealtimeTx > 0L -> currentRealtimeTx
                sockTx > 0L -> sockTx
                else -> 0L
            }

            // 5. Active connections
            val activeConnections = parseConnections(connText)

            // 6. Active services
            val servicesText = sections["SERVICES"] ?: ""
            val activeServices = extractServices(servicesText, basePackageName)

            // 7. Permissions
            val permissions = parsePermissions(packageInfo)

            // 8. Battery & Power Telemetry
            val batteryText = sections["BATTERYSTATS"] ?: ""
            val batteryData = parseBatteryStats(batteryText, effectiveUid ?: -1)

            AppInspectionData(
                packageName = basePackageName,
                appName = appName,
                versionName = versionName,
                versionCode = versionCode,
                uid = targetUidForData,
                status = status,
                processes = processes,
                totalCpuPercent = totalCpu,
                ramTotalMb = totalPssKb / 1024.0,
                ramDalvikMb = dalvikKb / 1024.0,
                ramNativeMb = nativeKb / 1024.0,
                ramGraphicsMb = graphicsKb / 1024.0,
                rxBytes = rxBytes,
                txBytes = txBytes,
                rxBytesToday = combinedRxToday,
                txBytesToday = combinedTxToday,
                rxBytes7Days = combinedRx7Days,
                txBytes7Days = combinedTx7Days,
                rxSpeedBps = rxSpeedBps,
                txSpeedBps = txSpeedBps,
                activeConnections = activeConnections,
                topActivity = topActivity,
                activeServices = activeServices,
                permissions = permissions,
                batteryData = batteryData,
                isPartialData = (effectiveUid == null || packageInfo == null),
            )
        }.onFailure { err ->
            Log.e("AppRootInspector", "Failed to inspect app: $packageName", err)
        }
    }

    /**
     * Executes force-stop on the app via root.
     */
    suspend fun forceStopApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val basePkg = packageName.substringBefore(":")
        val result = runSuCommand("am force-stop $basePkg")
        result.isSuccess
    }

    /**
     * Kills a specific process PID via root.
     */
    suspend fun killProcess(pid: Int): Boolean = withContext(Dispatchers.IO) {
        val result = runSuCommand("kill -9 $pid")
        result.isSuccess
    }

    /**
     * Uninstalls the app via root.
     */
    suspend fun uninstallApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val basePkg = packageName.substringBefore(":")
        val result = runSuCommand("pm uninstall $basePkg")
        result.isSuccess
    }

    /**
     * Clears internal and external caches for the app via root.
     */
    suspend fun clearAppCache(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val basePkg = packageName.substringBefore(":")
        val cmd = "rm -rf /data/data/$basePkg/cache/* /data/data/$basePkg/code_cache/* /sdcard/Android/data/$basePkg/cache/* 2>/dev/null"
        val result = runSuCommand(cmd)
        result.isSuccess
    }

    /**
     * Attempts to launch the app activity.
     */
    fun launchApp(context: Context, packageName: String): Boolean {
        return runCatching {
            val basePkg = packageName.substringBefore(":")
            val intent = context.packageManager.getLaunchIntentForPackage(basePkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (intent != null) {
                context.startActivity(intent)
                true
            } else false
        }.getOrDefault(false)
    }

    /**
     * Prevents the app from running in the background via root.
     */
    suspend fun restrictBackgroundUsage(packageName: String, context: Context? = null): Boolean = withContext(Dispatchers.IO) {
        val basePkg = packageName.substringBefore(":")
        val targetUid = context?.let { ctx ->
            runCatching {
                ctx.packageManager.getPackageUid(basePkg, 0)
            }.getOrNull()
        }
        val uidCommands = if (targetUid != null) {
            "cmd appops set --uid $targetUid RUN_IN_BACKGROUND ignore 2>/dev/null; " +
                "cmd appops set --uid $targetUid RUN_ANY_IN_BACKGROUND ignore 2>/dev/null; " +
                "appops set --uid $targetUid RUN_IN_BACKGROUND ignore 2>/dev/null; " +
                "appops set --uid $targetUid RUN_ANY_IN_BACKGROUND ignore 2>/dev/null; "
        } else ""

        val command = buildString {
            append("dumpsys deviceidle whitelist -$basePkg 2>/dev/null; ")
            append("cmd deviceidle whitelist -$basePkg 2>/dev/null; ")
            append("cmd deviceidle except-idle-whitelist -$basePkg 2>/dev/null; ")
            append("cmd appops set $basePkg RUN_IN_BACKGROUND ignore 2>/dev/null; ")
            append("cmd appops set $basePkg RUN_ANY_IN_BACKGROUND ignore 2>/dev/null; ")
            append("cmd appops set --uid $basePkg RUN_IN_BACKGROUND ignore 2>/dev/null; ")
            append("cmd appops set --uid $basePkg RUN_ANY_IN_BACKGROUND ignore 2>/dev/null; ")
            append("appops set $basePkg RUN_IN_BACKGROUND ignore 2>/dev/null; ")
            append("appops set $basePkg RUN_ANY_IN_BACKGROUND ignore 2>/dev/null; ")
            append(uidCommands)
            append("cmd activity set-bg-restriction-level $basePkg restricted 2>/dev/null; ")
            append("cmd activity set-standby-bucket $basePkg restricted 2>/dev/null || am set-standby-bucket $basePkg restricted 2>/dev/null; ")
            append("am set-inactive $basePkg true 2>/dev/null; ")
            append("echo 'OK'")
        }

        val result = runSuCommand(command)
        result.isSuccess
    }

    /**
     * Runs an arbitrary shell command using the su binary with timeout protection.
     */
    suspend fun runSuCommand(command: String, timeoutMs: Long = 5000L): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            runCatching { process.outputStream.close() }
            val outputDeferred = async(Dispatchers.IO) {
                process.inputStream.bufferedReader().use { it.readText() }
            }
            val completed = withTimeoutOrNull(timeoutMs) {
                val text = outputDeferred.await()
                val exitCode = process.waitFor()
                Pair(exitCode, text)
            }
            if (completed == null) {
                process.destroyForcibly()
                outputDeferred.cancel()
                throw TimeoutException("Root command timed out after ${timeoutMs}ms: $command")
            }
            val (exitCode, output) = completed
            if (exitCode == 0 || output.isNotBlank()) {
                output
            } else {
                throw IllegalStateException("Command failed with exit code $exitCode")
            }
        }
    }

    private fun parseSections(raw: String): Map<String, String> {
        val map = mutableMapOf<String, StringBuilder>()
        var currentSection = ""
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("===") && trimmed.endsWith("===")) {
                currentSection = trimmed.removeSurrounding("===").trim()
                map[currentSection] = StringBuilder()
            } else if (currentSection.isNotEmpty()) {
                map[currentSection]?.appendLine(line)
            }
        }
        return map.mapValues { it.value.toString().trim() }
    }

    private fun uidStatStatFallback(text: String): Pair<Long, Long> {
        val parts = text.split("---TX---")
        val rx = parts.getOrNull(0)?.trim()?.toLongOrNull() ?: 0L
        val tx = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
        return Pair(rx, tx)
    }

    fun parseBatteryStats(rawText: String, uid: Int, deviceBatteryCapacityMah: Double = 4500.0): AppBatteryInspectionData {
        if (rawText.isBlank()) return AppBatteryInspectionData()

        val reportedCapacity = Regex("""Capacity:\s*([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
            .find(rawText)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val effectiveBatteryCapacity = if (reportedCapacity != null && reportedCapacity > 500.0) {
            reportedCapacity
        } else {
            deviceBatteryCapacityMah
        }

        var totalMah = 0.0
        var cpuMah = 0.0
        var wakelockMah = 0.0
        var radioMah = 0.0
        var wifiMah = 0.0

        var fgTimeSec = 0L
        var bgTimeSec = 0L
        var wlTimeSec = 0L
        var wakeups = 0
        var totalCpuSec = 0L

        val uidAppIndex = if (uid >= 10000) uid % 100000 - 10000 else uid
        val validUidPrefixes = if (uid > 0) {
            setOf(
                "$uid",
                "u0a$uidAppIndex",
                "u0_a$uidAppIndex",
                "u0a${uid % 100000}",
                "u0_a${uid % 100000}"
            )
        } else emptySet()

        rawText.lineSequence().forEach { line ->
            val trimmed = line.trim()

            // 1. Checkin line strictly for target UID: 9,<uid>,l,pwi,uid,<mah>,...
            if (uid > 0 && trimmed.contains(",pwi,")) {
                val parts = trimmed.split(",")
                val pwiUid = parts.getOrNull(1)?.toIntOrNull()
                val pwiType = parts.getOrNull(4)
                if (pwiUid == uid && pwiType == "uid") {
                    val mah = parts.getOrNull(5)?.toDoubleOrNull() ?: 0.0
                    if (mah > 0.0) totalMah = mah
                    val checkinCpu = parts.getOrNull(8)?.toDoubleOrNull() ?: 0.0
                    if (checkinCpu > 0.0) cpuMah = checkinCpu
                    val checkinWl = parts.getOrNull(9)?.toDoubleOrNull() ?: 0.0
                    if (checkinWl > 0.0) wakelockMah = checkinWl
                    val checkinRadio = parts.getOrNull(10)?.toDoubleOrNull() ?: 0.0
                    if (checkinRadio > 0.0) radioMah = checkinRadio
                    val checkinWifi = parts.getOrNull(11)?.toDoubleOrNull() ?: 0.0
                    if (checkinWifi > 0.0) wifiMah = checkinWifi
                }
            }

            // 2. Dump line strictly matching this UID: "Uid u0a124: 14.2 ( cpu=12.4 wake=1.2 ... )"
            if (uid > 0 && trimmed.startsWith("Uid ", ignoreCase = true)) {
                val uidPart = trimmed.substringAfter("Uid ").substringBefore(":").trim().lowercase(Locale.ROOT)
                val isTargetUid = validUidPrefixes.any { it.equals(uidPart, ignoreCase = true) }
                if (isTargetUid) {
                    val afterColon = trimmed.substringAfter(":")
                    val drainMatch = Regex("""^\s*([0-9]+(?:\.[0-9]+)?)""").find(afterColon)
                    val d = drainMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                    if (d != null && d > 0.0) {
                        totalMah = d
                    }
                    Regex("""cpu=([0-9]+(?:\.[0-9]+)?)""").find(afterColon)?.let {
                        val c = it.groupValues[1].toDoubleOrNull() ?: 0.0
                        if (c > 0.0) cpuMah = c
                    }
                    Regex("""wake=([0-9]+(?:\.[0-9]+)?)""").find(afterColon)?.let {
                        val w = it.groupValues[1].toDoubleOrNull() ?: 0.0
                        if (w > 0.0) wakelockMah = w
                    }
                    Regex("""(?:mobile_radio|radio)=([0-9]+(?:\.[0-9]+)?)""").find(afterColon)?.let {
                        val r = it.groupValues[1].toDoubleOrNull() ?: 0.0
                        if (r > 0.0) radioMah = r
                    }
                    Regex("""wifi=([0-9]+(?:\.[0-9]+)?)""").find(afterColon)?.let {
                        val wf = it.groupValues[1].toDoubleOrNull() ?: 0.0
                        if (wf > 0.0) wifiMah = wf
                    }
                }
            }

            // 3. Checkin process line strictly for target UID: 9,<uid>,l,pr,<process>,<userMs>,<sysMs>,<fgMs>,<starts>
            if (uid > 0 && trimmed.contains(",pr,")) {
                val parts = trimmed.split(",")
                val prUid = parts.getOrNull(1)?.toIntOrNull()
                if (prUid == uid) {
                    val userMs = parts.getOrNull(5)?.toLongOrNull() ?: 0L
                    val sysMs = parts.getOrNull(6)?.toLongOrNull() ?: 0L
                    val fgMs = parts.getOrNull(7)?.toLongOrNull() ?: 0L
                    val cSec = (userMs + sysMs) / 1000L
                    val fSec = fgMs / 1000L
                    if (cSec > totalCpuSec) totalCpuSec = cSec
                    if (fSec > fgTimeSec) fgTimeSec = fSec
                }
            }

            // 4. CPU time extraction
            if (trimmed.startsWith("Total cpu time:") || trimmed.startsWith("CPU:") || trimmed.contains("cpu time:")) {
                val userMatch = Regex("""(?:u=|usr\s*[:=]?\s*|User:\s*)([0-9hmsd ]+)""").find(trimmed)
                val sysMatch = Regex("""(?:sys\s*[:=]?\s*|System:\s*)([0-9hmsd ]+)""").find(trimmed)
                val uSec = userMatch?.let { parseDurationSec(it.groupValues[1]) } ?: 0L
                val sSec = sysMatch?.let { parseDurationSec(it.groupValues[1]) } ?: 0L
                val cSec = uSec + sSec
                if (cSec > totalCpuSec) totalCpuSec = cSec
            }

            // 5. Foreground activity time
            if (trimmed.startsWith("Foreground activities:") || trimmed.startsWith("Foreground:") || trimmed.startsWith("Foreground for:") || trimmed.startsWith("Top:")) {
                val timeStr = trimmed.substringAfter(":").substringBefore("(").trim()
                val sec = parseDurationSec(timeStr)
                if (sec > fgTimeSec) fgTimeSec = sec
            }

            // 6. Background time
            if (trimmed.startsWith("Background:") || trimmed.startsWith("Background for:") || trimmed.startsWith("Background cpu time:")) {
                val timeStr = trimmed.substringAfter(":").trim()
                val sec = parseDurationSec(timeStr)
                if (sec > bgTimeSec) bgTimeSec = sec
            }

            // 7. Wakelocks
            if (trimmed.startsWith("Wake lock ") || trimmed.startsWith("Partial wakelocks:") || trimmed.startsWith("Wakelocks:") || trimmed.contains("wakelock")) {
                val timeMatch = Regex("([0-9]+h\\s*)?([0-9]+m\\s*)?([0-9]+s\\s*)?([0-9]+ms)?").find(trimmed.substringAfter(":"))
                if (timeMatch != null && timeMatch.value.isNotBlank()) {
                    val sec = parseDurationSec(timeMatch.value)
                    if (sec > wlTimeSec) wlTimeSec = sec
                }
            }

            // 8. Wakeups / Alarms
            if (trimmed.startsWith("Wakeups:") || trimmed.startsWith("Alarms:")) {
                val count = Regex("\\d+").find(trimmed.substringAfter(":"))?.value?.toIntOrNull() ?: 0
                if (count > wakeups) wakeups = count
            }
        }

        // Realistic energy modeling fallback if Android's power profile is disabled or empty in package dump
        val estimatedCpuMah = (totalCpuSec / 3600.0) * 80.0
        val estimatedWlMah = (wlTimeSec / 3600.0) * 15.0

        val effectiveBgTimeSec = maxOf(
            bgTimeSec,
            (totalCpuSec - fgTimeSec).coerceAtLeast(0L) + wlTimeSec
        )

        val sumComponents = cpuMah + wakelockMah + radioMah + wifiMah
        if (totalMah <= 0.0) {
            if (sumComponents > 0.0) {
                totalMah = sumComponents
            } else if (totalCpuSec > 0L) {
                totalMah = estimatedCpuMah + estimatedWlMah
                if (cpuMah <= 0.0) cpuMah = estimatedCpuMah
                if (wakelockMah <= 0.0) wakelockMah = estimatedWlMah
            }
        } else {
            if (sumComponents > totalMah) {
                totalMah = sumComponents
            }
            if (cpuMah <= 0.0 && totalCpuSec > 0L) {
                val remain = (totalMah - wakelockMah - radioMah - wifiMah).coerceAtLeast(0.0)
                cpuMah = if (remain > 0) remain else estimatedCpuMah.coerceAtMost(totalMah)
            }
        }

        // Attribution of components between foreground (screen active) and background (silent processes/notifications)
        val fgCpuRatio = if (fgTimeSec > 0L && totalCpuSec > 0L) {
            (fgTimeSec.toDouble() / maxOf(fgTimeSec, totalCpuSec).toDouble()).coerceIn(0.0, 1.0)
        } else if (fgTimeSec > 0L) {
            1.0
        } else {
            0.0
        }

        val fgCpuMah = cpuMah * fgCpuRatio
        val bgCpuMah = cpuMah * (1.0 - fgCpuRatio)

        val remainMah = (totalMah - cpuMah - wakelockMah).coerceAtLeast(0.0)
        val remainBg = if (fgTimeSec <= 0L) {
            remainMah
        } else if (effectiveBgTimeSec <= 0L) {
            0.0
        } else {
            val totalActive = (fgTimeSec + effectiveBgTimeSec).toDouble()
            remainMah * (effectiveBgTimeSec.toDouble() / totalActive).coerceIn(0.0, 1.0)
        }
        val remainFg = (remainMah - remainBg).coerceAtLeast(0.0)

        // Wakelocks happen while running in background, attributing strictly to background drain
        var fgMah = (fgCpuMah + remainFg).coerceAtLeast(0.0)
        var bgMah = (wakelockMah + bgCpuMah + remainBg).coerceAtLeast(0.0)

        // Ensure fgMah + bgMah == totalMah
        val computedTotal = fgMah + bgMah
        if (computedTotal > 0.0 && totalMah > 0.0) {
            val scale = totalMah / computedTotal
            fgMah *= scale
            bgMah = (totalMah - fgMah).coerceAtLeast(0.0)
        } else if (totalMah > 0.0) {
            if (fgTimeSec > 0L && effectiveBgTimeSec == 0L) {
                fgMah = totalMah
                bgMah = 0.0
            } else {
                bgMah = totalMah
                fgMah = 0.0
            }
        }

        val percentDrain = if (effectiveBatteryCapacity > 0) {
            (totalMah / effectiveBatteryCapacity) * 100.0
        } else 0.0

        val impact = when {
            totalMah > 50.0 || wlTimeSec > 600 || wakeups > 100 -> PowerImpactLevel.VERY_HIGH
            totalMah > 20.0 || wlTimeSec > 180 || wakeups > 30 -> PowerImpactLevel.HIGH
            totalMah > 5.0 || wlTimeSec > 30 || wakeups > 10 -> PowerImpactLevel.MEDIUM
            totalMah > 0.5 || wlTimeSec > 0 -> PowerImpactLevel.LOW
            else -> PowerImpactLevel.MINIMAL
        }

        return AppBatteryInspectionData(
            totalMah = totalMah,
            foregroundMah = fgMah,
            backgroundMah = bgMah,
            cpuMah = cpuMah,
            wakelockMah = wakelockMah,
            mobileRadioMah = radioMah,
            wifiMah = wifiMah,
            percentTotalDrain = percentDrain,
            wakelockTimeSec = wlTimeSec,
            foregroundTimeSec = fgTimeSec,
            backgroundTimeSec = effectiveBgTimeSec,
            wakeupAlarmsCount = wakeups,
            powerImpact = impact,
        )
    }

    private fun parseDurationSec(str: String): Long {
        if (str.isBlank()) return 0L
        var total = 0L
        Regex("(\\d+)\\s*d").find(str)?.groupValues?.get(1)?.toLongOrNull()?.let { total += it * 86400L }
        Regex("(\\d+)\\s*h").find(str)?.groupValues?.get(1)?.toLongOrNull()?.let { total += it * 3600L }
        Regex("(\\d+)\\s*m(?!s)").find(str)?.groupValues?.get(1)?.toLongOrNull()?.let { total += it * 60L }
        Regex("(\\d+)\\s*s").find(str)?.groupValues?.get(1)?.toLongOrNull()?.let { total += it }
        Regex("(\\d+)\\s*ms").find(str)?.groupValues?.get(1)?.toLongOrNull()?.let { if (it >= 500) total += 1L }
        return total
    }

    fun isPackageProcess(cmd: String, packageName: String): Boolean {
        val trimmed = cmd.trim()
        if (!trimmed.contains(packageName)) return false
        val tokens = trimmed.split(Regex("\\s+"))
        val firstToken = tokens.firstOrNull()?.substringAfterLast("/") ?: return false

        // Discard shell interpreters, system binaries, grep, and diagnostic command lines
        val ignoredCommands = setOf(
            "grep", "su", "sh", "bash", "toybox", "top", "ps", "pidof", "pgrep",
            "dumpsys", "cat", "echo", "tr", "kill", "logcat"
        )
        if (ignoredCommands.contains(firstToken.lowercase(Locale.ROOT))) {
            return false
        }

        val procName = firstToken.substringAfterLast("=").removeSurrounding("[", "]").removeSurrounding("(", ")")
        if (procName == packageName || procName.startsWith("$packageName:")) {
            return true
        }

        for (token in tokens) {
            if (token.startsWith("--nice-name=")) {
                val name = token.removePrefix("--nice-name=")
                if (name == packageName || name.startsWith("$packageName:")) {
                    return true
                }
            }
        }
        return false
    }

    fun parseTopOutput(
        text: String,
        packageName: String,
        extraPackageName: String? = null,
        targetUid: Int? = null,
        coresCount: Int = 1,
    ): List<ProcessDetail> {
        val list = mutableListOf<ProcessDetail>()
        val timeRegex = Regex("^\\d+:\\d+.*")
        val effectiveCores = coresCount.coerceAtLeast(1)
        text.lineSequence().forEach { line ->
            val tokens = line.trim().split(Regex("\\s+"))
            if (tokens.size >= 5) {
                val pid = tokens[0].toIntOrNull()
                val user = tokens.getOrNull(1) ?: "unknown"

                if ((targetUid == null || targetUid >= 10000) && (user == "root" || user == "0")) {
                    return@forEach
                }

                val timeIdx = tokens.indexOfFirst { timeRegex.matches(it) }

                val (cpu, mem, cmd) = if (timeIdx in 2..(tokens.size - 2)) {
                    val rawCpuVal = tokens[timeIdx - 2].replace("%", "").toDoubleOrNull()
                    val cpuVal = rawCpuVal?.let { (it / effectiveCores).coerceIn(0.0, 100.0) }
                    val memVal = tokens[timeIdx - 1].replace("%", "").toDoubleOrNull()
                    val cmdVal = tokens.drop(timeIdx + 1).joinToString(" ")
                    Triple(cpuVal, memVal, cmdVal)
                } else if (tokens.size >= 12) {
                    val rawCpuVal = tokens[8].replace("%", "").toDoubleOrNull()
                    val cpuVal = rawCpuVal?.let { (it / effectiveCores).coerceIn(0.0, 100.0) }
                    val memVal = tokens[9].replace("%", "").toDoubleOrNull()
                    val cmdVal = tokens.drop(11).joinToString(" ")
                    Triple(cpuVal, memVal, cmdVal)
                } else {
                    Triple(null, null, "")
                }

                val matchesApp = isPackageProcess(cmd, packageName) ||
                    (extraPackageName != null && isPackageProcess(cmd, extraPackageName))

                if (pid != null && cpu != null && matchesApp) {
                    list.add(
                        ProcessDetail(
                            pid = pid,
                            name = cmd.substringAfterLast("/").substringAfterLast(" "),
                            user = user,
                            cpuPercent = cpu,
                            memPercent = mem ?: 0.0,
                        )
                    )
                }
            }
        }
        return list
    }

    fun parsePsOutput(
        text: String,
        packageName: String,
        extraPackageName: String? = null,
        targetUid: Int? = null,
        coresCount: Int = 1,
    ): List<ProcessDetail> {
        val list = mutableListOf<ProcessDetail>()
        val effectiveCores = coresCount.coerceAtLeast(1)
        text.lineSequence().forEach { line ->
            val tokens = line.trim().split(Regex("\\s+"))
            if (tokens.size >= 5) {
                val pid = tokens[0].toIntOrNull()
                if (pid != null) {
                    val user = tokens.getOrNull(1) ?: "unknown"

                    if ((targetUid == null || targetUid >= 10000) && (user == "root" || user == "0")) {
                        return@forEach
                    }

                    val rawCpu = tokens.getOrNull(2)?.replace("%", "")?.toDoubleOrNull() ?: 0.0
                    val cpu = (rawCpu / effectiveCores).coerceIn(0.0, 100.0)
                    val mem = tokens.getOrNull(3)?.replace("%", "")?.toDoubleOrNull() ?: 0.0
                    val cmd = tokens.drop(4).joinToString(" ")
                    val matchesApp = isPackageProcess(cmd, packageName) ||
                        (extraPackageName != null && isPackageProcess(cmd, extraPackageName))
                    if (matchesApp) {
                        list.add(
                            ProcessDetail(
                                pid = pid,
                                name = cmd.substringAfterLast("/").substringAfterLast(" "),
                                user = user,
                                cpuPercent = cpu,
                                memPercent = mem,
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    fun parseSmaps(text: String): LongArray {
        var totalPss = 0L
        var dalvik = 0L
        var native = 0L
        var totalRss = 0L

        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            when {
                lower.startsWith("pss:") -> {
                    val num = Regex("\\d+").find(trimmed)?.value?.toLongOrNull() ?: 0L
                    totalPss += num
                }
                lower.startsWith("pss_anon:") || lower.startsWith("rssanon:") -> {
                    val num = Regex("\\d+").find(trimmed)?.value?.toLongOrNull() ?: 0L
                    dalvik += num
                }
                lower.startsWith("pss_file:") || lower.startsWith("rssfile:") -> {
                    val num = Regex("\\d+").find(trimmed)?.value?.toLongOrNull() ?: 0L
                    native += num
                }
                lower.startsWith("rss:") || lower.startsWith("vmrss:") -> {
                    val num = Regex("\\d+").find(trimmed)?.value?.toLongOrNull() ?: 0L
                    totalRss += num
                }
            }
        }
        if (totalPss == 0L && totalRss > 0L) {
            totalPss = totalRss
        }
        return longArrayOf(totalPss, dalvik, native, totalRss)
    }

    fun parseMeminfo(text: String): LongArray {
        val result = LongArray(4) { 0L }
        var multiProcessSum = 0L

        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            when {
                Regex("^([0-9,]+)\\s*k:\\s+", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) -> {
                    val match = Regex("^([0-9,]+)\\s*k:\\s+", RegexOption.IGNORE_CASE).find(trimmed)
                    val rawNum = match?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull() ?: 0L
                    multiProcessSum += rawNum
                }
                lower.startsWith("total pss:") || lower.startsWith("total:") || (lower.startsWith("total") && lower.contains("pss")) -> {
                    val numbers = Regex("\\d+").findAll(trimmed).map { it.value.toLong() }.toList()
                    if (numbers.isNotEmpty()) {
                        result[0] = numbers[0]
                    }
                }
                lower.contains("dalvik heap") || lower.contains("java heap") -> {
                    val numbers = Regex("\\d+").findAll(trimmed).map { it.value.toLong() }.toList()
                    if (numbers.isNotEmpty()) {
                        result[1] = numbers[0]
                    }
                }
                lower.contains("native heap") -> {
                    val numbers = Regex("\\d+").findAll(trimmed).map { it.value.toLong() }.toList()
                    if (numbers.isNotEmpty()) {
                        result[2] = numbers[0]
                    }
                }
                lower.contains("egl mtrack") || lower.contains("gl mtrack") || lower.contains("graphics") -> {
                    val numbers = Regex("\\d+").findAll(trimmed).map { it.value.toLong() }.toList()
                    if (numbers.isNotEmpty()) {
                        result[3] = (result[3] + numbers[0])
                    }
                }
            }
        }
        if (result[0] == 0L && multiProcessSum > 0L) {
            result[0] = multiProcessSum
        }
        return result
    }

    fun parseProcIo(text: String): Pair<Long, Long> {
        var totalRchar = 0L
        var totalWchar = 0L
        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("rchar:")) {
                totalRchar += trimmed.substringAfter("rchar:").trim().toLongOrNull() ?: 0L
            } else if (trimmed.startsWith("wchar:")) {
                totalWchar += trimmed.substringAfter("wchar:").trim().toLongOrNull() ?: 0L
            }
        }
        return Pair(totalRchar, totalWchar)
    }

    fun parseSocketBytes(text: String): Pair<Long, Long> {
        var totalRx = 0L
        var totalTx = 0L
        text.lineSequence().forEach { line ->
            val rxMatch = Regex("bytes_received:(\\d+)").find(line)
            if (rxMatch != null) {
                totalRx += rxMatch.groupValues[1].toLongOrNull() ?: 0L
            }
            val txMatch = Regex("(?:bytes_acked|bytes_sent):(\\d+)").find(line)
            if (txMatch != null) {
                totalTx += txMatch.groupValues[1].toLongOrNull() ?: 0L
            }
        }
        return Pair(totalRx, totalTx)
    }

    fun parseBpfUidStats(text: String, targetUid: Int): Pair<Long, Long> {
        var rxTotal = 0L
        var txTotal = 0L
        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val tokens = trimmed.split(Regex("\\s+"))
            if (tokens.size >= 5) {
                val uid = tokens[0].toIntOrNull()
                if (uid == targetUid) {
                    val rx = tokens[1].toLongOrNull() ?: 0L
                    val tx = tokens[3].toLongOrNull() ?: 0L
                    if (rx > 0L || tx > 0L) {
                        return Pair(rx, tx)
                    }
                }
            }
            if (tokens.size >= 8) {
                val tag = tokens[2]
                val uid = tokens[3].toIntOrNull()
                if (uid == targetUid && (tag == "0x0" || tag == "0")) {
                    rxTotal += tokens[5].toLongOrNull() ?: 0L
                    txTotal += tokens[7].toLongOrNull() ?: 0L
                }
            }
        }
        return Pair(rxTotal, txTotal)
    }

    fun parseQtaguidStats(text: String, targetUid: Int): Pair<Long, Long> {
        var totalRx = 0L
        var totalTx = 0L
        text.lineSequence().forEach { line ->
            val tokens = line.trim().split(Regex("\\s+"))
            if (tokens.size >= 8) {
                val tag = tokens[2]
                val uid = tokens[3].toIntOrNull()
                if (uid == targetUid && (tag == "0x0" || tag == "0")) {
                    totalRx += tokens[5].toLongOrNull() ?: 0L
                    totalTx += tokens[7].toLongOrNull() ?: 0L
                }
            }
        }
        return Pair(totalRx, totalTx)
    }

    fun parseNetstatsOutput(
        text: String,
        targetUid: Int,
        todayStartSec: Long = 0L,
        sevenDaysAgoSec: Long = 0L,
    ): NetBreakdown {
        var rxTotal = 0L
        var txTotal = 0L
        var rxToday = 0L
        var txToday = 0L
        var rx7Days = 0L
        var tx7Days = 0L
        var insideTargetUid = false
        val uidRegex = Regex("\\buid=$targetUid\\b")

        text.lineSequence().forEach { line ->
            if (line.contains("uid=")) {
                insideTargetUid = uidRegex.containsMatchIn(line)
            }
            if (insideTargetUid) {
                val isBaseTag = !line.contains("tag=") || line.contains("tag=0x0") || line.contains("tag=0 ")
                if (isBaseTag) {
                    val rxMatch = Regex("(?:rxBytes|rb)=(\\d+)").find(line)
                    val txMatch = Regex("(?:txBytes|tb)=(\\d+)").find(line)
                    val stMatch = Regex("st=(\\d+)").find(line)

                    val rx = rxMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val tx = txMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val st = stMatch?.groupValues?.get(1)?.toLongOrNull()

                    rxTotal += rx
                    txTotal += tx

                    if (st != null) {
                        if (todayStartSec > 0L && st >= todayStartSec) {
                            rxToday += rx
                            txToday += tx
                        }
                        if (sevenDaysAgoSec > 0L && st >= sevenDaysAgoSec) {
                            rx7Days += rx
                            tx7Days += tx
                        }
                    }
                }
            }
        }

        if (rxTotal == 0L && txTotal == 0L) {
            val (bpfRx, bpfTx) = parseBpfUidStats(text, targetUid)
            rxTotal = bpfRx
            txTotal = bpfTx
        }

        return NetBreakdown(
            rxTotal = rxTotal,
            txTotal = txTotal,
            rxToday = if (rxToday > 0L) rxToday else rxTotal,
            txToday = if (txToday > 0L) txToday else txTotal,
            rx7Days = if (rx7Days > 0L) rx7Days else rxTotal,
            tx7Days = if (tx7Days > 0L) tx7Days else txTotal,
        )
    }

    /**
     * Uses Android's native NetworkStatsManager system service to retrieve exact byte usage
     * (Wi-Fi + Mobile cellular) for any application UID within a time interval.
     */
    fun getNativeAppUsage(
        context: Context,
        uid: Int,
        startTimeMs: Long,
        endTimeMs: Long = System.currentTimeMillis(),
    ): Pair<Long, Long> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return Pair(0L, 0L)
        return runCatching {
            val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return Pair(0L, 0L)

            var rxTotal = 0L
            var txTotal = 0L

            // 1. Wi-Fi
            runCatching {
                @Suppress("DEPRECATION")
                val statsWifi = nsm.queryDetailsForUid(ConnectivityManager.TYPE_WIFI, null, startTimeMs, endTimeMs, uid)
                val bucket = NetworkStats.Bucket()
                while (statsWifi.hasNextBucket()) {
                    statsWifi.getNextBucket(bucket)
                    rxTotal += bucket.rxBytes
                    txTotal += bucket.txBytes
                }
                statsWifi.close()
            }

            // 2. Mobile Cellular
            runCatching {
                @Suppress("DEPRECATION")
                val statsMobile = nsm.queryDetailsForUid(ConnectivityManager.TYPE_MOBILE, null, startTimeMs, endTimeMs, uid)
                val bucket = NetworkStats.Bucket()
                while (statsMobile.hasNextBucket()) {
                    statsMobile.getNextBucket(bucket)
                    rxTotal += bucket.rxBytes
                    txTotal += bucket.txBytes
                }
                statsMobile.close()
            }

            Pair(rxTotal, txTotal)
        }.getOrDefault(Pair(0L, 0L))
    }

    fun isAppInForeground(activitiesText: String, packageName: String): Boolean {
        var foundFocusLine = false
        for (line in activitiesText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("mCurrentFocus") || trimmed.startsWith("mFocusedApp")) {
                foundFocusLine = true
                if (trimmed.contains("$packageName/") || trimmed.contains("$packageName}") || trimmed.contains(" $packageName ")) {
                    return true
                }
            }
        }
        if (foundFocusLine) return false

        for (line in activitiesText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("topResumedActivity=")) {
                return trimmed.contains("$packageName/")
            }
        }
        return false
    }

    private fun extractTopActivity(text: String, packageName: String): String? {
        text.lineSequence().forEach { line ->
            if (line.contains(packageName) && (line.contains("ActivityRecord") || line.contains("mResumedActivity") || line.contains("topResumedActivity"))) {
                val match = Regex("$packageName/([a-zA-Z0-9_.]+)").find(line)
                if (match != null) {
                    val component = match.groupValues[1]
                    return component.removePrefix(".")
                }
            }
        }
        return null
    }

    private fun extractServices(text: String, packageName: String): List<String> {
        val services = mutableListOf<String>()
        text.lineSequence().forEach { line ->
            if (line.contains("ServiceRecord{") && line.contains(packageName)) {
                val match = Regex("$packageName/([a-zA-Z0-9_.]+)").find(line)
                if (match != null) {
                    val simpleName = match.groupValues[1].removePrefix(".")
                    if (!services.contains(simpleName)) {
                        services.add(simpleName)
                    }
                }
            }
        }
        return services
    }

    fun parseConnections(text: String): List<NetworkConnection> {
        val connections = mutableListOf<NetworkConnection>()
        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("tcp") || trimmed.startsWith("udp")) {
                val parts = trimmed.split(Regex("\\s+"))
                if (parts.size >= 5) {
                    val proto = parts[0].uppercase(Locale.ROOT)
                    val secondPart = parts.getOrNull(1) ?: ""
                    val isSsFormat = secondPart.toIntOrNull() == null

                    val state: String
                    val local: String
                    val remote: String

                    if (isSsFormat) {
                        state = secondPart
                        local = parts.getOrNull(4) ?: ""
                        remote = parts.getOrNull(5) ?: ""
                    } else {
                        local = parts.getOrNull(3) ?: ""
                        remote = parts.getOrNull(4) ?: ""
                        state = parts.getOrNull(5) ?: "ESTABLISHED"
                    }

                    if (remote.isNotBlank() && remote != "*:*" && !remote.startsWith("0.0.0.0") && !remote.startsWith("[::]")) {
                        connections.add(
                            NetworkConnection(
                                protocol = proto,
                                localAddress = local,
                                remoteAddress = remote,
                                state = state,
                            )
                        )
                    }
                }
            }
        }
        return connections.take(15)
    }

    fun parsePermissions(packageInfo: PackageInfo?): List<AppPermissionItem> {
        if (packageInfo == null) return emptyList()
        val requested = packageInfo.requestedPermissions ?: return emptyList()
        val flags = packageInfo.requestedPermissionsFlags ?: IntArray(requested.size)

        return requested.indices.mapNotNull { i ->
            val permName = requested[i] ?: return@mapNotNull null
            val isGranted = if (flags.size > i) {
                (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            } else false

            val (friendlyLabel, isDangerous) = formatPermission(permName)
            if (isDangerous || permName.contains("INTERNET") || permName.contains("NETWORK") || permName.contains("WAKE_LOCK")) {
                AppPermissionItem(
                    permission = permName,
                    label = friendlyLabel,
                    isGranted = isGranted,
                    isDangerous = isDangerous,
                )
            } else null
        }.sortedWith(compareByDescending<AppPermissionItem> { it.isGranted }.thenByDescending { it.isDangerous })
    }

    fun formatPermission(perm: String?): Pair<String, Boolean> {
        if (perm.isNullOrBlank()) return "Desconhecido" to false
        return when {
            perm.endsWith(".CAMERA") -> "Câmera" to true
            perm.endsWith(".RECORD_AUDIO") -> "Microfone" to true
            perm.endsWith(".ACCESS_FINE_LOCATION") -> "Localização Precisa" to true
            perm.endsWith(".ACCESS_COARSE_LOCATION") -> "Localização Aproximada" to true
            perm.endsWith(".ACCESS_BACKGROUND_LOCATION") -> "Localização em Segundo Plano" to true
            perm.endsWith(".READ_CONTACTS") -> "Ler Contatos" to true
            perm.endsWith(".WRITE_CONTACTS") -> "Gravar Contatos" to true
            perm.endsWith(".READ_EXTERNAL_STORAGE") -> "Ler Armazenamento" to true
            perm.endsWith(".WRITE_EXTERNAL_STORAGE") -> "Gravar Armazenamento" to true
            perm.endsWith(".MANAGE_EXTERNAL_STORAGE") -> "Acesso Total aos Arquivos" to true
            perm.endsWith(".READ_MEDIA_IMAGES") -> "Ler Fotos" to true
            perm.endsWith(".READ_MEDIA_VIDEO") -> "Ler Vídeos" to true
            perm.endsWith(".READ_MEDIA_AUDIO") -> "Ler Áudios" to true
            perm.endsWith(".POST_NOTIFICATIONS") -> "Enviar Notificações" to true
            perm.endsWith(".READ_PHONE_STATE") -> "Estado do Telefone / IMEI" to true
            perm.endsWith(".CALL_PHONE") -> "Fazer Ligações" to true
            perm.endsWith(".READ_CALL_LOG") -> "Histórico de Chamadas" to true
            perm.endsWith(".SEND_SMS") -> "Enviar SMS" to true
            perm.endsWith(".RECEIVE_SMS") -> "Receber SMS" to true
            perm.endsWith(".BODY_SENSORS") -> "Sensores Corporais" to true
            perm.endsWith(".ACTIVITY_RECOGNITION") -> "Reconhecimento de Atividade Física" to true
            perm.endsWith(".BLUETOOTH_CONNECT") -> "Conectar via Bluetooth" to true
            perm.endsWith(".BLUETOOTH_SCAN") -> "Escanear Bluetooth" to true
            perm.endsWith(".INTERNET") -> "Acesso à Internet" to false
            perm.endsWith(".ACCESS_NETWORK_STATE") -> "Ver Estado da Rede" to false
            perm.endsWith(".WAKE_LOCK") -> "Impedir Hibernação" to false
            else -> perm.substringAfterLast(".") to false
        }
    }

    /**
     * Formats raw byte count into human-readable format (B, KB, MB, GB).
     */
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.size - 1)
        val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }

    /**
     * Formats bytes per second into human-readable transfer rate (e.g. "3.2 MB/s").
     */
    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0) return ""
        return "${formatBytes(bytesPerSec)}/s"
    }
}
