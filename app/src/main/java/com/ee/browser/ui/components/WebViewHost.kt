package com.ee.browser.ui.components

import android.content.Context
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
 * Detects horizontal swipe gestures on WebView to trigger back (swipe right)
 * and forward (swipe left) navigation, reports vertical scroll direction
 * for auto-hiding the top address bar, and supports pull-to-refresh when
 * the page is already at the top (scrollY == 0).
 */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit = {}
    var onPullStateChanged: (offsetPx: Float, ready: Boolean) -> Unit = { _, _ -> }
    var onPullRefresh: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val triggerDistance = 64 * density
    private val verticalThreshold = 24 * density
    private val pullTriggerDistance = 72 * density
    private val pullMaxDistance = 112 * density

    private var downX = 0f
    private var downY = 0f
    private var lastScrollAnchorY = 0f
    private var trackingHorizontal = false
    private var triggered = false

    private var startedAtTop = false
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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastScrollAnchorY = ev.y
                trackingHorizontal = true
                triggered = false
                startedAtTop = (currentWebView()?.scrollY ?: 0) == 0
                resetPull()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY

                // Pull-to-refresh: only when gesture started at scrollY == 0 and finger pulls down.
                if (startedAtTop && !triggered) {
                    val atTopNow = (currentWebView()?.scrollY ?: 0) == 0
                    if (!pulling && atTopNow && dy > touchSlop && dy > abs(dx) * 1.3f) {
                        pulling = true
                        trackingHorizontal = false
                        val cancel = MotionEvent.obtain(ev).apply {
                            action = MotionEvent.ACTION_CANCEL
                        }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                    }
                    if (pulling) {
                        val rawPull = (dy - touchSlop) * 0.48f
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

                // Vertical scroll direction for top bar auto-hide:
                // Finger moving up (ev.y < lastScrollAnchorY) => page scrolls down => hide top bar.
                // Finger moving down (ev.y > lastScrollAnchorY) => page scrolls up => show top bar.
                val vDelta = ev.y - lastScrollAnchorY
                if (abs(vDelta) >= verticalThreshold && abs(dy) > abs(dx)) {
                    onScrollDirectionChanged(vDelta < 0)
                    lastScrollAnchorY = ev.y
                }

                if (trackingHorizontal && !triggered) {
                    if (abs(dy) > touchSlop * 2 && abs(dy) > abs(dx)) {
                        trackingHorizontal = false
                    } else if (abs(dx) >= triggerDistance && abs(dx) > abs(dy) * 1.8f) {
                        val handled = if (dx > 0) onSwipeBack() else onSwipeForward()
                        if (handled) {
                            triggered = true
                            trackingHorizontal = false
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
                trackingHorizontal = false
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
                trackingHorizontal = false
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
