package com.ee.browser.core.webview

import android.net.Uri
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebView
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks recent taps on video / play controls so a following main-frame navigation
 * (typical ad interstitial) can open in a new tab instead of replacing the player.
 */
object VideoNavHelper {
    private const val GESTURE_WINDOW_MS = 2_500L
    private val lastGestureAt = ConcurrentHashMap<String, Long>()

    fun bridgeFor(tabId: String): Bridge = Bridge(tabId)

    fun installHooks(webView: WebView) {
        webView.evaluateJavascript(
            """
            (function(){
              if (window.__eeVideoNavHookInstalled) return;
              window.__eeVideoNavHookInstalled = true;
              var mark = function(){
                try { if (window.EeVideoNav) window.EeVideoNav.mark(); } catch(e) {}
              };
              var hit = function(t){
                if (!t || !t.closest) return false;
                return !!t.closest(
                  'video, .vjs-big-play-button, .ytp-large-play-button,' +
                  'button[class*="play"], [class*="play-btn"], [class*="playBtn"],' +
                  '[class*="PlayButton"], [aria-label*="播放"], [aria-label*="play"],' +
                  '[aria-label*="Play"], [class*="btn-play"], [class*="playbutton"]'
                );
              };
              document.addEventListener('click', function(ev){
                if (hit(ev.target)) mark();
              }, true);
              document.addEventListener('touchend', function(ev){
                if (hit(ev.target)) mark();
              }, true);
            })();
            """.trimIndent(),
            null,
        )
    }

    fun hasRecentGesture(tabId: String): Boolean {
        val at = lastGestureAt[tabId] ?: return false
        return SystemClock.elapsedRealtime() - at < GESTURE_WINDOW_MS
    }

    fun consumeRecentGesture(tabId: String): Boolean {
        val ok = hasRecentGesture(tabId)
        lastGestureAt.remove(tabId)
        return ok
    }

    fun clear(tabId: String) {
        lastGestureAt.remove(tabId)
    }

    fun hostsDiffer(currentUrl: String?, nextUri: Uri): Boolean {
        val curHost = runCatching { Uri.parse(currentUrl.orEmpty()).host }.getOrNull()
            ?.lowercase()
            ?.removePrefix("www.")
            .orEmpty()
        val nextHost = nextUri.host?.lowercase()?.removePrefix("www.").orEmpty()
        if (curHost.isEmpty() || nextHost.isEmpty()) return false
        return curHost != nextHost
    }

    class Bridge(private val tabId: String) {
        @JavascriptInterface
        fun mark() {
            lastGestureAt[tabId] = SystemClock.elapsedRealtime()
        }
    }
}
