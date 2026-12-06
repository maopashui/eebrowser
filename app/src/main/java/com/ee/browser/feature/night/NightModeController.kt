package com.ee.browser.feature.night

import android.graphics.Color
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Page dark adaptation via WebView algorithmic darkening + CSS injection.
 *
 * Browser chrome stays near-black; page surfaces are forced to charcoal (not
 * pure black / leftover white). Text uses a gray scale for hierarchy.
 */
class NightModeController {
    @Volatile
    var pageNightEnabled: Boolean = false

    fun applyBaseSettings(webView: WebView) {
        webView.setBackgroundColor(if (pageNightEnabled) DARK_BG else Color.WHITE)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, pageNightEnabled)
            }
        }
    }

    fun applyPageNightIfNeeded(webView: WebView) {
        applyBaseSettings(webView)
        if (!pageNightEnabled) {
            webView.evaluateJavascript(REMOVE_SCRIPT, null)
            return
        }
        webView.evaluateJavascript(INJECT_SCRIPT, null)
    }

    companion object {
        /** Page canvas charcoal (matches CSS --ee-bg). */
        private const val DARK_BG = 0xFF1A1A1A.toInt()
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
                :root {
                  color-scheme: dark !important;
                  --ee-bg: #1a1a1a;
                  --ee-bg-raised: #222222;
                  --ee-bg-sunken: #141414;
                  --ee-fg: #e8eaed;
                  --ee-fg-secondary: #c4c7cc;
                  --ee-fg-muted: #9aa0a6;
                  --ee-fg-faint: #80868b;
                  --ee-border: #2e3033;
                  --ee-border-strong: #3c4043;
                  --ee-link: #8ab4f8;
                  --ee-link-visited: #c58af9;
                }
                html, body {
                  background-color: var(--ee-bg) !important;
                  color: var(--ee-fg) !important;
                }
                body, div, main, section, article, aside, header, footer, nav,
                ul, ol, li, table, thead, tbody, tr, td, th, form, fieldset,
                dialog, figure, figcaption, details, summary, menu {
                  background-color: var(--ee-bg) !important;
                  color: var(--ee-fg-secondary) !important;
                  border-color: var(--ee-border) !important;
                }
                /* Slightly raised panels / cards when sites use common cues. */
                [class*="card"], [class*="Card"], [class*="panel"], [class*="Panel"],
                [class*="modal"], [class*="Modal"], [class*="dialog"], [class*="Dialog"],
                [class*="popover"], [class*="menu"], [class*="Menu"],
                [class*="dropdown"], [class*="sheet"], [class*="Sheet"] {
                  background-color: var(--ee-bg-raised) !important;
                }
                h1, h2, h3, h4, h5, h6 {
                  color: var(--ee-fg) !important;
                  background-color: transparent !important;
                }
                p, span, label, legend, caption, figcaption, blockquote, pre, code, kbd {
                  color: var(--ee-fg-secondary) !important;
                  background-color: transparent !important;
                }
                small, time, .meta, [class*="muted"], [class*="secondary"],
                [class*="subtitle"], [class*="hint"], [class*="caption"],
                [class*="description"], [class*="helper"] {
                  color: var(--ee-fg-muted) !important;
                }
                strong, b, em {
                  color: var(--ee-fg) !important;
                }
                a, a * {
                  color: var(--ee-link) !important;
                  background-color: transparent !important;
                }
                a:visited, a:visited * {
                  color: var(--ee-link-visited) !important;
                }
                input, textarea, select {
                  background-color: var(--ee-bg-raised) !important;
                  background-image: none !important;
                  color: var(--ee-fg) !important;
                  border-color: var(--ee-border-strong) !important;
                }
                /*
                 * Soft action chips — dark analogue of typical light styles like
                 * linear-gradient(#fff, #ececec) + border #d4d4d4 + color #333.
                 * Must clear background-image or white gradients stay visible.
                 */
                button,
                input[type="submit"],
                input[type="button"],
                input[type="reset"],
                [role="button"] {
                  background-color: #2c2c2c !important;
                  background-image: linear-gradient(#3a3a3a, #2a2a2a) !important;
                  color: #c4c7cc !important;
                  border: 1px solid #3c4043 !important;
                  text-shadow: none !important;
                  box-shadow: none !important;
                }
                button:hover, button:focus,
                input[type="submit"]:hover, input[type="submit"]:focus,
                input[type="button"]:hover, input[type="button"]:focus,
                input[type="reset"]:hover, input[type="reset"]:focus {
                  background-color: #3a3a3a !important;
                  background-image: linear-gradient(#454545, #333333) !important;
                  color: #e8eaed !important;
                  border-color: #5f6368 !important;
                }
                button *, input[type="submit"] *, input[type="button"] *, input[type="reset"] * {
                  color: inherit !important;
                  background: transparent !important;
                }
                ::placeholder {
                  color: var(--ee-fg-faint) !important;
                }
                hr {
                  border-color: var(--ee-border) !important;
                  background-color: var(--ee-border) !important;
                }
                img, video, canvas, picture {
                  background-color: transparent !important;
                  opacity: 0.95;
                }
                svg {
                  background-color: transparent !important;
                }
                pre, code, kbd, samp {
                  background-color: var(--ee-bg-sunken) !important;
                  color: var(--ee-fg) !important;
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
