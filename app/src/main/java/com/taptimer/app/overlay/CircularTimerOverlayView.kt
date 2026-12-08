package com.taptimer.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.taptimer.app.data.TimeFormatters
import kotlin.math.abs

/**
 * Custom floating View supporting:
 * - Idle edge mode: completely invisible thin edge hotzone that listens for double-tap
 * - Running mode: visible circular timer with rotating arc and MM:SS text
 * - Stop transition: shrink-and-fade animation
 */
@SuppressLint("ViewConstructor")
class CircularTimerOverlayView(
    context: Context,
    private val onDoubleTap: (tapRawY: Float) -> Unit,
    private val onDragDelta: (dx: Int, dy: Int) -> Unit,
    private val onWindowSizeChanged: (widthPx: Int, heightPx: Int) -> Unit
) : View(context) {

    enum class Mode {
        IDLE_EDGE,
        RUNNING,
        SHRINKING
    }

    private val density = resources.displayMetrics.density
    val edgeWidthPx: Int = (28f * density).toInt()
    val edgeHeightPx: Int = (240f * density).toInt()
    val runningSizePx: Int = (160f * density).toInt()

    private var mode: Mode = Mode.IDLE_EDGE
    private var formattedTime: String = "00:00"
    private var ringAngleDeg: Float = 0f
    private var pulseFraction: Float = 0f

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var isDragging = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(232, 15, 23, 42)
    }

    private val trackRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f * density
        color = Color.argb(60, 148, 163, 184)
    }

    private val activeArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6.5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.rgb(56, 189, 248) // #38BDF8
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = Color.argb(90, 56, 189, 248)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(248, 250, 252)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = 32f * density
    }

    private val arcBounds = RectF()

    private val ringAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 2000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = null
        addUpdateListener {
            ringAngleDeg = it.animatedValue as Float
            pulseFraction = ((ringAngleDeg % 180f) / 180f)
            invalidate()
        }
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (mode != Mode.SHRINKING) {
                    onDoubleTap(e.rawY)
                }
                return true
            }
        }
    )

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (mode == Mode.IDLE_EDGE) {
            setMeasuredDimension(edgeWidthPx, edgeHeightPx)
        } else {
            setMeasuredDimension(runningSizePx, runningSizePx)
        }
    }

    fun enterInvisibleEdgeMode() {
        ringAnimator.cancel()
        animate().cancel()
        mode = Mode.IDLE_EDGE
        formattedTime = "00:00"
        visibility = VISIBLE
        scaleX = 1f
        scaleY = 1f
        alpha = 1f
        onWindowSizeChanged(edgeWidthPx, edgeHeightPx)
        requestLayout()
        invalidate()
    }

    fun startRunningMode() {
        animate().cancel()
        mode = Mode.RUNNING
        formattedTime = "00:00"
        visibility = VISIBLE
        scaleX = 0.5f
        scaleY = 0.5f
        alpha = 0.85f
        onWindowSizeChanged(runningSizePx, runningSizePx)
        requestLayout()
        animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(240L)
            .setInterpolator(OvershootInterpolator(1.3f))
            .setListener(null)
            .start()
        if (!ringAnimator.isStarted) {
            ringAnimator.start()
        }
        invalidate()
    }

    fun updateElapsed(elapsedMillis: Long) {
        val next = TimeFormatters.formatElapsed(elapsedMillis)
        if (next != formattedTime) {
            formattedTime = next
            textPaint.textSize = if (next.length > 5) 24f * density else 32f * density
            invalidate()
        }
    }

    fun shrinkAndDismiss(keepEdgeArmed: Boolean) {
        ringAnimator.cancel()
        animate().cancel()
        mode = Mode.SHRINKING
        animate()
            .scaleX(0f)
            .scaleY(0f)
            .alpha(0f)
            .setDuration(280L)
            .setInterpolator(AccelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (keepEdgeArmed) {
                        enterInvisibleEdgeMode()
                    } else {
                        visibility = GONE
                    }
                }
            })
            .start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mode == Mode.IDLE_EDGE) {
            // Completely invisible hotzone
            return
        }

        val cx = width / 2f
        val cy = height / 2f
        val outerRadius = (minOf(width, height) / 2f) - (4f * density)
        canvas.drawCircle(cx, cy, outerRadius, bgPaint)

        val pulseRadius = outerRadius - (1f * density) + (pulseFraction * 2.5f * density)
        pulsePaint.alpha = ((1f - pulseFraction) * 90).toInt().coerceIn(0, 90)
        canvas.drawCircle(cx, cy, pulseRadius, pulsePaint)

        val ringInset = 11f * density
        arcBounds.set(ringInset, ringInset, width - ringInset, height - ringInset)
        canvas.drawOval(arcBounds, trackRingPaint)
        canvas.drawArc(arcBounds, ringAngleDeg - 90f, 110f, false, activeArcPaint)

        val textY = cy - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(formattedTime, cx, textY, textPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)

        if (mode == Mode.IDLE_EDGE) {
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                isDragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val totalDx = event.rawX - downRawX
                val totalDy = event.rawY - downRawY
                if (!isDragging && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                    isDragging = true
                }
                if (isDragging) {
                    val stepDx = (event.rawX - lastRawX).toInt()
                    val stepDy = (event.rawY - lastRawY).toInt()
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    if (stepDx != 0 || stepDy != 0) {
                        onDragDelta(stepDx, stepDy)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        ringAnimator.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }
}
