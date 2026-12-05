package com.ee.browser.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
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
    barHeightPx: Float,
    topBarCollapsePx: Float = 0f,
    onTopBarCollapsePx: (Float) -> Unit = {},
    onSwipeBack: () -> Boolean = { false },
    onSwipeForward: () -> Boolean = { false },
    onPullRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val str = LocalEeStrings.current
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var pullReady by remember { mutableStateOf(false) }
    val safeBarHeight = barHeightPx.coerceAtLeast(1f)
    val collapse = topBarCollapsePx.coerceIn(0f, safeBarHeight)
    val topBarVisible = collapse < safeBarHeight * 0.35f
    // Fixed layout size: WebView only translates with the bar (one rigid unit).
    val webTranslationY = (safeBarHeight - collapse).coerceAtLeast(0f)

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
                container.barHeightPx = safeBarHeight
                container.syncCollapseFromUi(collapse)
                container.topBarVisible = topBarVisible
                container.onTopBarCollapsePx = onTopBarCollapsePx
                container.onSwipeBack = onSwipeBack
                container.onSwipeForward = onSwipeForward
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
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = webTranslationY },
        )

        if (pullOffsetPx > 1f) {
            val progress = (pullOffsetPx / 120f).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer { translationY = webTranslationY }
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
 * Top chrome collapse synced with page scroll (1:1, no midpoint snap):
 * - Touches go to the WebView first so in-page lists can scroll immediately.
 * - Main-document scroll-down is converted into bar collapse (scroll undone) until
 *   the bar is fully hidden; then the page scrolls normally.
 * - At page top, finger-down expands the bar 1:1; release leaves it where it is.
 * - Mid-page fast fling toward top can still reveal the bar.
 */
private class SwipeNavigationLayout(context: Context) : FrameLayout(context) {
    var barHeightPx: Float = 0f
    var topBarVisible: Boolean = true
    var onTopBarCollapsePx: (Float) -> Unit = {}
    var onSwipeBack: () -> Boolean = { false }
    var onSwipeForward: () -> Boolean = { false }
    var onPullStateChanged: (offsetPx: Float, ready: Boolean) -> Unit = { _, _ -> }
    var onPullRefresh: () -> Unit = {}

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val edgeZonePx = 32 * density
    private val triggerDistance = 64 * density
    /** Finger flicked toward page top (positive yVelocity) on a long page. */
    private val flingRevealVelocity = 900 * density
    /** Start revealing while still clearly moving — not near a full stop. */
    private val revealWhileMovingPx = 1600 * density
    private val pullStartSlop = touchSlop * 2.5f
    private val pullTriggerDistance = 80 * density
    private val pullMaxDistance = 120 * density

    private var downX = 0f
    private var downRawY = 0f
    private var lastRawY = 0f
    private var collapsePx = 0f
    private var collapseAnimator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null

    private var drivingExpand = false
    private var sentCancelToChild = false
    private var edgeBackEligible = false
    private var edgeForwardEligible = false
    private var triggered = false
    private var fingerDown = false
    private var ignoringScroll = false

    private var pullAllowedForGesture = false
    private var innerScrolledDown = false
    private var pulling = false
    private var pullOffset = 0f

    /**
     * After a fast fling toward page top: reveal during deceleration (fast→slow),
     * while residual momentum can still carry the page — not after it nearly stops.
     */
    private var waitingFlingReveal = false
    private var flingPeakAbsVel = 0f
    private var revealArmedAtMs = 0L
    private var lastScrollAtMs = 0L
    private var scrollVelocityY = 0f

    private val flingRevealRunnable = Runnable {
        if (!waitingFlingReveal || fingerDown) return@Runnable
        startFlingReveal(scrollVelocityY.takeIf { abs(it) > 1f } ?: flingPeakAbsVel)
    }

    private fun currentWebView(): WebView? = getChildAt(0) as? WebView

    fun syncCollapseFromUi(px: Float) {
        val height = barHeightPx.coerceAtLeast(1f)
        val next = px.coerceIn(0f, height)
        if (abs(next - collapsePx) < 0.5f) return
        if (drivingExpand || collapseAnimator?.isRunning == true) return
        collapsePx = next
    }

    private fun publishCollapse(px: Float) {
        val height = barHeightPx.coerceAtLeast(1f)
        val next = px.coerceIn(0f, height)
        if (abs(next - collapsePx) < 0.5f) return
        collapsePx = next
        onTopBarCollapsePx(next)
    }

    private fun setCollapseImmediate(px: Float) {
        collapseAnimator?.cancel()
        collapseAnimator = null
        publishCollapse(px)
    }

    private fun animateCollapseTo(target: Float, durationMs: Long = 200L) {
        val height = barHeightPx.coerceAtLeast(1f)
        val end = target.coerceIn(0f, height)
        collapseAnimator?.cancel()
        val start = collapsePx
        if (abs(start - end) < 1f) {
            publishCollapse(end)
            return
        }
        collapseAnimator = ValueAnimator.ofFloat(start, end).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { anim ->
                publishCollapse(anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun revealDurationForVelocity(velocityPxPerSec: Float): Long {
        val v = abs(velocityPxPerSec)
        return when {
            v > 3500f * density -> 140L
            v > 2000f * density -> 170L
            v > 1200f * density -> 200L
            else -> 240L
        }
    }

    private fun revealFallbackDelay(velocityPxPerSec: Float): Long {
        val v = abs(velocityPxPerSec)
        return when {
            v > 2500f * density -> 40L
            v > 1500f * density -> 56L
            else -> 72L
        }
    }

    private fun cancelFlingReveal() {
        waitingFlingReveal = false
        removeCallbacks(flingRevealRunnable)
    }

    private fun startFlingReveal(velocityHint: Float) {
        if (fingerDown || drivingExpand) return
        if (collapsePx <= 0.5f) {
            cancelFlingReveal()
            return
        }
        cancelFlingReveal()
        animateCollapseTo(0f, revealDurationForVelocity(velocityHint))
    }

    private fun requestFlingReveal(releaseYVel: Float) {
        waitingFlingReveal = true
        flingPeakAbsVel = abs(releaseYVel)
        revealArmedAtMs = SystemClock.uptimeMillis()
        removeCallbacks(flingRevealRunnable)
        postDelayed(flingRevealRunnable, revealFallbackDelay(releaseYVel))
    }

    private fun expandBarAsPageContinuation(velocityHint: Float) {
        cancelFlingReveal()
        if (collapsePx <= 0.5f || drivingExpand || fingerDown) return
        animateCollapseTo(0f, revealDurationForVelocity(velocityHint))
    }

    /**
     * Convert main-document scroll into chrome collapse (1:1) while the bar still has
     * room. Inner overflow lists that don't change WebView.scrollY are unaffected.
     */
    private fun handleWebScroll(scrollY: Int, oldScrollY: Int) {
        if (ignoringScroll) return
        val dy = scrollY - oldScrollY
        val height = barHeightPx.coerceAtLeast(1f)
        val now = SystemClock.uptimeMillis()
        val dt = (now - lastScrollAtMs).coerceAtLeast(1L)
        if (lastScrollAtMs != 0L) {
            scrollVelocityY = dy * 1000f / dt
        }
        lastScrollAtMs = now

        // Scroll down → collapse bar first by undoing that portion of page scroll.
        if (dy > 0 && collapsePx < height - 0.5f && !drivingExpand) {
            cancelFlingReveal()
            val room = height - collapsePx
            val take = dy.toFloat().coerceAtMost(room)
            if (take > 0.5f) {
                setCollapseImmediate(collapsePx + take)
                val undo = take.roundToInt()
                if (undo != 0) {
                    val wv = currentWebView()
                    if (wv != null) {
                        ignoringScroll = true
                        wv.scrollBy(0, -undo)
                        ignoringScroll = false
                    }
                }
            }
            return
        }

        // Already into the page: keep bar fully collapsed.
        if (dy > 0 && scrollY > 1 && collapsePx < height - 0.5f && !drivingExpand) {
            cancelFlingReveal()
            setCollapseImmediate(height)
            return
        }

        // Absolute top after a fast upward fling: expand as leftover page travel.
        // Do not auto-expand a partial collapse left intentionally by the finger.
        if (scrollY <= 1 && dy <= 0 && !drivingExpand && !fingerDown) {
            if (waitingFlingReveal || abs(scrollVelocityY) > flingRevealVelocity) {
                expandBarAsPageContinuation(
                    velocityHint = maxOf(abs(scrollVelocityY), flingRevealVelocity),
                )
            }
            return
        }

        // Mid-page: start reveal during fast→slow, while momentum still remains.
        if (waitingFlingReveal && !fingerDown && dy <= 0) {
            val speed = abs(scrollVelocityY)
            if (speed > flingPeakAbsVel) flingPeakAbsVel = speed

            val elapsed = now - revealArmedAtMs
            val decelerating = speed < flingPeakAbsVel * 0.88f
            val midBand = (flingPeakAbsVel * 0.62f).coerceAtLeast(revealWhileMovingPx)
            val earlyStart =
                (decelerating && speed <= midBand) ||
                    (elapsed >= 24L && decelerating && speed > revealWhileMovingPx * 0.35f)

            if (earlyStart) {
                removeCallbacks(flingRevealRunnable)
                startFlingReveal(maxOf(speed, flingRevealVelocity))
            }
        }
    }

    private fun pageAtTop(): Boolean {
        val wv = currentWebView() ?: return true
        return wv.scrollY <= 1 && !wv.canScrollVertically(-1)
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
                if (pulling) resetPull()
            }
        }
    }

    private fun cancelChildTouch(ev: MotionEvent) {
        if (sentCancelToChild) return
        sentCancelToChild = true
        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        (child as? WebView)?.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            handleWebScroll(scrollY, oldScrollY)
        }
    }

    override fun onDetachedFromWindow() {
        cancelFlingReveal()
        collapseAnimator?.cancel()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val height = barHeightPx.coerceAtLeast(1f)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                collapseAnimator?.cancel()
                cancelFlingReveal()
                downX = ev.x
                downRawY = ev.rawY
                lastRawY = ev.rawY
                fingerDown = true
                drivingExpand = false
                sentCancelToChild = false
                triggered = false
                edgeBackEligible = downX <= edgeZonePx
                edgeForwardEligible = width > 0 && downX >= width - edgeZonePx

                val wv = currentWebView()
                val atTop = pageAtTop()
                innerScrolledDown = false
                pullAllowedForGesture = topBarVisible && atTop && collapsePx < 1f
                if (pullAllowedForGesture && wv != null) {
                    probeInnerScrollAt(wv, ev.x, ev.y)
                }
                resetPull()
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                val fingerDy = ev.rawY - lastRawY
                lastRawY = ev.rawY
                val totalDx = ev.x - downX
                val totalDy = ev.rawY - downRawY

                // Pull-to-refresh when bar fully shown at top.
                if (pullAllowedForGesture && !innerScrolledDown && !triggered && !drivingExpand) {
                    val atTopNow = pageAtTop()
                    if (!pulling && atTopNow && collapsePx < 1f &&
                        totalDy > pullStartSlop && totalDy > abs(totalDx) * 2.0f
                    ) {
                        pulling = true
                        edgeBackEligible = false
                        edgeForwardEligible = false
                        cancelChildTouch(ev)
                    }
                    if (pulling) {
                        val rawPull = (totalDy - pullStartSlop) * 0.45f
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

                // Expand chrome 1:1 at page top (WebView cannot scroll further up).
                val atTop = pageAtTop()
                val verticalIntent = abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.2f
                if (verticalIntent && fingerDy > 0.1f && collapsePx > 0.5f && atTop) {
                    val next = (collapsePx - fingerDy).coerceIn(0f, height)
                    setCollapseImmediate(next)
                    drivingExpand = next > 0.5f
                    cancelChildTouch(ev)
                    if (next <= 0.5f) {
                        // Fully expanded: hand off to pull-to-refresh if still dragging down.
                        drivingExpand = false
                        if (pullAllowedForGesture || (topBarVisible && pageAtTop())) {
                            pullAllowedForGesture = true
                            pulling = true
                            pullOffset = 0f
                            onPullStateChanged(0f, false)
                        }
                    }
                    return true
                }
                if (drivingExpand) {
                    return true
                }

                // Edge-only horizontal swipe for back/forward.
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
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(ev)
                velocityTracker?.computeCurrentVelocity(1000)
                val yVel = velocityTracker?.yVelocity ?: 0f
                velocityTracker?.recycle()
                velocityTracker = null
                fingerDown = false
                // Leave collapse where the finger left it — no midpoint snap.
                drivingExpand = false
                edgeBackEligible = false
                edgeForwardEligible = false
                pullAllowedForGesture = false

                if (collapsePx >= height - 0.5f &&
                    yVel > flingRevealVelocity &&
                    !pageAtTop()
                ) {
                    requestFlingReveal(yVel)
                } else if (
                    collapsePx >= height - 0.5f &&
                    yVel > flingRevealVelocity &&
                    pageAtTop()
                ) {
                    expandBarAsPageContinuation(yVel)
                }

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
                velocityTracker?.recycle()
                velocityTracker = null
                fingerDown = false
                cancelFlingReveal()
                drivingExpand = false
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
