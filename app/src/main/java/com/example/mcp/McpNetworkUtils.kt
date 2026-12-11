package com.example.mcp

import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Discovers the device's active local Wi-Fi / LAN IPv4 address for LAN MCP binding display.
 */
object McpNetworkUtils {
    fun getLocalWifiIpAddress(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()

            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val ifaceName = iface.name.lowercase()
                val priority = when {
                    ifaceName.startsWith("wlan") -> 1
                    ifaceName.startsWith("wifi") -> 2
                    ifaceName.startsWith("eth") -> 3
                    ifaceName.startsWith("ap") -> 4
                    else -> 10
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        val isPrivate = addr.isSiteLocalAddress ||
                            host.startsWith("192.168.") ||
                            host.startsWith("10.") ||
                            host.startsWith("172.")
                        val finalPriority = if (isPrivate) priority else priority + 20
                        candidates += finalPriority to host
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        }.getOrNull()
    }
}
