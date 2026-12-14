package dev.kazzu.godpanel.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.R

/**
 * Horizontal ping-pong ball animation used to feel the display refresh
 * rate: at higher Hz the motion stays visibly smoother.
 */
class SmoothnessTestView(context: Context) : View(context) {

    private var position = 0f
    private var animator: ValueAnimator? = null

    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.dk_red_primary)
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.dk_red_dim)
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0x33FFFFFF
    }

    val isRunning: Boolean get() = animator?.isRunning == true

    fun start() {
        if (isRunning) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1_600
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                position = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        invalidate()
    }

    fun stop() {
        animator?.cancel()
        animator = null
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = h * 0.3f
        val y = h / 2f
        canvas.drawLine(pad, y, w - pad, y, trackPaint)

        val x = pad + (w - 2 * pad) * position
        val radius = h * 0.18f
        canvas.drawLine(x - radius * 4f, y, x - radius, y, trailPaint)
        canvas.drawCircle(x, y, radius, ballPaint)
    }
}
