package com.ee.browser.feature.adblock

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import io.github.edsuns.adfilter.AdFilter
import io.github.edsuns.adfilter.DownloadState
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ad blocking backed by AdblockAndroid.
 * Filter lists are subscribed and refreshed over the network.
 */
class AdBlockEngine(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val started = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var autoUpdate: Boolean = true

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            runOnMain {
                val live = filterOrNull()?.viewModel?.isEnabled ?: return@runOnMain
                if (live.value != value) live.value = value
            }
        }

    fun ensureLoaded() {
        if (!started.compareAndSet(false, true)) {
            syncEnabled()
            return
        }
        runOnMain {
            AdFilter.create(appContext)
            syncEnabled()
            ensureSubscriptions()
            maybeUpdateSubscriptions()
        }
    }

    fun applyAutoUpdate(enabled: Boolean) {
        autoUpdate = enabled
        if (enabled && started.get()) {
            runOnMain { maybeUpdateSubscriptions() }
        }
    }

    fun setupWebView(webView: WebView) {
        runCatching { AdFilter.get().setupWebView(webView) }
    }

    fun intercept(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        if (!enabled || view == null || request == null) return null
        return runCatching {
            AdFilter.get().shouldIntercept(view, request).resourceResponse
        }.getOrNull()
    }

    fun performScript(view: WebView?, url: String?) {
        if (!enabled) return
        runCatching { AdFilter.get().performScript(view, url) }
    }

    fun updateSubscriptions() {
        runOnMain {
            AdFilter.create(appContext)
            ensureSubscriptions()
            downloadAll()
            prefs.edit().putLong(KEY_LAST_UPDATE, System.currentTimeMillis()).apply()
        }
    }

    fun ruleCount(): Int {
        val filters = filterOrNull()?.viewModel?.filters?.value ?: return 0
        return filters.values.sumOf { it.filtersCount.coerceAtLeast(0) }
    }

    private fun syncEnabled() {
        val live = filterOrNull()?.viewModel?.isEnabled ?: return
        if (live.value != enabled) live.value = enabled
    }

    private fun ensureSubscriptions() {
        val viewModel = AdFilter.get().viewModel
        val wantedUrls = SUBSCRIPTIONS.values.toSet()
        viewModel.filters.value?.values?.toList()
            ?.filter { it.url !in wantedUrls }
            ?.forEach { viewModel.removeFilter(it.id) }
        val existingUrls = viewModel.filters.value?.values?.map { it.url }?.toSet().orEmpty()
        SUBSCRIPTIONS.forEach { (name, url) ->
            if (url !in existingUrls) {
                val filter = viewModel.addFilter(name, url)
                viewModel.download(filter.id)
            } else {
                val filter = viewModel.filters.value?.values?.firstOrNull { it.url == url }
                if (filter != null &&
                    !filter.downloadState.isRunning &&
                    (!filter.hasDownloaded() || filter.downloadState == DownloadState.FAILED)
                ) {
                    viewModel.download(filter.id)
                }
            }
        }
    }

    private fun maybeUpdateSubscriptions() {
        if (!autoUpdate) return
        val last = prefs.getLong(KEY_LAST_UPDATE, 0L)
        val stale = last == 0L || System.currentTimeMillis() - last >= UPDATE_INTERVAL_MS
        if (!stale) return
        downloadAll()
        prefs.edit().putLong(KEY_LAST_UPDATE, System.currentTimeMillis()).apply()
    }

    private fun downloadAll() {
        val viewModel = AdFilter.get().viewModel
        viewModel.filters.value?.keys?.forEach { id ->
            viewModel.download(id)
        }
    }

    private fun filterOrNull(): AdFilter? = runCatching { AdFilter.get() }.getOrNull()

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val PREFS = "ee_adblock"
        private const val KEY_LAST_UPDATE = "last_update_ms"
        private const val UPDATE_INTERVAL_MS = 3L * 24 * 60 * 60 * 1000

        /** Community lists downloaded and refreshed by AdblockAndroid. */
        private val SUBSCRIPTIONS = linkedMapOf(
            "AdGuard Base" to "https://filters.adtidy.org/extension/chromium/filters/2_optimized.txt",
            "EasyPrivacy Lite" to "https://filters.adtidy.org/extension/chromium/filters/118_optimized.txt",
            "AdGuard Tracking Protection" to "https://filters.adtidy.org/extension/chromium/filters/3.txt",
            "AdGuard Chinese" to "https://filters.adtidy.org/extension/chromium/filters/224.txt",
        )
    }
}
