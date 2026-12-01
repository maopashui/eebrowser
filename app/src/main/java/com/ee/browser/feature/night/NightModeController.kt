package com.ee.browser.feature.night

import android.webkit.WebView

/**
 * Page dark adaptation via CSS injection — not a global invert filter.
 */
class NightModeController {
    @Volatile
    var pageNightEnabled: Boolean = false

    fun applyPageNightIfNeeded(webView: WebView) {
        if (!pageNightEnabled) {
            webView.evaluateJavascript(REMOVE_SCRIPT, null)
            return
        }
        webView.evaluateJavascript(INJECT_SCRIPT, null)
    }

    companion object {
        private const val STYLE_ID = "ee-night-style"

        private val INJECT_SCRIPT = """
            (function() {
              if (document.getElementById('$STYLE_ID')) return;
              var s = document.createElement('style');
              s.id = '$STYLE_ID';
              s.textContent = `
                :root { color-scheme: dark; }
                html, body {
                  background-color: #121212 !important;
                  color: #e8e8e8 !important;
                }
                body * {
                  border-color: #3a3a3a !important;
                }
                a { color: #8ab4f8 !important; }
                input, textarea, select, button {
                  background-color: #1e1e1e !important;
                  color: #e8e8e8 !important;
                }
                img, video, canvas, svg {
                  opacity: 0.92;
                }
                [style*="background-color: white"],
                [style*="background-color:#fff"],
                [style*="background-color: #fff"],
                [style*="background: white"],
                [style*="background:#fff"] {
                  background-color: #1a1a1a !important;
                }
              `;
              (document.head || document.documentElement).appendChild(s);
            })();
        """.trimIndent()

        private val REMOVE_SCRIPT = """
            (function() {
              var s = document.getElementById('$STYLE_ID');
              if (s) s.remove();
            })();
        """.trimIndent()
    }
}
