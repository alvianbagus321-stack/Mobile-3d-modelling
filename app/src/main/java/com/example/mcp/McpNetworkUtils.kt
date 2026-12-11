package com.example.mcp

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URLEncoder

data class HttpByteRange(
    val start: Long,
    val endInclusive: Long
) {
    val contentLength: Long get() = (endInclusive - start + 1L).coerceAtLeast(0L)
}

sealed interface HttpByteRangeResult {
    data object NoRange : HttpByteRangeResult
    data class Satisfiable(val range: HttpByteRange) : HttpByteRangeResult
    data object Unsatisfiable : HttpByteRangeResult
}

/**
 * Discovers the device's active local Wi-Fi / LAN IPv4 address for LAN MCP binding display,
 * and dynamically resolves external Tunnel/Reverse-Proxy or LAN download URLs from HTTP headers.
 */
object McpNetworkUtils {
    private val SAFE_HOST_REGEX = Regex("^[A-Za-z0-9.\\-:\\[\\]]+$")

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

    /**
     * Dynamically resolves the external Base URL (`scheme://host[:port]`) from the incoming
     * HTTP request headers in priority order:
     * 1. `X-Forwarded-Proto` + `X-Forwarded-Host` (for Cloudflare/ngrok/reverse-proxy tunnels)
     * 2. `Host` header + request scheme (`http://<LAN-IP>:8765` or `http://127.0.0.1:8765`)
     * 3. Fallback `http://<fallbackHost>:<fallbackPort>`
     */
    fun resolveBaseUrl(
        forwardedProto: String?,
        forwardedHost: String?,
        hostHeader: String?,
        requestScheme: String? = "http",
        fallbackHost: String = "127.0.0.1",
        fallbackPort: Int = McpServerState.DEFAULT_PORT
    ): String {
        val rawFwdHost = forwardedHost
            ?.split(',')
            ?.firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() && SAFE_HOST_REGEX.matches(it) }

        val rawHost = hostHeader
            ?.split(',')
            ?.firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() && SAFE_HOST_REGEX.matches(it) }

        val rawProto = forwardedProto
            ?.split(',')
            ?.firstOrNull()
            ?.trim()
            ?.lowercase()
            ?.takeIf { it == "http" || it == "https" }

        val fallbackScheme = requestScheme
            ?.trim()
            ?.lowercase()
            ?.takeIf { it == "http" || it == "https" }
            ?: "http"

        return when {
            rawFwdHost != null -> {
                val scheme = rawProto ?: if (
                    rawFwdHost.contains("trycloudflare.com", ignoreCase = true) ||
                    rawFwdHost.contains("ngrok", ignoreCase = true)
                ) "https" else fallbackScheme
                "$scheme://$rawFwdHost"
            }

            rawHost != null -> {
                val scheme = rawProto ?: fallbackScheme
                "$scheme://$rawHost"
            }

            else -> {
                val safeFallback = fallbackHost.trim().takeIf { it.isNotBlank() && SAFE_HOST_REGEX.matches(it) }
                    ?: "127.0.0.1"
                "http://$safeFallback:$fallbackPort"
            }
        }
    }

    fun buildDownloadUrl(
        baseUrl: String,
        exportId: String,
        filename: String,
        requireAuth: Boolean,
        bearerToken: String
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        val encodedFilename = URLEncoder.encode(filename, "UTF-8").replace("+", "%20")
        val plainUrl = "$cleanBase/exports/$exportId/$encodedFilename"
        return if (requireAuth && bearerToken.isNotBlank()) {
            val encodedToken = URLEncoder.encode(bearerToken, "UTF-8")
            "$plainUrl?token=$encodedToken"
        } else {
            plainUrl
        }
    }

    fun parseHttpByteRange(rangeHeader: String?, totalLength: Long): HttpByteRangeResult {
        if (rangeHeader.isNullOrBlank()) return HttpByteRangeResult.NoRange
        if (totalLength <= 0L) return HttpByteRangeResult.Unsatisfiable
        val trimmed = rangeHeader.trim()
        if (!trimmed.startsWith("bytes=", ignoreCase = true)) {
            return HttpByteRangeResult.NoRange
        }
        val spec = trimmed.substring(6).substringBefore(',').trim()
        val dashIdx = spec.indexOf('-')
        if (dashIdx < 0) return HttpByteRangeResult.Unsatisfiable

        val startStr = spec.substring(0, dashIdx).trim()
        val endStr = spec.substring(dashIdx + 1).trim()

        return if (startStr.isEmpty()) {
            // Suffix byte range: bytes=-<N>
            val suffix = endStr.toLongOrNull() ?: return HttpByteRangeResult.Unsatisfiable
            if (suffix <= 0L) return HttpByteRangeResult.Unsatisfiable
            val start = (totalLength - suffix).coerceAtLeast(0L)
            HttpByteRangeResult.Satisfiable(HttpByteRange(start, totalLength - 1L))
        } else {
            val start = startStr.toLongOrNull() ?: return HttpByteRangeResult.Unsatisfiable
            if (start < 0L || start >= totalLength) return HttpByteRangeResult.Unsatisfiable
            val end = if (endStr.isEmpty()) {
                totalLength - 1L
            } else {
                val parsedEnd = endStr.toLongOrNull() ?: return HttpByteRangeResult.Unsatisfiable
                parsedEnd.coerceAtMost(totalLength - 1L)
            }
            if (end < start) return HttpByteRangeResult.Unsatisfiable
            HttpByteRangeResult.Satisfiable(HttpByteRange(start, end))
        }
    }
}

