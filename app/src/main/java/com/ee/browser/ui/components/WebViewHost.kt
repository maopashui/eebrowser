package com.ee.browser.ui.components

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ee.browser.ui.theme.EeColor
import com.ee.browser.ui.theme.EeIcons
import com.ee.browser.ui.theme.EeShape
import com.ee.browser.ui.theme.EeSpacing
import com.ee.browser.ui.theme.EeTypography
import com.ee.browser.ui.theme.LocalEeStrings
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WebViewHost(
    webView: WebView,
    topBarVisible: Boolean = true,
    onSwipeBack: () -> Boolean = { false },
    onSwipeForward: () -> Boolean = { false },
    onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit = {},
    onPullRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var pullReady by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        AndroidView(
            factory = { context ->
                SwipeNavigationLayout(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { container ->
                container.topBarVisible = topBarVisible
                container.onSwipeBack = onSwipeBack
                container.onSwipeForward = onSwipeForward
                container.onScrollDirectionChanged = onScrollDirectionChanged
                container.onPullStateChanged = { offsetPx, ready ->
                    pullOffsetPx = offsetPx
                    pullReady = ready
                }
                container.onPullRefresh = onPullRefresh
                if (webView.parent === container) return@AndroidView
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.removeAllViews()
                container.addView(
                    webView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (pullOffsetPx > 1f) {
            val progress = (pullOffsetPx / 120f).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, (pullOffsetPx * 0.55f).roundToInt()) }
                    .alpha(progress.coerceAtLeast(0.25f))
                    .clip(EeShape.Lg)
                    .background(EeColor.Surface)
                    .border(EeSpacing.ThinBorder, EeColor.Hairline, EeShape.Lg)
                    .padding(horizontal = EeSpacing.Md, vertical = EeSpacing.Xs),
            ) {
                Icon(
                    imageVector = EeIcons.Refresh,
                    contentDescription = null,
                    tint = if (pullReady) EeColor.TextPrimary else EeColor.TextMuted,
                    modifier = Modifier
                        .size(15.dp)
                        .rotate(if (pullReady) 180f else progress * 150f),
                )
                Spacer(modifier = Modifier.width(EeSpacing.Xs))
                Text(
                    text = if (pullReady) str.releaseToRefresh else str.pullToRefresh,
                    style = EeTypography.bodySmall.copy(
                        color = if (pullReady) EeColor.TextPrimary else EeColor.TextMuted,
                    ),
                )
            }
        }
    }
}

/**
 * - Edge-only horizontal swipe (within 32dp of left/right edge) triggers back/forward,
 *   leaving center horizontal gestures to web page carousels/sliders/tables.
 * - Uses screen-space rawY + cooldown to report vertical scroll direction for the top bar,
 *   preventing feedback jitter when the top bar animates in/out.
 * - Pull-to-refresh only activates when the top bar is already visible, WebView is at top,
 *   and no inner scrollable DOM element under the touch point is scrolled down.
 */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var topBarVisible: Boolean = true
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit = {}
    var onPullStateChanged: (offsetPx: Float, ready: Boolean) -> Unit = { _, _ -> }
    var onPullRefresh: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val edgeZonePx = 32 * density
    private val triggerDistance = 64 * density
    private val verticalThreshold = 40 * density
    private val pullStartSlop = touchSlop * 2.5f
    private val pullTriggerDistance = 80 * density
    private val pullMaxDistance = 120 * density

    private var downX = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastScrollAnchorRawY = 0f
    private var lastTopBarToggleAt = 0L
    private var lastReportedScrollingDown: Boolean? = null

    private var edgeBackEligible = false
    private var edgeForwardEligible = false
    private var triggered = false

    private var pullAllowedForGesture = false
    private var innerScrolledDown = false
    private var pulling = false
    private var pullOffset = 0f

    private fun currentWebView(): WebView? = getChildAt(0) as? WebView

    private fun resetPull() {
        if (pulling || pullOffset > 0f) {
            pulling = false
            pullOffset = 0f
            onPullStateChanged(0f, false)
        }
    }

    private fun probeInnerScrollAt(webView: WebView, viewX: Float, viewY: Float) {
        val cssX = (viewX / density).roundToInt()
        val cssY = (viewY / density).roundToInt()
        val js = """
            (function(){
              if ((window.scrollY || document.documentElement.scrollTop || document.body.scrollTop || 0) > 2) return '1';
              var el = document.elementFromPoint($cssX, $cssY);
              while (el && el !== document.body && el !== document.documentElement) {
                if (el.scrollTop > 2) return '1';
                el = el.parentElement;
              }
              return '0';
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { res ->
            if (res == "\"1\"" || res == "1") {
                innerScrolledDown = true
                if (pulling) {
                    resetPull()
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downRawX = ev.rawX
                downRawY = ev.rawY
                lastScrollAnchorRawY = ev.rawY
                triggered = false
                edgeBackEligible = downX <= edgeZonePx
                edgeForwardEligible = width > 0 && downX >= width - edgeZonePx

                val wv = currentWebView()
                val atTop = wv != null && wv.scrollY == 0 && !wv.canScrollVertically(-1)
                innerScrolledDown = false
                // Only allow pull-to-refresh if top bar is already visible and page is at top.
                pullAllowedForGesture = topBarVisible && atTop
                if (pullAllowedForGesture && wv != null) {
                    probeInnerScrollAt(wv, ev.x, ev.y)
                }
                resetPull()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY

                // Pull-to-refresh: strict top check + inner DOM scroll check + vertical intent.
                if (pullAllowedForGesture && !innerScrolledDown && !triggered) {
                    val wv = currentWebView()
                    val atTopNow = wv != null && wv.scrollY == 0 && !wv.canScrollVertically(-1)
                    if (!pulling && atTopNow && dy > pullStartSlop && dy > abs(dx) * 2.0f) {
                        pulling = true
                        edgeBackEligible = false
                        edgeForwardEligible = false
                        val cancel = MotionEvent.obtain(ev).apply {
                            action = MotionEvent.ACTION_CANCEL
                        }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                    }
                    if (pulling) {
                        val rawPull = (dy - pullStartSlop) * 0.45f
                        if (rawPull <= 0f) {
                            pullOffset = 0f
                            onPullStateChanged(0f, false)
                        } else {
                            pullOffset = rawPull.coerceAtMost(pullMaxDistance)
                            onPullStateChanged(pullOffset, pullOffset >= pullTriggerDistance)
                        }
                        return true
                    }
                }

                // Vertical scroll direction using screen-space rawY so top bar animation
                // shifting the WebView container never causes feedback oscillation.
                val vDelta = ev.rawY - lastScrollAnchorRawY
                if (abs(vDelta) >= verticalThreshold && abs(dy) > abs(dx) * 1.4f) {
                    val scrollingDown = vDelta < 0
                    val now = SystemClock.uptimeMillis()
                    val wv = currentWebView()
                    val nearTop = (wv?.scrollY ?: 0) < (16 * density)
                    // Keep top bar visible while near the very top; apply cooldown against jitter.
                    val effectiveDown = if (scrollingDown && nearTop) false else scrollingDown
                    if (effectiveDown != lastReportedScrollingDown && now - lastTopBarToggleAt >= 260L) {
                        lastReportedScrollingDown = effectiveDown
                        lastTopBarToggleAt = now
                        onScrollDirectionChanged(effectiveDown)
                    }
                    lastScrollAnchorRawY = ev.rawY
                }

                // Edge-only horizontal swipe for back/forward.
                if ((edgeBackEligible || edgeForwardEligible) && !triggered) {
                    if (abs(dy) > touchSlop * 2 && abs(dy) > abs(dx)) {
                        edgeBackEligible = false
                        edgeForwardEligible = false
                    } else if (abs(dx) >= triggerDistance && abs(dx) > abs(dy) * 1.8f) {
                        val handled = when {
                            dx > 0 && edgeBackEligible -> onSwipeBack()
                            dx < 0 && edgeForwardEligible -> onSwipeForward()
                            else -> false
                        }
                        if (handled) {
                            triggered = true
                            edgeBackEligible = false
                            edgeForwardEligible = false
                            val cancel = MotionEvent.obtain(ev).apply {
                                action = MotionEvent.ACTION_CANCEL
                            }
                            super.dispatchTouchEvent(cancel)
                            cancel.recycle()
                            return true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                edgeBackEligible = false
                edgeForwardEligible = false
                pullAllowedForGesture = false
                if (pulling) {
                    val shouldRefresh = pullOffset >= pullTriggerDistance
                    resetPull()
                    if (shouldRefresh) {
                        onPullRefresh()
                    }
                    return true
                }
                if (triggered) {
                    triggered = false
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                edgeBackEligible = false
                edgeForwardEligible = false
                pullAllowedForGesture = false
                resetPull()
                if (triggered) {
                    triggered = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
