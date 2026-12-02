package com.ee.browser.feature.night

import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Page dark adaptation via WebView algorithmic darkening + CSS injection.
 */
class NightModeController {
    @Volatile
    var pageNightEnabled: Boolean = false

    fun applyPageNightIfNeeded(webView: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, pageNightEnabled)
            }
        }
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
              var s = document.getElementById('$STYLE_ID');
              if (!s) {
                s = document.createElement('style');
                s.id = '$STYLE_ID';
                (document.head || document.documentElement).appendChild(s);
              }
              s.textContent = `
                :root { color-scheme: dark !important; }
                html, body {
                  background-color: #121212 !important;
                  color: #e4e4e7 !important;
                }
                body, div, main, section, article, aside, header, footer, nav, ul, ol, li, table, tr, td, th, form, fieldset, dialog {
                  background-color: #121212 !important;
                  color: #e4e4e7 !important;
                  border-color: #2e3033 !important;
                }
                a, a * { color: #8ab4f8 !important; }
                input, textarea, select, button {
                  background-color: #1e2022 !important;
                  color: #e4e4e7 !important;
                  border-color: #3a3d40 !important;
                }
                img, video, canvas, picture {
                  background-color: transparent !important;
                  opacity: 0.92;
                }
                svg {
                  background-color: transparent !important;
                }
              `;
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
