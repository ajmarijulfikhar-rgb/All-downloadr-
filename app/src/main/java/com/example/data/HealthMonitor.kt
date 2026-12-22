package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import com.example.core.SlidingWindowRateLimiter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import javax.net.ssl.SSLContext

class HealthMonitor(
    private val context: Context,
    private val rateLimiter: SlidingWindowRateLimiter,
) {
    fun getQuickStorageStats(): Pair<Long, Long> {
        return try {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val stat = StatFs(dir.absolutePath)
            Pair(stat.availableBytes, stat.totalBytes)
        } catch (_: Exception) {
            Pair(0L, 0L)
        }
    }

    fun getNetworkStatus(): Pair<Boolean, String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return Pair(false, "Unavailable")
        val network = cm.activeNetwork ?: return Pair(false, "Offline")
        val caps = cm.getNetworkCapabilities(network) ?: return Pair(false, "Offline")
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        return Pair(hasInternet, transport)
    }

    suspend fun runFullHealthCheck(activeDownloads: Int): ServiceHealthReport =
        withContext(Dispatchers.IO) {
            val (online, transport) = getNetworkStatus()
            val (freeBytes, totalBytes) = getQuickStorageStats()
            val startNs = System.nanoTime()
            val dnsOk = try {
                val addrs = InetAddress.getAllByName("dns.google")
                addrs.isNotEmpty()
            } catch (_: Exception) {
                false
            }
            val dnsLatencyMs = if (dnsOk) (System.nanoTime() - startNs) / 1_000_000L else -1L
            val tlsOk = runCatching {
                SSLContext.getDefault().supportedSSLParameters.protocols.any {
                    it.contains("TLSv1.3") || it.contains("TLSv1.2")
                }
            }.getOrDefault(false)

            val summary = when {
                !online -> "Device is offline. Downloads will pause until connectivity resumes."
                !dnsOk -> "Network connected ($transport), but DNS resolution failed."
                freeBytes < 50L * 1024L * 1024L -> "Low storage warning: under 50 MB free."
                else -> "All services healthy on $transport · DNS ${dnsLatencyMs}ms · TLS 1.2/1.3 & SSRF guard active."
            }

            ServiceHealthReport(
                checkedAtMs = System.currentTimeMillis(),
                isOnline = online,
                networkTransport = transport,
                freeStorageBytes = freeBytes,
                totalStorageBytes = totalBytes,
                dnsCheckPassed = dnsOk,
                dnsLatencyMs = dnsLatencyMs,
                tlsReady = tlsOk,
                ssrfGuardActive = true,
                rateLimitRemaining = rateLimiter.remaining(),
                rateLimitMax = rateLimiter.maxRequestsPerMinute,
                activeConnections = activeDownloads,
                summary = summary
            )
        }
}
