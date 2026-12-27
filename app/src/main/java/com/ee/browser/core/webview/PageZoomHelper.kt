package com.ee.browser.core.webview

import android.webkit.WebView

/**
 * Re-enable pinch zoom on pages that lock the viewport with
 * `user-scalable=no` or `maximum-scale=1`.
 */
object PageZoomHelper {
    fun enable(webView: WebView) {
        webView.evaluateJavascript(SCRIPT, null)
    }

    private const val SCRIPT = """
        (function(){
          if (window.__eeForceZoomInstalled) {
            if (window.__eeForceZoomApply) window.__eeForceZoomApply();
            return;
          }
          window.__eeForceZoomInstalled = true;

          function locked(content){
            var c = content || '';
            if (/user-scalable\s*=\s*(no|0|false)/i.test(c)) return true;
            var m = c.match(/maximum-scale\s*=\s*([0-9.]+)/i);
            return !!(m && parseFloat(m[1]) <= 1);
          }

          function unlock(content){
            var parts = String(content || '').split(',');
            var map = {};
            var order = [];
            for (var i = 0; i < parts.length; i++) {
              var raw = parts[i].trim();
              if (!raw) continue;
              var eq = raw.indexOf('=');
              var key = (eq >= 0 ? raw.slice(0, eq) : raw).trim().toLowerCase();
              var val = eq >= 0 ? raw.slice(eq + 1).trim() : '';
              if (!map.hasOwnProperty(key)) order.push(key);
              map[key] = val;
            }
            map['user-scalable'] = 'yes';
            var max = parseFloat(map['maximum-scale'] || '0');
            if (!max || max < 5) map['maximum-scale'] = '5.0';
            if (!map['minimum-scale']) map['minimum-scale'] = '0.25';
            if (order.indexOf('user-scalable') < 0) order.push('user-scalable');
            if (order.indexOf('maximum-scale') < 0) order.push('maximum-scale');
            if (order.indexOf('minimum-scale') < 0) order.push('minimum-scale');
            return order.map(function(k){
              return map[k] ? (k + '=' + map[k]) : k;
            }).join(', ');
          }

          function apply(){
            var metas = document.getElementsByTagName('meta');
            for (var i = 0; i < metas.length; i++) {
              var meta = metas[i];
              var name = (meta.getAttribute('name') || '').toLowerCase();
              if (name !== 'viewport') continue;
              var content = meta.getAttribute('content') || '';
              if (!locked(content)) continue;
              var next = unlock(content);
              if (next !== content) meta.setAttribute('content', next);
            }
          }

          window.__eeForceZoomApply = apply;
          apply();

          var obs = new MutationObserver(apply);
          var root = document.documentElement || document;
          obs.observe(root, {
            childList: true,
            subtree: true,
            attributes: true,
            attributeFilter: ['content', 'name']
          });
        })();
    """
}
