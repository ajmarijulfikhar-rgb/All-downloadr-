package com.example.core

import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale

sealed interface UrlValidationResult {
    data class Valid(val normalizedUrl: String, val host: String, val scheme: String) : UrlValidationResult
    data class Invalid(val reason: String) : UrlValidationResult
}

object UrlSecurityValidator {
    private const val MAX_URL_LENGTH = 2048

    private val URL_REGEX = Regex(
        """https?://[^\s"'<>\]\)]+""",
        RegexOption.IGNORE_CASE
    )

    private val BLOCKED_HOST_SUFFIXES = listOf(
        ".local",
        ".localhost",
        ".internal",
        ".home.arpa",
    )

    private val BLOCKED_EXACT_HOSTS = setOf(
        "localhost",
        "localhost.localdomain",
        "metadata.google.internal",
        "metadata",
        "0.0.0.0",
        "::",
        "::1",
    )

    private val INVALID_FILENAME_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

    fun validate(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("Please enter a media URL.")
        }
        if (trimmed.length > MAX_URL_LENGTH) {
            return UrlValidationResult.Invalid("URL exceeds maximum allowed length ($MAX_URL_LENGTH characters).")
        }
        if (trimmed.any { it.isWhitespace() || it.code < 32 }) {
            return UrlValidationResult.Invalid("URL contains invalid whitespace or control characters.")
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid("Malformed URL syntax.")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
            ?: return UrlValidationResult.Invalid("URL must start with https:// or http://")

        if (scheme != "https" && scheme != "http") {
            return UrlValidationResult.Invalid("Only https:// and http:// links are permitted for security.")
        }

        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return UrlValidationResult.Invalid("URLs with embedded credentials are blocked for security.")
        }

        val rawHost = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
            ?: return UrlValidationResult.Invalid("URL is missing a valid hostname.")

        if (rawHost.isBlank() || isBlockedHostName(rawHost)) {
            return UrlValidationResult.Invalid("Private, loopback, or internal hosts are blocked (SSRF protection).")
        }

        val port = uri.port
        if (port != -1 && port !in listOf(80, 443, 8080, 8443)) {
            return UrlValidationResult.Invalid("Non-standard port ($port) is blocked for security.")
        }

        val literalIp = parseIpLiteralOrNull(rawHost)
        if (literalIp != null && isDisallowedIpAddress(literalIp)) {
            return UrlValidationResult.Invalid("Private or reserved IP addresses are blocked (SSRF protection).")
        }

        return UrlValidationResult.Valid(
            normalizedUrl = uri.toString(),
            host = rawHost,
            scheme = scheme
        )
    }

    fun isBlockedHostName(host: String): Boolean {
        val h = host.lowercase(Locale.ROOT).trim().removeSurrounding("[", "]").trimEnd('.')
        if (h in BLOCKED_EXACT_HOSTS) return true
        if (BLOCKED_HOST_SUFFIXES.any { h.endsWith(it) }) return true
        // Reject integer/hex/octal obfuscated IPv4 like 2130706433 or 0x7f000001
        if (h.matches(Regex("""^\d+$""")) || h.matches(Regex("""^0x[0-9a-f]+$"""))) return true
        return false
    }

    fun isDisallowedIpAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        val bytes = address.address
        if (address is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            // 0.0.0.0/8, 10.0.0.0/8, 100.64.0.0/10 (CGNAT), 127.0.0.0/8,
            // 169.254.0.0/16 (link-local / cloud metadata), 172.16.0.0/12,
            // 192.0.0.0/24, 192.168.0.0/16, 198.18.0.0/15, 224.0.0.0/4+
            return b0 == 0 ||
                b0 == 10 ||
                b0 == 127 ||
                (b0 == 100 && b1 in 64..127) ||
                (b0 == 169 && b1 == 254) ||
                (b0 == 172 && b1 in 16..31) ||
                (b0 == 192 && b1 == 0 && b2 == 0) ||
                (b0 == 192 && b1 == 168) ||
                (b0 == 198 && b1 in 18..19) ||
                b0 >= 224
        }
        if (address is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // Unique local fc00::/7
            if ((b0 and 0xFE) == 0xFC) return true
            // Link-local fe80::/10
            if (b0 == 0xFE && (b1 and 0xC0) == 0x80) return true
            // IPv4-mapped ::ffff:a.b.c.d
            val isV4Mapped = (0..9).all { bytes[it].toInt() == 0 } &&
                (bytes[10].toInt() and 0xFF) == 0xFF &&
                (bytes[11].toInt() and 0xFF) == 0xFF
            if (isV4Mapped) {
                val mapped = bytes.copyOfRange(12, 16)
                val v4 = InetAddress.getByAddress(mapped)
                return isDisallowedIpAddress(v4)
            }
        }
        return false
    }

    private fun parseIpLiteralOrNull(host: String): InetAddress? {
        val cleaned = host.removeSurrounding("[", "]")
        val looksLikeIp = cleaned.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$""")) || cleaned.contains(':')
        if (!looksLikeIp) return null
        return try {
            InetAddress.getByName(cleaned)
        } catch (_: Exception) {
            null
        }
    }

    fun extractValidUrlsFromText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return URL_REGEX.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', '!', '?') }
            .filter { validate(it) is UrlValidationResult.Valid }
            .distinct()
            .toList()
    }

    /**
     * Redacts query parameters, fragments, and long paths so diagnostics logs never retain private tokens or URLs.
     */
    fun redactForLogs(rawUrl: String): String {
        return try {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: "unknown"
            val host = uri.host?.lowercase(Locale.ROOT) ?: "unknown-host"
            val hasQuery = !uri.rawQuery.isNullOrEmpty()
            if (hasQuery) "$scheme://$host/[redacted?params]" else "$scheme://$host/[path]"
        } catch (_: Exception) {
            "[invalid-url]"
        }
    }

    fun sanitizeFileName(rawName: String, fallbackExtension: String = "bin"): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(INVALID_FILENAME_CHARS, "_")
            .trim()
            .trim('.')
            .take(80)
        val ext = fallbackExtension.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]"""), "")
            .ifBlank { "bin" }
        return when {
            base.isBlank() -> "ajmeri_media_${System.currentTimeMillis()}.$ext"
            base.contains('.') -> base
            else -> "$base.$ext"
        }
    }

    /**
     * Custom OkHttp Dns that rejects any host resolving to loopback, private, link-local, or reserved IPs.
     */
    val safeDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (isBlockedHostName(hostname)) {
                throw UnknownHostException("Blocked internal host: $hostname")
            }
            val addresses = Dns.SYSTEM.lookup(hostname)
            if (addresses.isEmpty()) {
                throw UnknownHostException("No addresses resolved for $hostname")
            }
            val safe = addresses.filterNot { isDisallowedIpAddress(it) }
            if (safe.isEmpty()) {
                throw UnknownHostException("Resolved address blocked by SSRF guard: $hostname")
            }
            return safe
        }
    }

    /**
     * Custom OkHttp interceptor that validates redirect Location targets before following.
     */
    val redirectSafetyInterceptor: Interceptor = Interceptor { chain ->
        val response: Response = chain.proceed(chain.request())
        val location = response.header("Location")
        if (response.isRedirect && !location.isNullOrBlank()) {
            val resolved = response.request.url.resolve(location)
                ?: run {
                    response.close()
                    throw IOException("Blocked malformed redirect target.")
                }
            val check = validate(resolved.toString())
            if (check is UrlValidationResult.Invalid) {
                response.close()
                throw IOException("Redirect blocked: ${check.reason}")
            }
        }
        response
    }
}
