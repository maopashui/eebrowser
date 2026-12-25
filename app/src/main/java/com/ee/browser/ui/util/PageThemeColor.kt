package com.ee.browser.ui.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.webkit.WebView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class ChromeTone(
    val background: Color,
    val content: Color,
    val muted: Color,
) {
    val isLight: Boolean get() = background.luminance() >= 0.55f
}

fun colorsNear(a: Color, b: Color, threshold: Float = 0.03f): Boolean {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return dr * dr + dg * dg + db * db < threshold * threshold
}

fun chromeToneFor(background: Color): ChromeTone {
    val light = background.luminance() >= 0.55f
    return if (light) {
        ChromeTone(
            background = background,
            content = Color(0xFF1F2328),
            muted = Color(0xFF5F6670),
        )
    } else {
        ChromeTone(
            background = background,
            content = Color(0xFFF2F4F7),
            muted = Color(0xFFC5CAD1),
        )
    }
}

object PageThemeColor {
    private val mainHandler = Handler(Looper.getMainLooper())

    const val THEME_JS: String = """
(function(){
  function cssToHex(input){
    if(!input) return '';
    try{
      var c=document.createElement('canvas');
      c.width=c.height=1;
      var ctx=c.getContext('2d');
      if(!ctx) return '';
      ctx.clearRect(0,0,1,1);
      ctx.fillStyle='#000000';
      ctx.fillStyle=String(input).trim();
      ctx.fillRect(0,0,1,1);
      var d=ctx.getImageData(0,0,1,1).data;
      if(d[3]<16) return '';
      function h(n){return ('0'+n.toString(16)).slice(-2);}
      return '#'+h(d[0])+h(d[1])+h(d[2]);
    }catch(e){ return ''; }
  }
  function bg(el){
    if(!el) return '';
    try{ return cssToHex(getComputedStyle(el).backgroundColor); }catch(e){ return ''; }
  }
  var reader=document.getElementById('ee-novel-reader');
  if(reader){
    var rh=bg(reader);
    if(rh) return rh;
  }
  var metas=document.querySelectorAll('meta[name="theme-color"]');
  for(var i=0;i<metas.length;i++){
    var m=metas[i];
    var media=m.getAttribute('media');
    if(media){
      try{ if(!window.matchMedia(media).matches) continue; }catch(e){}
    }
    var hex=cssToHex(m.getAttribute('content')||'');
    if(hex) return hex;
  }
  return '';
})()
"""

    const val BODY_BG_JS: String = """
(function(){
  function cssToHex(input){
    if(!input) return '';
    try{
      var c=document.createElement('canvas');
      c.width=c.height=1;
      var ctx=c.getContext('2d');
      if(!ctx) return '';
      ctx.fillStyle='#000000';
      ctx.fillStyle=String(input).trim();
      ctx.fillRect(0,0,1,1);
      var d=ctx.getImageData(0,0,1,1).data;
      if(d[3]<16) return '';
      function h(n){return ('0'+n.toString(16)).slice(-2);}
      return '#'+h(d[0])+h(d[1])+h(d[2]);
    }catch(e){ return ''; }
  }
  function bg(el){
    if(!el) return '';
    try{ return cssToHex(getComputedStyle(el).backgroundColor); }catch(e){ return ''; }
  }
  return bg(document.body)||bg(document.documentElement)||'';
})()
"""

    suspend fun read(window: Window?, webView: WebView): Color? {
        val declared = evaluateColor(webView, THEME_JS)
        if (declared != null) return declared
        val dominant = sampleDominantColor(window, webView)
        if (dominant != null) return dominant
        return evaluateColor(webView, BODY_BG_JS)
    }

    private suspend fun evaluateColor(webView: WebView, script: String): Color? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                webView.evaluateJavascript(script) { raw ->
                    if (cont.isActive) cont.resume(parseJsColor(raw))
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    fun parseJsColor(raw: String?): Color? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val hex = raw.trim().removeSurrounding("\"")
        if (hex.length != 7 || hex[0] != '#') return null
        return runCatching {
            Color(android.graphics.Color.parseColor(hex))
        }.getOrNull()
    }

    private suspend fun sampleDominantColor(window: Window?, webView: WebView): Color? {
        if (webView.visibility != View.VISIBLE) return null
        val width = webView.width
        val height = webView.height
        if (width <= 8 || height <= 8) return null
        val captured = captureWebView(window, webView) ?: return null
        return withContext(Dispatchers.Default) {
            try {
                dominantColor(captured)
            } finally {
                captured.recycle()
            }
        }
    }

    private suspend fun captureWebView(window: Window?, webView: WebView): Bitmap? {
        val width = webView.width
        val height = webView.height
        val full = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val copied = if (window != null) {
            val loc = IntArray(2)
            webView.getLocationInWindow(loc)
            val rect = Rect(loc[0], loc[1], loc[0] + width, loc[1] + height)
            suspendCancellableCoroutine { cont ->
                runCatching {
                    PixelCopy.request(window, rect, full, { result ->
                        if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
                    }, mainHandler)
                }.onFailure {
                    if (cont.isActive) cont.resume(false)
                }
            }
        } else {
            false
        }
        if (!copied) {
            val drawn = runCatching {
                webView.draw(Canvas(full))
                true
            }.getOrDefault(false)
            if (!drawn) {
                full.recycle()
                return null
            }
        }
        val targetW = 72
        val targetH = (height * targetW / width.toFloat()).toInt().coerceAtLeast(24)
        val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
        if (scaled != full) full.recycle()
        return scaled
    }

    private fun dominantColor(bitmap: Bitmap): Color? {
        val counts = HashMap<Int, Int>(256)
        val sumR = HashMap<Int, Long>(256)
        val sumG = HashMap<Int, Long>(256)
        val sumB = HashMap<Int, Long>(256)
        var bestKey = 0
        var bestCount = 0
        var seen = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                if ((pixel ushr 24) < 24) continue
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                val next = (counts[key] ?: 0) + 1
                counts[key] = next
                sumR[key] = (sumR[key] ?: 0L) + r
                sumG[key] = (sumG[key] ?: 0L) + g
                sumB[key] = (sumB[key] ?: 0L) + b
                seen++
                if (next > bestCount) {
                    bestCount = next
                    bestKey = key
                }
            }
        }
        if (seen == 0 || bestCount == 0) return null
        return Color(
            red = ((sumR[bestKey] ?: 0L) / bestCount).toInt(),
            green = ((sumG[bestKey] ?: 0L) / bestCount).toInt(),
            blue = ((sumB[bestKey] ?: 0L) / bestCount).toInt(),
        )
    }
}
