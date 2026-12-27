package com.ee.browser.ui.components

import android.content.Context
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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

/**
 * Hosts the tab [WebView] with pull-to-refresh and edge swipe back/forward.
 */
@Composable
fun WebViewHost(
    webView: WebView,
    onSwipeBack: () -> Boolean = { false },
    onSwipeForward: () -> Boolean = { false },
    onPullRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var pullReady by remember { mutableStateOf(false) }

    val onSwipeBackUpdated = rememberUpdatedState(onSwipeBack)
    val onSwipeForwardUpdated = rememberUpdatedState(onSwipeForward)
    val onPullRefreshUpdated = rememberUpdatedState(onPullRefresh)

    Box(modifier = modifier.clipToBounds()) {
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
                container.onSwipeBack = { onSwipeBackUpdated.value() }
                container.onSwipeForward = { onSwipeForwardUpdated.value() }
                container.onPullStateChanged = { offsetPx, ready ->
                    pullOffsetPx = offsetPx
                    pullReady = ready
                }
                container.onPullRefresh = { onPullRefreshUpdated.value() }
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

/** Edge swipe + pull-to-refresh around a single WebView child. */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onPullStateChanged: (offsetPx: Float, ready: Boolean) -> Unit = { _, _ -> }
    var onPullRefresh: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val edgeZonePx = 32 * density
    private val triggerDistance = 64 * density
    private val pullStartSlop = touchSlop * 2.5f
    private val pullTriggerDistance = 80 * density
    private val pullMaxDistance = 120 * density
    private val midPageScrollSlop = (80f * density).coerceAtLeast(1f)

    private var downX = 0f
    private var downRawY = 0f
    private var sentCancelToChild = false
    private var edgeBackEligible = false
    private var edgeForwardEligible = false
    private var triggered = false
    private var fingerDown = false

    private var pullArmed = false
    private var pullBlocked = false
    private var innerScrolledDown = false
    private var pulling = false
    private var pullOffset = 0f
    private var pullDownRawY = 0f
    private var multiTouch = false

    private fun currentWebView(): WebView? = getChildAt(0) as? WebView

    private fun handleWebScroll(scrollY: Int) {
        if (fingerDown && scrollY > 1) {
            pullBlocked = true
            pullArmed = false
            if (pulling) resetPull()
        }
    }

    private fun pageAtTop(): Boolean {
        val wv = currentWebView() ?: return true
        return wv.scrollY <= 1 && !wv.canScrollVertically(-1)
    }

    private fun inMidPageTouchFastPath(): Boolean {
        if (pulling) return false
        if (edgeBackEligible || edgeForwardEligible) return false
        val scrollY = currentWebView()?.scrollY ?: return false
        return scrollY > midPageScrollSlop
    }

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
                pullBlocked = true
                pullArmed = false
                if (pulling) resetPull()
            }
        }
    }

    private fun canPullRefreshNow(): Boolean {
        return pullArmed &&
            !pullBlocked &&
            !innerScrolledDown &&
            !triggered &&
            pageAtTop()
    }

    private fun updatePullFromFinger(totalPullDy: Float) {
        if (totalPullDy <= pullStartSlop) {
            if (pulling) resetPull()
            return
        }
        if (!pulling) {
            pulling = true
            edgeBackEligible = false
            edgeForwardEligible = false
        }
        val rawPull = (totalPullDy - pullStartSlop) * 0.45f
        pullOffset = rawPull.coerceIn(0f, pullMaxDistance)
        onPullStateChanged(pullOffset, pullOffset >= pullTriggerDistance)
    }

    private fun cancelChildTouch(ev: MotionEvent) {
        if (sentCancelToChild) return
        sentCancelToChild = true
        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    private fun resumeChildTouch(ev: MotionEvent) {
        if (!sentCancelToChild) return
        sentCancelToChild = false
        val down = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_DOWN }
        super.dispatchTouchEvent(down)
        down.recycle()
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        (child as? WebView)?.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            handleWebScroll(scrollY)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downRawY = ev.rawY
                pullDownRawY = ev.rawY
                fingerDown = true
                sentCancelToChild = false
                triggered = false
                multiTouch = false
                edgeBackEligible = downX <= edgeZonePx
                edgeForwardEligible = width > 0 && downX >= width - edgeZonePx

                val wv = currentWebView()
                val atTop = pageAtTop()
                innerScrolledDown = false
                pullArmed = atTop
                pullBlocked = !atTop
                if (pullArmed && wv != null) {
                    probeInnerScrollAt(wv, ev.x, ev.y)
                }
                resetPull()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Pinch-zoom belongs to the page; stop pull / edge-swipe from stealing it.
                multiTouch = true
                edgeBackEligible = false
                edgeForwardEligible = false
                pullArmed = false
                pullBlocked = true
                if (pulling) {
                    resetPull()
                    resumeChildTouch(ev)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (multiTouch || ev.pointerCount > 1) {
                    return super.dispatchTouchEvent(ev)
                }
                if (inMidPageTouchFastPath()) {
                    return super.dispatchTouchEvent(ev)
                }

                val totalDx = ev.x - downX
                val totalDy = ev.rawY - downRawY

                if (pulling) {
                    val pullDy = ev.rawY - pullDownRawY
                    updatePullFromFinger(pullDy)
                    if (pulling) {
                        cancelChildTouch(ev)
                        return true
                    }
                    pullDownRawY = ev.rawY
                    resumeChildTouch(ev)
                }

                val fromAnchor = ev.rawY - pullDownRawY
                if (canPullRefreshNow() &&
                    fromAnchor > pullStartSlop &&
                    fromAnchor > abs(ev.x - downX) * 2.0f
                ) {
                    updatePullFromFinger(fromAnchor)
                    if (pulling) {
                        cancelChildTouch(ev)
                        return true
                    }
                }

                if ((edgeBackEligible || edgeForwardEligible) && !triggered) {
                    if (abs(totalDy) > touchSlop * 2 && abs(totalDy) > abs(totalDx)) {
                        edgeBackEligible = false
                        edgeForwardEligible = false
                    } else if (abs(totalDx) >= triggerDistance && abs(totalDx) > abs(totalDy) * 1.8f) {
                        val handled = when {
                            totalDx > 0 && edgeBackEligible -> onSwipeBack()
                            totalDx < 0 && edgeForwardEligible -> onSwipeForward()
                            else -> false
                        }
                        if (handled) {
                            triggered = true
                            edgeBackEligible = false
                            edgeForwardEligible = false
                            cancelChildTouch(ev)
                            return true
                        }
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (ev.pointerCount <= 2) {
                    multiTouch = false
                }
            }
            MotionEvent.ACTION_UP -> {
                fingerDown = false
                multiTouch = false
                edgeBackEligible = false
                edgeForwardEligible = false
                pullArmed = false
                pullBlocked = false

                if (pulling) {
                    val shouldRefresh = pullOffset >= pullTriggerDistance
                    resetPull()
                    if (shouldRefresh) onPullRefresh()
                    return true
                }
                if (triggered) {
                    triggered = false
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                fingerDown = false
                multiTouch = false
                edgeBackEligible = false
                edgeForwardEligible = false
                pullArmed = false
                pullBlocked = false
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
