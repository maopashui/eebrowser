package com.ee.browser.feature.pagemode

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Text mode for novel-like pages: hide media, extract chapter text,
 * block ad taps, and auto-advance to the next page or chapter.
 */
class PageTextModeController {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var keepingUrlChange: Boolean = false
        private set

    private val clearKeepUrl = Runnable { keepingUrlChange = false }

    var onReaderNavigated: ((tabId: String, url: String, title: String) -> Unit)? = null
    var onHoldFrame: ((Bitmap?) -> Unit)? = null
    var captureHoldFrame: (() -> Bitmap?)? = null

    private val holdTimeout = Runnable { endHold() }

    fun bridgeFor(tabId: String): Bridge = Bridge(tabId)

    fun applySettings(webView: WebView) {
        webView.settings.loadsImagesAutomatically = !enabled
        webView.settings.blockNetworkImage = enabled
        webView.settings.javaScriptCanOpenWindowsAutomatically = !enabled
    }

    fun applyPageIfNeeded(webView: WebView) {
        applySettings(webView)
        webView.evaluateJavascript(
            if (enabled) NovelReaderScript.INJECT else NovelReaderScript.REMOVE,
            null,
        )
    }

    inner class Bridge(
        private val tabId: String,
    ) {
        @JavascriptInterface
        fun onReaderNavigated(url: String?, title: String?) {
            val nextUrl = url?.trim().orEmpty()
            if (nextUrl.isEmpty()) return
            val nextTitle = title?.trim().orEmpty()
            mainHandler.post {
                markKeepingUrlChange()
                onReaderNavigated?.invoke(tabId, nextUrl, nextTitle)
            }
        }

        @JavascriptInterface
        fun beginTransition() {
            val latch = CountDownLatch(1)
            mainHandler.post {
                startHold()
                latch.countDown()
            }
            runCatching { latch.await(350, TimeUnit.MILLISECONDS) }
        }

        @JavascriptInterface
        fun endTransition() {
            mainHandler.post { endHold() }
        }
    }

    fun markKeepingUrlChange() {
        keepingUrlChange = true
        mainHandler.removeCallbacks(clearKeepUrl)
        mainHandler.postDelayed(clearKeepUrl, 2_000L)
    }

    fun startHold() {
        markKeepingUrlChange()
        mainHandler.removeCallbacks(holdTimeout)
        onHoldFrame?.invoke(captureHoldFrame?.invoke())
        mainHandler.postDelayed(holdTimeout, 8_000L)
    }

    fun endHold() {
        mainHandler.removeCallbacks(holdTimeout)
        onHoldFrame?.invoke(null)
        mainHandler.removeCallbacks(clearKeepUrl)
        mainHandler.postDelayed(clearKeepUrl, 800L)
    }

    companion object {
        val COLLECT_IMAGES_JS = """
            (function(){
              var urls = [];
              var seen = {};
              function add(u){
                if (!u) return;
                u = String(u).trim();
                if (!u || u.indexOf('javascript:') === 0 || u.indexOf('blob:') === 0) return;
                if (seen[u]) return;
                seen[u] = 1;
                urls.push(u);
              }
              function tooSmall(img){
                var w = img.naturalWidth || img.width || 0;
                var h = img.naturalHeight || img.height || 0;
                return w > 0 && h > 0 && (w < 48 || h < 48);
              }
              document.querySelectorAll('img').forEach(function(img){
                if (tooSmall(img)) return;
                add(img.currentSrc || img.src);
              });
              document.querySelectorAll('a[href]').forEach(function(a){
                var href = a.href || '';
                if (/\.(png|jpe?g|gif|webp|bmp|avif)(\?|#|$)/i.test(href)) add(href);
              });
              return JSON.stringify(urls);
            })();
        """.trimIndent()
    }
}
