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
 * - Idle mode: compact translucent draggable dot
 * - Running mode: circular timer with rotating arc and MM:SS text
 * - Stop transition: shrink-and-fade animation
 */
@SuppressLint("ViewConstructor")
class CircularTimerOverlayView(
    context: Context,
    private val onDoubleTap: () -> Unit,
    private val onDragDelta: (dx: Int, dy: Int) -> Unit,
    private val onSizeChangedForWindow: (sizePx: Int) -> Unit
) : View(context) {

    enum class Mode {
        IDLE_DOT,
        RUNNING,
        SHRINKING
    }

    private val density = resources.displayMetrics.density
    val idleSizePx: Int = (38f * density).toInt()
    val runningSizePx: Int = (88f * density).toInt()

    private var mode: Mode = Mode.IDLE_DOT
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
        color = Color.argb(225, 15, 23, 42) // #E10F172A
    }

    private val idleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.argb(190, 56, 189, 248) // #BE38BDF8
    }

    private val idleCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(220, 56, 189, 248)
    }

    private val trackRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
        color = Color.argb(60, 148, 163, 184)
    }

    private val activeArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.rgb(56, 189, 248) // #38BDF8
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.argb(90, 56, 189, 248)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(248, 250, 252)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = 17f * density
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
                    onDoubleTap()
                }
                return true
            }
        }
    )

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val targetSize = if (mode == Mode.IDLE_DOT) idleSizePx else runningSizePx
        setMeasuredDimension(targetSize, targetSize)
    }

    fun showIdleDot() {
        ringAnimator.cancel()
        animate().cancel()
        mode = Mode.IDLE_DOT
        formattedTime = "00:00"
        visibility = VISIBLE
        scaleX = 0.7f
        scaleY = 0.7f
        alpha = 0f
        onSizeChangedForWindow(idleSizePx)
        requestLayout()
        animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(200L)
            .setInterpolator(OvershootInterpolator(1.2f))
            .setListener(null)
            .start()
        invalidate()
    }

    fun startRunningMode() {
        animate().cancel()
        mode = Mode.RUNNING
        formattedTime = "00:00"
        visibility = VISIBLE
        scaleX = 0.55f
        scaleY = 0.55f
        alpha = 0.85f
        onSizeChangedForWindow(runningSizePx)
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
            textPaint.textSize = if (next.length > 5) 13.5f * density else 17f * density
            invalidate()
        }
    }

    fun shrinkAndDismiss(returnToDot: Boolean) {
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
                    if (returnToDot) {
                        showIdleDot()
                    } else {
                        visibility = GONE
                    }
                }
            })
            .start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f

        if (mode == Mode.IDLE_DOT) {
            val radius = (minOf(width, height) / 2f) - (2.5f * density)
            bgPaint.color = Color.argb(190, 15, 23, 42)
            canvas.drawCircle(cx, cy, radius, bgPaint)
            canvas.drawCircle(cx, cy, radius, idleBorderPaint)
            canvas.drawCircle(cx, cy, 4.5f * density, idleCorePaint)
            return
        }

        // Running or shrinking circular timer
        val outerRadius = (minOf(width, height) / 2f) - (4f * density)
        bgPaint.color = Color.argb(232, 15, 23, 42)
        canvas.drawCircle(cx, cy, outerRadius, bgPaint)

        val pulseRadius = outerRadius - (1f * density) + (pulseFraction * 2.5f * density)
        pulsePaint.alpha = ((1f - pulseFraction) * 90).toInt().coerceIn(0, 90)
        canvas.drawCircle(cx, cy, pulseRadius, pulsePaint)

        val ringInset = 7f * density
        arcBounds.set(ringInset, ringInset, width - ringInset, height - ringInset)
        canvas.drawOval(arcBounds, trackRingPaint)
        canvas.drawArc(arcBounds, ringAngleDeg - 90f, 110f, false, activeArcPaint)

        val textY = cy - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(formattedTime, cx, textY, textPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)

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
