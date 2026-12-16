// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

/**
 * When a favorite shows on the home screen (#233): only while a VPN is up, a given Bluetooth
 * device is connected, or the phone is on a given Wi-Fi network. A favorite can have several,
 * and shows while any one holds. Each is a short line of text, so a rule the launcher no longer
 * understands reads back as none.
 */
sealed interface ContextRule {
    data object Vpn : ContextRule
    data object AnyBluetooth : ContextRule
    data class Bluetooth(val address: String, val name: String) : ContextRule
    data class Wifi(val ssid: String) : ContextRule

    fun encode(): String = when (this) {
        Vpn -> "vpn"
        AnyBluetooth -> "bt:*"
        is Bluetooth -> "bt:$address\t$name"
        is Wifi -> "wifi:$ssid"
    }

    fun holds(state: ContextState): Boolean = when (this) {
        Vpn -> state.vpn
        AnyBluetooth -> state.bluetooth.isNotEmpty()
        is Bluetooth -> state.bluetooth.any { it.equals(address, ignoreCase = true) }
        is Wifi -> state.ssid != null && state.ssid == ssid
    }

    companion object {
        fun parse(raw: String?): ContextRule? = when {
            raw == null -> null
            raw == "vpn" -> Vpn
            raw == "bt:*" -> AnyBluetooth
            raw.startsWith("bt:") -> raw.removePrefix("bt:").split('\t', limit = 2).let { parts ->
                parts[0].takeIf { it.isNotBlank() }?.let { Bluetooth(it, parts.getOrNull(1) ?: it) }
            }
            raw.startsWith("wifi:") -> raw.removePrefix("wifi:").takeIf { it.isNotEmpty() }?.let(::Wifi)
            else -> null
        }

        /** Several rules stored together, one per line; a single old-style rule reads as one. */
        fun parseAll(raw: String?): List<ContextRule> =
            raw?.split('\n')?.mapNotNull(::parse)?.distinct().orEmpty()

        fun encodeAll(rules: Collection<ContextRule>): String = rules.distinct().joinToString("\n") { it.encode() }
    }
}

/** What the phone is connected to right now, as far as the rules in use need to know. */
data class ContextState(
    val vpn: Boolean = false,
    /** Addresses of the Bluetooth devices connected right now. */
    val bluetooth: Set<String> = emptySet(),
    /** The Wi-Fi network's name, or null when not on Wi-Fi or Android won't say. */
    val ssid: String? = null,
)

/** Turns Android's quoted, sometimes placeholder SSID into a plain name, or null. */
internal fun cleanSsid(raw: String?): String? {
    if (raw.isNullOrBlank() || raw == "<unknown ssid>") return null
    return raw.removeSurrounding("\"").takeIf { it.isNotBlank() }
}
