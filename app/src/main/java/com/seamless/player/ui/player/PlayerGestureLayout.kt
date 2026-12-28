package com.seamless.player.ui.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Touch handling for the conventional player.
 *
 *   drag down from the top      -> dismiss the player
 *   vertical drag, left half    -> brightness
 *   vertical drag, right half   -> volume
 *   horizontal drag             -> scrub, committed when you let go
 *   double tap, left / right    -> seek back / forward
 *   long press                  -> 2x speed while held
 *   single tap                  -> falls through to PlayerView, which shows its controls
 *
 * Single taps are deliberately *not* intercepted, so the controller keeps ownership of
 * show/hide. The detector is fed from onInterceptTouchEvent — which sees every event even
 * when nothing is being intercepted — and only claims the stream once a double tap or long
 * press has actually been recognised.
 */
class PlayerGestureLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    interface Listener {
        /** [delta] is movement since the last event as a fraction of height; positive is up. */
        fun onVerticalDrag(rightHalf: Boolean, delta: Float)
        fun onSeekStart()
        /** [cumulative] is total horizontal movement as a fraction of width. */
        fun onSeekDrag(cumulative: Float)
        fun onGestureEnd()
        /** The dismiss drag was carried far enough, or thrown fast enough, to commit. */
        fun onSwipeDownToClose()
        /** Double tap on one side or the other. */
        fun onDoubleTapSeek(rightHalf: Boolean)
        fun onSpeedBoostStart()
        fun onSpeedBoostEnd()

        /**
         * A touch has begun. Used to keep the controls up while something is being pressed
         * or dragged, so they cannot time out from under a finger.
         */
        fun onTouchDown()

        /**
         * A single tap was recognised. Reported, not intercepted — the tap still reaches
         * PlayerView underneath, which is what brings the controls up. This exists so the
         * chrome can *start leaving* on the release rather than after Media3 has finished
         * with it.
         */
        fun onSingleTap()

        /**
         * Whether [x], [y] lands on a control rather than on the picture.
         *
         * The detector is fed from onInterceptTouchEvent, so it sees every touch in the
         * player including ones that belong to a button — and a long press on the speed
         * button was starting the speed *boost* on top of whatever the button itself does.
         * Only the activity knows where its controls are, so it answers this and the
         * gestures below keep out of those areas entirely.
         */
        fun isOverControl(x: Float, y: Float): Boolean
    }

    var listener: Listener? = null

    /** Cleared while the screen lock is engaged, so no drag reaches the player. */
    var gesturesEnabled: Boolean = true

    /** Mirrors the setting; when off, the top band behaves like anywhere else. */
    var swipeDownToCloseEnabled: Boolean = true

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var mode = Mode.NONE
    private var rightHalf = false
    private var boosting = false

    /** Set when the detector recognised something, so the rest of the stream is ours. */
    private var claimedByDetector = false

    private var velocity: VelocityTracker? = null

    private enum class Mode { NONE, VERTICAL, SEEK, CLOSE }

    // Android inverts a child's transform before dispatching touches. Never move this receiver.
    private val card get() = getChildAt(0) as DismissCard
    private var settle: android.animation.ValueAnimator? = null
    var closing = false
        private set
    private var startedOnControl = false
    private var pointer = -1

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (closing) return true
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && settle != null && gesturesEnabled) {
            // Catch a returning card at its current position.
            stopSettle()
            mode = Mode.CLOSE
            pointer = ev.getPointerId(0)
            downY = ev.y - card.translationY
            velocity?.recycle()
            velocity = VelocityTracker.obtain().apply { addMovement(ev) }
            return true
        }
        if (mode == Mode.CLOSE && ev.actionMasked != MotionEvent.ACTION_DOWN) return onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        /**
         * onSingleTapConfirmed, which waits out the double-tap window before reporting.
         *
         * This was onSingleTapUp, chosen so the controls came up without that wait, and the
         * price was that the first tap of every double tap counted as a single tap as well:
         * the controls appeared and were put away again when the second tap landed, so a
         * seek flashed the whole transport bar. A third of a second before a lone tap counts
         * is the smaller cost, and it is the one every player with double-tap seeking pays.
         */
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (!gesturesEnabled || overControl(e)) return false
            listener?.onSingleTap()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (!gesturesEnabled || overControl(e)) return false
            claimedByDetector = true
            listener?.onDoubleTapSeek(e.x > width / 2f)
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            // Only a stationary press counts; a drag that happens to dwell is not a hold.
            // A press on a button is that button's business, not a gesture.
            if (!gesturesEnabled || mode != Mode.NONE || overControl(e)) return
            claimedByDetector = true
            boosting = true
            listener?.onSpeedBoostStart()
        }
    })

    private fun overControl(e: MotionEvent): Boolean =
        listener?.isOverControl(e.x, e.y) == true

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!gesturesEnabled) return false

        // Fed here rather than in onTouchEvent so double tap and long press are recognised
        // even while the controller still owns single taps.
        detector.onTouchEvent(ev)

        // The release has to be handled *here*, before the claim short-circuits below.
        //
        // Interception starts on the event after the one that returns true, so returning
        // true for ACTION_UP means this view's onTouchEvent never sees the release at all —
        // and a long press that ended there would leave the speed boost switched on for the
        // rest of the session. Ending it on both paths is the fix; endBoost() is idempotent.
        if (ev.actionMasked == MotionEvent.ACTION_UP ||
            ev.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            val claimed = claimedByDetector
            endBoost()
            claimedByDetector = false
            // Swallow the release of a gesture that was ours.
            //
            // A press held still until it became the speed boost has no events between its
            // down and its up, so this up is the first chance there is to claim it. Clearing the
            // claim and then letting the up through handed PlayerView a down and an up it reads
            // as a tap — and a tap on a hidden controller raises it, the moment the finger
            // lifted off a hold. Intercepting here sends PlayerView a cancel instead, so a hold
            // shows the 2x badge while held and nothing at all when released.
            if (claimed) return true

            // A tap on the picture is this layout's, not PlayerView's. Left to PlayerView, the
            // first tap of a double tap raised the controller at once; taking the release here
            // hands it a cancel instead, and the tap is answered from onSingleTapConfirmed
            // once it is known not to be half of a double tap. Buttons are not the picture.
            if (ev.actionMasked == MotionEvent.ACTION_UP && mode == Mode.NONE && !overControl(ev)) {
                velocity?.recycle()
                velocity = null
                return true
            }
        }

        if (claimedByDetector) return true

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startedOnControl = overControl(ev)
                pointer = ev.getPointerId(0)
                downX = ev.x
                downY = ev.y
                lastY = ev.y
                mode = Mode.NONE
                velocity?.recycle()
                velocity = VelocityTracker.obtain().apply { addMovement(ev) }
                // Reported for every touch, including ones that land on a button or on the
                // timeline, so the controls' linger restarts while they are being used.
                listener?.onTouchDown()
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(ev)
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (mode == Mode.NONE && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    mode = when {
                        isDismissDrag(dx, dy) -> Mode.CLOSE
                        abs(dx) > abs(dy) -> Mode.SEEK
                        else -> Mode.VERTICAL
                    }
                    rightHalf = downX > width / 2f
                    if (mode == Mode.CLOSE) applyDismissProgress(dy)
                    if (mode == Mode.SEEK) listener?.onSeekStart()
                    return true
                }
            }
        }
        // Everything else goes to the children until it turns out to be a gesture.
        return false
    }

    /** A downward, mostly-vertical drag that began in the band along the top edge. */
    private fun isDismissDrag(dx: Float, dy: Float): Boolean =
        swipeDownToCloseEnabled && !startedOnControl &&
            downY <= height * TOP_BAND &&
            dy > 0 &&
            abs(dy) > abs(dx)

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!gesturesEnabled) return true
        if (mode == Mode.CLOSE && (ev.pointerCount > 1 || ev.getPointerId(0) != pointer)) {
            mode = Mode.NONE
            velocity?.recycle()
            velocity = null
            springBack()
            return true
        }
        detector.onTouchEvent(ev)
        velocity?.addMovement(ev)

        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> when (mode) {
                Mode.VERTICAL -> {
                    // Screen coordinates grow downwards; invert so dragging up increases.
                    val delta = (lastY - ev.y) / height.coerceAtLeast(1)
                    lastY = ev.y
                    listener?.onVerticalDrag(rightHalf, delta)
                }
                Mode.SEEK -> listener?.onSeekDrag((ev.x - downX) / width.coerceAtLeast(1))
                Mode.CLOSE -> applyDismissProgress((ev.y - downY).coerceAtLeast(0f))
                Mode.NONE -> Unit
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (mode == Mode.CLOSE) finishDismiss(ev)
                else if (mode != Mode.NONE) listener?.onGestureEnd()

                endBoost()
                mode = Mode.NONE
                claimedByDetector = false
                velocity?.recycle()
                velocity = null
            }
        }
        return true
    }

    /**
     * Commits on distance *or* speed. Requiring distance alone made the gesture feel heavy:
     * a quick flick reads as "dismiss" even though it has barely travelled.
     */
    private fun finishDismiss(ev: MotionEvent) {
        if (ev.actionMasked == MotionEvent.ACTION_CANCEL) return springBack()
        val travelled = ev.y - downY
        val speed = velocity?.let {
            it.computeCurrentVelocity(1000)
            it.getYVelocity(pointer)
        } ?: 0f

        if (DismissMotion.shouldClose(travelled, height, speed, touchSlop)) animateOut(speed) else springBack()
    }

    private fun applyDismissProgress(distance: Float) {
        val y = distance.coerceIn(0f, height.toFloat())
        val fraction = y / height.coerceAtLeast(1)
        card.apply {
            translationY = y
            scaleX = 1f - fraction * DISMISS_SCALE
            scaleY = scaleX
            cornerRadius = (fraction * 4f).coerceAtMost(1f) * MAX_CORNER_DP * resources.displayMetrics.density
        }
    }

    private fun stopSettle() {
        settle?.removeAllListeners()
        settle?.cancel()
        settle = null
    }

    private fun animateOut(speed: Float) {
        closing = true
        val remaining = (height - card.translationY).coerceAtLeast(1f)
        val ms = (1000f * remaining / speed.coerceAtLeast(1f))
            .coerceIn(EXIT_MIN_MS.toFloat(), EXIT_MAX_MS.toFloat())
        // Cubic Hermite with measured starting velocity and zero terminal velocity.
        val slope = speed * ms / (1000f * remaining)
        settleTo(height.toFloat(), ms.toLong(), android.animation.TimeInterpolator { t ->
            DismissMotion.exitFraction(t, slope)
        })
    }

    private fun settleTo(target: Float, ms: Long, curve: android.animation.TimeInterpolator) {
        stopSettle()
        val animator = android.animation.ValueAnimator.ofFloat(card.translationY, target)
        settle = animator
        animator.duration = ms
        animator.interpolator = curve
        animator.addUpdateListener { applyDismissProgress(it.animatedValue as Float) }
        animator.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                settle = null
                if (closing) listener?.onSwipeDownToClose()
            }
        })
        animator.start()
    }

    /** Safe to call repeatedly; only the first call after a boost does anything. */
    private fun endBoost() {
        if (!boosting) return
        boosting = false
        listener?.onSpeedBoostEnd()
    }

    private fun springBack() = settleTo(0f, SPRING_MS, DecelerateInterpolator(1.6f))

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!closing && (mode == Mode.CLOSE || settle != null)) resetTransform()
    }

    fun resetTransform() {
        stopSettle()
        closing = false
        mode = Mode.NONE
        velocity?.recycle()
        velocity = null
        applyDismissProgress(0f)
    }

    private companion object {
        /** How far down the screen the dismiss gesture may start. */
        const val TOP_BAND = 0.40f
        /** How far the picture shrinks over a full-height drag. Subtle on purpose. */
        const val DISMISS_SCALE = 0.14f
        /** Corner rounding once the shrink is fully established. */
        const val MAX_CORNER_DP = 22f
        /** The floor and ceiling on how long the card takes to leave once committed. */
        const val EXIT_MIN_MS = 260L
        const val EXIT_MAX_MS = 430L
        const val SPRING_MS = 190L
    }
}

// Paint over the four corners. Clipping a TextureView ancestor blanks video on some drivers.
class DismissCard(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val cornerMask = Path()
    private val corner = RectF()
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

    /** Grows as the dismiss drag progresses; drives the painted corners. */
    var cornerRadius = 0f
        set(value) {
            // Half a pixel is not a corner anyone can see, and a drag delivers a value per
            // frame; redrawing for changes below that is work with nothing to show for it.
            if (abs(field - value) < 0.5f && value != 0f) return
            field = value
            rebuildCornerMask()
            invalidate()
        }


    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildCornerMask()
    }

    /** The corners themselves: four slivers, each the size of one corner and no larger. */
    private fun rebuildCornerMask() {
        cornerMask.reset()
        if (cornerRadius <= 0f || width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val r = cornerRadius
        val d = r * 2f

        // Top left.
        corner.set(0f, 0f, d, d)
        cornerMask.moveTo(0f, 0f)
        cornerMask.lineTo(0f, r)
        cornerMask.arcTo(corner, 180f, 90f)
        cornerMask.close()

        // Top right.
        corner.set(w - d, 0f, w, d)
        cornerMask.moveTo(w, 0f)
        cornerMask.lineTo(w - r, 0f)
        cornerMask.arcTo(corner, 270f, 90f)
        cornerMask.close()

        // Bottom right.
        corner.set(w - d, h - d, w, h)
        cornerMask.moveTo(w, h)
        cornerMask.lineTo(w, h - r)
        cornerMask.arcTo(corner, 0f, 90f)
        cornerMask.close()

        // Bottom left.
        corner.set(0f, h - d, d, h)
        cornerMask.moveTo(0f, h)
        cornerMask.lineTo(r, h)
        cornerMask.arcTo(corner, 90f, 90f)
        cornerMask.close()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (cornerRadius > 0f) canvas.drawPath(cornerMask, cornerPaint)
    }

}
