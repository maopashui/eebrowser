package com.ee.browser.feature.adblock

import android.content.Context
import android.net.Uri
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight domain / path rule engine for WebView request interception.
 * Rules are one host or host-substring per line; lines starting with # are comments.
 */
class AdBlockEngine(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val blockedContains = ConcurrentHashMap.newKeySet<String>()
    private val loaded = AtomicBoolean(false)

    @Volatile
    var enabled: Boolean = true

    fun ensureLoaded() {
        if (loaded.get()) return
        synchronized(this) {
            if (loaded.get()) return
            loadFromAssets("adblock/hosts.txt")
            loaded.set(true)
        }
    }

    fun reloadRules() {
        synchronized(this) {
            blockedHosts.clear()
            blockedContains.clear()
            loadFromAssets("adblock/hosts.txt")
            loaded.set(true)
        }
    }

    fun ruleCount(): Int = blockedHosts.size + blockedContains.size

    fun shouldBlock(uri: Uri?): Boolean {
        if (!enabled || uri == null) return false
        ensureLoaded()
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        if (blockedHosts.contains(host)) return true
        if (blockedHosts.any { host == it || host.endsWith(".$it") }) return true
        val full = uri.toString().lowercase()
        return blockedContains.any { full.contains(it) }
    }

    private fun loadFromAssets(path: String) {
        runCatching {
            appContext.assets.open(path).bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    when {
                        line.startsWith("||") && line.endsWith("^") -> {
                            blockedHosts += line.removePrefix("||").removeSuffix("^").lowercase()
                        }
                        line.startsWith("||") -> {
                            blockedHosts += line.removePrefix("||").lowercase()
                        }
                        line.startsWith("*") -> {
                            blockedContains += line.trim('*').lowercase()
                        }
                        line.contains("/") -> {
                            blockedContains += line.lowercase()
                        }
                        else -> blockedHosts += line.lowercase()
                    }
                }
            }
        }
    }
}
