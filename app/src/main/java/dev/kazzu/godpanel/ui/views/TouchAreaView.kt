package dev.kazzu.godpanel.ui.views

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.TouchLatencyTracker
import kotlin.math.min

/**
 * Interactive surface for the Touch Response Test.
 *
 * Renders expanding ripples for every tap, forwards the raw [MotionEvent]s
 * to a [TouchLatencyTracker] and annotates the newest ripple with the
 * measured latency once the next frame is committed.
 */
class TouchAreaView(context: Context) : View(context) {

    private data class Ripple(
        val x: Float,
        val y: Float,
        val bornAtMs: Long,
        var latencyMs: Double? = null
    )

    var tracker: TouchLatencyTracker? = null
    var onSample: ((lastMs: Double, avgMs: Double, samples: Int) -> Unit)? = null

    private val ripples = ArrayDeque<Ripple>()
    private val maxRipples = 8

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = 0x14FFFFFF
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x88FFFFFF.toInt()
        textAlign = Paint.Align.CENTER
    }

    init {
        ripplePaint.color = ContextCompat.getColor(context, R.color.dk_red_primary)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            tracker?.onEvent(event)
            addRipple(event.x, event.y)
        }
        return true
    }

    private fun addRipple(x: Float, y: Float) {
        val ripple = Ripple(x, y, android.os.SystemClock.uptimeMillis())
        ripples.addLast(ripple)
        while (ripples.size > maxRipples) ripples.removeFirst()
        // Keep the visual annotation in sync with the tracker callback.
        tracker?.addListener(latencyListener)
        invalidate()
    }

    private val latencyListener = TouchLatencyTracker.Listener { last, avg, samples ->
        ripples.lastOrNull()?.let { if (it.latencyMs == null) it.latencyMs = last }
        onSample?.invoke(last, avg, samples)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        // Subtle grid
        val step = min(w, h) / 10f
        var x = 0f
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += step
        }
        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += step
        }

        if (ripples.isEmpty()) {
            hintPaint.textSize = h * 0.045f
            canvas.drawText(
                context.getString(R.string.touch_area_hint),
                w / 2f, h / 2f, hintPaint
            )
            return
        }

        val now = android.os.SystemClock.uptimeMillis()
        textPaint.textSize = min(w, h) * 0.05f

        for (ripple in ripples) {
            val age = now - ripple.bornAtMs
            if (age > 900) continue
            val progress = age / 900f
            val alpha = ((1f - progress) * 220).toInt().coerceIn(0, 255)
            ripplePaint.alpha = alpha
            val radius = min(w, h) * (0.06f + progress * 0.16f)
            canvas.drawCircle(ripple.x, ripple.y, radius, ripplePaint)
            canvas.drawCircle(ripple.x, ripple.y, 6f, ripplePaint)

            ripple.latencyMs?.let { ms ->
                textPaint.alpha = alpha
                canvas.drawText(
                    context.getString(R.string.touch_ms_value, ms.toFloat()),
                    ripple.x, ripple.y - radius - 12f, textPaint
                )
            }
        }

        // Animate continuously while ripples are alive.
        if (ripples.any { now - it.bornAtMs <= 900 }) {
            postInvalidateOnAnimation()
        } else {
            ripples.clear()
        }
    }

    fun reset() {
        ripples.clear()
        invalidate()
    }

    /** Unused path helper kept for potential future shapes. */
    @Suppress("unused")
    private fun circlePath(cx: Float, cy: Float, r: Float): Path = Path().apply {
        addCircle(cx, cy, r, Path.Direction.CW)
    }
}
