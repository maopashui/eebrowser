package com.ee.browser.feature.adblock

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray

/**
 * Injects the element picker and re-applies saved hide rules on later visits.
 */
class ElementMarkHelper(
    context: Context,
) {
    private val store = ElementMarkStore(context)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var pickerActive: Boolean = false
        private set

    var onMarked: (() -> Unit)? = null

    fun bridge(): Bridge = Bridge()

    fun applySavedMarks(webView: WebView, url: String?, privateSession: Boolean) {
        val selectors = store.selectorsFor(url ?: webView.url, privateSession)
        val payload = JSONArray(selectors).toString()
        webView.evaluateJavascript(
            """
            (function(sels){
              var id = 'ee-ad-mark-style';
              var old = document.getElementById(id);
              if (old) old.remove();
              if (!sels || !sels.length) return;
              var css = sels.map(function(s){
                return s + '{display:none!important;visibility:hidden!important;pointer-events:none!important;}';
              }).join('');
              var style = document.createElement('style');
              style.id = id;
              style.textContent = css;
              (document.documentElement || document.head).appendChild(style);
            })($payload);
            """.trimIndent(),
            null,
        )
    }

    fun startPicker(webView: WebView) {
        pickerActive = true
        webView.evaluateJavascript(PICKER_START, null)
    }

    fun stopPicker(webView: WebView?) {
        pickerActive = false
        pendingMark = null
        webView?.evaluateJavascript(PICKER_STOP, null)
    }

    fun markCount(url: String?, privateSession: Boolean): Int =
        store.countFor(url, privateSession)

    fun clearMarks(webView: WebView, url: String?, privateSession: Boolean) {
        val pageUrl = url ?: webView.url
        val selectors = store.selectorsFor(pageUrl, privateSession)
        store.clearHost(pageUrl, privateSession)
        val payload = JSONArray(selectors).toString()
        webView.evaluateJavascript(
            """
            (function(sels){
              var style = document.getElementById('ee-ad-mark-style');
              if (style) style.remove();
              (sels || []).forEach(function(s){
                try {
                  document.querySelectorAll(s).forEach(function(el){
                    el.style.removeProperty('display');
                    el.style.removeProperty('visibility');
                    el.style.removeProperty('pointer-events');
                    el.style.removeProperty('outline');
                    el.style.removeProperty('outline-offset');
                  });
                } catch (e) {}
              });
            })($payload);
            """.trimIndent(),
            null,
        )
        webView.reload()
    }

    inner class Bridge {
        @JavascriptInterface
        fun onMarked(selector: String?) {
            val rule = selector?.trim().orEmpty()
            if (rule.isEmpty()) return
            mainHandler.post {
                if (!pickerActive) return@post
                val callback = pendingMark
                callback?.invoke(rule)
                onMarked?.invoke()
            }
        }
    }

    fun bindPending(webView: WebView, privateSession: Boolean) {
        val pageUrl = webView.url
        pendingMark = { selector ->
            val url = webView.url ?: pageUrl
            store.add(url, selector, privateSession)
            applySavedMarks(webView, url, privateSession)
        }
    }

    @Volatile
    private var pendingMark: ((String) -> Unit)? = null

    companion object {
        private val PICKER_START = """
            (function(){
              if (window.__eeAdPickerStop) window.__eeAdPickerStop();
              window.__eeAdPickerOn = true;
              var last = null;
              var lastOutline = '';
              var lastOffset = '';
              var downX = 0, downY = 0, moved = false, downTarget = null;
              var handledAt = 0;
              function restore(){
                if (!last) return;
                last.style.outline = lastOutline;
                last.style.outlineOffset = lastOffset;
                last = null;
              }
              function highlight(el){
                if (!el || el === last) return;
                restore();
                last = el;
                lastOutline = el.style.outline;
                lastOffset = el.style.outlineOffset;
                el.style.outline = '2px solid #E11D48';
                el.style.outlineOffset = '1px';
              }
              function cssEscape(s){
                if (window.CSS && CSS.escape) return CSS.escape(s);
                return String(s).replace(/[^a-zA-Z0-9_-]/g, function(ch){ return '\\\\' + ch; });
              }
              function selectorOf(el){
                if (!el || el.nodeType !== 1) return '';
                if (el.id) {
                  var idSel = '#' + cssEscape(el.id);
                  try { if (document.querySelectorAll(idSel).length === 1) return idSel; } catch (e) {}
                }
                var parts = [];
                var node = el;
                while (node && node.nodeType === 1 && node !== document.documentElement) {
                  var part = node.tagName.toLowerCase();
                  if (node.id) {
                    parts.unshift('#' + cssEscape(node.id));
                    break;
                  }
                  var parent = node.parentElement;
                  if (parent) {
                    var same = [];
                    for (var i = 0; i < parent.children.length; i++) {
                      if (parent.children[i].tagName === node.tagName) same.push(parent.children[i]);
                    }
                    if (same.length > 1) part += ':nth-of-type(' + (same.indexOf(node) + 1) + ')';
                  }
                  parts.unshift(part);
                  node = parent;
                }
                return parts.join(' > ');
              }
              function targetFrom(ev){
                var t = ev.target;
                if (t && t.nodeType !== 1) t = t.parentElement;
                if (!t || t === document.documentElement || t === document.body) return null;
                return t;
              }
              function swallow(ev){
                if (!ev) return;
                ev.preventDefault();
                ev.stopPropagation();
                if (ev.stopImmediatePropagation) ev.stopImmediatePropagation();
              }
              function markEl(t, ev){
                if (!window.__eeAdPickerOn || !t) return;
                if (Date.now() - handledAt < 800) {
                  swallow(ev);
                  return;
                }
                swallow(ev);
                restore();
                var sel = selectorOf(t);
                if (!sel) return;
                t.style.setProperty('display', 'none', 'important');
                handledAt = Date.now();
                try {
                  if (window.EeAdMark) window.EeAdMark.onMarked(sel);
                  else if (typeof EeAdMark !== 'undefined') EeAdMark.onMarked(sel);
                } catch (e) {}
              }
              window.__eeAdPickerDown = function(ev){
                if (!window.__eeAdPickerOn) return;
                var t = targetFrom(ev);
                downTarget = t;
                downX = ev.clientX || (ev.touches && ev.touches[0] && ev.touches[0].clientX) || 0;
                downY = ev.clientY || (ev.touches && ev.touches[0] && ev.touches[0].clientY) || 0;
                moved = false;
                if (t) highlight(t);
              };
              window.__eeAdPickerMove = function(ev){
                var x = ev.clientX || (ev.touches && ev.touches[0] && ev.touches[0].clientX) || 0;
                var y = ev.clientY || (ev.touches && ev.touches[0] && ev.touches[0].clientY) || 0;
                if (Math.abs(x - downX) > 12 || Math.abs(y - downY) > 12) moved = true;
                var t = targetFrom(ev);
                if (t) highlight(t);
              };
              window.__eeAdPickerUp = function(ev){
                if (!window.__eeAdPickerOn || moved) return;
                var t = targetFrom(ev) || downTarget;
                markEl(t, ev);
              };
              window.__eeAdPickerClick = function(ev){
                if (!window.__eeAdPickerOn) return;
                if (Date.now() - handledAt < 800) {
                  swallow(ev);
                  return;
                }
                markEl(targetFrom(ev), ev);
              };
              window.__eeAdPickerStop = function(){
                window.__eeAdPickerOn = false;
                restore();
                document.removeEventListener('pointerdown', window.__eeAdPickerDown, true);
                document.removeEventListener('pointermove', window.__eeAdPickerMove, true);
                document.removeEventListener('pointerup', window.__eeAdPickerUp, true);
                document.removeEventListener('touchstart', window.__eeAdPickerDown, true);
                document.removeEventListener('touchmove', window.__eeAdPickerMove, true);
                document.removeEventListener('touchend', window.__eeAdPickerUp, true);
                document.removeEventListener('mousemove', window.__eeAdPickerMove, true);
                document.removeEventListener('click', window.__eeAdPickerClick, true);
              };
              document.addEventListener('pointerdown', window.__eeAdPickerDown, true);
              document.addEventListener('pointermove', window.__eeAdPickerMove, true);
              document.addEventListener('pointerup', window.__eeAdPickerUp, true);
              document.addEventListener('touchstart', window.__eeAdPickerDown, true);
              document.addEventListener('touchmove', window.__eeAdPickerMove, true);
              document.addEventListener('touchend', window.__eeAdPickerUp, true);
              document.addEventListener('mousemove', window.__eeAdPickerMove, true);
              document.addEventListener('click', window.__eeAdPickerClick, true);
            })();
        """.trimIndent()

        private val PICKER_STOP = """
            (function(){
              if (window.__eeAdPickerStop) window.__eeAdPickerStop();
              else window.__eeAdPickerOn = false;
            })();
        """.trimIndent()
    }
}
