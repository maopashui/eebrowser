package com.ee.browser.feature.lanshare

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

object LanAddress {
    fun ipv4(context: Context): String? {
        val fromActive = activeNetworkIpv4(context)
        if (!fromActive.isNullOrBlank()) return fromActive
        return interfaceIpv4()
    }

    private fun activeNetworkIpv4(context: Context): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(network) ?: return null
        val wifiOrEth = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        if (!wifiOrEth) return null
        val props = cm.getLinkProperties(network) ?: return null
        return props.linkAddresses
            .mapNotNull { it.address as? Inet4Address }
            .firstOrNull { !it.isLoopbackAddress && !it.isAnyLocalAddress }
            ?.hostAddress
    }

    private fun interfaceIpv4(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull()
            ?: return null
        val preferred = interfaces.filter { iface ->
            iface.isUp && !iface.isLoopback && (
                iface.name.startsWith("wlan") ||
                    iface.name.startsWith("ap") ||
                    iface.name.startsWith("eth")
                )
        }
        val candidates = preferred.ifEmpty {
            interfaces.filter { it.isUp && !it.isLoopback }
        }
        for (iface in candidates) {
            val address = iface.inetAddresses.toList()
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            if (address != null) return address.hostAddress
        }
        return null
    }
}
