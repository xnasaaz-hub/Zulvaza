package com.zulvaza.sellercenter.data.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.ConnectionSpec
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Resolves IPv4 addresses ahead of IPv6 so mobile carriers and Android emulators with broken or
 * stalled AAAA routes connect immediately without false "no internet" timeouts.
 */
object Ipv4FirstDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        if (addresses.size <= 1) return addresses
        val ipv4 = addresses.filterIsInstance<Inet4Address>()
        val others = addresses.filter { it !is Inet4Address }
        return if (ipv4.isNotEmpty()) ipv4 + others else addresses
    }
}

/**
 * Tracks real server reachability confirmed by actual HTTP responses so transient ConnectivityManager
 * glitches never trap the user behind a false "No internet connection" banner.
 */
object NetworkReachability {
    private val lastReachableMs = AtomicLong(0L)
    private val _reachabilityEvents = MutableSharedFlow<Long>(extraBufferCapacity = 8)
    val reachabilityEvents: SharedFlow<Long> = _reachabilityEvents.asSharedFlow()

    fun markServerReachable() {
        val now = System.currentTimeMillis()
        lastReachableMs.set(now)
        _reachabilityEvents.tryEmit(now)
    }

    fun wasRecentlyReachable(withinMs: Long = 30_000L): Boolean {
        val last = lastReachableMs.get()
        return last > 0L && (System.currentTimeMillis() - last) <= withinMs
    }
}

object ZulvazaHttpClientFactory {
    fun create(
        connectTimeoutSec: Long = 20L,
        readTimeoutSec: Long = 45L,
        writeTimeoutSec: Long = 90L,
        pingIntervalSec: Long = 20L,
        followRedirects: Boolean = true
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .dns(Ipv4FirstDns)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSec, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(followRedirects)
            .followSslRedirects(followRedirects)
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
        if (pingIntervalSec > 0L) {
            builder.pingInterval(pingIntervalSec, TimeUnit.SECONDS)
        }
        return builder.build()
    }
}
