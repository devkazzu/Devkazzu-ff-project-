package dev.kazzu.godpanel.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import androidx.core.content.ContextCompat
import dev.kazzu.godpanel.R

/**
 * Lightweight sparkline of recent frame times (ms). Renders the last
 * [maxPoints] samples with a filled gradient area underneath.
 */
class FrameSparklineView(context: Context) : View(context) {

    private val samples = ArrayDeque<Float>()
    private val maxPoints = 150

    /** Cap in milliseconds used to normalise the Y axis. */
    var scaleCapMs: Float = 50f

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = 0x18FFFFFF
    }

    init {
        linePaint.color = ContextCompat.getColor(context, R.color.dk_red_primary)
        fillPaint.color = ContextCompat.getColor(context, R.color.dk_red_glow)
    }

    fun pushSample(frameTimeMs: Float) {
        if (frameTimeMs <= 0f || frameTimeMs > 2_000f) return
        if (samples.size >= maxPoints) samples.removeFirst()
        samples.addLast(frameTimeMs)
        invalidate()
    }

    fun clear() {
        samples.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Baseline grid at 16.7 ms (60 fps) and 33.3 ms (30 fps).
        listOf(16.67f, 33.33f).forEach { ms ->
            val y = h - (ms / scaleCapMs).coerceIn(0f, 1f) * h
            canvas.drawLine(0f, y, w, y, gridPaint)
        }

        if (samples.size < 2) return

        val path = Path()
        val fill = Path()
        val stepX = w / (maxPoints - 1)
        val offsetX = w - (samples.size - 1) * stepX

        samples.forEachIndexed { index, value ->
            val x = offsetX + index * stepX
            val y = h - (value / scaleCapMs).coerceIn(0f, 1f) * (h - 4f) - 2f
            if (index == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, h)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(offsetX + (samples.size - 1) * stepX, h)
        fill.close()

        canvas.drawPath(fill, fillPaint)
        canvas.drawPath(path, linePaint)
    }
}
